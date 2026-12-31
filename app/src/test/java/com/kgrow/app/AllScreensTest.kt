package com.kgrow.app

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.kgrow.app.data.*
import com.kgrow.app.rest.RestController
import com.kgrow.app.ui.KGrowApp
import com.kgrow.app.ui.Routes
import com.kgrow.app.ui.theme.KGrowTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Abre todas as telas em vários temas, tamanhos de tela e de letra. As imagens saem em app/build/ui. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class AllScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun walk(folder: String, data: AppData, fontScale: Float = 1f, change: (Settings) -> Settings = { it }) {
        val out = File(System.getProperty("user.dir"), "build/ui/$folder").apply { deleteRecursively(); mkdirs() }
        val vm = AppViewModel(ApplicationProvider.getApplicationContext<Application>())
        vm.repo.updateData { data }
        vm.repo.updateSettings { change(Settings(onboarded = true, sex = Sex.MALE, birthYear = 2000, heightCm = 178, goal = BodyGoal.BULK, activity = ActivityLevel.LIGHT)) }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) { KGrowTheme(settings) { KGrowApp(vm) } }
        }
        val routes = listOfNotNull(
            null to "inicio", Routes.TODAY to "hoje", Routes.RECOVERY to "recuperacao", Routes.HYPERTROPHY to "coach", Routes.PROGRESS to "progresso", Routes.EXERCISES to "exercicios",
            Routes.exercise("lat_pulldown") to "exercicio", Routes.exercise("hip_thrust") to "exercicio2", Routes.ROUTINES to "treinos", Routes.PROGRAMS to "programas",
            Routes.WATER to "agua", Routes.GYM to "academia", Routes.NUTRITION to "nutricao", Routes.DIET_CALC to "dieta", Routes.BODY to "corpo",
            Routes.HISTORY to "historico", Routes.SETTINGS to "ajustes", Routes.WIDGETS to "widgets", Routes.exerciseEdit("new") to "novo-exercicio", Routes.routine("new") to "nova-rotina",
            data.routines.firstOrNull()?.let { Routes.routine(it.id) to "rotina" },
            data.workouts.firstOrNull()?.let { Routes.workoutDetail(it.id) to "treino-feito" },
        )
        for ((route, name) in routes) {
            if (route != null) vm.openRoute.value = route
            rule.mainClock.advanceTimeBy(2500)
            rule.onRoot().captureRoboImage(File(out, "$name.png").path)
            repeat(2) { i ->
                rule.onRoot().performTouchInput { swipeUp(startY = bottom * 0.75f, endY = bottom * 0.35f, durationMillis = 1200) }
                rule.mainClock.advanceTimeBy(1800)
                rule.onRoot().captureRoboImage(File(out, "$name-rolado${i + 1}.png").path)
            }
        }
        vm.startPlan(DailyPlanner.plans(vm.data.value.workouts, vm.allExercises(), vm.settings.value, body = vm.data.value.body).first())
        vm.openRoute.value = Routes.WORKOUT
        rule.mainClock.advanceTimeBy(3000)
        rule.onRoot().captureRoboImage(File(out, "treino.png").path)
        // Fim da série de trabalho: a pergunta do esforço e, depois da resposta, o peso novo da próxima
        val first = vm.data.value.active!!.exercises.first()
        val work = first.sets.first { it.type != SetType.WARMUP }
        first.sets.takeWhile { it.id != work.id }.forEach { vm.toggleSetDone(first.id, it.id) }
        vm.toggleSetDone(first.id, work.id)
        rule.mainClock.advanceTimeBy(1500)
        rule.onRoot().captureRoboImage(File(out, "treino-esforco.png").path)
        vm.markEffort(first.id, work.id, Effort.EASY)
        rule.mainClock.advanceTimeBy(1500)
        rule.onRoot().captureRoboImage(File(out, "treino-ajustado.png").path)
        RestController.skip()
        rule.onRoot().performTouchInput { swipeUp(startY = bottom * 0.75f, endY = bottom * 0.35f, durationMillis = 1200) }
        rule.mainClock.advanceTimeBy(1800)
        rule.onRoot().captureRoboImage(File(out, "treino-rolado.png").path)
        RestController.init(ApplicationProvider.getApplicationContext())
        RestController.start("Supino reto", 90, "Próxima: Supino reto · série 3 de 4 · 80 kg × 8")
        rule.mainClock.advanceTimeBy(1500)
        rule.onRoot().captureRoboImage(File(out, "treino-descanso.png").path)
        RestController.skip()
        montage(out)
    }

    /** A folha de sons, que abre do treino e dos ajustes. */
    @Test fun somDoDescanso() {
        rule.setContent {
            KGrowTheme(Settings(themeMode = ThemeMode.LIGHT)) {
                androidx.compose.material3.Surface { com.kgrow.app.ui.components.RestSoundContent(Settings()) {} }
            }
        }
        rule.onRoot().captureRoboImage(File(System.getProperty("user.dir"), "build/ui/descanso/sons.png").path)
    }

    /** Junta as telas numa folha só, em tamanho reduzido, para comparar de uma vez. */
    private fun montage(dir: File) {
        val files = dir.listFiles { f -> f.extension == "png" && !f.name.startsWith("_") }!!.sortedBy { it.lastModified() }
        files.chunked(12).forEachIndexed { page, group ->
            val first = android.graphics.BitmapFactory.decodeFile(group[0].path)
            val w = 330
            val h = w * first.height / first.width
            val sheet = android.graphics.Bitmap.createBitmap(w * 6 + 50, (h + 10) * 2, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(sheet).apply { drawColor(android.graphics.Color.rgb(90, 90, 120)) }
            group.forEachIndexed { i, f ->
                val x = (i % 6) * (w + 10); val y = (i / 6) * (h + 10)
                val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(android.graphics.BitmapFactory.decodeFile(f.path), null, android.graphics.Rect(x, y, x + w, y + h), paint)
            }
            File(dir, "_folha$page.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun demo() = TestData.demoData(System.currentTimeMillis())

    @Test fun padrao() = walk("padrao", demo())

    @Test fun claro() = walk("claro", demo()) { it.copy(themeMode = ThemeMode.LIGHT) }

    @Test fun vazio() = walk("vazio", AppData())

    @Test
    @Config(sdk = [35], qualifiers = "w320dp-h568dp-xhdpi")
    fun telaPequenaLetraGrande() = walk("pequena", demo(), fontScale = 1.3f)
}
