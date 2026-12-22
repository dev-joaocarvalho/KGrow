package com.kgrow.app.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

val ptBR: Locale = Locale.forLanguageTag("pt-BR")
private val zone: ZoneId get() = ZoneId.systemDefault()

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

fun oneRepMax(weight: Double, reps: Int, formula: OneRmFormula): Double {
    if (reps <= 0 || weight <= 0) return 0.0
    if (reps == 1) return weight
    return when (formula) {
        OneRmFormula.EPLEY -> weight * (1 + reps / 30.0)
        OneRmFormula.BRZYCKI -> if (reps >= 37) weight else weight * 36.0 / (37 - reps)
        OneRmFormula.LOMBARDI -> weight * Math.pow(reps.toDouble(), 0.10)
    }
}

fun WorkoutSet.volume(): Double = (weight ?: 0.0) * (reps ?: 0)

fun Workout.completedSets(): List<Pair<WorkoutExercise, WorkoutSet>> =
    exercises.flatMap { ex -> ex.sets.filter { it.done }.map { ex to it } }

fun Workout.volume(countWarmup: Boolean): Double =
    completedSets().filter { countWarmup || it.second.type != SetType.WARMUP }.sumOf { it.second.volume() }

fun Workout.durationMillis(now: Long = System.currentTimeMillis()): Long = (endedAt ?: now) - startedAt

fun Workout.setCount(): Int = completedSets().count { it.second.type != SetType.WARMUP }

fun Settings.weekStart(): DayOfWeek = if (weekStartsMonday) DayOfWeek.MONDAY else DayOfWeek.SUNDAY

fun Settings.startOfWeek(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(weekStart()))

/** Semanas consecutivas (ate a atual) com pelo menos um treino. */
fun weekStreak(workouts: List<Workout>, settings: Settings): Int {
    if (workouts.isEmpty()) return 0
    val weeks = workouts.map { settings.startOfWeek(it.startedAt.toLocalDate()) }.toSet()
    var week = settings.startOfWeek(LocalDate.now())
    if (week !in weeks) week = week.minusWeeks(1)
    var count = 0
    while (week in weeks) {
        count++
        week = week.minusWeeks(1)
    }
    return count
}

data class SetRecord(val workout: Workout, val set: WorkoutSet)

data class ExerciseStats(
    val sessions: Int,
    val totalSets: Int,
    val bestOneRm: SetRecord?,
    val heaviest: SetRecord?,
    val bestVolumeSet: SetRecord?,
    val mostReps: SetRecord?,
    val longest: SetRecord?,
    val history: List<Pair<Workout, WorkoutExercise>>,
)

fun exerciseStats(exerciseId: String, workouts: List<Workout>, formula: OneRmFormula): ExerciseStats {
    val history = workouts.sortedByDescending { it.startedAt }.mapNotNull { w ->
        w.exercises.firstOrNull { it.exerciseId == exerciseId && it.sets.any { s -> s.done } }?.let { w to it }
    }
    val sets = history.flatMap { (w, ex) -> ex.sets.filter { it.done && it.type != SetType.WARMUP }.map { SetRecord(w, it) } }
    return ExerciseStats(
        sessions = history.size,
        totalSets = sets.size,
        bestOneRm = sets.filter { (it.set.weight ?: 0.0) > 0 }.maxByOrNull { oneRepMax(it.set.weight ?: 0.0, it.set.reps ?: 0, formula) },
        heaviest = sets.filter { (it.set.weight ?: 0.0) > 0 }.maxByOrNull { it.set.weight ?: 0.0 },
        bestVolumeSet = sets.filter { it.set.volume() > 0 }.maxByOrNull { it.set.volume() },
        mostReps = sets.filter { (it.set.reps ?: 0) > 0 }.maxByOrNull { it.set.reps ?: 0 },
        longest = sets.filter { (it.set.durationSec ?: 0) > 0 }.maxByOrNull { it.set.durationSec ?: 0 },
        history = history,
    )
}

/** Treino leve de propósito: não serve de base para medir força nem para sugerir carga. */
val Workout.isDeload get() = name.contains("deload", ignoreCase = true)

/** Series da ultima sessao com o exercicio, para mostrar como "anterior". */
fun previousSets(exerciseId: String, workouts: List<Workout>): List<WorkoutSet> =
    workouts.asSequence()
        .sortedByDescending { it.startedAt }
        .mapNotNull { w -> w.exercises.firstOrNull { it.exerciseId == exerciseId && it.sets.any { s -> s.done } } }
        .firstOrNull()?.sets?.filter { it.done } ?: emptyList()

/**
 * A série da última vez que corresponde à série [index] de hoje: aquecimento compara com aquecimento
 * e série de trabalho com série de trabalho, mesmo que a quantidade de aquecimentos tenha mudado.
 */
fun matchingPrevious(sets: List<WorkoutSet>, index: Int, previous: List<WorkoutSet>): WorkoutSet? {
    val warmup = sets.getOrNull(index)?.type == SetType.WARMUP
    val position = sets.take(index).count { (it.type == SetType.WARMUP) == warmup }
    return previous.filter { (it.type == SetType.WARMUP) == warmup }.getOrNull(position)
}

/** Melhor 1RM estimado historico antes de um treino especifico. */
fun bestOneRmBefore(exerciseId: String, workouts: List<Workout>, before: Long, formula: OneRmFormula): Double =
    workouts.filter { it.startedAt < before }
        .flatMap { w -> w.exercises.filter { it.exerciseId == exerciseId }.flatMap { it.sets } }
        .filter { it.done && it.type != SetType.WARMUP }
        .maxOfOrNull { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, formula) } ?: 0.0

