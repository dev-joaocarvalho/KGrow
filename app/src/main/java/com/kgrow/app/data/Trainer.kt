package com.kgrow.app.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** A academia da pessoa tem o equipamento e o aparelho desse exercício? */
fun Settings.canDo(e: Exercise): Boolean =
    e.id !in unavailableExercises &&
        (e.equipment == Equipment.BODYWEIGHT || e.equipment == Equipment.OTHER || e.equipment in gymEquipment)

/** Uma alternativa para um exercício, com o motivo da escolha. */
data class Substitute(val exercise: Exercise, val reason: String, val score: Double)

/**
 * Troca inteligente: quando falta o aparelho (ou está ocupado), escolhe o melhor substituto
 * para o mesmo músculo e o mesmo padrão de movimento, entre o que a academia tem.
 */
object Substitutes {

    fun suggest(
        ex: Exercise,
        all: List<Exercise>,
        settings: Settings,
        workouts: List<Workout>,
        exclude: Set<String> = emptySet(),
        count: Int = 4,
    ): List<Substitute> {
        val family = DailyPlanner.family(ex.id)
        val compound = ExerciseMeta.get(ex.id)?.compound
        val force = ExerciseMeta.get(ex.id)?.force
        val history = workouts.flatMap { w -> w.exercises.filter { it.sets.any { s -> s.done } }.map { it.exerciseId } }.toSet()
        return all.asSequence()
            .filter { it.id != ex.id && it.id !in exclude && it.muscle == ex.muscle && settings.canDo(it) }
            .mapNotNull { c ->
                val rating = Hypertrophy.rating(c) ?: return@mapNotNull null
                var score = rating.score * 10.0
                val why = mutableListOf<String>()
                if (c.id in family) { score += 25; why += "mesmo movimento" }
                val meta = ExerciseMeta.get(c.id)
                if (compound != null && meta?.compound == compound) score += 6
                if (force != null && meta?.force == force) score += 4
                if (c.secondary.any { it in ex.secondary }) score += 3
                if (rating.vShape) { score += 4; if (ex.muscle in Hypertrophy.vPriority) why += "bom para o V" }
                if (rating.avoidForV) score -= 30
                if (c.id in history) { score += 5; why += "você já tem cargas registradas" }
                if (rating.score >= 5) why += "nota máxima para hipertrofia"
                Substitute(c, why.joinToString(" · ").ifBlank { rating.why }.replaceFirstChar { it.uppercase() }, score)
            }
            .sortedByDescending { it.score }
            .take(count)
            .toList()
    }
}

/** Um dia da semana planejada. */
data class PlannedDay(
    val date: LocalDate,
    val plan: DailyPlan?,
    val reason: String,
) {
    val rest get() = plan == null
    val label: String
        get() {
            val today = LocalDate.now()
            return when (date) {
                today -> "Hoje"
                today.plusDays(1) -> "Amanhã"
                else -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("pt", "BR")).replace(".", "").replaceFirstChar { it.uppercase() }
            }
        }
}

/**
 * Planeja os próximos 7 dias como um personal: distribui os treinos da meta semanal,
 * coloca o descanso onde a recuperação precisa e escolhe o foco de cada dia simulando
 * a recuperação muscular dos treinos anteriores.
 */
object WeekPlanner {

    private const val DAY = 24L * 3600 * 1000

    fun plan(
        workouts: List<Workout>,
        all: List<Exercise>,
        settings: Settings,
        body: List<BodyEntry> = emptyList(),
        now: Long = System.currentTimeMillis(),
        days: Int = 7,
        /** Check-in de hoje: num dia muito ruim o plano da semana também pede descanso. */
        checkIn: CheckIn? = null,
    ): List<PlannedDay> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val weekStart = settings.startOfWeek(today)
        val doneThisWeek = workouts.count { !it.startedAt.toLocalDate().isBefore(weekStart) && it.startedAt.toLocalDate().isBefore(today) }
        val trainedToday = workouts.any { it.startedAt.toLocalDate() == today }
        val simulated = workouts.toMutableList()
        val out = mutableListOf<PlannedDay>()
        var sessionsInWeek = doneThisWeek + if (trainedToday) 1 else 0
        var currentWeek = weekStart
        var consecutive = consecutiveDaysBefore(workouts, today)
        // A análise do coach vem dos dados reais; os treinos simulados só mexem na recuperação
        val adapt = Adaptive.analyze(workouts, all.associateBy { it.id }, body, now, settings)
        val usedTemplates = mutableListOf<DayTemplate>()

