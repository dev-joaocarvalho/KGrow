package com.kgrow.app

import com.kgrow.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

/** Regras de cálculo: séries, recordes, carga sugerida, deload, água, anilhas e números. */
class LogicTest {
    private val day = 86_400_000L
    private val now = System.currentTimeMillis()
    private val all = ExerciseLibrary.all
    private val byId = all.associateBy { it.id }
    private fun set(kg: Double?, reps: Int?, type: SetType = SetType.NORMAL, done: Boolean = true) = WorkoutSet(type = type, weight = kg, reps = reps, done = done)
    private fun workout(ex: String, sets: List<WorkoutSet>, daysAgo: Double, name: String = "Treino") = Workout(
        name = name, startedAt = now - (daysAgo * day).toLong(), endedAt = now - (daysAgo * day).toLong() + 3_600_000,
        exercises = listOf(WorkoutExercise(exerciseId = ex, sets = sets)),
    )

    @Test fun `serie anterior compara aquecimento com aquecimento`() {
        val before = listOf(set(40.0, 10, SetType.WARMUP), set(80.0, 10), set(80.0, 9))
        val today = listOf(set(40.0, 10, SetType.WARMUP), set(56.0, 6, SetType.WARMUP), set(80.0, 10), set(80.0, 10), set(80.0, 10))
        assertEquals(40.0, matchingPrevious(today, 0, before)!!.weight!!, 0.0)
        assertNull("não há 2º aquecimento antes", matchingPrevious(today, 1, before))
        assertEquals(10, matchingPrevious(today, 2, before)!!.reps)
        assertEquals(9, matchingPrevious(today, 3, before)!!.reps)
        assertNull(matchingPrevious(today, 4, before))
    }

    @Test fun `numeros estranhos nao derrubam o app`() {
        assertEquals("0", fmtNum(Double.NaN))
        assertEquals("0", fmtNum(Double.POSITIVE_INFINITY))
        assertEquals("30000000000", fmtNum(3e10))
        assertEquals("72,5", fmtNum(72.5))
        assertEquals("12", fmtNum(12.04, 1))
        assertEquals("-1,5", fmtNum(-1.5))
    }

    @Test(timeout = 5000) fun `metas zeradas nao travam`() {
        assertEquals(0, AppData(water = listOf(WaterEntry(ml = 300))).waterStreak(0))
        assertEquals(0, AppData().waterStreak(-10))
        assertEquals(1, AppData(water = listOf(WaterEntry(ml = 2500))).waterStreak(2500))
        val (plates, rest) = platesPerSide(100.0, 20.0, listOf(20.0, 0.0, -5.0))
        assertEquals(listOf(20.0, 20.0), plates); assertEquals(0.0, rest, 0.001)
        assertTrue(platesPerSide(10.0, 20.0, listOf(5.0)).first.isEmpty())
        // Um peso digitado errado (999999999) desenhava milhões de anilhas e congelava o app
        platesPerSide(999_999_999.0, 20.0, Settings().plates).let { (p, r) -> assertEquals(20, p.size); assertTrue(r > 0) }
    }

    @Test fun `anilhas fecham o peso`() {
        for (kg in listOf(22.5, 47.5, 60.0, 102.5, 187.5)) {
            val (plates, rest) = platesPerSide(kg, 20.0, Settings().plates)
            assertEquals(kg, 20 + plates.sum() * 2 + rest, 0.001)
        }
    }

    @Test fun `progressao dupla sobe a carga so no topo da faixa`() {
        val ex = byId.getValue("hack_squat"); val p = Hypertrophy.prescription(ex)!!; val s = Settings()
        val top = Hypertrophy.nextLoad(ex, listOf(workout(ex.id, List(3) { set(80.0, p.repsHigh) }, 3.0)), s)!!
        assertEquals(82.5, top.weightKg!!, 0.001); assertEquals(p.repsLow, top.targetReps)
        val mid = Hypertrophy.nextLoad(ex, listOf(workout(ex.id, listOf(set(80.0, 9), set(80.0, 8), set(80.0, 7)), 3.0)), s)!!
        assertEquals(80.0, mid.weightKg!!, 0.001); assertEquals(8, mid.targetReps)
        val heavy = Hypertrophy.nextLoad(ex, listOf(workout(ex.id, List(3) { set(100.0, 3) }, 3.0)), s)!!
        assertTrue(heavy.weightKg!! < 100 && heavy.weightKg!! > 0)
        assertTrue(Hypertrophy.nextLoad(ex, emptyList(), s)!!.firstTime)
    }

    @Test fun `em libras a carga sugerida e redonda`() {
        val ex = byId.getValue("hack_squat"); val p = Hypertrophy.prescription(ex)!!; val s = Settings(unit = WeightUnit.LB)
        val next = Hypertrophy.nextLoad(ex, listOf(workout(ex.id, List(3) { set(185 / LB_PER_KG, p.repsHigh) }, 3.0)), s)!!
        assertEquals("190 lb", s.fmtWeight(next.weightKg!!))
    }

