package com.kgrow.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import com.kgrow.app.data.*
import com.kgrow.app.rest.RestController
import com.kgrow.app.widget.WidgetKind
import com.kgrow.app.widget.todayPlan
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Desenha cada widget como a tela inicial faria. As imagens saem em app/build/ui/widgets. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xxhdpi")
class WidgetTest {
    private lateinit var app: Application
    private val repo get() = Repository.get(app)
    private val out = File(System.getProperty("user.dir"), "build/ui/widgets").apply { mkdirs() }
    private val profile = Settings(onboarded = true, sex = Sex.MALE, birthYear = 2000, heightCm = 178, goal = BodyGoal.BULK, activity = ActivityLevel.LIGHT)

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        RestController.init(app)
        repo.updateSettings { profile }
        repo.updateData { TestData.demoData(System.currentTimeMillis()) }
    }

    @After fun tearDown() = RestController.skip()

    private fun texts(v: View): List<String> = when (v) {
        is TextView -> listOf(v.text.toString())
        is android.view.ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }

    private fun draw(k: WidgetKind, w: Int, h: Int): Pair<Bitmap, List<String>> {
        val views = runBlocking { k.create().compose(app, size = DpSize(w.dp, h.dp)) }
        val root = FrameLayout(app)
        root.addView(views.apply(app, root))
        root.measure(View.MeasureSpec.makeMeasureSpec(w * 3, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h * 3, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w * 3, h * 3)
        val bmp = Bitmap.createBitmap(w * 3, h * 3, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        return bmp to texts(root)
    }

    private fun sheet(name: String, size: (WidgetKind) -> Pair<Int, Int>, columns: Int) {
        val all = WidgetKind.entries.map { k -> size(k).let { (w, h) -> draw(k, w, h) } }
        all.forEachIndexed { i, (_, t) -> assertTrue("${WidgetKind.entries[i]} vazio: $t", t.any { it.isNotBlank() }) }
        val cw = all.maxOf { it.first.width } + 24; val ch = all.maxOf { it.first.height } + 24
        val rows = (all.size + columns - 1) / columns
        val bmp = Bitmap.createBitmap(cw * columns, ch * rows, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp).apply { drawColor(Color.rgb(108, 116, 140)) }
        all.forEachIndexed { i, (b, _) -> c.drawBitmap(b, (i % columns) * cw + 12f, (i / columns) * ch + 12f, null) }
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun usual(k: WidgetKind) = when (k) { WidgetKind.TODAY, WidgetKind.VOLUME -> 340 to 220; else -> 340 to 140 }

    @Test fun `todos desenham no escuro, no claro, pequenos e sem dados`() {
        sheet("escuro", ::usual, 2)
        // As amostras da galeria e do seletor do Android saem daqui: copie de build/ui/widgets para res/drawable-nodpi
        WidgetKind.entries.forEach { k -> usual(k).let { (w, h) -> File(out, "widget_${k.name.lowercase()}.webp").outputStream().use { o -> draw(k, w, h).first.compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, o) } } }
        sheet("pequeno", { 160 to 160 }, 4)
        sheet("minimo", { if (it == WidgetKind.VOLUME) 180 to 110 else 110 to 110 }, 4)
        repo.updateSettings { profile.copy(themeMode = ThemeMode.LIGHT, accent = 0xFF6C8CFF) }
        sheet("claro", ::usual, 2)
        repo.updateSettings { Settings() }; repo.updateData { AppData() }
        sheet("vazio", ::usual, 2)
    }

    /** Esticado na tela inicial, nada some: o Android descarta sem avisar o que passa de 10 itens numa coluna. */
    @Test fun `esticado o widget continua inteiro`() {
        repo.updateData { AppData() }
        for ((w, h) in listOf(260 to 314, 340 to 420, 400 to 600)) {
            WidgetKind.entries.forEach { k ->
                org.robolectric.shadows.ShadowLog.clear()
                val (bmp, texts) = draw(k, w, h)
                val cut = org.robolectric.shadows.ShadowLog.getLogs().filter { "Truncated" in it.msg.orEmpty() }
                assertTrue("$k em $w x $h perdeu itens: ${cut.map { it.msg }}", cut.isEmpty())
                if (k == WidgetKind.TODAY) assertTrue("sem o botão em $w x $h: $texts", "Começar" in texts)
                if (h == 420) File(out, "alto-${k.name.lowercase()}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test fun `treino em andamento e descanso aparecem na hora`() {
        val plan = todayPlan(repo.data.value, profile)!!
        repo.updateData { it.copy(active = DailyPlanner.toWorkout(plan)) }
        val today = draw(WidgetKind.TODAY, 340, 220)
        assertTrue(today.second.toString(), "EM ANDAMENTO" in today.second && "Continuar" in today.second)
        RestController.start("Supino", 90, "Próxima: Supino · série 2 de 4")
        val rest = draw(WidgetKind.REST, 340, 140)
        assertTrue(rest.second.toString(), "Pular" in rest.second && rest.second.any { it.startsWith("01:") })
        val small = draw(WidgetKind.REST, 110, 110)
        assertTrue(small.second.toString(), "Pular" in small.second)
        File(out, "contando-minimo.png").outputStream().use { small.first.compress(Bitmap.CompressFormat.PNG, 100, it) }
        File(out, "andamento.png").outputStream().use { today.first.compress(Bitmap.CompressFormat.PNG, 100, it) }
        File(out, "contando.png").outputStream().use { rest.first.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun `cada widget esta registrado no Android`() {
        val info = app.packageManager.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_RECEIVERS).receivers!!.map { it.name }
        WidgetKind.entries.forEach { assertTrue("${it.name} fora do manifesto", it.receiver.name in info) }
    }
}
