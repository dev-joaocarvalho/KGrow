package com.kgrow.app.data

import kotlin.math.roundToInt

/** Tendência de força de um músculo nas últimas semanas. */
enum class Trend(val label: String) {
    PROGRESSING("Evoluindo"),
    STALLED("Estagnado"),
    REGRESSING("Caindo"),
    UNKNOWN("Poucos dados"),
}

data class MuscleTrend(
    val muscle: MuscleGroup,
    val trend: Trend,
    /** Variação média do 1RM estimado por semana, em %. */
    val pctPerWeek: Double,
    /** Séries duras por semana, média das últimas 3 semanas. */
    val avgWeeklySets: Double,
    /** Ajuste de séries por sessão aplicado no treino do dia. */
    val setDelta: Int,
)

enum class InsightKind { VOLUME_UP, VOLUME_DOWN, SWAP, DELOAD, PRIORITY, NUTRITION, GOOD }

data class Insight(val kind: InsightKind, val title: String, val detail: String)

/** Tudo o que o coach aprendeu com os dados e vai aplicar no treino em V. */
data class Adaptation(
    val trends: Map<MuscleGroup, MuscleTrend>,
    val stalledExercises: Set<String>,
    val deload: Boolean,
    val priorityBoost: Map<MuscleGroup, Double>,
    val insights: List<Insight>,
) {
    fun setDelta(m: MuscleGroup) = trends[m]?.setDelta ?: 0

    companion object { val NONE = Adaptation(emptyMap(), emptySet(), false, emptyMap(), emptyList()) }
}

/**
 * Coach adaptativo do shape em V. A cada treino registrado ele recalcula:
 * - a tendência de força de cada músculo (1RM estimado por exercício ao longo das semanas);
 * - o volume ideal: músculo estagnado e se recuperando bem ganha séries; músculo caindo perde séries;
 * - exercícios travados há vários treinos, que são trocados por uma variação para renovar o estímulo;
 * - sinais de fadiga acumulada (força caindo em vários músculos, RPE alto, semanas seguidas sem pausa) que pedem deload;
 * - músculos do V (dorsal e ombros) atrasados em relação ao peito, que ganham prioridade;
 * - peso e cintura, para avisar quando o superávit calórico está alargando a cintura ou faltando energia para crescer.
 */
object Adaptive {

    private const val DAY = 24L * 3600 * 1000
    private const val WEEK = 7 * DAY

    private val vMuscles = listOf(MuscleGroup.BACK, MuscleGroup.SHOULDERS)

    private fun fmtSets(v: Double): String {
        val r = Hypertrophy.roundSets(v)
        return if (r % 1.0 == 0.0) r.toInt().toString() else String.format(java.util.Locale("pt", "BR"), "%.1f", r)
    }