        for (i in 0 until days) {
            val date = today.plusDays(i.toLong())
            val dayWeek = settings.startOfWeek(date)
            if (dayWeek != currentWeek) { currentWeek = dayWeek; sessionsInWeek = 0 }
            // Horário típico de treino: o mesmo da última sessão, ou 18h
            val hour = workouts.maxByOrNull { it.startedAt }?.let { java.time.Instant.ofEpochMilli(it.startedAt).atZone(zone).hour } ?: 18
            val at = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli().coerceAtLeast(now)

            if (i == 0 && trainedToday) {
                out += PlannedDay(date, null, "Treino de hoje feito. Agora é recuperar: proteína, água e sono.")
                consecutive++
                continue
            }
            val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(date, currentWeek.plusDays(7)).toInt()
            val needed = (settings.weeklyGoal - sessionsInWeek).coerceAtLeast(0)
            val options = DailyPlanner.plans(simulated, all, settings, at, body, adapt, checkIn.takeIf { i == 0 })
            // Hoje segue o cartão do treino do dia; nos outros dias alterna o foco da semana
            val best = if (i == 0) options.firstOrNull()
            else options.firstOrNull { it.template !in usedTemplates.takeLast(2) && it.template !in usedTemplates.takeLast(3).filter { t -> t.legs && settings.split == Split.UPPER_LOWER } }
                ?: options.firstOrNull()
            val ready = best != null && best.template.focus.map { m -> readiness(simulated, all, m, at, settings.recoveryFactor()) }.average() >= 0.75
            val mustTrain = needed >= daysLeft && needed > 0
            val train = when {
                best == null -> false
                needed == 0 -> false
                consecutive >= 3 -> false
                // O mesmo critério do cartão do treino do dia, para os dois nunca se contradizerem
                best.restRecommended -> false
                mustTrain -> true
                // Espaça os treinos que faltam pelos dias restantes da semana
                !ready -> false
                needed * 2 >= daysLeft -> true
                consecutive >= 2 -> false
                else -> i % 2 == 0 || needed >= daysLeft - 1
            }
            if (train && best != null) {
                val reason = when {
                    mustTrain && !ready -> "Para fechar a meta da semana. Músculos quase recuperados; o volume já vem ajustado."
                    else -> best.reason
                }
                out += PlannedDay(date, best, reason)
                simulated += DailyPlanner.toWorkout(best).let { w ->
                    w.copy(
                        startedAt = at, endedAt = at + best.minutes * 60_000L,
                        exercises = w.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(done = true) }) },
                    )
                }
                sessionsInWeek++
                consecutive++
                usedTemplates += best.template
            } else {
                val reason = when {
                    needed == 0 -> "Meta da semana cumprida. Descanso ativo: caminhada leve e alongamento."
                    consecutive >= 3 -> "Depois de 3 dias seguidos, um dia livre para o corpo se recuperar e crescer."
                    best != null && best.restRecommended -> best.reason
                    best != null && !ready -> "Músculos ainda se recuperando do último treino."
                    else -> "Dia de descanso para espaçar os treinos da semana."
                }
                out += PlannedDay(date, null, reason)
                consecutive = 0
            }
        }
        return out
    }

    private fun readiness(workouts: List<Workout>, all: List<Exercise>, m: MuscleGroup, at: Long, factor: Double): Double {
        val byId = all.associateBy { it.id }
        return (Recovery.compute(workouts, { byId[it] }, at, factor)[m]?.percent ?: 1f).toDouble()
    }

    private fun consecutiveDaysBefore(workouts: List<Workout>, today: LocalDate): Int {
        val days = workouts.map { it.startedAt.toLocalDate() }.toSet()
        var n = 0
        var d = today.minusDays(1)
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }
}
