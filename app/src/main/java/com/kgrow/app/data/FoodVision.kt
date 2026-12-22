package com.kgrow.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import kotlin.math.max
import kotlin.math.roundToInt

/** Um alimento visto na foto, com a porção estimada e os macros dessa porção. */
@Serializable
data class FoodItem(
    val name: String,
    val grams: Double,
    val kcal: Double,
    @SerialName("protein_g") val proteinG: Double,
    @SerialName("carbs_g") val carbsG: Double,
    @SerialName("fat_g") val fatG: Double,
) {
    /** Mesmo alimento com outra porção: os macros acompanham na mesma proporção. */
    fun withGrams(g: Double): FoodItem {
        val f = if (grams > 0) g / grams else 1.0
        return copy(grams = g, kcal = kcal * f, proteinG = proteinG * f, carbsG = carbsG * f, fatG = fatG * f)
    }
}

@Serializable
data class MealAnalysis(
    @SerialName("is_food") val isFood: Boolean,
    val meal: String,
    val items: List<FoodItem>,
    val confidence: String,
    val assumptions: String,
)

fun List<FoodItem>.toEntry(name: String) = FoodEntry(
    name = name,
    kcal = sumOf { it.kcal }.roundToInt(),
    proteinG = (sumOf { it.proteinG } * 10).roundToInt() / 10.0,
    carbsG = (sumOf { it.carbsG } * 10).roundToInt() / 10.0,
    fatG = (sumOf { it.fatG } * 10).roundToInt() / 10.0,
)

/**
 * Lê uma foto de refeição com o Gemini, do Google, no plano grátis, e devolve os alimentos,
 * as porções e os macros. A chave é da própria pessoa, grátis, e fica só no aparelho (veja [ApiKeys]).
 */
object FoodVision {

    /**
     * Modelos do plano grátis, do preferido ao reserva. Cada modelo tem a própria cota do dia:
     * se a de um acabar (ou ele sair do ar), o próximo assume e a foto continua sendo lida.
     */
    val MODELS = listOf("gemini-helium", "gemini-3.8-flash", "gemini-flash-lite-latest")

    const val KEY_URL = "https://aistudio.google.com/apikey"
    private const val BASE_URL = "https://generativelanguage.googleapis.com"

    class VisionException(message: String) : Exception(message)

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private const val SYSTEM = """Você é um nutricionista que estima calorias e macronutrientes a partir de fotos de refeições.
Identifique cada alimento visível e estime a porção em gramas pelo tamanho no prato, pelos talheres, pelas mãos e pelas embalagens.
Calcule kcal, proteína, carboidrato e gordura de cada porção com base em tabelas de composição como a TACO e a do USDA.
Inclua óleo, manteiga, molhos e açúcar quando aparecerem ou forem comuns no preparo (por exemplo, arroz e carnes refogados levam óleo).
Se houver um rótulo com tabela nutricional legível, use os valores do rótulo para a porção mostrada.
Quando a pessoa mandar uma observação sobre a refeição, ela vale mais do que o que você supôs pela foto.
Use nomes curtos em português do Brasil. Em "meal", dê um nome curto para a refeição inteira (por exemplo "Arroz, feijão e frango").
Em "assumptions", diga em uma ou duas frases curtas o que você supôs e não dá para ver com certeza (tipo de preparo, óleo, recheio).
Em "confidence", use "alta" quando os alimentos e as porções estão claros, "média" quando há alguma dúvida e "baixa" quando a foto não deixa ver bem.
Se a foto não mostrar comida nem bebida, responda com is_food false e items vazio."""

