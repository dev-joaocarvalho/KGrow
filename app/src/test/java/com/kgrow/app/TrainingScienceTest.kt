package com.kgrow.app

import com.kgrow.app.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Simula pessoas seguindo o treino do dia por 6 semanas e confere o plano contra o que os estudos mostram. */
class TrainingScienceTest {
    private val all = ExerciseLibrary.all
    private val byId = all.associateBy { it.id }
    private val zone = ZoneId.systemDefault()
    private val muscles = Hypertrophy.weeklyTargets(Settings()).keys.toList()

    private val pattern = mapOf(
        2 to listOf(0, 3), 3 to listOf(0, 2, 4), 4 to listOf(0, 1, 3, 4), 5 to listOf(0, 1, 2, 4, 5), 6 to listOf(0, 1, 2, 3, 4, 5),
    )

    private class Sim(val s: Settings, val workouts: List<Workout>, val start: LocalDate, val minutes: List<Int>)

    private fun simulate(s: Settings, weeks: Int = 6): Sim {
        val start = s.startOfWeek(LocalDate.now()).minusWeeks(weeks.toLong())
        val done = mutableListOf<Workout>()
        val mins = mutableListOf<Int>()
        repeat(weeks) { w ->
            pattern.getValue(s.weeklyGoal).forEach { d ->
                val at = start.plusWeeks(w.toLong()).plusDays(d.toLong()).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
                val plan = DailyPlanner.plans(done, all, s, at).first()
                mins += plan.minutes
                done += DailyPlanner.toWorkout(plan).let { wo ->
                    wo.copy(startedAt = at, endedAt = at + plan.minutes * 60_000L, exercises = wo.exercises.map { e ->
                        e.copy(sets = e.sets.map { it.copy(done = true, weight = 40.0 + 2.5 * done.count { p -> p.exercises.any { x -> x.exerciseId == e.exerciseId } }, reps = 10) })
                    })
                }
            }
        }
        return Sim(s, done, start, mins)
    }

    private fun fmt(v: Double) = "%5.1f".format(java.util.Locale.US, v)

    private class Row(val key: String, val s: Settings, val week: Map<MuscleGroup, Double>, val max: Map<MuscleGroup, Double>, val freq: Map<MuscleGroup, Double>, val minutes: List<Int>, val order: String)

    /** Médias das semanas cheias do ciclo (a primeira, de adaptação, fica de fora), com os perfis simulados em paralelo. */
    private fun simulateAll(): List<Row> {
        val cases = TrainingFocus.entries.flatMap { f -> Experience.entries.flatMap { x -> (2..6).map { n -> Triple(f, x, n) } } }
        return cases.parallelStream().map { (f, x, n) ->
            val s = Settings(onboarded = true, focus = f, experience = x, weeklyGoal = n, sessionMinutes = if (x == Experience.BEGINNER) 60 else 75)
            val sim = simulate(s)
            val to = Periodization.accumulationWeeks(x).coerceAtMost(5)
            val weeks = to - 1.0
            val inWeeks = sim.workouts.filter { w -> val d = w.startedAt.toLocalDate(); !d.isBefore(sim.start.plusWeeks(1)) && d.isBefore(sim.start.plusWeeks(to.toLong())) && !w.isDeload }
            val each = inWeeks.map { w -> muscleSets(listOf(w)) { byId[it] } }
            val sum = muscleSets(inWeeks) { byId[it] }
            Row(
                "${f.name.take(5)} ${x.name.take(5)} ${n}d", s,
                muscles.associateWith { (sum[it] ?: 0.0) / weeks },
                muscles.associateWith { m -> each.maxOf { it[m] ?: 0.0 } },
                muscles.associateWith { m -> each.count { (it[m] ?: 0.0) >= 2 } / weeks },
                sim.minutes, sim.workouts.takeLast(n * 2).take(n).joinToString(",") { it.routineId!!.removePrefix("auto:") },
            )
        }.toList()
    }

    private val rows get() = cached ?: simulateAll().also { cached = it }

    private companion object { var cached: List<Row>? = null }

    /** Junta todos os problemas numa mensagem só, com o perfil em que apareceram. */
    private fun verify(problems: List<String>) = assertTrue("${problems.size} problemas:\n" + problems.joinToString("\n"), problems.isEmpty())

