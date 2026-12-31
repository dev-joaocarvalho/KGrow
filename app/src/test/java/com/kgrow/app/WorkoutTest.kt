package com.kgrow.app

import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.kgrow.app.data.*
import com.kgrow.app.rest.RestController
import com.kgrow.app.rest.RestService
import com.kgrow.app.ui.art.ExerciseArts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Treino em andamento, descanso, rotinas e backup, pelo mesmo caminho que a tela usa. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkoutTest {
    private lateinit var app: Application
    private lateinit var vm: AppViewModel
    private val active get() = vm.data.value.active!!

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        vm = AppViewModel(app)
        vm.repo.updateSettings { Settings(onboarded = true, vProgramAdded = true) }
        vm.repo.updateData { AppData(routines = DailyPlanner.starterRoutines(), folders = listOf("Shape em V")) }
    }

    @After fun tearDown() = RestController.skip()

    private fun past(id: String, vararg sets: WorkoutSet) = Workout(
        name = "Antes", startedAt = System.currentTimeMillis() - 3 * 86_400_000L, endedAt = System.currentTimeMillis() - 3 * 86_400_000L + 1000,
        exercises = listOf(WorkoutExercise(exerciseId = id, sets = sets.toList())),
    )
    private fun done(kg: Double, reps: Int, type: SetType = SetType.NORMAL) = WorkoutSet(type = type, weight = kg, reps = reps, done = true)

    @Test fun `treino completo do plano ate o historico`() {
        vm.startPlan(DailyPlanner.plans(emptyList(), vm.allExercises(), vm.settings.value).first())
        val ex = active.exercises.first()
        assertEquals(2, ex.sets.count { it.type == SetType.WARMUP })
        ex.sets.forEach { s -> vm.updateSet(ex.id, s.id) { it.copy(weight = 60.0, reps = 10) }; vm.toggleSetDone(ex.id, s.id) }
        assertNotNull("o descanso começa sozinho", vm.rest.value)
        assertTrue(vm.rest.value!!.next.startsWith("Próxima: "))
        vm.adjustRest(15); vm.skipRest(); assertNull(vm.rest.value)
        val planned = active.exercises.sumOf { e -> e.sets.count { it.type != SetType.WARMUP } }
        val id = vm.finishWorkout(false)!!
        val saved = vm.data.value.workouts.single { it.id == id }
        assertNull(vm.data.value.active); assertEquals(1, saved.exercises.size); assertEquals(planned, saved.plannedSets)
        assertTrue(saved.exercises.single().sets.all { it.done })
    }

    @Test fun `treino sem nenhuma serie e descartado`() {
        vm.startEmptyWorkout(); vm.addExercisesToActive(listOf("squat"))
        assertNull(vm.finishWorkout(false)); assertTrue(vm.data.value.workouts.isEmpty()); assertNull(vm.data.value.active)
    }

    @Test fun `recorde avisa uma vez e nao repete com a mesma marca`() {
        vm.repo.updateData { it.copy(workouts = listOf(past("squat", done(100.0, 5)))) }
        vm.startEmptyWorkout(); vm.addExercisesToActive(listOf("squat"))
        val seen = mutableListOf<String>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        scope.launch { vm.messages.collect { seen += it } }
        repeat(2) { vm.addSet(active.exercises[0].id) }
        val ex = active.exercises[0]
        ex.sets.take(3).forEach { s -> vm.updateSet(ex.id, s.id) { it.copy(weight = 105.0, reps = 5) }; vm.toggleSetDone(ex.id, s.id) }
        assertEquals(seen.toString(), 1, seen.count { it.startsWith("Novo recorde") })
        scope.cancel()
    }

    @Test fun `campos vazios usam o valor cinza da ultima vez`() {
        vm.repo.updateData { it.copy(workouts = listOf(past("squat", done(50.0, 10, SetType.WARMUP), done(100.0, 5)))) }
        vm.repo.updateSettings { it.copy(prefillFromPrevious = false) }
        vm.startEmptyWorkout(); vm.addExercisesToActive(listOf("squat"))
        val ex = active.exercises[0]
        vm.updateSet(ex.id, ex.sets[0].id) { it.copy(weight = 102.5) }
        vm.toggleSetDone(ex.id, ex.sets[0].id)
        val s = active.exercises[0].sets[0]
        assertEquals(102.5, s.weight!!, 0.0); assertEquals("reps da série de trabalho, não do aquecimento", 5, s.reps)
    }

    @Test fun `atualizar a rotina mantem carga e repeticoes fixadas`() {
        val r = Routine(name = "R", exercises = listOf(RoutineExercise("squat", sets = listOf(PlannedSet(weight = 90.0, reps = 8), PlannedSet(weight = 90.0, reps = 8)))))
        vm.saveRoutine(r); vm.startRoutine(r)
        val ex = active.exercises[0]; vm.addSet(ex.id)
        assertTrue(vm.routineChanged())
        vm.toggleSetDone(ex.id, ex.sets[0].id); vm.finishWorkout(true)
        val sets = vm.data.value.routines.single { it.id == r.id }.exercises[0].sets
        assertEquals(3, sets.size); assertEquals(90.0, sets[0].weight!!, 0.0); assertEquals(8, sets[1].reps)
    }

    @Test fun `superset descansa so no fim do grupo`() {
        vm.startEmptyWorkout(); vm.addExercisesToActive(listOf("db_curl", "triceps_pushdown"))
        val (a, b) = active.exercises
        vm.toggleSuperset(a.id)
        vm.toggleSetDone(a.id, a.sets[0].id); assertNull(vm.rest.value)
        vm.toggleSetDone(b.id, b.sets[0].id); assertNotNull(vm.rest.value)
    }

    @Test fun `trocar exercicio nao leva a carga do antigo`() {
        vm.startEmptyWorkout(); vm.addExercisesToActive(listOf("squat"))
        val ex = active.exercises[0]
        vm.updateSet(ex.id, ex.sets[0].id) { it.copy(weight = 140.0, reps = 5) }
        vm.smartReplace(ex.id, "leg_extension", false)
        val hint = Hypertrophy.nextLoad(vm.exercise("leg_extension")!!, emptyList(), vm.settings.value)!!.weightKg
        assertEquals("leg_extension", active.exercises[0].exerciseId); assertTrue("só a estimativa do novo", hint != 140.0 && active.exercises[0].sets.all { it.weight == hint })
    }

    @Test fun `pastas nao aceitam nome vazio nem repetido`() {
        vm.addFolder("  "); vm.addFolder(" Shape em V "); assertEquals(listOf("Shape em V"), vm.data.value.folders)
        vm.renameFolder("Shape em V", "   "); assertEquals(listOf("Shape em V"), vm.data.value.folders)
        vm.renameFolder("Shape em V", "Meu V"); assertTrue(vm.data.value.routines.all { it.folder == "Meu V" })
    }

    @Test fun `backup vai e volta igual`() {
        vm.repo.updateData { TestData.demoData(System.currentTimeMillis()) }
        val before = vm.data.value; val text = vm.exportJson()
        vm.resetAll(); assertTrue(vm.data.value.workouts.isEmpty())
        assertTrue(vm.importJson(text)); assertEquals(before, vm.data.value)
        assertFalse(vm.importJson("isto não é um backup")); assertEquals(before, vm.data.value)
    }

    @Test fun `agua comida e check-in do dia`() {
        vm.addWater(300); vm.addWater(-5); assertEquals(300, vm.data.value.waterOn(LocalDate.now()))
        vm.undoWater(); assertEquals(0, vm.data.value.waterOn(LocalDate.now()))
        vm.addFood(QuickFoods[0]); assertEquals(120, vm.data.value.foodOn(LocalDate.now()).totals().kcal)
        vm.saveCheckIn(CheckIn(sleep = 0, energy = 0, soreness = 2)); assertEquals(Readiness.VERY_LOW, vm.data.value.checkInToday()!!.readiness)
    }

    /** O defeito que fechava o app: pular o descanso antes de o serviço chegar ao primeiro plano. */
    @Test fun `servico de descanso sempre entra em primeiro plano`() {
        RestController.start("Supino", 60, "Próxima: Supino")
        assertNotNull(shadowOf(app).nextStartedService)
        RestController.skip()
        assertNull("não pode parar um serviço que ainda está subindo", shadowOf(app).nextStoppedService)
        val late = Robolectric.buildService(RestService::class.java).create().startCommand(0, 1)
        assertTrue("precisa passar pelo primeiro plano mesmo assim", shadowOf(late.get()).isForegroundStopped)
        assertTrue(shadowOf(late.get()).isStoppedBySelf)

        RestController.start("Supino", 60)
        val s = Robolectric.buildService(RestService::class.java).create().startCommand(0, 1)
        assertNotNull(shadowOf(s.get()).lastForegroundNotification); assertFalse(shadowOf(s.get()).isStoppedBySelf)
        RestController.skip(); assertTrue(shadowOf(s.get()).isStoppedBySelf)
    }

    @Test fun `sem vibracao o aviso usa o canal silencioso`() {
        RestController.configure(Settings(vibrate = false)); RestController.inForeground = false
        RestController.onAlarm("Supino", "", System.currentTimeMillis())
        val n = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.last()
        assertEquals("rest_done_marimba_quiet", n.channelId)
        assertFalse(app.getSystemService(NotificationManager::class.java).getNotificationChannel(n.channelId).shouldVibrate())
        RestController.configure(Settings())
    }

    @Test fun `todo exercicio tem o proprio desenho`() {
        val missing = ExerciseLibrary.all.filterNot { ExerciseArts.has(it.id) }.map { it.id }
        assertTrue("sem desenho: $missing", missing.isEmpty())
        // Exercícios criados pela pessoa também ganham um
        MuscleGroup.entries.forEach { m -> Equipment.entries.forEach { e -> assertNotNull(ExerciseArts.of(Exercise("x-$m-$e", "x", m, equipment = e))) } }
    }
}