    @Test fun `deload nao baixa a carga nem parece queda de forca`() {
        val ex = byId.getValue("hack_squat"); val s = Settings()
        val normal = workout(ex.id, List(3) { set(80.0, 9) }, 9.0)
        val light = workout(ex.id, List(2) { set(80.0, 5) }, 3.0, "Pernas · Deload")
        assertEquals(80.0, Hypertrophy.nextLoad(ex, listOf(normal, light), s)!!.weightKg!!, 0.001)
        val d = Hypertrophy.deloadLoad(ex, listOf(normal), s)!!
        assertEquals(80.0, d.weightKg!!, 0.001); assertEquals(6, d.targetReps)
        val history = (1..8).map { workout(ex.id, List(3) { set(80.0, 9) }, 40.0 - it * 4) } + light.copy(startedAt = now - day)
        assertNotEquals(Trend.REGRESSING, Adaptive.analyze(history, byId, settings = s).trends.getValue(MuscleGroup.QUADS).trend)
    }

    @Test fun `quem esta secando nao recebe aviso para comer mais`() {
        val history = (1..8).map { workout("hack_squat", List(3) { set(80.0, 9) }, 38.0 - it * 4) }
        val body = (0..4).map { BodyEntry(date = now - (28 - it * 7) * day, weightKg = 90.0 - it * 0.5) }
        fun titles(g: BodyGoal) = Adaptive.analyze(history, byId, body, now, Settings(goal = g)).insights.map { it.title }
        assertFalse("Falta energia para crescer" in titles(BodyGoal.CUT))
        assertTrue("Falta energia para crescer" in titles(BodyGoal.BULK))
    }

    @Test fun `metas de nutricao fecham a conta e respeitam o objetivo`() {
        val body = listOf(BodyEntry(weightKg = 80.0))
        fun t(g: BodyGoal) = Nutrition.targets(Settings(sex = Sex.MALE, birthYear = LocalDate.now().year - 25, heightCm = 180, goal = g), body)!!
        assertTrue(t(BodyGoal.CUT).kcal < t(BodyGoal.MAINTAIN).kcal && t(BodyGoal.MAINTAIN).kcal < t(BodyGoal.BULK).kcal)
        BodyGoal.entries.forEach { g -> t(g).let { assertEquals(it.kcal, it.proteinG * 4 + it.carbsG * 4 + it.fatG * 9); assertTrue(it.proteinG in 128..192) } }
        assertNull(Nutrition.targets(Settings(), body))
    }

    @Test fun `recuperacao vai de zero a cem e volta com o tempo`() {
        val w = workout("lat_pulldown", List(6) { set(60.0, 10) }, 0.05)
        val r0 = Recovery.compute(listOf(w), { byId[it] }, now).getValue(MuscleGroup.BACK)
        val r1 = Recovery.compute(listOf(w), { byId[it] }, now + day).getValue(MuscleGroup.BACK)
        val r5 = Recovery.compute(listOf(w), { byId[it] }, now + 5 * day).getValue(MuscleGroup.BACK)
        assertTrue(r0.percent < 0.1f && r1.percent > r0.percent && r5.percent == 1f)
        assertNull(r5.readyAt)
    }

    /** Centenas de perfis e históricos aleatórios: o plano do dia e o da semana têm de sair sempre coerentes. */
    @Test fun `planos sao sempre validos e coerentes`() {
        val rnd = Random(42)
        repeat(250) { round ->
            val s = Settings(
                weeklyGoal = rnd.nextInt(2, 8), sessionMinutes = listOf(45, 60, 75, 90).random(rnd), experience = Experience.entries.random(rnd),
                focus = TrainingFocus.entries.random(rnd), goal = BodyGoal.entries.random(rnd), sex = Sex.entries.random(rnd),
                birthYear = LocalDate.now().year - rnd.nextInt(14, 80), heightCm = rnd.nextInt(145, 205), profileWeightKg = rnd.nextDouble(45.0, 140.0),
                gymEquipment = Equipment.entries.filter { rnd.nextInt(4) > 0 }.toSet(), unit = WeightUnit.entries.random(rnd),
            )
            val names = all.filter { it.type == ExerciseType.WEIGHT_REPS }.shuffled(rnd).take(25)
            val history = List(rnd.nextInt(0, 40)) {
                Workout(
                    name = if (rnd.nextInt(8) == 0) "X · Deload" else "X", startedAt = now - rnd.nextLong(0, 60 * day), endedAt = null,
                    exercises = names.shuffled(rnd).take(5).map { e ->
                        WorkoutExercise(exerciseId = e.id, sets = List(rnd.nextInt(1, 5)) { set(rnd.nextInt(0, 60) * 2.5, rnd.nextInt(1, 20), SetType.entries.random(rnd)) })
                    },
                ).let { it.copy(endedAt = it.startedAt + 3_600_000) }
            }
            val check = if (rnd.nextBoolean()) CheckIn(sleep = rnd.nextInt(3), energy = rnd.nextInt(3), soreness = rnd.nextInt(3)) else null
            val plans = DailyPlanner.plans(history, all, s, now, checkIn = check)
            assertTrue("rodada $round sem plano", plans.isNotEmpty())
            plans.forEach { p ->
                val ids = p.exercises.map { it.exercise.id }
                assertTrue("rodada $round: ${p.title} vazio", ids.isNotEmpty())
                assertEquals("rodada $round: exercício repetido", ids.size, ids.toSet().size)
                p.exercises.forEach { e ->
                    assertTrue(s.canDo(e.exercise)); assertTrue("séries ${e.sets}", e.sets in 1..6)
                    e.suggestion?.weightKg?.let { assertTrue("rodada $round: carga $it", it > 0 && it < 1000) }
                    e.suggestion?.targetReps?.let { assertTrue(it in 1..30) }
                }
                assertTrue("rodada $round: ${p.minutes} min em ${s.sessionMinutes}", p.minutes <= s.sessionMinutes + 6)
            }
            val week = WeekPlanner.plan(history, all, s, now = now, checkIn = check)
            assertEquals(7, week.size)
            assertTrue(week.none { it.reason.isBlank() })
            if (plans.first().restRecommended) assertTrue("rodada $round: cartão pede descanso e a semana pede treino", week.first().rest)
            val data = AppData(workouts = history)
            val adapt = Adaptive.analyze(history, byId, settings = s)
            WeeklyReporter.build(data, { byId[it] }, s, adapt, now).let { assertTrue(it.score in 0..100 && it.actions.isNotEmpty()) }
            history.maxByOrNull { it.startedAt }?.let { w -> assertTrue(Coach.review(w, history, { byId[it] }, s).score in 20..100) }
            assertTrue(Blueprint.rules(s, emptyList()).size >= 9)
        }
    }

