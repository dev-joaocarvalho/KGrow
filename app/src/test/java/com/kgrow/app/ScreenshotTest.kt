package com.kgrow.app

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.kgrow.app.data.*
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp

/**
 * Gera as imagens das telas usadas no README, com dados de demonstração.
 * Rode com: ./gradlew :app:testDebugUnitTest --tests "*ScreenshotTest*"
 * As imagens vão para docs/screenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class ScreenshotTest {

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val out = File(System.getProperty("user.dir"), "../docs/screenshots").apply { mkdirs() }

    private fun demoData(now: Long) = TestData.demoData(now)

    private fun shoot(vm: AppViewModel, route: String?, name: String, settle: Long = 2500) {
        if (route != null) vm.openRoute.value = route
        rule.mainClock.advanceTimeBy(settle)
        rule.onRoot().captureRoboImage(File(out, "$name.png").path)
    }

    @Test
    fun screens() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = AppViewModel(app)
        val now = System.currentTimeMillis()
        // Sem o último treino, que dependendo da hora faz de hoje um dia de descanso
        vm.repo.updateData { demoData(now).let { d -> d.copy(workouts = d.workouts.filter { it.startedAt < now - 40 * 3600_000L }) } }
        vm.repo.updateSettings { it.copy(onboarded = true, userName = "", sex = com.kgrow.app.data.Sex.MALE, birthYear = 2000, heightCm = 178, goal = com.kgrow.app.data.BodyGoal.BULK, activity = com.kgrow.app.data.ActivityLevel.LIGHT, weeklyGoal = 5) }

        rule.mainClock.autoAdvance = false
        rule.setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            KGrowTheme(settings) { KGrowApp(vm) }
        }

        shoot(vm, null, "01-inicio", 3500)
        shoot(vm, Routes.TODAY, "25-treino-de-hoje")
        shoot(vm, Routes.RECOVERY, "26-recuperacao")
        shoot(vm, Routes.HYPERTROPHY, "02-coach")
        shoot(vm, Routes.PROGRESS, "03-progresso")
        shoot(vm, Routes.EXERCISES, "04-exercicios")
        shoot(vm, Routes.exercise("lat_pulldown"), "05-exercicio")
        shoot(vm, Routes.ROUTINES, "06-treinos")
        shoot(vm, Routes.WATER, "07-agua")
        shoot(vm, Routes.GYM, "09-academia")
        shoot(vm, Routes.NUTRITION, "11-nutricao")

        val plan = DailyPlanner.plans(vm.data.value.workouts, vm.allExercises(), vm.settings.value, body = vm.data.value.body).first()
        vm.startPlan(plan)
        shoot(vm, Routes.WORKOUT, "08-treino-ao-vivo", 3000)
        shoot(vm, Routes.HOME, "28-inicio-treinando", 3000)
        vm.discardWorkout()
        vm.repo.updateSettings { it.copy(themeMode = com.kgrow.app.data.ThemeMode.LIGHT) }
        shoot(vm, Routes.HOME, "27-inicio-claro", 3500)
    }

    /** Cartões do personal: semana planejada e troca inteligente de exercício. */
    @Test
    fun trainer() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = AppViewModel(app)
        val now = System.currentTimeMillis()
        vm.repo.updateData { demoData(now) }
        vm.repo.updateSettings { it.copy(onboarded = true, unavailableExercises = setOf("hack_squat")) }
        val all = vm.allExercises()
        val week = WeekPlanner.plan(vm.data.value.workouts, all, vm.settings.value, vm.data.value.body, now)
        val lateral = all.first { it.id == "lateral_raise_cable" }
        val subs = Substitutes.suggest(lateral, all, vm.settings.value, vm.data.value.workouts)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            KGrowTheme(settings) {
                androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                    androidx.compose.foundation.layout.Column(
                        androidx.compose.ui.Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                    ) {
                        com.kgrow.app.ui.components.WeekPlanCard(week)
                        com.kgrow.app.ui.components.GymSetupCard {}
                    }
                    com.kgrow.app.ui.components.SmartSwapDialog("Elevação lateral na polia", subs, { _, _ -> }, {}, {})
                }
            }
        }
        rule.mainClock.advanceTimeBy(2500)
        rule.onRoot().captureRoboImage(File(out, "10-personal.png").path)
    }

    /** Primeiro acesso em etapas. */
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test
    fun onboarding() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = AppViewModel(app)
        vm.repo.updateData { AppData() }
        vm.repo.updateSettings { Settings(onboarded = false) }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            KGrowTheme(settings) { KGrowApp(vm) }
        }
        fun shot(name: String) = com.github.takahirom.roborazzi.captureScreenRoboImage(File(out, name).path)
        fun next(wait: Long = 1500) {
            rule.onNodeWithText("Continuar").performClick()
            rule.mainClock.advanceTimeBy(wait)
        }
        rule.mainClock.advanceTimeBy(2500)
        shot("12-boas-vindas.png")
        rule.onNodeWithText("Montar meu plano").performClick()
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithText("Masculino").performClick()
        rule.onNode(hasSetTextAction() and hasText("Idade")).performTextInput("27")
        rule.onNode(hasSetTextAction() and hasText("Altura")).performTextInput("178")
        rule.onNode(hasSetTextAction() and hasText("Peso")).performTextInput("79")
        rule.onNodeWithText("Moderado").performClick()
        rule.mainClock.advanceTimeBy(800)
        next() // nível
        next(2500) // objetivo
        shot("13-objetivo.png")
        next() // foco
        next(2500) // rotina
        shot("17-rotina.png")
        next() // academia
        next(3000) // plano
        shot("18-plano.png")
        val plan = rule.onNode(hasScrollAction() and hasAnyDescendant(hasText("Seu plano está pronto")))
        repeat(2) {
            plan.performTouchInput { swipeUp(startY = bottom * 0.85f, endY = bottom * 0.2f, durationMillis = 2000) }
            rule.mainClock.advanceTimeBy(600)
        }
        rule.mainClock.advanceTimeBy(1500)
        shot("19-regras.png")
    }

    /** Coach: check-in do dia e análise depois do treino. */
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    @Test
    fun coach() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = AppViewModel(app)
        val now = System.currentTimeMillis()
        vm.repo.updateData { demoData(now) }
        vm.repo.updateSettings { it.copy(onboarded = true, userName = "", sex = com.kgrow.app.data.Sex.MALE, birthYear = 2000, heightCm = 178, goal = com.kgrow.app.data.BodyGoal.BULK) }
        // Último treino com um recorde para a análise ter o que mostrar
        val last = vm.data.value.workouts.first()
        val boosted = last.copy(exercises = last.exercises.mapIndexed { k, ex ->
            if (k == 0) ex.copy(sets = ex.sets.map { s -> if (s.type == SetType.WARMUP) s else s.copy(weight = (s.weight ?: 0.0) + 5.0) }) else ex
        })
        vm.repo.updateData { a -> a.copy(workouts = listOf(boosted) + a.workouts.drop(1)) }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            KGrowTheme(settings) { KGrowApp(vm) }
        }
        rule.mainClock.advanceTimeBy(3000)
        rule.onNodeWithText("Como você está hoje?", substring = true).performClick()
        rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithText("Bem").performClick()
        rule.onNodeWithText("Alta").performClick()
        rule.onNodeWithText("Nenhuma").performClick()
        rule.mainClock.advanceTimeBy(1200)
        com.github.takahirom.roborazzi.captureScreenRoboImage(File(out, "15-checkin.png").path)
        rule.onNodeWithText("Ajustar treino").performClick()
        vm.openRoute.value = Routes.workoutDetail(boosted.id)
        rule.mainClock.advanceTimeBy(3000)
        rule.onRoot().captureRoboImage(File(out, "14-analise.png").path)
        vm.openRoute.value = Routes.NUTRITION
        rule.mainClock.advanceTimeBy(2500)
        repeat(2) {
            rule.onRoot().performTouchInput { swipeUp(startY = bottom * 0.85f, endY = bottom * 0.25f, durationMillis = 2000) }
            rule.mainClock.advanceTimeBy(600)
        }
        rule.mainClock.advanceTimeBy(1500)
        rule.onRoot().captureRoboImage(File(out, "16-natural.png").path)
        vm.openRoute.value = Routes.WIDGETS
        rule.mainClock.advanceTimeBy(2500)
        rule.onRoot().captureRoboImage(File(out, "24-widgets.png").path)
        vm.openRoute.value = Routes.HYPERTROPHY
        rule.mainClock.advanceTimeBy(2500)
        // O relógio do teste é manual: rola aos poucos até o cartão das repetições chegar ao topo
        for (i in 1..40) {
            val at = rule.onAllNodesWithText("6, 12 ou 20 repetições?").fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.top
            if (at != null && at < 600f) break
            rule.onRoot().performTouchInput { swipeUp(startY = bottom * 0.6f, endY = bottom * 0.48f, durationMillis = 900) }
            rule.mainClock.advanceTimeBy(1500)
        }
        rule.onRoot().captureRoboImage(File(out, "23-ciencia.png").path)
    }

    /** Calculadora de dieta e a leitura de uma refeição por foto. */
    @Test
    fun diet() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = AppViewModel(app)
        val now = System.currentTimeMillis()
        vm.repo.updateData { demoData(now) }
        vm.repo.updateSettings { it.copy(onboarded = true, userName = "", sex = Sex.MALE, birthYear = 2000, heightCm = 178, goal = BodyGoal.BULK, activity = ActivityLevel.LIGHT) }

        rule.mainClock.autoAdvance = false
        rule.setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            KGrowTheme(settings) { KGrowApp(vm) }
        }

        shoot(vm, Routes.DIET_CALC, "20-calculadora")
        repeat(2) {
            rule.onRoot().performTouchInput { swipeUp(startY = bottom * 0.85f, endY = bottom * 0.2f, durationMillis = 2000) }
            rule.mainClock.advanceTimeBy(800)
        }
        rule.mainClock.advanceTimeBy(1500)
        rule.onRoot().captureRoboImage(File(out, "21-calculadora-conta.png").path)

    }

    /** Resultado da leitura de uma refeição por foto, já somando nas metas do dia. */
    @Test
    fun mealPhoto() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = AppViewModel(app)
        vm.repo.updateData { demoData(System.currentTimeMillis()) }
        vm.repo.updateSettings { it.copy(onboarded = true, sex = Sex.MALE, birthYear = 2000, heightCm = 178, goal = BodyGoal.BULK, activity = ActivityLevel.LIGHT) }
        val targets = Nutrition.targets(vm.settings.value, vm.data.value.body)
        val eaten = vm.data.value.foodOn(java.time.LocalDate.now()).totals()
        val state = MealScan.Done(
            MealAnalysis(
                isFood = true, meal = "Arroz, feijão, frango e salada",
                items = listOf(
                    FoodItem("Arroz branco", 150.0, 195.0, 3.8, 42.0, 0.4),
                    FoodItem("Feijão carioca", 100.0, 76.0, 4.8, 13.6, 0.5),
                    FoodItem("Peito de frango grelhado", 130.0, 213.0, 40.3, 0.0, 4.6),
                    FoodItem("Salada de alface e tomate", 80.0, 15.0, 0.8, 2.8, 0.2),
                    FoodItem("Azeite", 5.0, 44.0, 0.0, 0.0, 5.0),
                ),
                confidence = "alta",
                assumptions = "Considerei o frango grelhado com um fio de óleo e um fio de azeite na salada.",
            ),
            photo = null,
        )
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            KGrowTheme(settings) {
                androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow) {
                    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().padding(top = 28.dp)) {
                        com.kgrow.app.ui.components.MealScanContent(state, targets, eaten, { _, _ -> }, {}, {})
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(2500)
        rule.onRoot().captureRoboImage(File(out, "22-foto-refeicao.png").path)
    }
}
