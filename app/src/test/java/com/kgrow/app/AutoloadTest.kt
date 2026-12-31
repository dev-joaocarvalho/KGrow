package com.kgrow.app

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.kgrow.app.data.*
import com.kgrow.app.rest.RestController
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Peso no automático: o de começo, o ajuste de uma série para a outra e o que a pessoa digita. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AutoloadTest {
    private val byId = ExerciseLibrary.all.associateBy { it.id }
    private val man = Settings(onboarded = true, vProgramAdded = true, sex = Sex.MALE, birthYear = 2000, heightCm = 178, profileWeightKg = 78.0, experience = Experience.BEGINNER)
    private val woman = man.copy(sex = Sex.FEMALE, heightCm = 163, profileWeightKg = 60.0)
    private val bench = byId.getValue("bench_press")
    private lateinit var vm: AppViewModel
    private val active get() = vm.data.value.active!!

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        vm = AppViewModel(app)
        vm.repo.updateSettings { man }
        vm.repo.updateData { AppData() }
    }

    @After fun tearDown() = RestController.skip()

    private fun set(kg: Double?, reps: Int, effort: Effort? = null) = WorkoutSet(weight = kg, reps = reps, effort = effort, rpe = effort?.rpe, done = true)
    private fun start(id: String, s: Settings) = Hypertrophy.nextLoad(byId.getValue(id), emptyList(), s)!!
    private fun next(kg: Double, reps: Int, effort: Effort?, range: IntRange = 8..12, id: String = "bench_press", s: Settings = man) =
        Autoload.next(byId.getValue(id), set(kg, reps, effort), range, s)!!

    // ---------- Primeira vez ----------

    @Test fun `todo exercicio com peso ja comeca com uma carga plausivel`() {
        val people = listOf(man, woman).flatMap { p -> Experience.entries.flatMap { x -> listOf(45.0, 60.0, 78.0, 110.0).map { p.copy(experience = x, profileWeightKg = it) } } } + Settings()
        val bad = ExerciseLibrary.all.filter { it.type == ExerciseType.WEIGHT_REPS }.flatMap { e ->
            people.mapNotNull { p ->
                val sug = Hypertrophy.nextLoad(e, emptyList(), p)
                val kg = sug?.weightKg
                val limit = if (e.equipment == Equipment.DUMBBELL) 45.0 else if (e.id.contains("leg_press") || e.id == "calf_leg_press") 260.0 else 170.0
                if (kg == null || kg <= 0 || kg > limit || sug.targetReps == null) "${e.id} ${p.sex} ${p.experience} ${p.profileWeightKg}: $kg" else null
            }
        }
        assertTrue("${bad.size}:\n" + bad.take(40).joinToString("\n"), bad.isEmpty())
        listOf("bench_press", "bench_press_db", "squat", "leg_press", "lat_pulldown", "lateral_raise", "db_curl", "triceps_pushdown", "hip_thrust", "leg_extension", "rdl", "ohp_db").forEach { id ->
            println("INICIO $id: " + listOf(man, man.copy(experience = Experience.INTERMEDIATE), man.copy(experience = Experience.ADVANCED), woman, woman.copy(experience = Experience.INTERMEDIATE)).joinToString(" | ") { p -> start(id, p).let { "${it.weightKg} × ${it.targetReps}" } })
        }
    }

    @Test fun `o peso de comeco respeita o corpo e o nivel`() {
        for (id in listOf("bench_press", "squat", "lat_pulldown", "db_curl", "leg_press")) {
            val kg = start(id, man).weightKg!!
            assertTrue("$id: mulher abaixo do homem", start(id, woman).weightKg!! < kg)
            assertTrue("$id: avançado acima do iniciante", start(id, man.copy(experience = Experience.ADVANCED)).weightKg!! > kg)
            assertTrue("$id: 65 anos abaixo", start(id, man.copy(birthYear = java.time.LocalDate.now().year - 65)).weightKg!! < kg)
            assertTrue("$id: menos repetições pedem mais peso", start(id, man.copy(repStyle = RepStyle.HEAVY)).weightKg!! >= start(id, man.copy(repStyle = RepStyle.LIGHT)).weightKg!!)
        }
        val sug = start("bench_press", man)
        assertTrue(sug.firstTime); assertTrue(sug.headline, sug.headline.startsWith("Comece com"))
    }

    @Test fun `em libras o peso de comeco e redondo`() {
        val s = man.copy(unit = WeightUnit.LB)
        listOf("bench_press", "lat_pulldown", "db_curl", "leg_press").forEach { id ->
            val lb = start(id, s).weightKg!! * LB_PER_KG
            assertEquals("$id: $lb lb", 0.0, Math.abs(lb / 2.5 - Math.round(lb / 2.5)), 0.01)
        }
    }

    @Test fun `quem ja mostrou forca em outro exercicio comeca mais perto`() {
        fun w(kg: Double) = Workout(name = "A", startedAt = System.currentTimeMillis() - 86_400_000L, endedAt = System.currentTimeMillis(), exercises = listOf(WorkoutExercise(exerciseId = "bench_press", sets = List(3) { set(kg, 10) })))
        val incline = byId.getValue("incline_bench")
        fun est(l: List<Workout>) = Hypertrophy.nextLoad(incline, l, man)!!.weightKg!!
        assertTrue(est(listOf(w(70.0))) > est(emptyList())); assertTrue(est(listOf(w(20.0))) < est(emptyList()))
        val squat = byId.getValue("squat")
        val far = Hypertrophy.nextLoad(squat, listOf(w(70.0)), man)!!.weightKg!! / Hypertrophy.nextLoad(squat, emptyList(), man)!!.weightKg!!
        val near = est(listOf(w(70.0))) / est(emptyList())
        assertTrue("outro músculo conta menos: $far e $near", far in 1.0..near)
    }

    @Test fun `exercicio criado pela pessoa tambem ganha uma estimativa`() {
        val own = Exercise(id = "meu", name = "Meu supino", muscle = MuscleGroup.CHEST, equipment = Equipment.MACHINE, type = ExerciseType.WEIGHT_REPS)
        val kg = Autoload.starting(own, emptyList(), man, 10)
        assertNotNull(kg); assertTrue("$kg", kg!! in 5.0..40.0)
    }

    // ---------- De uma série para a outra ----------

    @Test fun `a resposta do esforco decide a proxima serie`() {
        assertEquals("quase falhou dentro da faixa: mantém", 0, next(40.0, 10, Effort.NEAR).change)
        assertEquals(40.0, next(40.0, 10, Effort.UNKNOWN).weightKg!!, 0.0)
        val easy = next(40.0, 10, Effort.EASY)
        assertEquals("sobrou muito: sobe", 1, easy.change); assertTrue("${easy.weightKg}", easy.weightKg!! in 42.5..52.0)
        val fail = next(40.0, 6, Effort.FAILED)
        assertEquals("falhou abaixo da faixa: baixa", -1, fail.change); assertTrue("${fail.weightKg}", fail.weightKg!! in 28.0..37.5)
        assertEquals("falhou no meio da faixa: mantém o peso", 0, next(40.0, 11, Effort.FAILED).change)
        assertTrue("e pede menos repetições", next(40.0, 11, Effort.FAILED).reps < 11)
        assertTrue("sobrou muito mais: sobe mais", next(40.0, 12, Effort.EASY).weightKg!! >= next(40.0, 12, Effort.SOME).weightKg!!)
        assertTrue("nunca mais de 30% de uma vez", next(40.0, 25, Effort.EASY).weightKg!! <= 52.5)
    }

    @Test fun `em qualquer situacao a proxima serie fica na faixa e no passo certo`() {
        val exs = listOf("bench_press", "bench_press_db", "leg_press", "lateral_raise", "triceps_pushdown", "squat").map { byId.getValue(it) }
        for (e in exs) for (range in listOf(6..8, 8..12, 12..15, 10..20)) for (kg in listOf(4.0, 7.0, 12.0, 40.0, 100.0)) for (reps in 1..30) for (ef in Effort.entries + null) {
            val n = Autoload.next(e, set(kg, reps, ef), range, man)!!
            val tag = "${e.id} $range $kg × $reps $ef -> $n"
            assertTrue(tag, n.reps in range)
            assertTrue(tag, n.weightKg!! > 0 && n.weightKg!! in kg * 0.5..kg * 1.75)
            assertEquals(tag, n.change, n.weightKg!!.compareTo(kg))
            val step = Hypertrophy.loadStep(e, man, kg)
            assertEquals(tag, 0.0, Math.abs((n.weightKg!! - kg) / step - Math.round((n.weightKg!! - kg) / step)), 0.001)
        }
    }

    @Test fun `mais folga nunca resulta em menos peso`() {
        val order = listOf(Effort.FAILED, Effort.NEAR, Effort.SOME, Effort.EASY)
        for (reps in 1..25) for (range in listOf(6..8, 8..12, 12..15)) order.zipWithNext { a, b ->
            assertTrue("$reps em $range: $a e $b", next(40.0, reps, a, range).weightKg!! <= next(40.0, reps, b, range).weightKg!!)
        }
    }

    @Test fun `sem peso so as repeticoes mudam`() {
        val pull = ExerciseLibrary.all.first { it.type == ExerciseType.REPS_ONLY }
        val n = Autoload.next(pull, set(null, 10, Effort.EASY), 8..12, man)!!
        assertNull(n.weightKg); assertTrue(n.reps > 10)
        assertTrue(Autoload.next(pull, set(null, 10, Effort.FAILED), 8..12, man)!!.reps < 10)
    }

    @Test fun `na semana leve o peso nunca sobe`() {
        assertNull(Autoload.next(bench, set(40.0, 12, Effort.EASY), 8..12, man, deload = true))
        assertTrue(Autoload.next(bench, set(40.0, 8, Effort.FAILED), 8..12, man, deload = true)!!.weightKg!! < 40.0)
    }

    // ---------- No treino em andamento ----------

    private fun plan() = vm.startPlan(DailyPlanner.plans(emptyList(), vm.allExercises(), vm.settings.value).first())
    private fun work(ex: WorkoutExercise) = ex.sets.filter { it.type != SetType.WARMUP }
    private fun ex(i: Int = 0) = active.exercises[i]

    @Test fun `o primeiro treino ja vem com peso em todas as series`() {
        plan()
        active.exercises.forEach { e ->
            if (byId.getValue(e.exerciseId).type != ExerciseType.WEIGHT_REPS) return@forEach
            assertTrue(e.exerciseId, work(e).all { it.weight != null && it.reps != null && it.auto })
            e.sets.filter { it.type == SetType.WARMUP }.forEach { w -> assertTrue("${e.exerciseId}: aquecimento ${w.weight}", w.weight!! <= work(e).first().weight!!) }
        }
    }

    @Test fun `marcar facil sobe as proximas e mudar a resposta refaz a conta`() {
        plan()
        val e = active.exercises.first { byId.getValue(it.exerciseId).type == ExerciseType.WEIGHT_REPS && work(it).size >= 3 }
        fun now() = work(active.exercises.first { it.id == e.id })
        val kg = now()[0].weight!!
        e.sets.filter { it.type == SetType.WARMUP }.forEach { vm.toggleSetDone(e.id, it.id) }
        vm.toggleSetDone(e.id, now()[0].id)
        assertEquals("sem resposta, no alvo, mantém", kg, now()[1].weight!!, 0.0)
        vm.markEffort(e.id, now()[0].id, Effort.EASY)
        val up = now()[1].weight!!
        assertTrue("$kg -> $up", up > kg); assertEquals(up, now()[2].weight!!, 0.0)
        assertEquals("a série feita não muda", kg, now()[0].weight!!, 0.0); assertEquals(4.0, now()[0].rpe!!, 0.0)
        vm.markEffort(e.id, now()[0].id, Effort.EASY); assertEquals("repetir não soma de novo", up, now()[1].weight!!, 0.0)
        vm.markEffort(e.id, now()[0].id, Effort.NEAR); assertEquals("mudou de ideia: volta", kg, now()[1].weight!!, 0.0)
        assertTrue("o descanso mostra o peso novo: ${vm.rest.value!!.next}", vm.rest.value!!.next.contains(man.fmtWeight(kg)))
        vm.markEffort(e.id, now()[0].id, Effort.EASY)
        assertTrue("o descanso acompanha: ${vm.rest.value!!.next}", vm.rest.value!!.next.contains(man.fmtWeight(up)))
        vm.toggleSetDone(e.id, now()[0].id)
        assertNull("desmarcar apaga a resposta", now()[0].effort); assertNull(now()[0].rpe)
    }

    @Test fun `o peso digitado a mao manda`() {
        vm.startEmptyWorkout(); vm.addExercisesToActive(listOf("bench_press"))
        assertEquals(Hypertrophy.prescription(bench, man)!!.sets, work(ex()).size)
        val id = ex().id
        // Usou 60 em vez do sugerido: as próximas partem do que ela fez de verdade
        vm.updateSet(id, ex().sets[0].id) { it.copy(weight = 60.0, reps = 8) }
        vm.updateSet(id, ex().sets[2].id) { it.copy(weight = 45.0) }
        vm.toggleSetDone(id, ex().sets[0].id); vm.markEffort(id, ex().sets[0].id, Effort.NEAR)
        assertEquals(60.0, ex().sets[1].weight!!, 2.5); assertEquals("pirâmide dela fica", 45.0, ex().sets[2].weight!!, 0.0)
        // Corrigiu a série já feita
        vm.updateSet(id, ex().sets[0].id) { it.copy(weight = 50.0) }
        assertEquals(50.0, ex().sets[1].weight!!, 2.5)
    }

    @Test fun `a forca de hoje corrige o proximo exercicio do mesmo musculo`() {
        vm.startEmptyWorkout(); vm.addExercisesToActive(listOf("bench_press", "incline_bench", "squat"))
        val before = ex(1).sets[0].weight!!; val squat = ex(2).sets[0].weight!!
        vm.updateSet(ex().id, ex().sets[0].id) { it.copy(weight = 70.0, reps = 10) }
        vm.toggleSetDone(ex().id, ex().sets[0].id); vm.markEffort(ex().id, ex().sets[0].id, Effort.EASY)
        assertTrue("$before -> ${ex(1).sets[0].weight}", ex(1).sets[0].weight!! > before); assertEquals(squat, ex(2).sets[0].weight!!, 0.0)
    }

    @Test fun `com o peso automatico desligado nada muda sozinho`() {
        vm.repo.updateSettings { it.copy(hypertrophyCoach = false) }
        vm.startEmptyWorkout(); vm.addExercisesToActive(listOf("bench_press"))
        assertNull(ex().sets[0].weight)
        assertNull("nem estimativa no plano", Hypertrophy.nextLoad(bench, emptyList(), vm.settings.value)!!.weightKg)
        repeat(3) { i -> vm.updateSet(ex().id, ex().sets[i].id) { it.copy(weight = 40.0, reps = 10) } }
        vm.toggleSetDone(ex().id, ex().sets[0].id); vm.markEffort(ex().id, ex().sets[0].id, Effort.EASY)
        assertEquals(40.0, ex().sets[1].weight!!, 0.0)
    }

    @Test fun `o proximo treino parte do que funcionou`() {
        val s = man
        fun w(vararg sets: WorkoutSet) = listOf(Workout(name = "A", startedAt = System.currentTimeMillis() - 3 * 86_400_000L, endedAt = System.currentTimeMillis(), exercises = listOf(WorkoutExercise(exerciseId = "bench_press", sets = sets.toList()))))
        // A primeira foi pesada demais e o app baixou: vale o peso que rendeu a faixa
        assertEquals(40.0, Hypertrophy.nextLoad(bench, w(set(50.0, 4, Effort.FAILED), set(40.0, 9, Effort.NEAR), set(40.0, 8, Effort.NEAR)), s, 8..12)!!.weightKg!!, 0.0)
        // Dentro da faixa, mas folgado: sobe
        assertTrue(Hypertrophy.nextLoad(bench, w(set(40.0, 10), set(40.0, 10), set(40.0, 10, Effort.EASY)), s, 8..12)!!.weightKg!! > 40.0)
        assertEquals(40.0, Hypertrophy.nextLoad(bench, w(set(40.0, 10), set(40.0, 10), set(40.0, 10, Effort.NEAR)), s, 8..12)!!.weightKg!!, 0.0)
    }

    @Test fun `repetir um treino antigo nao traz as respostas antigas`() {
        val old = Workout(name = "A", startedAt = System.currentTimeMillis() - 3 * 86_400_000L, endedAt = System.currentTimeMillis(), exercises = listOf(WorkoutExercise(exerciseId = "bench_press", repRange = "8-12", sets = List(3) { set(40.0, 12, Effort.NEAR) })))
        vm.repo.updateData { it.copy(workouts = listOf(old)) }
        vm.repeatWorkout(old)
        assertTrue(ex().sets.all { it.effort == null && it.rpe == null && !it.done })
        assertTrue("bateu o topo da faixa: já vem com mais peso", ex().sets.all { it.weight!! > 40.0 })
    }

    @Test fun `as preferencias mudam a prescricao sem sair do seguro`() {
        for (r in RepStyle.entries) for (n in SetStyle.entries) for (e in ExerciseLibrary.all) {
            val p = Hypertrophy.prescription(e, man.copy(repStyle = r, setStyle = n)) ?: continue
            assertTrue("${e.id} $r $n: $p", p.sets in 2..5 && (!e.type.usesReps || (p.repsLow >= 5 && p.repsHigh <= 30 && p.repsLow < p.repsHigh)))
        }
        val heavy = man.copy(repStyle = RepStyle.HEAVY)
        assertEquals(6, Hypertrophy.prescription(bench, heavy)!!.repsLow); assertEquals(8, Hypertrophy.prescription(bench, heavy)!!.repsHigh)
        assertEquals("ombro isolado não vai a 6", 8, Hypertrophy.prescription(byId.getValue("lateral_raise"), heavy)!!.repsLow)
        assertEquals("padrão igual a antes", Hypertrophy.prescription(bench), Hypertrophy.prescription(bench, man))
        assertEquals("faixa da pessoa fica", "5-7", Hypertrophy.repRangeFor(bench, "5-7", heavy)); assertEquals("6-8", Hypertrophy.repRangeFor(bench, "", heavy))
    }

    @Test fun `backup antigo abre sem os campos novos`() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val s = json.decodeFromString(WorkoutSet.serializer(), """{"weight":40.0,"reps":10,"done":true}""")
        assertNull(s.effort); assertFalse(s.auto)
        val st = json.decodeFromString(Settings.serializer(), """{"onboarded":true}""")
        assertEquals(RepStyle.VARIED, st.repStyle); assertEquals(SetStyle.IDEAL, st.setStyle); assertTrue(st.askEffort)
    }
}
