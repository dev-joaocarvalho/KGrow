package com.kgrow.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.BadRequestException
import com.anthropic.errors.InternalServerException
import com.anthropic.errors.OverloadedException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.ServiceUnavailableException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaBase64ImageSource
import com.anthropic.models.beta.messages.BetaContentBlockParam
import com.anthropic.models.beta.messages.BetaJsonOutputFormat
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.time.Duration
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
 * Lê uma foto de refeição com o Claude e devolve os alimentos, as porções e os macros.
 * A chave da API é da própria pessoa e fica só no aparelho (veja [ApiKeys]).
 */
object FoodVision {

    const val MODEL = "claude-opus-5-5"

    class VisionException(message: String) : Exception(message)

    private val json = Json { ignoreUnknownKeys = true }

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
    private val schema: BetaJsonOutputFormat.Schema by lazy {
        fun num() = mapOf("type" to "number")
        fun str() = mapOf("type" to "string")
        val item = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "name" to str(), "grams" to num(), "kcal" to num(),
                "protein_g" to num(), "carbs_g" to num(), "fat_g" to num(),
            ),
            "required" to listOf("name", "grams", "kcal", "protein_g", "carbs_g", "fat_g"),
            "additionalProperties" to false,
        )
        BetaJsonOutputFormat.Schema.builder()
            .putAdditionalProperty("type", JsonValue.from("object"))
            .putAdditionalProperty(
                "properties",
                JsonValue.from(
                    mapOf(
                        "is_food" to mapOf("type" to "boolean"),
                        "meal" to str(),
                        "items" to mapOf("type" to "array", "items" to item),
                        "confidence" to mapOf("type" to "string", "enum" to listOf("alta", "média", "baixa")),
                        "assumptions" to str(),
                    ),
                ),
            )
            .putAdditionalProperty("required", JsonValue.from(listOf("is_food", "meal", "items", "confidence", "assumptions")))
            .putAdditionalProperty("additionalProperties", JsonValue.from(false))
            .build()
    }

    /** Chamada bloqueante: rode fora da thread principal. */
    fun analyze(apiKey: String, jpeg: ByteArray, note: String?, baseUrl: String? = null): MealAnalysis {
        val client = AnthropicOkHttpClient.builder()
            .apiKey(apiKey)
            .timeout(Duration.ofSeconds(120))
            .apply { if (baseUrl != null) baseUrl(baseUrl).maxRetries(0) }
            .build()
        try {
            val image = BetaBase64ImageSource.builder()
                .data(Base64.encodeToString(jpeg, Base64.NO_WRAP))
                .mediaType(BetaBase64ImageSource.MediaType.IMAGE_JPEG)
                .build()
            val ask = buildString {
                append("Estime os alimentos, as porções e os macros desta refeição.")
                if (!note.isNullOrBlank()) append("\nObservação da pessoa sobre a refeição: ").append(note.trim())
            }
            val params = MessageCreateParams.builder()
                .model(MODEL)
                .maxTokens(16000L)
                .system(SYSTEM)
                .addUserMessageOfContentBlockParams(listOf(BetaContentBlockParam.ofImage(image), BetaContentBlockParam.ofText(ask)))
                .outputConfig(
                    BetaOutputConfig.builder()
                        .effort(BetaOutputConfig.Effort.MEDIUM)
                        .format(BetaJsonOutputFormat.builder().schema(schema).build())
                        .build(),
                )
                // Se o modelo recusar, o servidor tenta de novo num modelo reserva em vez de parar.
                .fallbacksDefault()
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .build()

            val message = try {
                client.beta().messages().create(params)
            } catch (e: UnauthorizedException) {
                throw VisionException("A chave da API não foi aceita. Confira em Ajustes > Análise por foto.")
            } catch (e: PermissionDeniedException) {
                throw VisionException("Essa chave da API não tem permissão para usar o modelo.")
            } catch (e: RateLimitException) {
                throw VisionException("Muitas análises seguidas. Espere alguns segundos e tente de novo.")
            } catch (e: BadRequestException) {
                val msg = e.apiMessage().orElse("")
                throw VisionException(
                    if (msg.contains("credit", ignoreCase = true)) "A conta da API está sem créditos. Adicione créditos no Console da Anthropic."
                    else "Não deu para analisar esta foto. Tente outra.",
                )
            } catch (e: OverloadedException) {
                throw VisionException("O serviço está ocupado agora. Tente de novo em instantes.")
            } catch (e: InternalServerException) {
                throw VisionException("O serviço está com problema agora. Tente de novo em instantes.")
            } catch (e: ServiceUnavailableException) {
                throw VisionException("O serviço está fora do ar agora. Tente de novo em instantes.")
            } catch (e: AnthropicServiceException) {
                throw VisionException("Não deu para analisar agora (erro ${e.statusCode()}). Tente de novo.")
            } catch (e: AnthropicIoException) {
                throw VisionException("Sem conexão com a internet. Confira a rede e tente de novo.")
            }

            when (message.stopReason().orElse(null)) {
                BetaStopReason.REFUSAL -> throw VisionException("Não deu para analisar esta foto. Tente outra.")
                BetaStopReason.MAX_TOKENS -> throw VisionException("A análise ficou longa demais. Tente uma foto com menos itens.")
                else -> {}
            }
            val text = message.content().mapNotNull { it.text().orElse(null)?.text() }.joinToString("")
            val result = runCatching { json.decodeFromString(MealAnalysis.serializer(), text) }
                .getOrElse { throw VisionException("A resposta veio num formato inesperado. Tente de novo.") }
            return result.copy(items = result.items.filter { it.grams > 0 || it.kcal > 0 })
        } finally {
            client.close()
        }
    }

    /**
     * Abre a foto, endireita pela orientação da câmera e reduz para no máximo [maxEdge] px.
     * Mais resolução que isso não melhora a estimativa e só deixa a análise mais cara e lenta.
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
    private const val ANTHROPIC = "anthropic"

    fun anthropic(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ANTHROPIC, null)?.takeIf { it.isNotBlank() }

    fun setAnthropic(context: Context, key: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            if (key.isNullOrBlank()) remove(ANTHROPIC) else putString(ANTHROPIC, key.trim())
        }.apply()
    }

    /** Só o começo e o fim, para a pessoa reconhecer qual chave está salva. */
    fun mask(key: String): String = if (key.length <= 12) "••••" else key.take(7) + "…" + key.takeLast(4)
}

/** Andamento da leitura de uma refeição por foto. A foto vai junto para aparecer na tela. */
sealed interface MealScan {
    data object Idle : MealScan
    class Loading(val photo: ByteArray?) : MealScan
    class Done(val result: MealAnalysis, val photo: ByteArray?) : MealScan
    class Failed(val message: String, val photo: ByteArray?, val canRetry: Boolean) : MealScan
}
