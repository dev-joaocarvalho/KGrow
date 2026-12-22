package com.kgrow.app.data

import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.math.roundToInt

@Serializable
enum class Sex(val label: String) { MALE("Masculino"), FEMALE("Feminino") }

/** Atividade fora da academia (trabalho, passos). O treino entra à parte, pela meta semanal. */
@Serializable
enum class ActivityLevel(val label: String, val detail: String, val factor: Double) {
    SEDENTARY("Sedentário", "Trabalho sentado, menos de 5 mil passos", 1.2),
    LIGHT("Leve", "Em pé às vezes, 5 a 8 mil passos", 1.3),
    MODERATE("Moderado", "Bastante em pé, 8 a 12 mil passos", 1.4),
    HIGH("Alto", "Trabalho físico, mais de 12 mil passos", 1.55),
}

@Serializable
enum class BodyGoal(val label: String, val detail: String, val kcalFactor: Double, val proteinPerKg: Double, val weeklyRatePct: Double) {
    BULK("Bulking", "Ganhar massa com o mínimo de gordura", 1.10, 1.8, 0.25),
    RECOMP("Recomposição", "Perder gordura e ganhar músculo ao mesmo tempo", 1.0, 2.2, 0.0),
    MAINTAIN("Manutenção", "Manter o peso e o shape", 1.0, 1.8, 0.0),
    CUT("Cutting", "Secar preservando os músculos", 0.80, 2.3, -0.6),
}

/** Gasto diário: basal, dia a dia e treinos. */
data class EnergyBreakdown(val bmr: Double, val daily: Double, val training: Double) {
    val maintenance get() = bmr + daily + training
}

data class MacroTargets(
    val kcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val fiberG: Int,
    val waterMl: Int,
    val maintenance: Int,
    val weightKg: Double,
    /** Ajuste diário feito pelo coach a partir da tendência de peso (kcal). */
    val adjustment: Int,
    val trendKgPerWeek: Double?,
    val targetKgPerWeek: Double,
    val notes: List<String>,
)

/**
 * Metas diárias de macros baseadas no perfil e no objetivo.
 * Gasto basal por Mifflin-St Jeor; o gasto do treino vem da meta semanal.
 * Proteína de 1,6–2,4 g/kg (maior no cutting), gordura ≥ 0,7 g/kg e o restante em carboidrato.
 * Com 2+ semanas de pesagens, as calorias se ajustam para bater o ritmo ideal do objetivo.
 */
object Nutrition {

    fun missing(s: Settings, body: List<BodyEntry>): List<String> = buildList {
        if (s.sex == null) add("sexo")
        if (s.birthYear == null) add("idade")
        if (s.heightCm == null) add("altura")
        if (currentWeight(s, body) == null) add("peso")
    }

    fun currentWeight(s: Settings, body: List<BodyEntry>): Double? =
        body.filter { it.weightKg != null }.maxByOrNull { it.date }?.weightKg ?: s.profileWeightKg

    fun targets(s: Settings, body: List<BodyEntry>, now: Long = System.currentTimeMillis()): MacroTargets? {
        val sex = s.sex ?: return null
        val height = s.heightCm ?: return null
        val year = s.birthYear ?: return null
        val weight = currentWeight(s, body) ?: return null
        val age = (LocalDate.now().year - year).coerceIn(14, 90)

        val maintenance = energy(sex, weight, height, age, s.activity, s.weeklyGoal).maintenance

        val notes = mutableListOf<String>()
        val goal = s.goal
        var kcal = maintenance * s.goalKcalFactor()
        if (goal == BodyGoal.RECOMP) kcal -= 150

        // Tendência de peso das últimas 3 semanas (regressão linear simples)
        val trend = weeklyTrend(body, now)
        val target = weight * s.goalRatePct() / 100
        var adjustment = 0
        if (trend != null) {
            val diff = target - trend // kg/semana que faltam
            adjustment = ((diff * 7700 / 7) / 50).roundToInt() * 50
            adjustment = adjustment.coerceIn(-300, 300)
            if (kotlin.math.abs(diff) < 0.1) adjustment = 0
            kcal += adjustment
            fun pace(kg: Double) = when {
                kotlin.math.abs(kg) < 0.05 -> "ficar estável"
                kg > 0 -> "subir ${fmtKg(kg)} por semana"
                else -> "cair ${fmtKg(-kg)} por semana"
            }
            val current = when {
                kotlin.math.abs(trend) < 0.05 -> "Seu peso está estável"
                trend > 0 -> "Seu peso está subindo ${fmtKg(trend)} por semana"
                else -> "Seu peso está caindo ${fmtKg(-trend)} por semana"
            }
            notes += if (adjustment == 0) "Ritmo de peso no ponto certo para ${goal.label.lowercase()}. Mantenha as metas."
            else "$current; o ideal para ${goal.label.lowercase()} é ${pace(target)}. O coach já ajustou ${if (adjustment > 0) "+$adjustment" else "−${-adjustment}"} kcal por dia."
        } else {
            notes += "Registre seu peso 2 a 3 vezes por semana: depois de 2 semanas o coach ajusta as calorias pela sua evolução real."
        }
        val floor = if (sex == Sex.MALE) 1500.0 else 1200.0
        kcal = kcal.coerceAtLeast(floor)

        val protein = (weight * goal.proteinPerKg).roundToInt()
        val fat = maxOf(weight * 0.7, kcal * 0.25 / 9).roundToInt()
        val carbs = ((kcal - protein * 4 - fat * 9) / 4).roundToInt().coerceAtLeast(50)
        val total = protein * 4 + fat * 9 + carbs * 4
        val fiber = (total / 1000.0 * 14).roundToInt()
        val water = ((weight * 35 + s.weeklyGoal * 500 / 7.0) / 50).roundToInt() * 50

        when (goal) {
            BodyGoal.BULK -> notes += "Superávit pequeno: ganhe cerca de ${fmtKg(target)}/semana. Mais rápido que isso vira gordura."
            BodyGoal.CUT -> notes += "Proteína alta e treino pesado seguram os músculos no déficit. Ritmo ideal: perder ${fmtKg(-target)}/semana."
            BodyGoal.RECOMP -> notes += "Recomposição funciona melhor com proteína alta, sono de 7 a 9 h e progressão de carga constante."
            BodyGoal.MAINTAIN -> {}
        }
        notes += "Divida a proteína em ${s.mealsPerDay} refeições de cerca de ${proteinPerMeal(protein, weight, s.mealsPerDay)} g: cada refeição com 0,4 g/kg ou mais estimula o crescimento ao máximo."

        return MacroTargets(
            kcal = total, proteinG = protein, carbsG = carbs, fatG = fat, fiberG = fiber, waterMl = water,
            maintenance = (maintenance / 10).roundToInt() * 10, weightKg = weight,
            adjustment = adjustment, trendKgPerWeek = trend, targetKgPerWeek = target, notes = notes,
        )
    }