    /** 1RM estimado da melhor série de trabalho do exercício em cada treino, em ordem cronológica. */
    private fun sessions(exId: String, workouts: List<Workout>): List<Pair<Long, Double>> =
        workouts.mapNotNull { w ->
            val sets = w.exercises.filter { it.exerciseId == exId }.flatMap { it.sets }
                .filter { it.done && it.type != SetType.WARMUP && (it.weight ?: 0.0) > 0 && (it.reps ?: 0) in 1..30 }
            if (sets.isEmpty()) null
            else w.startedAt to sets.maxOf { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, OneRmFormula.EPLEY) }
        }.sortedBy { it.first }

    /** Exercício travado: feito 4+ vezes e os 3 últimos treinos não superaram o melhor anterior. */
    private fun stalled(s: List<Pair<Long, Double>>): Boolean {
        if (s.size < 4) return false
        val before = s.dropLast(3).maxOf { it.second }
        val recent = s.takeLast(3).maxOf { it.second }
        return recent <= before * 1.005
    }

    /** Variação semanal (%) entre o começo e o fim da janela, usando a média de 2 treinos em cada ponta. */
    private fun weeklyChange(s: List<Pair<Long, Double>>): Double? {
        if (s.size < 3) return null
        val span = (s.last().first - s.first().first).toDouble() / WEEK
        if (span < 1.5) return null
        val first = s.take(2).map { it.second }.average()
        val last = s.takeLast(2).map { it.second }.average()
        if (first <= 0) return null
        return (last / first - 1) * 100 / span
    }

    fun analyze(
        workouts: List<Workout>,
        byId: Map<String, Exercise>,
        body: List<BodyEntry> = emptyList(),
        now: Long = System.currentTimeMillis(),
        /** Com o perfil, o deload segue o ciclo planejado em vez de um limite fixo de semanas. */
        settings: Settings? = null,
    ): Adaptation {
        val done = workouts.filter { it.endedAt != null || it.exercises.any { e -> e.sets.any { s -> s.done } } }
        if (done.size < 3) return Adaptation.NONE.copy(
            insights = listOf(Insight(InsightKind.GOOD, "O coach está aprendendo com você",
                "Depois de 3 treinos registrados o plano começa a se ajustar sozinho à sua evolução.")),
        )
        // Treino de deload é leve de propósito: contar a força dele pareceria uma queda
        val window = done.filter { it.startedAt >= now - 6 * WEEK && !it.isDeload }
        val resolve: (String) -> Exercise? = { byId[it] }
        val vShape = settings == null || settings.focus == TrainingFocus.V_SHAPE
        val priority = settings?.focus?.priority ?: vMuscles
        val targets = Hypertrophy.weeklyTargets(settings ?: Settings())

        // ---- Força por exercício e por músculo ----
        val exIds = window.flatMap { w -> w.exercises.map { it.exerciseId } }.distinct()
        val perEx = exIds.associateWith { sessions(it, window) }.filterValues { it.isNotEmpty() }
        val stalledEx = perEx.filter { (_, s) -> stalled(s) }.keys
        val muscleChanges = mutableMapOf<MuscleGroup, MutableList<Pair<Double, Int>>>()
        perEx.forEach { (id, s) ->
            val e = byId[id] ?: return@forEach
            val c = weeklyChange(s) ?: return@forEach
            muscleChanges.getOrPut(e.muscle) { mutableListOf() } += c to s.size
        }

        // ---- Volume semanal recente (média de 3 semanas) ----
        val last3 = done.filter { it.startedAt >= now - 3 * WEEK }
        val weeksCovered = ((now - (last3.minOfOrNull { it.startedAt } ?: now)).toDouble() / WEEK).coerceIn(1.0, 3.0)
        val sets3 = muscleSets(last3, resolve).mapValues { it.value / weeksCovered }

        // ---- RPE recente, quando registrado ----
        val rpes = done.filter { it.startedAt >= now - 2 * WEEK }
            .flatMap { w -> w.exercises.flatMap { it.sets } }
            .filter { it.done && it.type != SetType.WARMUP }.mapNotNull { it.rpe }
        val highRpe = rpes.size >= 10 && rpes.average() >= 9.3

        // ---- Tendência e ajuste de volume por músculo ----
        val trends = mutableMapOf<MuscleGroup, MuscleTrend>()
        Recovery.tracked.forEach { m ->
            val list = muscleChanges[m].orEmpty()
            val pct = if (list.isEmpty()) 0.0 else list.sumOf { it.first * it.second } / list.sumOf { it.second }
            val trend = when {
                list.isEmpty() -> Trend.UNKNOWN
                pct >= 0.5 -> Trend.PROGRESSING
                pct <= -1.0 -> Trend.REGRESSING
                else -> Trend.STALLED
            }
            val weekly = sets3[m] ?: 0.0
            val target = targets[m] ?: (6..10)
            val delta = when (trend) {
                // Estagnado com volume abaixo do teto: mais estímulo. No teto, o problema é recuperação.
                Trend.STALLED -> if (weekly < target.last) 1 else -1
                Trend.REGRESSING -> -1
                // Evoluindo: o volume está funcionando. Nos músculos do foco, empurra até a faixa ideal.
                Trend.PROGRESSING -> if (m in priority && weekly < target.first) 1 else 0
                Trend.UNKNOWN -> if (m in priority && weekly < target.first) 1 else 0
            }
            trends[m] = MuscleTrend(m, trend, pct, weekly, delta)
        }

        // ---- Deload: fadiga acumulada ----
        val regressing = trends.values.count { it.trend == Trend.REGRESSING }
        val trainingWeeks = consecutiveTrainingWeeks(done, now)
        val cycle = settings?.let { Periodization.current(done, it, now) }
        // Deload em andamento continua até completar a semana; um deload recém-terminado bloqueia outro
        val deloadStart = done.filter { it.startedAt >= now - 14 * DAY && it.isDeload }.minOfOrNull { it.startedAt }
        val deloadOngoing = deloadStart != null && now - deloadStart < 6 * DAY
        val recentDeload = deloadStart != null && !deloadOngoing
        val planned = cycle?.deload ?: (trainingWeeks >= 8)
        val deload = deloadOngoing || (!recentDeload && (regressing >= 3 || (regressing >= 2 && highRpe) || planned))
        val deloadWhy = when {
            deloadOngoing -> "Deload em andamento: complete a semana leve antes de voltar a pesar."
            regressing >= 3 -> "A força caiu em $regressing músculos ao mesmo tempo, sinal clássico de fadiga acumulada."
            regressing >= 2 && highRpe -> "Força caindo e esforço percebido muito alto nas últimas semanas."
            cycle != null -> "Fim do ciclo de ${cycle.accumulation} semanas: deload planejado para a fadiga baixar e os ganhos aparecerem."
            else -> "Você treina há $trainingWeeks semanas seguidas sem pausa."
        }

        // ---- Músculos do foco com pouco volume; no V, também dorsal e ombros atrás do peito ----
        val boost = mutableMapOf<MuscleGroup, Double>()
        val chest = trends[MuscleGroup.CHEST]
        priority.forEach { m ->
            val t = trends[m] ?: return@forEach
            val target = targets[m] ?: return@forEach
            val behindChest = vShape && chest != null && chest.trend != Trend.UNKNOWN && t.trend != Trend.UNKNOWN && t.pctPerWeek < chest.pctPerWeek - 0.5
            // Quem escolheu menos séries sabe que fica abaixo da faixa: o coach não desfaz a escolha
            val lowVolume = t.avgWeeklySets < target.first && settings?.setStyle != SetStyle.FEW
            if (behindChest || lowVolume) boost[m] = 1.3
        }

        // ---- Insights para mostrar ----
        val insights = mutableListOf<Insight>()
        if (deload) insights += Insight(InsightKind.DELOAD, "Semana de deload",
            "$deloadWhy O plano corta as séries pela metade e pede 3–4 repetições de reserva por uma semana para você voltar mais forte.")
        boost.keys.forEach { m ->
            val t = trends.getValue(m)
            insights += Insight(InsightKind.PRIORITY, "${m.label} em prioridade",
                if (t.avgWeeklySets < (targets[m]?.first ?: 0))
                    "Só ${fmtSets(t.avgWeeklySets)} séries por semana, abaixo da faixa ideal. O treino do dia vai puxar esse músculo com mais frequência."
                else "Evoluindo mais devagar que o peito. Para o V ficar largo, ele ganha preferência na escolha do treino.")
        }
        trends.values.filter { it.setDelta > 0 && it.trend == Trend.STALLED }.forEach { t ->
            insights += Insight(InsightKind.VOLUME_UP, "${t.muscle.label}: +1 série",
                "Força parada há algumas semanas e volume abaixo do teto (${fmtSets(t.avgWeeklySets)}/semana). Mais séries para destravar.")
        }
        trends.values.filter { it.setDelta < 0 }.forEach { t ->
            insights += Insight(InsightKind.VOLUME_DOWN, "${t.muscle.label}: −1 série",
                if (t.trend == Trend.REGRESSING) "A força caiu ${"%.1f".format(ptBR, -t.pctPerWeek)}% por semana. Menos volume para recuperar e voltar a crescer."
                else "Volume já no teto e a força não sobe: o limite agora é recuperação, não estímulo.")
        }
        stalledEx.mapNotNull { byId[it] }.take(3).forEach { e ->
            insights += Insight(InsightKind.SWAP, "${e.name} travado",
                "3 treinos sem superar sua melhor marca. O plano troca por uma variação para renovar o estímulo; depois ele pode voltar.")
        }
        bodyInsight(body, trends, now, settings?.goal, vShape)?.let { insights += it }
        val progressing = trends.values.filter { it.trend == Trend.PROGRESSING }
        if (insights.isEmpty() && progressing.isNotEmpty()) insights += Insight(InsightKind.GOOD, "Tudo evoluindo",
            progressing.joinToString(", ") { it.muscle.label.lowercase() }.replaceFirstChar { it.uppercase() } +
                " subindo de força. O coach mantém o volume que está funcionando.")

        return Adaptation(trends, stalledEx, deload, boost, insights)
    }

    /** Semanas seguidas com pelo menos 2 treinos, contando da atual para trás. */
    private fun consecutiveTrainingWeeks(workouts: List<Workout>, now: Long): Int {
        var weeks = 0
        while (weeks < 20) {
            val end = now - weeks * WEEK
            val start = end - WEEK
            val n = workouts.count { it.startedAt in start until end }
            val sets = workouts.filter { it.startedAt in start until end }
                .sumOf { w -> w.exercises.sumOf { e -> e.sets.count { it.done && it.type != SetType.WARMUP } } }
            // Semana leve (poucas séries) conta como pausa
            if (n < 2 || sets < 25) break
            weeks++
        }
        return weeks
    }

    /** Peso e cintura: ajusta a mensagem de dieta ao objetivo, para crescer sem alargar a cintura. */
    private fun bodyInsight(body: List<BodyEntry>, trends: Map<MuscleGroup, MuscleTrend>, now: Long, goal: BodyGoal?, vShape: Boolean): Insight? {
        val recent = body.filter { it.date >= now - 5 * WEEK }.sortedBy { it.date }
        val weights = recent.filter { it.weightKg != null }
        val waists = recent.filter { it.waistCm != null }
        val weeksW = if (weights.size >= 2) (weights.last().date - weights.first().date).toDouble() / WEEK else 0.0
        val ratePct = if (weeksW >= 1.5) (weights.last().weightKg!! / weights.first().weightKg!! - 1) * 100 / weeksW else null
        val waistGain = if (waists.size >= 2 && (waists.last().date - waists.first().date) >= 2 * WEEK)
            waists.last().waistCm!! - waists.first().waistCm!! else null
        val stalled = trends.values.count { it.trend == Trend.STALLED || it.trend == Trend.REGRESSING } >=
            trends.values.count { it.trend == Trend.PROGRESSING }.coerceAtLeast(1)
        val cutting = goal == BodyGoal.CUT
        return when {
            waistGain != null && waistGain >= 1.5 -> Insight(InsightKind.NUTRITION, "Cintura subindo",
                "+${"%.1f".format(ptBR, waistGain)} cm nas últimas semanas. " +
                    if (cutting) "No cutting ela deveria cair: confira as porções e corte cerca de 200 kcal por dia."
                    else "${if (vShape) "Para o V, reduza" else "Reduza"} o superávit para cerca de 200 kcal e mantenha a proteína em 2 g/kg.")
            ratePct != null && ratePct > 0.6 -> Insight(InsightKind.NUTRITION, "Ganhando peso rápido",
                "${"%.1f".format(ptBR, ratePct)}% do peso por semana. Acima de 0,5% boa parte vira gordura; corte umas 200 kcal.")
            // Perder peso só é falta de energia para quem não está tentando secar
            !cutting && ratePct != null && ratePct < 0.05 && stalled -> Insight(InsightKind.NUTRITION, "Falta energia para crescer",
                "Peso parado e força travada. Some 200–300 kcal por dia, principalmente em carboidratos perto do treino.")
            else -> null
        }
    }

    /** Séries por sessão depois da adaptação. */
    fun adjustSets(base: Int, m: MuscleGroup, a: Adaptation, firstSlotOfMuscle: Boolean): Int {
        var sets = base
        val d = a.setDelta(m)
        // O acréscimo entra uma vez por músculo; o corte vale para todos os exercícios dele
        if (d > 0 && firstSlotOfMuscle) sets += d
        if (d < 0) sets += d
        sets = sets.coerceIn(2, 5)
        if (a.deload) sets = (sets / 2.0).roundToInt().coerceAtLeast(1)
        return sets
    }
}
