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
import kotlin.math.roundToInt
import kotlin.random.Random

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

    private val day = 24L * 3600 * 1000

    /** Doze semanas de treino em V com progressão realista, água de hoje e medidas corporais. */
    private fun demoData(now: Long): AppData {
        val rnd = Random(7)
        val pull = listOf("lat_pulldown" to 55.0, "chest_supported_row" to 50.0, "pullover_cable" to 25.0, "reverse_pec_deck" to 30.0, "lateral_raise_cable" to 7.5, "incline_curl" to 12.0)
        val push = listOf("incline_bench_db" to 26.0, "chest_press_machine" to 60.0, "lateral_raise_cable" to 7.5, "cable_crossover" to 15.0, "overhead_ext_cable" to 22.5, "triceps_pushdown" to 30.0)
        val legs = listOf("hack_squat" to 80.0, "rdl" to 70.0, "leg_curl_seated" to 45.0, "calf_standing" to 60.0, "cable_crunch" to 35.0)
        val arms = listOf("lateral_raise" to 10.0, "shoulder_press_machine" to 40.0, "reverse_pec_deck" to 30.0, "preacher_curl" to 25.0, "overhead_ext_cable" to 22.5, "hammer_curl" to 14.0)
        val days = listOf("V · Costas e bíceps" to pull, "V · Peito, ombros e tríceps" to push, "V · Pernas e abdômen" to legs, "V · Ombros e braços" to arms)
        val workouts = mutableListOf<Workout>()
        // Treinos em seg, ter, qui e sex das últimas 6 semanas, terminando ontem
        var t = now - 84 * day
        var i = 0
        while (t < now - day) {
            val dow = ((t / day) + 3) % 7 // 0 = segunda
            if (dow in listOf(0L, 1L, 3L, 4L)) {
                val week = ((t - (now - 84 * day)) / (7 * day)).toInt()
                // Semana 6 foi de deload: só dois treinos leves
                val deloadWeek = week == 6
                if (deloadWeek && dow >= 3L) { t += day; continue }
                val (name, list) = days[i % days.size]
                val start = t + 18L * 3600 * 1000 + rnd.nextLong(0, 3600_000)
                val exercises = list.map { (id, base) ->
                    // Ombros e costas evoluem bem; supino travado para o coach ter o que ajustar
                    val gain = if (id == "chest_press_machine") 0.0 else 0.016 * week
                    val w = (base * (1 + gain) / 2.5).roundToInt() * 2.5
                    val sets = List(if (deloadWeek) 1 else if (id.contains("lateral") || id == "lat_pulldown") 4 else 3) { s ->
                        WorkoutSet(weight = w, reps = (11 - s + rnd.nextInt(-1, 2)).coerceAtLeast(6), done = true, rpe = 8.0 + s * 0.5)
                    }
                    WorkoutExercise(exerciseId = id, sets = listOf(WorkoutSet(type = SetType.WARMUP, weight = (w * 0.5 / 2.5).roundToInt() * 2.5, reps = 10, done = true)) + sets, restSeconds = 90)
                }
                workouts += Workout(name = if (deloadWeek) "$name · Deload" else name, startedAt = start, endedAt = start + 62L * 60 * 1000 + rnd.nextLong(0, 900_000), exercises = exercises)
                i++
            }
            t += day
        }
        val body = (0..12).map { w ->
            BodyEntry(date = now - (84 - w * 7) * day, weightKg = 77.0 + w * 0.2, bodyFat = 16.0 - w * 0.15, waistCm = 83.0 - w * 0.1)
        }
        val water = listOf(500, 300, 500, 250, 400).mapIndexed { k, ml -> WaterEntry(time = now - (5 - k) * 3600_000L, ml = ml) }
        return AppData(
            routines = DailyPlanner.starterRoutines(),
            folders = listOf("Shape em V"),
            workouts = workouts.sortedByDescending { it.startedAt },
            body = body,
            water = water,
            favoriteExercises = setOf("lateral_raise_cable", "lat_pulldown", "incline_bench_db"),
            food = listOf(QuickFoods[2], QuickFoods[2], QuickFoods[7], QuickFoods[0], QuickFoods[1], QuickFoods[3], QuickFoods[4]).mapIndexed { k, f -> f.copy(date = now - (7 - k) * 1800_000L) },
        )
    }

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
        vm.repo.updateData { demoData(now) }
        vm.repo.updateSettings { it.copy(onboarded = true, userName = "", sex = com.kgrow.app.data.Sex.MALE, birthYear = 2000, heightCm = 178, goal = com.kgrow.app.data.BodyGoal.BULK, activity = com.kgrow.app.data.ActivityLevel.LIGHT) }

        rule.mainClock.autoAdvance = false
        rule.setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            KGrowTheme(settings) { KGrowApp(vm) }
        }

        shoot(vm, null, "01-inicio", 3500)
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