    /**
     * Gasto do dia em partes. Basal por Mifflin-St Jeor; a atividade fora da academia multiplica o basal;
     * a musculação soma ~5 kcal por minuto em sessões de ~70 min, distribuídas pela semana.
     */
    fun energy(sex: Sex, weightKg: Double, heightCm: Int, age: Int, activity: ActivityLevel, weeklyTrainings: Int): EnergyBreakdown {
        val bmr = 10 * weightKg + 6.25 * heightCm - 5 * age + if (sex == Sex.MALE) 5 else -161
        val training = weeklyTrainings.coerceIn(0, 7) * 70 * 5.0 / 7
        return EnergyBreakdown(bmr, bmr * (activity.factor - 1), training)
    }

    /** Variação de peso em kg por semana, se houver pesagens suficientes nas últimas 3 semanas. */
    fun weeklyTrend(body: List<BodyEntry>, now: Long): Double? {
        val day = 86_400_000.0
        val pts = body.filter { it.weightKg != null && it.date >= now - 21 * day && it.date <= now }
            .map { (it.date - now) / day to it.weightKg!! }
        if (pts.size < 3) return null
        val span = pts.maxOf { it.first } - pts.minOf { it.first }
        if (span < 13) return null
        val mx = pts.map { it.first }.average()
        val my = pts.map { it.second }.average()
        val num = pts.sumOf { (x, y) -> (x - mx) * (y - my) }
        val den = pts.sumOf { (x, _) -> (x - mx) * (x - mx) }
        if (den == 0.0) return null
        return num / den * 7
    }

    fun fmtKg(v: Double): String = String.format(java.util.Locale("pt", "BR"), "%.2f kg", v).replace(",00 kg", " kg")
}

/**
 * Ritmo de peso semanal (% do peso) ajustado ao nível: quanto mais treinado, mais devagar o natural
 * ganha músculo, então menor deve ser o superávit para não virar gordura.
 */
fun Settings.goalRatePct(): Double = when (goal) {
    BodyGoal.BULK -> when (experience) {
        Experience.BEGINNER -> 0.4
        Experience.INTERMEDIATE -> 0.25
        Experience.ADVANCED -> 0.15
    }
    BodyGoal.CUT -> if (experience == Experience.ADVANCED) -0.5 else -0.6
    else -> goal.weeklyRatePct
}

fun Settings.goalKcalFactor(): Double = when (goal) {
    BodyGoal.BULK -> when (experience) {
        Experience.BEGINNER -> 1.12
        Experience.INTERMEDIATE -> 1.08
        Experience.ADVANCED -> 1.05
    }
    else -> goal.kcalFactor
}

/** Ganho de músculo realista para natural, em kg por mês (modelo de Alan Aragon, % do peso corporal). */
fun Settings.realisticMuscleGainKg(weight: Double): ClosedFloatingPointRange<Double> {
    val pct = when (experience) {
        Experience.BEGINNER -> 1.0..1.5
        Experience.INTERMEDIATE -> 0.5..1.0
        Experience.ADVANCED -> 0.25..0.5
    }
    return (weight * pct.start / 100)..(weight * pct.endInclusive / 100)
}

/** Proteína por refeição: o total dividido nas refeições, com no mínimo 0,4 g/kg em cada uma. */
fun proteinPerMeal(totalG: Int, weight: Double, meals: Int): Int =
    maxOf(totalG / meals.coerceAtLeast(1).toDouble(), weight * 0.4).roundToInt()