    /** De madrugada, de manhã ou à noite: o cartão do dia e a semana do coach decidem a mesma coisa. */
    @Test fun `o treino de hoje e o mesmo no cartao e na semana a qualquer hora`() {
        val rnd = Random(7)
        val midnight = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val names = all.filter { it.type == ExerciseType.WEIGHT_REPS }
        var withHour = 0
        repeat(120) { round ->
            val at = midnight + listOf(10, 7 * 60, 12 * 60, 18 * 60 + 5, 23 * 60 + 40)[round % 5] * 60_000L
            val s = Settings(weeklyGoal = rnd.nextInt(3, 7), experience = Experience.entries.random(rnd))
            // Treinos de ontem e anteontem, para a recuperação estar no meio do caminho
            val history = List(rnd.nextInt(1, 4)) { i ->
                val start = midnight - i * day - rnd.nextLong(1, 10) * 3_600_000
                Workout(name = "X", startedAt = start, endedAt = start + 3_600_000, exercises = names.shuffled(rnd).take(6).map { WorkoutExercise(exerciseId = it.id, sets = List(4) { set(40.0, 10) }) })
            }
            val card = DailyPlanner.plans(history, all, s, at).first()
            val today = WeekPlanner.plan(history, all, s, now = at).first()
            if (card.restRecommended) assertTrue("rodada $round: cartão pede descanso e a semana pede treino", today.rest)
            today.plan?.let { assertEquals("rodada $round: treinos diferentes", it.template, card.template) }
            // O anel mostra a recuperação de agora: o texto só diz "recuperado" sem hora se já for verdade agora
            val seen = Recovery.compute(history, { byId[it] }, at, s.recoveryFactor())
            if (card.template.focus.all { (seen[it]?.percent ?: 1f) < 0.95f }) assertFalse("rodada $round: ${card.reason}", Regex("recuperados?( ·|$)").containsMatchIn(card.reason))
            if (Regex("recuperados? às \\d+h").containsMatchIn(card.reason)) withHour++
        }
        assertTrue("nenhuma rodada testou a hora do treino", withHour > 0)
    }

    @Test fun `todo exercicio tem dados completos`() {
        assertEquals("ids repetidos", all.size, all.map { it.id }.toSet().size)
        assertEquals("nomes repetidos", all.size, all.map { it.name.lowercase() }.toSet().size)
        all.forEach { e ->
            assertTrue(e.name, e.name.isNotBlank())
            assertFalse("${e.id} repete o principal nos secundários", e.muscle in e.secondary)
        }
    }

    @Test fun `revisao do treino conta as series que faltaram`() {
        val w = workout("lat_pulldown", List(3) { set(60.0, 10) }, 0.1).copy(plannedSets = 6)
        assertTrue(Coach.review(w, listOf(w), { byId[it] }, Settings()).summary.startsWith("3 de 6 séries"))
    }

    @Test fun `ciclo tem deload no fim e recomeca`() {
        fun week(i: Int) = (0..2).map { k -> workout("lat_pulldown", List(10) { set(60.0, 10) }, i * 7.0 + k) }
        val s = Settings(experience = Experience.INTERMEDIATE)
        val done = (1..5).flatMap { week(it) }
        val c = Periodization.current(done, s, now)
        assertTrue("semana ${c.week}", c.week in 5..6)
        assertEquals(1, Periodization.current(emptyList(), s, now).week)
        assertEquals("0–1", Periodization.shiftRir("1–2", -1)); assertEquals("0–1", Periodization.shiftRir("0–2", -1))
    }
}