    /** Formato fixo da resposta: o app lê os números direto, sem interpretar texto. */
    private val schema: JsonObject by lazy {
        val numFields = listOf("grams", "kcal", "protein_g", "carbs_g", "fat_g")
        buildJsonObject {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("is_food") { put("type", "boolean") }
                putJsonObject("meal") { put("type", "string") }
                putJsonObject("items") {
                    put("type", "array")
                    putJsonObject("items") {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("name") { put("type", "string") }
                            numFields.forEach { f -> putJsonObject(f) { put("type", "number") } }
                        }
                        putJsonArray("required") { add("name"); numFields.forEach { add(it) } }
                    }
                }
                putJsonObject("confidence") {
                    put("type", "string")
                    putJsonArray("enum") { add("alta"); add("média"); add("baixa") }
                }
                putJsonObject("assumptions") { put("type", "string") }
            }
            putJsonArray("required") { listOf("is_food", "meal", "items", "confidence", "assumptions").forEach { add(it) } }
        }
    }

    /** Resultado de uma tentativa com um modelo. */
    private sealed interface Attempt {
        class Ok(val analysis: MealAnalysis) : Attempt
        /** Vale tentar o próximo modelo (cota do dia, modelo fora do ar ou ocupado). */
        class Next(val error: VisionException) : Attempt
    }

    /** Chamada bloqueante: rode fora da thread principal. */
    fun analyze(apiKey: String, jpeg: ByteArray, note: String?, baseUrl: String = BASE_URL): MealAnalysis {
        val image = Base64.getEncoder().encodeToString(jpeg)
        val ask = buildString {
            append("Estime os alimentos, as porções e os macros desta refeição.")
            if (!note.isNullOrBlank()) append("\nObservação da pessoa sobre a refeição: ").append(note.trim())
        }
        var last: VisionException? = null
        for (model in MODELS) {
            when (val r = attempt(baseUrl, apiKey, model, image, ask)) {
                is Attempt.Ok -> return r.analysis
                is Attempt.Next -> last = r.error
            }
        }
        throw last ?: VisionException("Não deu para analisar agora. Tente de novo.")
    }

    private fun attempt(baseUrl: String, apiKey: String, model: String, image: String, ask: String): Attempt {
        val body = buildJsonObject {
            put("model", model)
            put("system_instruction", SYSTEM)
            putJsonArray("input") {
                addJsonObject {
                    put("type", "image")
                    put("data", image)
                    put("mime_type", "image/jpeg")
                }
                addJsonObject {
                    put("type", "text")
                    put("text", ask)
                }
            }
            putJsonObject("generation_config") {
                put("thinking_level", "low")
                put("max_output_tokens", 8192)
            }
            putJsonObject("response_format") {
                put("type", "text")
                put("mime_type", "application/json")
                put("schema", schema)
            }
            // A foto não fica guardada no Google depois da resposta
            put("store", false)
        }.toString()

        val conn = (URL(baseUrl.trimEnd('/') + "/v1beta/interactions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 90_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
            setRequestProperty("Api-Revision", "2026-05-20")
        }
        try {
            val code: Int
            val text: String
            try {
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                code = conn.responseCode
                text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            } catch (e: java.net.SocketTimeoutException) {
                return Attempt.Next(VisionException("A análise demorou demais. Confira a rede e tente de novo."))
            } catch (e: IOException) {
                throw VisionException("Sem conexão com a internet. Confira a rede e tente de novo.")
            }
            if (code !in 200..299) return failure(code, text)
            return Attempt.Ok(parse(text))
        } finally {
            conn.disconnect()
        }
    }

    /** Traduz o erro do serviço: alguns valem tentar outro modelo, outros param na hora. */
    private fun failure(code: Int, body: String): Attempt.Next {
        val error = runCatching { json.parseToJsonElement(body).obj("error") }.getOrNull()
        val kind = (error?.str("code").orEmpty() + " " + error?.str("status").orEmpty()).lowercase()
        val message = error?.str("message").orEmpty()
        val keyProblem = code == 401 || kind.contains("authentication") || kind.contains("api_key") ||
            message.contains("API key", ignoreCase = true)
        return when {
            keyProblem -> throw VisionException(
                "A chave não foi aceita. Se acabou de criar, espere um minuto e tente de novo; se não, confira em Ajustes > Análise por foto.",
            )
            code == 403 -> throw VisionException("Essa chave não tem permissão para usar o Gemini. Crie outra no Google AI Studio.")
            code == 429 && (kind.contains("rate_limit") || kind.contains("too_many")) ->
                Attempt.Next(VisionException("Muitas análises seguidas. Espere um minuto e tente de novo."))
            code == 429 -> Attempt.Next(VisionException("A cota grátis de hoje acabou. Ela volta de madrugada, por volta das 5h."))
            code >= 500 -> Attempt.Next(VisionException("O serviço está ocupado agora. Tente de novo em instantes."))
            // Modelo trocado de nome, fora do plano grátis ou que não aceita algum campo: tenta o próximo
            else -> Attempt.Next(VisionException("Não deu para analisar agora (erro $code). Tente de novo."))
        }
    }

    /** Lê o texto da resposta. Aceita o formato novo (steps) e o antigo (candidates). */
    private fun parse(body: String): MealAnalysis {
        val root = runCatching { json.parseToJsonElement(body) as JsonObject }
            .getOrElse { throw VisionException("A resposta veio num formato inesperado. Tente de novo.") }
        val status = root.str("status")
        if (status == "failed") throw VisionException("Não deu para analisar esta foto. Tente outra.")

        val fromSteps = root.arr("steps")?.filterIsInstance<JsonObject>()
            ?.lastOrNull { it.str("type") == "model_output" }
            ?.let { texts(it.arr("content")) }
        val fromOutputs = texts(root.arr("outputs"))
        val fromCandidates = (root.arr("candidates")?.firstOrNull() as? JsonObject)
            ?.obj("content")?.let { texts(it.arr("parts")) }
        val text = listOf(fromSteps, fromOutputs, fromCandidates).firstOrNull { !it.isNullOrBlank() }

        val tooLong = VisionException("A análise ficou longa demais. Tente uma foto com menos itens.")
        if (text.isNullOrBlank()) {
            if (status == "incomplete") throw tooLong
            throw VisionException("Não deu para analisar esta foto. Tente outra.")
        }
        val result = runCatching { json.decodeFromString(MealAnalysis.serializer(), stripFence(text)) }
            .getOrElse {
                if (status == "incomplete") throw tooLong
                throw VisionException("A resposta veio num formato inesperado. Tente de novo.")
            }
        return result.copy(items = result.items.filter { it.grams > 0 || it.kcal > 0 })
    }

    private fun texts(arr: JsonArray?): String? = arr?.filterIsInstance<JsonObject>()
        ?.filter { it.str("type").let { t -> t == null || t == "text" } }
        ?.mapNotNull { it.str("text") }
        ?.joinToString("")

    /** Se o texto vier entre ```json ... ```, tira as cercas. */
    private fun stripFence(text: String): String {
        val t = text.trim()
        if (!t.startsWith("```")) return t
        return t.substringAfter('\n').substringBeforeLast("```").trim()
    }

    private fun JsonElement.obj(name: String) = (this as? JsonObject)?.get(name) as? JsonObject
    private fun JsonObject.arr(name: String) = get(name) as? JsonArray
    private fun JsonObject.str(name: String) = (get(name) as? JsonPrimitive)?.contentOrNull

    /**
     * Abre a foto, endireita pela orientação da câmera e reduz para no máximo [maxEdge] px.
     * Mais resolução que isso não melhora a estimativa e só deixa a análise mais lenta.
     */
    fun prepareJpeg(context: Context, uri: Uri, maxEdge: Int = 1280): ByteArray? = runCatching { decode(context, uri, maxEdge) }.getOrNull()

    private fun decode(context: Context, uri: Uri, maxEdge: Int): ByteArray? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val rotation = resolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        val scale = minOf(1f, maxEdge.toFloat() / max(decoded.width, decoded.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(rotation)
        }
        val bitmap = if (scale < 1f || rotation != 0f) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        } else decoded
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
    }
}