fun bestWeightBefore(exerciseId: String, workouts: List<Workout>, before: Long): Double =
    workouts.filter { it.startedAt < before }
        .flatMap { w -> w.exercises.filter { it.exerciseId == exerciseId }.flatMap { it.sets } }
        .filter { it.done && it.type != SetType.WARMUP }
        .maxOfOrNull { it.weight ?: 0.0 } ?: 0.0

/** Quantidade de PRs batidos em um treino. */
fun prsInWorkout(workout: Workout, all: List<Workout>, formula: OneRmFormula): Int {
    return workout.exercises.count { ex ->
        val prevBest = bestOneRmBefore(ex.exerciseId, all, workout.startedAt, formula)
        val best = ex.sets.filter { it.done && it.type != SetType.WARMUP }
            .maxOfOrNull { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, formula) } ?: 0.0
        prevBest > 0 && best > prevBest
    }
}

/** Series por grupo muscular (principal conta 1, secundario conta 0.5). */
fun muscleSets(workouts: List<Workout>, resolve: (String) -> Exercise?): Map<MuscleGroup, Double> {
    val map = mutableMapOf<MuscleGroup, Double>()
    workouts.forEach { w ->
        w.exercises.forEach { ex ->
            val e = resolve(ex.exerciseId) ?: return@forEach
            val n = ex.sets.count { it.done && it.type != SetType.WARMUP }
            if (n == 0) return@forEach
            map[e.muscle] = (map[e.muscle] ?: 0.0) + n
            e.secondary.forEach { m -> map[m] = (map[m] ?: 0.0) + n * 0.5 }
        }
    }
    return map
}

// ---------- Formatacao ----------

fun Settings.toDisplay(kg: Double): Double = if (unit == WeightUnit.LB) kg * LB_PER_KG else kg
fun Settings.fromDisplay(v: Double): Double = if (unit == WeightUnit.LB) v / LB_PER_KG else v

fun fmtNum(v: Double, maxDecimals: Int = 2): String {
    if (v.isNaN() || v.isInfinite()) return "0"
    val rounded = (v * 100).roundToLong() / 100.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString()
    else if (maxDecimals <= 0) v.roundToLong().toString()
    else String.format(ptBR, "%.${maxDecimals}f", rounded).trimEnd('0').trimEnd(',')
}

fun Settings.fmtWeight(kg: Double, withUnit: Boolean = true): String {
    val v = toDisplay(kg)
    val s = fmtNum(v, if (unit == WeightUnit.LB) 1 else 2)
    return if (withUnit) "$s ${unit.label}" else s
}

/** Peso estimado (como o 1RM), com uma casa: mais que isso é precisão que a conta não tem. */
fun Settings.fmtEstimate(kg: Double): String = "${fmtNum(toDisplay(kg), 1)} ${unit.label}"

fun Settings.fmtVolume(kg: Double): String {
    val v = toDisplay(kg)
    return when {
        v >= 1_000_000 -> String.format(ptBR, "%.1fM %s", v / 1_000_000, unit.label)
        v >= 10_000 -> String.format(ptBR, "%.1fk %s", v / 1000, unit.label)
        else -> "${v.roundToLong()} ${unit.label}"
    }
}

fun fmtDuration(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun fmtDurationShort(ms: Long): String {
    val min = ms / 60000
    return if (min >= 60) "${min / 60}h${(min % 60).toString().padStart(2, '0')}" else "$min min"
}

fun fmtSeconds(sec: Int): String = "%d:%02d".format(sec / 60, sec % 60)

private val dayFmt = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", ptBR)
private val fullFmt = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", ptBR)
private val monthFmt = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", ptBR)
private val shortFmt = DateTimeFormatter.ofPattern("dd/MM", ptBR)

fun fmtDay(ms: Long): String = ms.toLocalDate().format(dayFmt).replaceFirstChar { it.titlecase(ptBR) }
fun fmtFullDate(ms: Long): String = ms.toLocalDate().format(fullFmt).replaceFirstChar { it.titlecase(ptBR) }
fun fmtMonth(date: LocalDate): String = date.format(monthFmt).replaceFirstChar { it.titlecase(ptBR) }
fun fmtShort(ms: Long): String = ms.toLocalDate().format(shortFmt)
fun fmtTime(ms: Long): String = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))

fun Settings.describeSet(s: WorkoutSet, type: ExerciseType): String = when (type) {
    ExerciseType.WEIGHT_REPS -> "${fmtWeight(s.weight ?: 0.0)} × ${s.reps ?: 0}"
    ExerciseType.WEIGHTED_BODYWEIGHT ->
        if ((s.weight ?: 0.0) > 0) "+${fmtWeight(s.weight ?: 0.0)} × ${s.reps ?: 0}" else "${s.reps ?: 0} reps"
    ExerciseType.REPS_ONLY -> "${s.reps ?: 0} reps"
    ExerciseType.DURATION -> fmtSeconds(s.durationSec ?: 0)
    ExerciseType.DISTANCE_DURATION -> "${fmtNum(s.distanceKm ?: 0.0)} km · ${fmtSeconds(s.durationSec ?: 0)}"
}

/** Calcula as anilhas por lado para atingir um peso total. */
/** Uma barra não comporta mais que isso; sem o limite, um número digitado errado travaria a tela. */
private const val MAX_PLATES_PER_SIDE = 20

fun platesPerSide(totalKg: Double, bar: Double, plates: List<Double>): Pair<List<Double>, Double> {
    var remaining = (totalKg - bar) / 2.0
    val result = mutableListOf<Double>()
    for (p in plates.filter { it > 0 }.sortedDescending()) {
        while (remaining + 1e-6 >= p && result.size < MAX_PLATES_PER_SIDE) {
            result += p
            remaining -= p
        }
    }
    return result to remaining.coerceAtLeast(0.0) * 2
}
