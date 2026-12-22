package com.kgrow.app

import com.kgrow.app.data.FoodVision
import com.kgrow.app.data.toEntry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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

/** Confere o pedido que o app monta e a leitura da resposta, com um servidor falso no lugar da API. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FoodVisionTest {

    private lateinit var server: MockWebServer

    @Before fun start() { server = MockWebServer().apply { start() } }
    @After fun stop() { server.shutdown() }

    private fun reply(code: Int, body: String) =
        server.enqueue(MockResponse().setResponseCode(code).setHeader("content-type", "application/json").setBody(body))

    private val meal = """{"is_food":true,"meal":"Arroz, feijão e frango","items":[""" +
        """{"name":"Arroz branco","grams":150,"kcal":195,"protein_g":3.8,"carbs_g":42,"fat_g":0.4},""" +
        """{"name":"Frango grelhado","grams":120,"kcal":198,"protein_g":37.2,"carbs_g":0,"fat_g":4.3}],""" +
        """"confidence":"alta","assumptions":"Considerei o frango grelhado com um fio de óleo."}"""

    private fun message(text: String, stop: String = "end_turn") = Json.encodeToString(
        kotlinx.serialization.json.JsonObject.serializer(),
        kotlinx.serialization.json.buildJsonObject {
            put("id", kotlinx.serialization.json.JsonPrimitive("msg_test"))
            put("type", kotlinx.serialization.json.JsonPrimitive("message"))
            put("role", kotlinx.serialization.json.JsonPrimitive("assistant"))
            put("model", kotlinx.serialization.json.JsonPrimitive(FoodVision.MODEL))
            put("content", kotlinx.serialization.json.buildJsonArray {
                add(kotlinx.serialization.json.buildJsonObject {
                    put("type", kotlinx.serialization.json.JsonPrimitive("text"))
                    put("text", kotlinx.serialization.json.JsonPrimitive(text))
                })
            })
            put("stop_reason", kotlinx.serialization.json.JsonPrimitive(stop))
            put("usage", kotlinx.serialization.json.buildJsonObject {
                put("input_tokens", kotlinx.serialization.json.JsonPrimitive(1500))
                put("output_tokens", kotlinx.serialization.json.JsonPrimitive(300))
            })
        },
    )

    private val photo = ByteArray(64) { it.toByte() }

    @Test
    fun buildsRequestAndReadsMeal() {
        reply(200, message(meal))
        val result = FoodVision.analyze("sk-ant-test", photo, "frango grelhado", baseUrl = server.url("/").toString())

        assertTrue(result.isFood)
        assertEquals(2, result.items.size)
        assertEquals("alta", result.confidence)
        val entry = result.items.toEntry(result.meal)
        assertEquals(393, entry.kcal)
        assertEquals(41.0, entry.proteinG, 0.01)

        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertTrue(req.path!!.startsWith("/v1/messages"))
        val auth = (req.getHeader("x-api-key") ?: "") + (req.getHeader("authorization") ?: "")
        assertTrue(auth.contains("sk-ant-test"))
        assertTrue(req.getHeader("anthropic-beta")!!.contains("server-side-fallback-2026-07-01"))

        val body = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
        assertEquals(FoodVision.MODEL, body["model"]!!.jsonPrimitive.content)
        assertEquals("default", body["fallbacks"]!!.jsonPrimitive.content)
        val output = body["output_config"]!!.jsonObject
        assertEquals("medium", output["effort"]!!.jsonPrimitive.content)
        val format = output["format"]!!.jsonObject
        assertEquals("json_schema", format["type"]!!.jsonPrimitive.content)
        val schema = format["schema"]!!.jsonObject
        assertFalse(schema["additionalProperties"]!!.jsonPrimitive.boolean)
        assertEquals(5, schema["required"]!!.jsonArray.size)

        val content = body["messages"]!!.jsonArray[0].jsonObject["content"]!!.jsonArray
        val image = content[0].jsonObject
        assertEquals("image", image["type"]!!.jsonPrimitive.content)
        assertEquals("image/jpeg", image["source"]!!.jsonObject["media_type"]!!.jsonPrimitive.content)
        assertTrue(content[1].jsonObject["text"]!!.jsonPrimitive.content.contains("frango grelhado"))
    }

    @Test
    fun wrongKeyGivesClearMessage() {
        reply(401, """{"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}""")
        try {
            FoodVision.analyze("sk-ant-wrong", photo, null, baseUrl = server.url("/").toString())
            fail("devia falhar")
        } catch (e: FoodVision.VisionException) {
            assertTrue(e.message!!.contains("chave"))
        }
    }

    @Test
    fun noCreditsGivesClearMessage() {
        reply(400, """{"type":"error","error":{"type":"invalid_request_error","message":"Your credit balance is too low to access the Anthropic API."}}""")
        try {
            FoodVision.analyze("sk-ant-test", photo, null, baseUrl = server.url("/").toString())
            fail("devia falhar")
        } catch (e: FoodVision.VisionException) {
            assertTrue(e.message!!.contains("créditos"))
        }
    }

    @Test
    fun refusalIsReported() {
        reply(200, message("", stop = "refusal"))
        try {
            FoodVision.analyze("sk-ant-test", photo, null, baseUrl = server.url("/").toString())
            fail("devia falhar")
        } catch (e: FoodVision.VisionException) {
            assertTrue(e.message!!.contains("foto"))
        }
    }

    @Test
    fun portionChangeScalesMacros() {
        val item = com.kgrow.app.data.FoodItem("Arroz", 100.0, 130.0, 2.7, 28.0, 0.3)
        val bigger = item.withGrams(250.0)
        assertEquals(325.0, bigger.kcal, 0.01)
        assertEquals(70.0, bigger.carbsG, 0.01)
    }
}
