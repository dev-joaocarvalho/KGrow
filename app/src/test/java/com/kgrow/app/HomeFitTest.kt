package com.kgrow.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.kgrow.app.data.*
import com.kgrow.app.rest.RestController
import com.kgrow.app.ui.KGrowApp
import com.kgrow.app.ui.theme.KGrowTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** O início cabe numa tela só, sem rolar, do celular pequeno ao tablet e em cada situação do dia. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w820dp-h1200dp-xhdpi")
class HomeFitTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private class Phone(val name: String, val w: Int, val h: Int, val font: Float = 1f)

    /** Altura já sem a barra de status e a de navegação, que o Android simulado não desenha. */
    private val phones = listOf(
        Phone("360x640", 360, 568), Phone("360x640 letra 1,15", 360, 568, 1.15f), Phone("360x800", 360, 724), Phone("360x800 letra 1,3", 360, 724, 1.3f),
        Phone("393x851", 393, 795), Phone("412x915", 412, 861), Phone("412x915 letra 1,3", 412, 861, 1.3f), Phone("800x1200", 800, 1130),
    )

    private fun fits(folder: String, data: AppData, rest: Boolean = false, change: (Settings) -> Settings = { it }) {
        val out = File(System.getProperty("user.dir"), "build/ui/inicio").apply { mkdirs() }
        val vm = AppViewModel(ApplicationProvider.getApplicationContext<Application>())
        vm.repo.updateData { data }
        vm.repo.updateSettings { change(Settings(onboarded = true, gymConfigured = true, sex = Sex.MALE, birthYear = 2000, heightCm = 178, goal = BodyGoal.BULK, activity = ActivityLevel.LIGHT, weeklyGoal = 5)) }
        RestController.init(ApplicationProvider.getApplicationContext())
        if (rest) RestController.start("Supino reto", 90, "Próxima: Supino reto")
        var phone by mutableStateOf(phones.first())
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, phone.font)) {
                KGrowTheme(settings) { Box(Modifier.requiredSize(phone.w.dp, phone.h.dp).testTag("celular")) { KGrowApp(vm) } }
            }
        }
        val cut = mutableListOf<String>()
        val shots = phones.map { p ->
            phone = p
            rule.mainClock.advanceTimeBy(2500)
            val range = rule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }
            assertEquals("a rolagem do início", 1, range.size)
            val extra = range.single().maxValue() / 2
            if (extra > 0) cut += "${p.name}: faltam ${extra.toInt()} dp"
            val f = File(out, "tmp-$folder-${p.name.filter { it.isLetterOrDigit() }}.png")
            rule.onNodeWithTag("celular").captureRoboImage(f.path)
            f
        }
        RestController.skip()
        sheet(File(out, "$folder.png"), shots)
        shots.forEach { it.delete() }
        assertTrue("$folder precisa rolar em: $cut", cut.isEmpty())
    }

    private fun sheet(to: File, files: List<File>) {
        val shots = files.map { BitmapFactory.decodeFile(it.path) }
        val h = 900
        val widths = shots.map { it.width * h / it.height }
        val sheet = Bitmap.createBitmap(widths.sum() + 12 * shots.size, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { drawColor(android.graphics.Color.rgb(90, 90, 120)) }
        var x = 0
        shots.forEachIndexed { i, b ->
            canvas.drawBitmap(b, null, Rect(x, 0, x + widths[i], h), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
            x += widths[i] + 12
        }
        to.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun demo() = TestData.demoData(System.currentTimeMillis())

    /** Sem o último treino da demonstração, que dependendo da hora faz de hoje um dia de descanso. */
    @Test fun treinoDoDia() = fits("treino", demo().let { d -> d.copy(workouts = d.workouts.filter { it.startedAt < System.currentTimeMillis() - 40 * 3600_000L }) }) { it.copy(userName = "Maria Fernanda") }

    @Test fun diaDeDescanso() {
        val now = System.currentTimeMillis()
        // Treinou o corpo todo ontem e hoje, várias vezes: o coach manda descansar
        val heavy = (0..5).map { d ->
            Workout(
                name = "Corpo inteiro", startedAt = now - d * 24 * 3600_000L - 2 * 3600_000L, endedAt = now - d * 24 * 3600_000L - 3600_000L,
                exercises = listOf("squat", "bench_press", "barbell_row", "overhead_press", "deadlift").map { id -> WorkoutExercise(exerciseId = id, sets = List(6) { WorkoutSet(weight = 60.0, reps = 8, done = true) }) },
            )
        }
        fits("descanso", AppData(workouts = heavy)) { it.copy(themeMode = ThemeMode.LIGHT) }
    }

    @Test fun treinoAberto() = fits(
        "andamento",
        demo().let { d -> d.copy(active = Workout(name = "Pernas e abdômen", startedAt = System.currentTimeMillis() - 212_000, exercises = listOf("squat", "leg_curl").map { WorkoutExercise(exerciseId = it, sets = List(4) { i -> WorkoutSet(done = i == 0) }) })) },
        rest = true,
    )

    @Test fun recemInstalado() = fits("vazio", AppData()) { Settings(onboarded = true) }
}