    @Test fun `de 3 a 6 dias cada musculo fica na faixa da semana`() = verify(rows.filter { it.s.weeklyGoal >= 3 }.flatMap { r ->
        val t = Hypertrophy.weeklyTargets(r.s)
        muscles.mapNotNull { m ->
            val v = r.week.getValue(m)
            if (v < t.getValue(m).first - 0.6 || v > t.getValue(m).last + 1.5) "${r.key} $m: ${fmt(v)} séries, meta ${t.getValue(m)}" else null
        }
    })

    @Test fun `nenhuma sessao passa do teto de series por musculo`() = verify(
        rows.flatMap { r -> r.max.filterValues { it > DailyPlanner.SESSION_CAP + 0.5 }.map { "${r.key} ${it.key}: ${fmt(it.value)}" } } +
            Programs.all.flatMap { p -> p.days.flatMap { d -> muscleSets(listOf(d.asWorkout())) { byId[it] }.filterValues { it > DailyPlanner.SESSION_CAP }.map { "${p.id} ${d.name} ${it.key}: ${fmt(it.value)}" } } },
    )

    @Test fun `musculos grandes treinam pelo menos duas vezes na semana`() {
        val big = listOf(MuscleGroup.BACK, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS)
        verify(rows.flatMap { r -> big.filter { r.freq.getValue(it) < 1.65 }.map { "${r.key} $it: ${fmt(r.freq.getValue(it))} vezes" } })
    }

    @Test fun `o treino cabe no tempo escolhido`() = verify(rows.filter { r -> r.minutes.any { it > r.s.sessionMinutes + 1 } }.map { "${it.key}: ${it.minutes.max()} min" })

    /** Cada preferência de séries e de repetições, nos perfis que mais mudam o plano. */
    private val styled by lazy {
        val cases = SetStyle.entries.flatMap { a -> RepStyle.entries.map { b -> a to b } }.filter { it != SetStyle.IDEAL to RepStyle.VARIED }
            .flatMap { (a, b) -> listOf(Experience.BEGINNER to 3, Experience.INTERMEDIATE to 4, Experience.ADVANCED to 5).map { (x, n) -> Settings(onboarded = true, setStyle = a, repStyle = b, experience = x, weeklyGoal = n, sessionMinutes = if (x == Experience.BEGINNER) 60 else 75) } }
        cases.parallelStream().map { it to simulate(it, 4) }.toList()
    }

    private fun Settings.tag() = "${setStyle.name} ${repStyle.name} ${experience.name.take(5)} ${weeklyGoal}d"

    @Test fun `as preferencias de series e repeticoes respeitam tempo e tetos`() = verify(styled.flatMap { (s, sim) ->
        val cap = sim.workouts.flatMap { w -> muscleSets(listOf(w)) { byId[it] }.filterValues { it > DailyPlanner.SESSION_CAP + 0.5 }.map { "${s.tag()} ${it.key}: ${fmt(it.value)} séries num treino" } }
        val time = sim.minutes.filter { it > s.sessionMinutes + 1 }.map { "${s.tag()}: $it min" }
        val short = sim.workouts.filter { it.exercises.size < 3 }.map { "${s.tag()}: treino com ${it.exercises.size} exercícios" }
        cap + time + short
    })

    @Test fun `mais series por exercicio aparece no treino e menos encurta`() {
        fun perExercise(style: SetStyle, x: Experience) = styled.filter { (s, _) -> s.setStyle == style && s.repStyle == RepStyle.MEDIUM && s.experience == x }
            .flatMap { it.second.workouts }.filter { !it.isDeload }.flatMap { it.exercises }.map { e -> e.sets.count { it.type != SetType.WARMUP } }.average()
        Experience.entries.forEach { x ->
            val (few, ideal, many) = SetStyle.entries.map { perExercise(it, x) }
            println("SERIES $x: ${fmt(few)} ${fmt(ideal)} ${fmt(many)}")
            assertTrue("$x: $few, $ideal, $many", few < ideal - 0.2 && many > ideal + 0.2)
        }
    }

