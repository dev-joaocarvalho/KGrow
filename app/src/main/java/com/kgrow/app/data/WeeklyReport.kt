package com.kgrow.app.data

import java.time.LocalDate
import kotlin.math.roundToInt

enum class ReportTone { GOOD, WARN, BAD, INFO }

data class ReportAction(val tone: ReportTone, val title: String, val detail: String)

data class WeeklyReport(
    val score: Int,
    val headline: String,
    val workouts: Int,
    val goal: Int,
    val hardSets: Int,
    val prs: Int,
    /** Proteína média nos dias registrados, em % da meta; nulo sem registros suficientes. */
    val proteinPct: Int?,
    val actions: List<ReportAction>,
)

/**
 * Relatório dos últimos 7 dias, como um personal faria no fim da semana:
 * frequência, volume por músculo contra a faixa ideal, força, peso, proteína e sono,
 * e no fim o que ajustar na semana seguinte.
 */
object WeeklyReporter {

    private const val DAY = 86_400_000L

    fun build(
        data: AppData,
        resolve: (String) -> Exercise?,
        s: Settings,
        adapt: Adaptation,
        now: Long = System.currentTimeMillis(),
    ): WeeklyReport {
        val since = now - 7 * DAY
        val week = data.workouts.filter { it.startedAt >= since && it.exercises.any { e -> e.sets.any { st -> st.done } } }
        val goal = s.weeklyGoal.coerceAtLeast(1)
        val sets = muscleSets(week, resolve)
        val hard = week.sumOf { w -> w.exercises.sumOf { e -> e.sets.count { it.done && it.type != SetType.WARMUP } } }
        val prs = week.sumOf { prsInWorkout(it, data.workouts, s.oneRmFormula) }
        val actions = mutableListOf<ReportAction>()

        // ---- Frequência ----
        val adherence = (week.size.toDouble() / goal).coerceAtMost(1.0)
        when {
            week.isEmpty() -> actions += ReportAction(ReportTone.BAD, "Nenhum treino em 7 dias",
                "Recomece com 2 treinos curtos nesta semana. Depois de uma pausa, a força volta rápido.")
            week.size < goal -> actions += ReportAction(ReportTone.WARN, "${week.size} de $goal treinos",
                if (goal - week.size >= 2) "Se a rotina está apertada, baixe a meta para ${week.size.coerceAtLeast(2)} dias nos ajustes: constância rende mais que volume."
                else "Faltou um treino. Na próxima semana, deixe o dia marcado na agenda.")
            else -> actions += ReportAction(ReportTone.GOOD, "Meta de treinos batida", "${week.size} treinos em 7 dias. Constância é o que mais faz um natural crescer.")
        }

        // ---- Volume por músculo prioritário ----
        val priority = s.focus.priority.filter { it in Hypertrophy.weeklyTargets }
        val under = priority.filter { (sets[it] ?: 0.0) < Hypertrophy.weeklyTargets.getValue(it).first }
        val over = Recovery.tracked.filter { m -> Hypertrophy.weeklyTargets[m]?.let { (sets[m] ?: 0.0) > it.last + 2 } == true }
        if (week.isNotEmpty()) {
            if (under.isNotEmpty()) {
                val m = under.first()
                val t = Hypertrophy.weeklyTargets.getValue(m)
                actions += ReportAction(ReportTone.WARN, "${under.joinToString(", ") { it.label }} abaixo do volume",
                    "${m.label} fez ${Hypertrophy.roundSets(sets[m] ?: 0.0).fmt()} séries; o mínimo para crescer é ${t.first}. O treino do dia vai priorizar ${if (under.size > 1) "esses músculos" else "esse músculo"}.")
            } else if (priority.isNotEmpty()) {
                actions += ReportAction(ReportTone.GOOD, "Volume certo nos músculos do seu foco",
                    priority.joinToString(", ") { it.label.lowercase() }.replaceFirstChar { it.uppercase() } + " dentro da faixa ideal de séries.")
            }
            if (over.isNotEmpty()) actions += ReportAction(ReportTone.WARN, "${over.joinToString(", ") { it.label }} com volume alto",
                "Acima da faixa ideal a recuperação piora sem ganho extra. O coach corta séries quando passar do teto.")
        }

        // ---- Força ----
        val progressing = adapt.trends.values.count { it.trend == Trend.PROGRESSING }
        val regressing = adapt.trends.values.filter { it.trend == Trend.REGRESSING }
        if (regressing.size >= 2) actions += ReportAction(ReportTone.BAD, "Força caindo em ${regressing.size} músculos",
            "Sinal de fadiga ou pouca comida e sono. ${if (adapt.deload) "O deload desta semana resolve isso." else "O coach reduz o volume desses músculos."}")
        else if (prs > 0) actions += ReportAction(ReportTone.GOOD, "$prs ${if (prs == 1) "recorde" else "recordes"} na semana",
            "Progressão de carga é o principal sinal de que o músculo está crescendo.")

        // ---- Peso no ritmo do objetivo ----
        val trend = Nutrition.weeklyTrend(data.body, now)
        val weight = Nutrition.currentWeight(s, data.body)
        if (trend != null && weight != null && s.goal != BodyGoal.MAINTAIN) {
            val target = weight * s.goalRatePct() / 100
            when (s.goal) {
                BodyGoal.BULK -> when {
                    trend < target * 0.4 -> actions += ReportAction(ReportTone.WARN, "Peso quase parado no bulking",
                        "${Nutrition.fmtKg(trend)}/semana contra ${Nutrition.fmtKg(target)} ideais. Some 150–200 kcal, de preferência carboidrato perto do treino.")
                    trend > target * 1.8 -> actions += ReportAction(ReportTone.WARN, "Ganhando peso rápido demais",
                        "${Nutrition.fmtKg(trend)}/semana. Para natural, o excesso vira gordura; tire 150–200 kcal.")
                    else -> actions += ReportAction(ReportTone.GOOD, "Peso no ritmo certo", "${Nutrition.fmtKg(trend)}/semana, dentro do ideal para ganhar músculo com pouca gordura.")
                }
                BodyGoal.CUT -> when {
                    trend > target * 0.4 -> actions += ReportAction(ReportTone.WARN, "Perda de peso lenta", "Corte mais 150 kcal ou adicione 2 caminhadas de 30 minutos.")
                    trend < target * 1.6 -> actions += ReportAction(ReportTone.WARN, "Perdendo peso rápido demais", "Acima de 1% por semana o risco de perder músculo sobe. Coma 150–200 kcal a mais.")
                    else -> actions += ReportAction(ReportTone.GOOD, "Cutting no ritmo certo", "Perdendo ${Nutrition.fmtKg(-trend)}/semana sem sacrificar músculo.")
                }
                else -> {}
            }
        } else if (s.goal != BodyGoal.MAINTAIN && data.body.none { it.weightKg != null && it.date >= since }) {
            actions += ReportAction(ReportTone.INFO, "Sem pesagem na semana", "Pese-se 2 a 3 vezes por semana, de manhã, para o coach ajustar suas calorias.")
        }

        // ---- Proteína ----
        val macros = Nutrition.targets(s, data.body, now)
        val days = (0 until 7).map { LocalDate.now().minusDays(it.toLong()) }
            .map { data.foodOn(it) }.filter { it.isNotEmpty() }
        val proteinPct = if (macros != null && days.size >= 2) (days.map { it.totals().protein }.average() / macros.proteinG * 100).roundToInt() else null
        if (proteinPct != null) actions += if (proteinPct < 85) ReportAction(ReportTone.WARN, "Proteína em $proteinPct% da meta",
            "Média de ${(macros!!.proteinG * proteinPct / 100.0).roundToInt()} g por dia contra ${macros.proteinG} g. Uma porção de proteína a mais em cada refeição fecha a conta.")
        else ReportAction(ReportTone.GOOD, "Proteína em dia", "$proteinPct% da meta em média nos dias registrados.")

        // ---- Sono pelos check-ins ----
        val checks = data.checkIns.filter { it.day > LocalDate.now().toEpochDay() - 7 }
        val badSleep = checks.count { it.sleep == 0 }
        if (checks.size >= 3 && badSleep * 2 >= checks.size) actions += ReportAction(ReportTone.WARN, "Sono ruim em $badSleep de ${checks.size} dias",
            "É dormindo que o músculo se recupera. Tente 7–9 h e horário fixo; dormir pouco reduz o ganho de massa mesmo com treino certo.")

        // ---- Nota ----
        val volumeScore = if (priority.isEmpty()) 1.0 else 1.0 - under.size.toDouble() / priority.size
        val strengthScore = when {
            adapt.trends.isEmpty() -> 0.7
            regressing.size >= 2 -> 0.3
            else -> (0.5 + progressing * 0.1 + prs * 0.05).coerceAtMost(1.0)
        }
        val nutritionScore = when {
            proteinPct == null -> 0.7
            proteinPct >= 90 -> 1.0
            else -> proteinPct / 100.0
        }
        val sleepScore = if (checks.size >= 3) 1.0 - badSleep.toDouble() / checks.size * 0.6 else 0.8
        val score = (adherence * 35 + volumeScore * 25 + strengthScore * 20 + nutritionScore * 12 + sleepScore * 8).roundToInt().coerceIn(0, 100)
        val headline = when {
            week.isEmpty() -> "Hora de voltar"
            score >= 85 -> "Semana excelente"
            score >= 70 -> "Boa semana"
            score >= 50 -> "Semana razoável"
            else -> "Semana fraca"
        }
        val sorted = actions.sortedBy { when (it.tone) { ReportTone.BAD -> 0; ReportTone.WARN -> 1; ReportTone.INFO -> 2; ReportTone.GOOD -> 3 } }
        return WeeklyReport(score, headline, week.size, goal, hard, prs, proteinPct, sorted.take(5))
    }

    private fun Double.fmt(): String = if (this % 1.0 == 0.0) toInt().toString() else String.format(java.util.Locale("pt", "BR"), "%.1f", this)
}