/** Chaves de serviços externos. Ficam fora dos ajustes para não irem no backup exportado. */
object ApiKeys {
    private const val PREFS = "kgrow-private"
    private const val GEMINI = "gemini"
    private const val OLD_ANTHROPIC = "anthropic"

    fun gemini(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // A chave paga da versão anterior não é mais usada: apaga do aparelho
        if (prefs.contains(OLD_ANTHROPIC)) prefs.edit().remove(OLD_ANTHROPIC).apply()
        return prefs.getString(GEMINI, null)?.takeIf { it.isNotBlank() }
    }

    fun setGemini(context: Context, key: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            if (key.isNullOrBlank()) remove(GEMINI) else putString(GEMINI, key.trim())
        }.apply()
    }

    /** Só o começo e o fim, para a pessoa reconhecer qual chave está salva. */
    fun mask(key: String): String = if (key.length <= 12) "••••" else key.take(6) + "…" + key.takeLast(4)
}

/** Andamento da leitura de uma refeição por foto. A foto vai junto para aparecer na tela. */
sealed interface MealScan {
    data object Idle : MealScan
    class Loading(val photo: ByteArray?) : MealScan
    class Done(val result: MealAnalysis, val photo: ByteArray?) : MealScan
    class Failed(val message: String, val photo: ByteArray?, val canRetry: Boolean) : MealScan
}