    @Test fun `o numero de series mostrado na escolha e o que o treino traz`() = verify(styled.mapNotNull { (s, sim) ->
        val real = sim.workouts.filter { !it.isDeload }.flatMap { it.exercises }.map { e -> e.sets.count { it.type != SetType.WARMUP } }.average()
        val label = Blueprint.setsLabel(s, s.setStyle)
        val r = repRangeOf(label)!!
        if (real < r.first - 0.5 || real > r.last + 0.5) "${s.tag()}: mostra $label, traz ${fmt(real)}" else null
    })

    @Test fun `a semana continua perto da faixa com as preferencias`() = verify(styled.filter { it.first.setStyle != SetStyle.FEW }.flatMap { (s, sim) ->
        val weeks = listOf(1L, 2L)
        val inWeeks = sim.workouts.filter { w -> weeks.any { k -> val d = w.startedAt.toLocalDate(); !d.isBefore(sim.start.plusWeeks(k)) && d.isBefore(sim.start.plusWeeks(k + 1)) } && !w.isDeload }
        val sum = muscleSets(inWeeks) { byId[it] }
        val t = Hypertrophy.weeklyTargets(s)
        muscles.mapNotNull { m ->
            val v = (sum[m] ?: 0.0) / weeks.size
            // Uma ou duas séries abaixo ainda rende quase tudo; acima do teto não rende mais nada
            if (v < t.getValue(m).first * 0.75 || v > t.getValue(m).last + 2) "${s.tag()} $m: ${fmt(v)} séries, meta ${t.getValue(m)}" else null
        }
    })

    @Test fun `as fichas se alternam na semana`() = verify(rows.filter { it.s.weeklyGoal in 3..5 }.mapNotNull { r ->
        val week = r.order.split(",")
        if (week.toSet().size != week.size) "${r.key}: ${r.order}" else null
    })

    @Test fun `programas prontos chegam ao volume que faz crescer`() {
        val big = listOf(MuscleGroup.BACK, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.BICEPS, MuscleGroup.TRICEPS)
        verify(Programs.all.flatMap { p ->
            val week = muscleSets(p.days.map { it.asWorkout() }) { byId[it] }
            big.filter { (week[it] ?: 0.0) !in 9.0..24.0 }.map { "${p.id} $it: ${week[it]}" } +
                listOf(MuscleGroup.CALVES to 6.0, MuscleGroup.ABS to 3.0).filter { (m, min) -> (week[m] ?: 0.0) < min }.map { (m, _) -> "${p.id} $m: ${week[m]}" }
        })
    }

    @Test fun `repeticoes e descanso ficam onde os estudos mostram o mesmo crescimento`() {
        verify(all.mapNotNull { e ->
            // Exercícios por tempo (prancha, caminhada com peso) contam segundos, não repetições
            if (e.type == ExerciseType.DURATION || e.type == ExerciseType.DISTANCE_DURATION) return@mapNotNull null
            val p = Hypertrophy.prescription(e) ?: return@mapNotNull null
            val min = if (e.muscle == MuscleGroup.ABS) 75 else 90
            if (p.repsLow < 5 || p.repsHigh > 30 || p.restSec < min) "${e.id}: ${p.repsLow}-${p.repsHigh}, ${p.restSec} s" else null
        } + Programs.all.flatMap { p -> p.days.flatMap { d -> d.exercises.filter { (it.restSeconds ?: 0) < if (byId.getValue(it.exerciseId).muscle == MuscleGroup.ABS) 75 else 90 }.map { "${p.id} ${it.exerciseId}: ${it.restSeconds} s" } } })
    }

    @Test fun `estudos citados tem doi valido e texto curto`() = verify(Hypertrophy.studies.filter { !Regex("""10\.\d{4,}/\S+""").matches(it.doi) || it.finding.length > 200 }.map { it.topic })

    @Test fun `todo exercicio das fichas existe na biblioteca`() = verify(
        (Programs.all.flatMap { p -> p.days.flatMap { it.exercises } } + DailyPlanner.starterRoutines().flatMap { it.exercises }).map { it.exerciseId }.filter { it !in byId }.distinct(),
    )

    private fun ProgramDay.asWorkout() = Workout(name = name, exercises = exercises.map { e -> WorkoutExercise(exerciseId = e.exerciseId, sets = e.sets.map { WorkoutSet(type = it.type, done = true, reps = 10) }) })
}
