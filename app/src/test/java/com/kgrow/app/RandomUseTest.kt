package com.kgrow.app

import android.app.Activity
import android.app.Application
import android.content.ContextWrapper
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.kgrow.app.data.*
import com.kgrow.app.rest.RestController
import com.kgrow.app.ui.Routes
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration
import kotlin.random.Random

/**
 * Milhares de toques, rolagens e textos aleatórios em todas as telas do app de verdade, sem parar.
 * Se algo fechar o app, o erro mostra a tela e os últimos passos para repetir.
 */
@RunWith(RobolectricTestRunner::class)
class RandomUseTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val typed = listOf("", "0", "72,5", "999999999", "-5", "1e30", ",,,", "NaN", "abc", "Supino", "çã🏋️", "x".repeat(300))

    private fun label(n: SemanticsNode): String = buildString {
        fun walk(x: SemanticsNode) {
            x.config.getOrNull(SemanticsProperties.ContentDescription)?.let { append(it.joinToString()).append(' ') }
            x.config.getOrNull(SemanticsProperties.Text)?.let { append(it.joinToString { t -> t.text }).append(' ') }
            if (length < 60) x.children.forEach(::walk)
        }
        walk(n)
    }.trim().take(60)

    /** Deixa o tempo do app andar: animações, atrasos e telas abrindo. */
    private fun pass(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    /** O que dá para tocar na janela da frente (um diálogo cobre a tela de trás). */
    private fun touchable(screen: Activity): List<SemanticsNode> {
        // Janelas de testes anteriores continuam na lista do sistema simulado
        fun mine(v: View) = generateSequence(v.context) { (it as? ContextWrapper)?.baseContext }.any { it === screen }
        fun roots(v: View): List<RootForTest> = (if (v is RootForTest && mine(v)) listOf(v) else emptyList()) +
            (if (v is ViewGroup) (0 until v.childCount).flatMap { roots(v.getChildAt(it)) } else emptyList())
        val front = WindowInspector.getGlobalWindowViews().map { roots(it) }.lastOrNull { it.isNotEmpty() } ?: return emptyList()
        return front.flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }.filter { n ->
            n.config.getOrNull(SemanticsProperties.Disabled) == null &&
                (n.config.contains(SemanticsActions.OnClick) || n.config.contains(SemanticsActions.SetText) || n.config.contains(SemanticsActions.ScrollBy))
        }
    }

    private fun use(base: Int, data: AppData, change: (Settings) -> Settings = { it }) {
        // KGROW_SEED e KGROW_STEPS permitem uma rodada mais longa ou diferente, sem mudar o código
        val seed = base + (System.getenv("KGROW_SEED")?.toIntOrNull() ?: 0)
        val steps = System.getenv("KGROW_STEPS")?.toIntOrNull() ?: 1000
        val app = ApplicationProvider.getApplicationContext<Application>()
        // Um celular sem o aplicativo que abriria o link também não pode derrubar o app
        shadowOf(app).checkActivities(true)
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val repo = Repository.get(app)
        val ready = Settings(onboarded = true, vProgramAdded = true, whiteDefault = true, sex = Sex.MALE, birthYear = 2000, heightCm = 178, profileWeightKg = 78.0)
        repo.updateData { data }
        repo.updateSettings { change(ready) }

        val rnd = Random(seed)
        val log = ArrayDeque<String>()
        fun note(s: String) { log += s; if (log.size > 25) log.removeFirst() }
        // Sem isto o relógio simulado nunca para enquanto houver animação na tela
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        var background: Throwable? = null
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> background = e }
        rule.mainClock.autoAdvance = false
        val screen = rule.activity
        try {
            pass(1500)
            val vm = ViewModelProvider(screen)[AppViewModel::class.java]
            fun routes() = listOf(
                Routes.HOME, Routes.ROUTINES, Routes.EXERCISES, Routes.PROGRESS, Routes.SETTINGS, Routes.HISTORY, Routes.BODY, Routes.PROGRAMS,
                Routes.TODAY, Routes.RECOVERY, Routes.WATER, Routes.HYPERTROPHY, Routes.GYM, Routes.NUTRITION, Routes.DIET_CALC, Routes.routine("new"), Routes.exerciseEdit("new"),
                Routes.exercise(vm.allExercises().random(rnd).id),
            ) + vm.data.value.routines.take(1).map { Routes.routine(it.id) } + vm.data.value.workouts.take(1).map { Routes.workoutDetail(it.id) } +
                if (vm.data.value.active != null) List(4) { Routes.WORKOUT } else emptyList()
            var acted = 0
            repeat(steps) { i ->
                if (i % 14 == 0) { val r = routes().random(rnd); note("== $r"); vm.openRoute.value = r; pass(900); assertNull("não abriu $r", vm.openRoute.value) }
                val n = touchable(screen).randomOrNull(rnd) ?: run { pass(400); return@repeat }
                val set = n.config.getOrNull(SemanticsActions.SetText)
                val scroll = n.config.getOrNull(SemanticsActions.ScrollBy)
                val click = n.config.getOrNull(SemanticsActions.OnClick)
                val hold = n.config.getOrNull(SemanticsActions.OnLongClick)
                acted++
                when {
                    set != null -> typed.random(rnd).let { t -> note("digita '${t.take(12)}' em ${label(n)}"); set.action?.invoke(AnnotatedString(t)) }
                    scroll != null -> { note("rola"); scroll.action?.invoke(0f, rnd.nextInt(-900, 1800).toFloat()) }
                    hold != null && rnd.nextInt(3) == 0 -> { note("segura ${label(n)}"); hold.action?.invoke() }
                    click != null -> { note("toca ${label(n)}"); click.action?.invoke() }
                }
                pass(listOf(50L, 350L, 700L).random(rnd))
                background?.let { throw it }
            }
            assertTrue("só $acted ações: as telas ficaram vazias", acted > steps * 0.8)
        } catch (e: Throwable) {
            throw AssertionError("Semente $seed: ${e::class.simpleName}: ${e.message?.take(300)}\n" + log.joinToString("\n"), e)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
            RestController.skip()
        }
    }

    private fun demo() = TestData.demoData(System.currentTimeMillis())

    @Test fun historicoCheio() = use(1, demo())
    @Test fun historicoCheioDeNovo() = use(2, demo())
    @Test fun claroEmLibras() = use(3, demo()) { it.copy(themeMode = ThemeMode.LIGHT, unit = WeightUnit.LB, goal = BodyGoal.CUT) }
    @Test fun appVazio() = use(4, AppData())
    @Test fun semPerfil() = use(5, AppData(routines = DailyPlanner.starterRoutines())) { Settings(onboarded = true, vProgramAdded = true, whiteDefault = true) }
    @Test fun treinoAberto() = use(6, demo().let { d ->
        d.copy(active = Workout(name = "Treino", exercises = listOf("squat", "plank", "treadmill", "pull_up").map { WorkoutExercise(exerciseId = it, sets = List(3) { WorkoutSet() }) }))
    })
    @Test fun primeiroAcesso() = use(7, AppData()) { Settings() }
}
