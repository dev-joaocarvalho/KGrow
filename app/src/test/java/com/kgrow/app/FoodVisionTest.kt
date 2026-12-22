package com.kgrow.app

import com.kgrow.app.data.FoodItem
import com.kgrow.app.data.FoodVision
import com.kgrow.app.data.toEntry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Confere o pedido que o app monta e a leitura da resposta, com um servidor falso no lugar do Gemini. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FoodVisionTest {

    private lateinit var server: MockWebServer
    private val photo = ByteArray(64) { it.toByte() }

    @Before fun start() { server = MockWebServer().apply { start() } }
    @After fun stop() { server.shutdown() }

    private val base get() = server.url("/").toString()

    private fun reply(code: Int, body: String) =
        server.enqueue(MockResponse().setResponseCode(code).setHeader("content-type", "application/json").setBody(body))

    private val meal = """{"is_food":true,"meal":"Arroz, feijão e frango","items":[""" +
        """{"name":"Arroz branco","grams":150,"kcal":195,"protein_g":3.8,"carbs_g":42,"fat_g":0.4},""" +
        """{"name":"Frango grelhado","grams":120,"kcal":198,"protein_g":37.2,"carbs_g":0,"fat_g":4.3}],""" +
        """"confidence":"alta","assumptions":"Considerei o frango grelhado com um fio de óleo."}"""

    /** Resposta no formato da Interactions API: o texto fica no passo model_output. */
    private fun interaction(text: String, status: String = "completed") = buildJsonObject {
        put("id", "v1_test")
        put("object", "interaction")
        put("model", FoodVision.MODELS.first())
        put("status", status)
        putJsonArray("steps") {
            addJsonObject { put("type", "user_input") }
            addJsonObject {
                put("type", "model_output")
                putJsonArray("content") { addJsonObject { put("type", "text"); put("text", text) } }
            }
        }
        putJsonObject("usage") { put("total_tokens", 900) }
    }.toString()

    private fun error(http: Int, code: String, message: String) =
        reply(http, """{"error":{"code":"$code","message":"$message"}}""")

    @Test
    fun buildsRequestAndReadsMeal() {
        reply(200, interaction(meal))
        val result = FoodVision.analyze("free-test-key-123456789", photo, "frango grelhado", base)

        assertTrue(result.isFood)
        assertEquals(2, result.items.size)
        assertEquals("alta", result.confidence)
        val entry = result.items.toEntry(result.meal)
        assertEquals(393, entry.kcal)
        assertEquals(41.0, entry.proteinG, 0.01)

        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/v1beta/interactions", req.path)
        assertEquals("free-test-key-123456789", req.getHeader("x-goog-api-key"))

        val body = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
        assertEquals("gemini-helium", body["model"]!!.jsonPrimitive.content)
        assertFalse(body["store"]!!.jsonPrimitive.boolean)
        assertTrue(body["system_instruction"]!!.jsonPrimitive.content.contains("nutricionista"))
        val format = body["response_format"]!!.jsonObject
        assertEquals("application/json", format["mime_type"]!!.jsonPrimitive.content)
        assertEquals(5, format["schema"]!!.jsonObject["required"]!!.jsonArray.size)
        val input = body["input"]!!.jsonArray
        assertEquals("image", input[0].jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals("image/jpeg", input[0].jsonObject["mime_type"]!!.jsonPrimitive.content)
        assertTrue(input[1].jsonObject["text"]!!.jsonPrimitive.content.contains("frango grelhado"))
    }

    @Test
    fun dailyQuotaMovesToTheNextFreeModel() {
        error(429, "quota_exceeded", "Daily quota exceeded")
        reply(200, interaction(meal))
        val result = FoodVision.analyze("free-test-key-123456789", photo, null, base)
        assertEquals(2, result.items.size)
        assertEquals("gemini-helium", modelOf(server.takeRequest().body.readUtf8()))
        assertEquals("gemini-3.8-flash", modelOf(server.takeRequest().body.readUtf8()))
    }

    @Test
    fun allQuotasGoneSaysWhenItComesBack() {
        repeat(FoodVision.MODELS.size) { error(429, "quota_exceeded", "Daily quota exceeded") }
        expectMessage("cota grátis") { FoodVision.analyze("free-test-key-123456789", photo, null, base) }
        assertEquals(FoodVision.MODELS.size, server.requestCount)
    }

    @Test
    fun wrongKeyStopsWithClearMessage() {
        error(401, "authentication", "The API key is missing, invalid, or expired.")
        expectMessage("chave") { FoodVision.analyze("wrong-key-123456789012", photo, null, base) }
        assertEquals(1, server.requestCount)
    }

    @Test
    fun legacyResponseShapeStillReads() {
        val legacy = buildJsonObject {
            putJsonArray("candidates") {
                addJsonObject {
                    putJsonObject("content") {
                        putJsonArray("parts") { addJsonObject { put("text", "```json\n$meal\n```") } }
                    }
                }
            }
        }.toString()
        reply(200, legacy)
        val result = FoodVision.analyze("free-test-key-123456789", photo, null, base)
        assertEquals("Arroz, feijão e frango", result.meal)
    }

    @Test
    fun cutOffAnswerIsReported() {
        reply(200, interaction("{\"is_food\":true,\"meal\":\"Arr", status = "incomplete"))
        expectMessage("longa demais") { FoodVision.analyze("free-test-key-123456789", photo, null, base) }
    }

    @Test
    fun portionChangeScalesMacros() {
        val item = FoodItem("Arroz", 100.0, 130.0, 2.7, 28.0, 0.3)
        val bigger = item.withGrams(250.0)
        assertEquals(325.0, bigger.kcal, 0.01)
        assertEquals(70.0, bigger.carbsG, 0.01)
    }

    private fun modelOf(body: String) = Json.parseToJsonElement(body).jsonObject["model"]!!.jsonPrimitive.content

    private fun expectMessage(part: String, block: () -> Unit) {
        try {
            block()
            fail("devia falhar")
        } catch (e: FoodVision.VisionException) {
            assertTrue("mensagem: ${e.message}", e.message!!.contains(part))
        }
    }
}
