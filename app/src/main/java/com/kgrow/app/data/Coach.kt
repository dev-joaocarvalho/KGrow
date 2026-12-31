package com.kgrow.app.data

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Check-in do dia: como a pessoa está antes de treinar
// ---------------------------------------------------------------------------

/** Respostas rápidas do dia. Cada nota vai de 0 (ruim) a 2 (bom); dor vai de 0 (nenhuma) a 2 (forte). */
@Serializable
data class CheckIn(
    val day: Long = LocalDate.now().toEpochDay(),
    val sleep: Int = 1,
    val energy: Int = 1,
    val soreness: Int = 0,
)

enum class Readiness(val label: String, val detail: String) {
    VERY_LOW("Corpo pedindo descanso", "Sono, energia e dor indicam que hoje rende mais descansar ou fazer mobilidade."),
    LOW("Dia leve", "Uma série a menos por exercício e cargas mantidas. Treinar leve hoje é melhor que faltar."),
    NORMAL("Pronto para treinar", "Siga o plano normal."),
    HIGH("Dia forte", "Sono e energia em alta: ótimo dia para tentar recordes."),
}

val CheckIn.score get() = sleep + energy + (2 - soreness)

val CheckIn.readiness: Readiness
    get() = when {
        score <= 1 -> Readiness.VERY_LOW
        score <= 3 -> Readiness.LOW
        score >= 6 -> Readiness.HIGH
        else -> Readiness.NORMAL
    }

fun AppData.checkInToday(): CheckIn? = checkIns.lastOrNull { it.day == LocalDate.now().toEpochDay() }

// ---------------------------------------------------------------------------
// Alimentação: registro rápido de calorias e macros
// ---------------------------------------------------------------------------

@Serializable
data class FoodEntry(
    val id: String = newId(),
    val date: Long = System.currentTimeMillis(),
    val name: String,
    val kcal: Int,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
)

data class FoodTotals(val kcal: Int, val protein: Double, val carbs: Double, val fat: Double)

fun AppData.foodOn(date: LocalDate): List<FoodEntry> = food.filter { it.date.toLocalDate() == date }

fun List<FoodEntry>.totals() = FoodTotals(sumOf { it.kcal }, sumOf { it.proteinG }, sumOf { it.carbsG }, sumOf { it.fatG })

/** Alimentos comuns para registrar em um toque (porções típicas). */
val QuickFoods = listOf(
    FoodEntry(name = "Whey (1 dose)", kcal = 120, proteinG = 24.0, carbsG = 3.0, fatG = 1.5),
    FoodEntry(name = "Frango grelhado 100 g", kcal = 165, proteinG = 31.0, fatG = 3.6),
    FoodEntry(name = "Ovo inteiro", kcal = 72, proteinG = 6.3, carbsG = 0.4, fatG = 4.8),
    FoodEntry(name = "Arroz cozido 100 g", kcal = 130, proteinG = 2.7, carbsG = 28.0, fatG = 0.3),
    FoodEntry(name = "Feijão cozido 100 g", kcal = 76, proteinG = 4.8, carbsG = 13.6, fatG = 0.5),
    FoodEntry(name = "Carne vermelha magra 100 g", kcal = 200, proteinG = 27.0, fatG = 10.0),
    FoodEntry(name = "Banana", kcal = 105, proteinG = 1.3, carbsG = 27.0, fatG = 0.4),
    FoodEntry(name = "Aveia 40 g", kcal = 150, proteinG = 5.3, carbsG = 27.0, fatG = 2.8),
    FoodEntry(name = "Iogurte grego", kcal = 130, proteinG = 10.0, carbsG = 8.0, fatG = 6.0),
    FoodEntry(name = "Pão francês", kcal = 135, proteinG = 4.5, carbsG = 28.0, fatG = 1.0),
    FoodEntry(name = "Batata-doce 100 g", kcal = 86, proteinG = 1.6, carbsG = 20.0, fatG = 0.1),
    FoodEntry(name = "Pasta de amendoim 15 g", kcal = 90, proteinG = 3.8, carbsG = 3.0, fatG = 7.5),
)

