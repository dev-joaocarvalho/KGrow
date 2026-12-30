package com.kgrow.app

import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.kgrow.app.data.RestSound
import com.kgrow.app.data.Settings
import com.kgrow.app.rest.RestController
import com.kgrow.app.rest.RestReceiver
import com.kgrow.app.rest.RestSounds
import com.kgrow.app.rest.RestTimer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Sons e notificação do descanso. As imagens da notificação saem em app/build/ui/descanso. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
class RestTest {
    private lateinit var app: Application
    private val nm get() = app.getSystemService(NotificationManager::class.java)
    private val out = File(System.getProperty("user.dir"), "build/ui/descanso").apply { mkdirs() }

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        RestController.init(app)
        RestController.configure(Settings())
        RestController.inForeground = false
    }

    @After fun tearDown() { RestController.skip(); RestController.configure(Settings()); RestController.inForeground = false }

    private fun timer(left: Int, total: Int) = RestTimer("Supino reto", System.currentTimeMillis() + left * 1000L, total, "Próxima: Supino reto · série 3 de 4 · 80 kg × 8")

    private fun render(name: String, layout: Int, r: RestTimer, night: Boolean) {
        RuntimeEnvironment.setQualifiers(if (night) "+night" else "+notnight")
        val ctx = ContextThemeWrapper(app, android.R.style.Theme_DeviceDefault_DayNight)
        val root = FrameLayout(ctx).apply { setBackgroundColor(if (night) Color.rgb(32, 33, 36) else Color.WHITE); setPadding(32, 24, 32, 24) }
        root.addView(RestController.countdownView(layout, r, "Supino reto · série 3 de 4 · 80 kg × 8").apply(ctx, root))
        root.measure(View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // Recolhida, a parte do app na notificação tem 48 dp de altura
        if (layout == R.layout.notif_rest) assertTrue("alta demais: ${root.height - 48}px", root.height - 48 <= 96)
        assertTrue((root.getChildAt(0) as ViewGroup).childCount == 2)
    }

    @Test fun `a contagem aparece inteira no tema claro e no escuro`() {
        for (night in listOf(false, true)) {
            val t = if (night) "escuro" else "claro"
            RestController.configure(Settings())
            render("aberta-$t", R.layout.notif_rest_big, timer(84, 120), night)
            render("recolhida-$t", R.layout.notif_rest, timer(84, 120), night)
            RestController.configure(Settings(accent = 0xFF6C8CFF))
            render("aberta-$t-cor", R.layout.notif_rest_big, timer(18, 90), night)
        }
    }

    @Test fun `cada som tem arquivo valido e canal proprio`() {
        RestSound.entries.forEach { s ->
            RestController.configure(Settings(restSound = s))
            val done = nm.notificationChannels.filter { it.id.startsWith("rest_done") }
            assertEquals("só o canal da escolha atual fica", 1, done.size)
            assertEquals(RestSounds.uri(app, s), done.single().sound)
            if (s == RestSound.NONE || s == RestSound.SYSTEM) return@forEach
            val id = app.resources.getIdentifier("rest_${s.name.lowercase()}", "raw", app.packageName)
            assertNotEquals("sem arquivo para $s", 0, id)
            val wav = app.resources.openRawResource(id).readBytes()
            assertEquals("RIFF", String(wav, 0, 4)); assertEquals("WAVE", String(wav, 8, 4))
            val pcm = java.nio.ByteBuffer.wrap(wav, 44, wav.size - 44).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer().let { b -> ShortArray(b.remaining()).also(b::get) }
            assertTrue("$s baixo demais", pcm.maxOf { kotlin.math.abs(it.toInt()) } > 20_000)
            assertTrue("$s termina com estalo", pcm.takeLast(20).all { kotlin.math.abs(it.toInt()) < 400 })
            assertTrue("$s dura ${pcm.size / 32_000f}s", pcm.size / 32_000f in 0.5f..2.5f)
        }
    }

    @Test fun `trocar a vibracao troca o canal sem perder o som`() {
        RestController.configure(Settings(restSound = RestSound.BOXE, vibrate = false))
        val c = nm.getNotificationChannel(RestController.doneChannel())
        assertFalse(c.shouldVibrate()); assertEquals(RestSounds.uri(app, RestSound.BOXE), c.sound)
    }

    @Test fun `o aviso de fim oferece mais 30 segundos`() {
        RestController.onAlarm("Supino", "Próxima: Supino · série 3 de 4", System.currentTimeMillis())
        val n = shadowOf(nm).allNotifications.last()
        assertEquals("Hora da série", n.extras.getString("android.title"))
        assertEquals("Supino · série 3 de 4", n.extras.getString("android.text"))
        RestReceiver().onReceive(app, shadowOf(n.actions.single().actionIntent).savedIntent)
        val r = RestController.state.value!!
        assertEquals(30, r.total); assertEquals("Próxima: Supino · série 3 de 4", r.next)
    }

    @Test fun `botoes da notificacao mudam o tempo e pulam`() {
        RestController.start("Supino", 60, "Próxima: Supino")
        val before = RestController.state.value!!.endsAt
        RestReceiver().onReceive(app, Intent(RestController.ACTION_ADD + ":15"))
        assertEquals(before + 15_000, RestController.state.value!!.endsAt)
        RestReceiver().onReceive(app, Intent(RestController.ACTION_SKIP))
        assertNull(RestController.state.value)
    }

    @Test fun `ajustes antigos sem o campo de som abrem com o padrao`() {
        val s = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString<Settings>("""{"vibrate":false}""")
        assertEquals(RestSound.MARIMBA, s.restSound); assertTrue(s.restCountdown)
    }
}