object FoodCoach {
    /** Sugestão prática para fechar a proteína do dia. */
    fun proteinTip(missingG: Double): String? {
        if (missingG < 8) return null
        val whey = (missingG / 24).roundToInt().coerceAtLeast(1)
        val chicken = ((missingG / 31) * 100 / 50).roundToInt() * 50
        val eggs = (missingG / 6.3).roundToInt()
        return when {
            missingG <= 30 -> "Faltam ${missingG.roundToInt()} g de proteína: 1 dose de whey ou ${chicken.coerceAtLeast(100)} g de frango fecham o dia."
            else -> "Faltam ${missingG.roundToInt()} g de proteína: por exemplo ${chicken} g de frango, ou $whey doses de whey, ou $eggs ovos divididos nas refeições."
        }
    }
}

// ---------------------------------------------------------------------------
// Análise do coach depois do treino
// ---------------------------------------------------------------------------

enum class ReviewKind { PR, UP, DOWN, INFO, NEXT, RECOVERY }

data class ReviewItem(val kind: ReviewKind, val title: String, val detail: String)

data class WorkoutReview(
    val score: Int,
    val headline: String,
    val summary: String,
    val items: List<ReviewItem>,
    val next: List<Pair<String, String>>,
)

object Coach {

    fun review(
        w: Workout,
        workouts: List<Workout>,
        resolve: (String) -> Exercise?,
        s: Settings,
    ): WorkoutReview {
        val f = s.oneRmFormula
        val before = workouts.filter { it.startedAt < w.startedAt }
        val items = mutableListOf<ReviewItem>()

        val work = w.exercises.flatMap { it.sets.filter { s -> s.type != SetType.WARMUP } }
        val done = work.count { it.done }
        val planned = maxOf(work.size, w.plannedSets)
        val completion = if (planned == 0) 0.0 else done.toDouble() / planned

        // Recordes e evolução por exercício
        var prs = 0
        var ups = 0
        var downs = 0
        w.exercises.forEach { ex ->
            val e = resolve(ex.exerciseId) ?: return@forEach
            val sets = ex.sets.filter { it.done && it.type != SetType.WARMUP && (it.reps ?: 0) > 0 }
            if (sets.isEmpty() || !e.type.usesReps) return@forEach
            val best = sets.maxOf { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, f) }
            val prevBest = bestOneRmBefore(ex.exerciseId, before, w.startedAt, f)
            val last = previousSets(ex.exerciseId, before).filter { it.type != SetType.WARMUP && (it.reps ?: 0) > 0 }
            val lastBest = last.maxOfOrNull { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, f) } ?: 0.0
            val top = sets.maxBy { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, f) }
            when {
                prevBest > 0 && best > prevBest + 0.01 -> {
                    prs++
                    items += ReviewItem(ReviewKind.PR, "Recorde em ${e.name}", "${s.describeSet(top, e.type)} · força estimada +${pct(best, prevBest)}")
                }
                lastBest > 0 && best > lastBest * 1.005 -> {
                    ups++
                    items += ReviewItem(ReviewKind.UP, "${e.name} evoluiu", "+${pct(best, lastBest)} em relação ao último treino")
                }
                lastBest > 0 && best < lastBest * 0.95 -> {
                    downs++
                    items += ReviewItem(ReviewKind.DOWN, "${e.name} abaixo do normal", "${pct(lastBest, best)} a menos que da última vez. Sono, comida e estresse pesam; se repetir, o coach ajusta o volume.")
                }
            }
        }

        // Volume comparado com a última vez que fez o mesmo treino
        val same = before.filter { it.routineId != null && it.routineId == w.routineId }.maxByOrNull { it.startedAt }
        val vol = w.volume(s.countWarmupInVolume)
        var volUp = false
        if (same != null) {
            val prev = same.volume(s.countWarmupInVolume)
            if (prev > 0) {
                val change = (vol - prev) / prev * 100
                volUp = change > 2
                if (kotlin.math.abs(change) >= 2) items += ReviewItem(
                    if (change > 0) ReviewKind.UP else ReviewKind.INFO,
                    "Volume ${if (change > 0) "+" else ""}${fmtNum(change, 0)}%",
                    "Comparado ao último \"${same.name}\" (${s.fmtVolume(prev)} → ${s.fmtVolume(vol)}).",
                )
            }
        }

        // Esforço registrado
        val rpes = work.filter { it.done }.mapNotNull { it.rpe }
        if (rpes.size >= 3) {
            val avg = rpes.average()
            items += when {
                avg < 7 -> ReviewItem(ReviewKind.INFO, "Esforço médio RPE ${fmtNum(avg, 1)}", "Ficou leve para hipertrofia. Na próxima, chegue mais perto da falha (RPE 8–9) nas séries de trabalho.")
                avg > 9.4 -> ReviewItem(ReviewKind.INFO, "Esforço médio RPE ${fmtNum(avg, 1)}", "Muito perto da falha em quase tudo. Guarde 1–2 repetições nos compostos para recuperar melhor.")
                else -> ReviewItem(ReviewKind.UP, "Esforço no ponto: RPE ${fmtNum(avg, 1)}", "Faixa ideal para crescer sem passar do limite de recuperação.")
            }
        }

        // Metas semanais batidas com este treino
        val end = w.endedAt ?: w.startedAt
        val week = muscleSets(workouts.filter { it.startedAt in (end - 7L * 86_400_000)..end }, resolve)
        val trained = w.exercises.mapNotNull { resolve(it.exerciseId)?.muscle }.distinct()
        val targets = Hypertrophy.weeklyTargets(s)
        val hit = trained.filter { m -> targets[m]?.let { (week[m] ?: 0.0) >= it.first } == true }
        if (hit.isNotEmpty()) items += ReviewItem(
            ReviewKind.UP, "Meta semanal batida",
            hit.joinToString(", ") { it.label.lowercase() }.replaceFirstChar { it.uppercase() } + " já chegaram na faixa ideal de séries da semana.",
        )

        // Quando os músculos voltam
        val rec = Recovery.compute(workouts.filter { it.startedAt <= end }, resolve, end + 60_000, s.recoveryFactor())
        val ready = trained.mapNotNull { m -> rec[m]?.readyAt?.let { m to it } }.maxByOrNull { it.second }
        if (ready != null) items += ReviewItem(
            ReviewKind.RECOVERY, "Recuperação",
            "${trained.joinToString(", ") { it.label.lowercase() }.replaceFirstChar { it.uppercase() }} voltam a ficar prontos ${weekdayOf(ready.second)}. Proteína e 7–9 h de sono aceleram.",
        )

        // Próximo treino: carga sugerida para cada exercício
        val after = workouts.filter { it.startedAt <= w.startedAt }
        val next = w.exercises.mapNotNull { ex ->
            val e = resolve(ex.exerciseId) ?: return@mapNotNull null
            if (ex.sets.none { it.done }) return@mapNotNull null
            val sug = Hypertrophy.nextLoad(e, after, s, Autoload.rangeOf(ex, e, s)) ?: return@mapNotNull null
            e.name to sug.headline
        }.take(6)

        var score = 45.0 + completion * 30 + prs.coerceAtMost(3) * 6 + ups.coerceAtMost(3) * 3 - downs * 3
        if (volUp) score += 4
        if (rpes.size >= 3 && rpes.average() in 7.0..9.4) score += 5
        val sc = score.roundToInt().coerceIn(20, 100)
        val headline = when {
            sc >= 90 -> "Treino excelente"
            sc >= 75 -> "Ótimo treino"
            sc >= 60 -> "Bom treino"
            else -> "Treino concluído"
        }
        val summary = buildList {
            add("$done de $planned séries")
            if (prs > 0) add("$prs ${if (prs == 1) "recorde" else "recordes"}")
            if (ups > 0) add("$ups ${if (ups == 1) "exercício evoluiu" else "exercícios evoluíram"}")
        }.joinToString(" · ")
        return WorkoutReview(sc, headline, summary, items.sortedBy { it.kind.ordinal }, next)
    }

    private fun pct(a: Double, b: Double) = if (b <= 0) "0%" else "${fmtNum((a - b) / b * 100, 1)}%"

    private fun weekdayOf(t: Long): String {
        val d = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate()
        val today = LocalDate.now()
        return when (d) {
            today -> "ainda hoje"
            today.plusDays(1) -> "amanhã"
            else -> {
                val name = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale("pt", "BR"))
                // "no sábado", "no domingo", "na segunda-feira"...
                (if (d.dayOfWeek.value >= 6) "no " else "na ") + name
            }
        }
    }

    /** Horário em que a pessoa costuma começar a treinar (mediana dos últimos treinos). */
    fun typicalHour(workouts: List<Workout>): Int {
        val hours = workouts.sortedByDescending { it.startedAt }.take(12)
            .map { Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).hour }.sorted()
        return if (hours.isEmpty()) 18 else hours[hours.size / 2]
    }
}
