package com.kgrow.app.data

import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Situação de recuperação de um músculo agora. */
data class MuscleRecovery(
    val muscle: MuscleGroup,
    /** 0 = acabou de treinar pesado, 1 = totalmente recuperado. */
    val percent: Float,
    val readyAt: Long?,
    val lastTrained: Long?,
) {
    val ready get() = percent >= 0.95f
    val status get() = when {
        percent >= 0.95f -> "Recuperado"
        percent >= 0.6f -> "Quase pronto"
        else -> "Em recuperação"
    }
}

object Recovery {

    /** Músculos mostrados no painel, na ordem de prioridade do V. */
    val tracked = listOf(
        MuscleGroup.BACK, MuscleGroup.SHOULDERS, MuscleGroup.CHEST, MuscleGroup.BICEPS, MuscleGroup.TRICEPS,
        MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.CALVES, MuscleGroup.ABS,
    )

    /** Horas para recuperar de uma sessão típica (~6 séries duras) do músculo. */
    private fun baseHours(m: MuscleGroup) = when (m) {
        MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES -> 66.0
        MuscleGroup.BACK, MuscleGroup.CHEST -> 56.0
        MuscleGroup.SHOULDERS, MuscleGroup.TRAPS -> 44.0
        MuscleGroup.BICEPS, MuscleGroup.TRICEPS, MuscleGroup.FOREARMS -> 44.0
        MuscleGroup.CALVES, MuscleGroup.ABS -> 32.0
        else -> 48.0
    }

    fun compute(workouts: List<Workout>, resolve: (String) -> Exercise?, now: Long = System.currentTimeMillis(), factor: Double = 1.0): Map<MuscleGroup, MuscleRecovery> {
        val since = now - 6L * 24 * 3600 * 1000
        val recent = workouts.filter { it.startedAt >= since }
        val result = mutableMapOf<MuscleGroup, MuscleRecovery>()
        val worst = mutableMapOf<MuscleGroup, Pair<Double, Long>>()
        val last = mutableMapOf<MuscleGroup, Long>()
        recent.forEach { w ->
            val end = w.endedAt ?: w.startedAt
            val sets = mutableMapOf<MuscleGroup, Double>()
            w.exercises.forEach { we ->
                val e = resolve(we.exerciseId) ?: return@forEach
                val n = we.sets.count { it.done && it.type != SetType.WARMUP }
                if (n == 0) return@forEach
                sets[e.muscle] = (sets[e.muscle] ?: 0.0) + n
                e.secondary.forEach { m -> sets[m] = (sets[m] ?: 0.0) + n * 0.5 }
            }
            sets.forEach { (m, n) ->
                if (n < 1) return@forEach
                val hours = baseHours(m) * factor * sqrt(n / 6.0).coerceIn(0.55, 1.35)
                val readyAt = end + (hours * 3600 * 1000).toLong()
                val pct = ((now - end) / (hours * 3600 * 1000)).coerceIn(0.0, 1.0)
                val cur = worst[m]
                if (cur == null || pct < cur.first) worst[m] = pct to readyAt
                last[m] = max(last[m] ?: 0L, end)
            }
        }
        (tracked + MuscleGroup.TRAPS + MuscleGroup.FOREARMS).forEach { m ->
            val w = worst[m]
            result[m] = MuscleRecovery(m, (w?.first ?: 1.0).toFloat(), w?.second?.takeIf { it > now }, last[m])
        }
        return result
    }

    fun fmtReady(readyAt: Long?, now: Long = System.currentTimeMillis()): String {
        if (readyAt == null || readyAt <= now) return "pronto"
        val h = ((readyAt - now) / 3_600_000.0).roundToInt().coerceAtLeast(1)
        return when {
            h < 24 -> "em ${h}h"
            h % 24 == 0 -> "em ${h / 24}d"
            else -> "em ${h / 24}d ${h % 24}h"
        }
    }
}

/** Um bloco do treino: um músculo e uma lista de exercícios preferidos, do melhor para o substituto. */
private class Slot(
    val muscle: MuscleGroup,
    val candidates: List<String>,
    val core: Boolean = true,
    /** Séries do exercício neste treino; sem valor, usa a prescrição do próprio exercício. */
    val sets: Int? = null,
)

/** Como a semana é dividida. Com poucos dias, só o corpo inteiro faz cada músculo treinar 2 a 3 vezes. */
enum class Split { FULL_BODY, UPPER_LOWER, PUSH_PULL_LEGS }

val Settings.split: Split
    get() = when {
        weeklyGoal <= 3 -> Split.FULL_BODY
        weeklyGoal == 4 -> Split.UPPER_LOWER
        else -> Split.PUSH_PULL_LEGS
    }

enum class DayTemplate(val title: String, val subtitle: String, val focus: List<MuscleGroup>) {
    V_PULL("Costas e bíceps", "Largura do V: dorsal, deltoide posterior e bíceps", listOf(MuscleGroup.BACK, MuscleGroup.BICEPS, MuscleGroup.SHOULDERS)),
    V_PUSH("Peito, ombros e tríceps", "Peitoral superior e deltoide lateral para ombros largos", listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS)),
    LEGS("Pernas e abdômen", "Base forte e cintura firme", listOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES, MuscleGroup.ABS)),
    DELTS_ARMS("Ombros e braços", "Especialização em V: deltoides 3D e braços", listOf(MuscleGroup.SHOULDERS, MuscleGroup.BICEPS, MuscleGroup.TRICEPS)),
    UPPER("Superior A", "Costas, peito e ombros, com foco em puxada e inclinado", listOf(MuscleGroup.BACK, MuscleGroup.CHEST, MuscleGroup.SHOULDERS)),
    GLUTES_LEGS("Glúteos e posterior", "Glúteos e posterior de coxa com prioridade", listOf(MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS, MuscleGroup.QUADS)),
    UPPER_B("Superior B", "Costas, peito e ombros, com foco em remada e deltoide posterior", listOf(MuscleGroup.BACK, MuscleGroup.CHEST, MuscleGroup.SHOULDERS)),
    LEGS_B("Pernas B", "Posterior, quadríceps e panturrilha por outros ângulos", listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.QUADS, MuscleGroup.CALVES, MuscleGroup.ABS)),
    FULL_A("Corpo inteiro A", "Agachamento, inclinado e puxada", listOf(MuscleGroup.QUADS, MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.SHOULDERS)),
    FULL_B("Corpo inteiro B", "Stiff, remada e supino", listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.BACK, MuscleGroup.CHEST, MuscleGroup.SHOULDERS)),
    FULL_C("Corpo inteiro C", "Leg press, puxada e crucifixo", listOf(MuscleGroup.QUADS, MuscleGroup.BACK, MuscleGroup.CHEST, MuscleGroup.SHOULDERS));

    val fullBody get() = name.startsWith("FULL")
    val legs get() = this == LEGS || this == LEGS_B || this == GLUTES_LEGS

    /** Treinos do mesmo tipo contam como repetição um do outro (ex.: Pernas A e Pernas B). */
    val group get() = when {
        legs -> "LEGS"
        this == UPPER || this == UPPER_B -> "UPPER"
        else -> name
    }
}

data class PlannedExercise(
    val exercise: Exercise,
    val sets: Int,
    val warmups: Int,
    val prescription: Prescription,
    val suggestion: LoadSuggestion?,
    val reduced: Boolean,
    /** Ajuste do coach adaptativo nesse exercício, ex.: "+1 série", "variação nova". */
    val tag: String? = null,
    val note: String = "",
)

data class DailyPlan(
    val template: DayTemplate,
    val exercises: List<PlannedExercise>,
    val minutes: Int,
    val workingSets: Int,
    val score: Double,
    val restRecommended: Boolean,
    val reason: String,
    val adaptation: Adaptation = Adaptation.NONE,
    /** Prontidão informada no check-in do dia, quando houver. */
    val readiness: Readiness? = null,
    /** Semana do mesociclo em que o treino cai. */
    val cycle: CycleWeek? = null,
) {
    val title get() = if (adaptation.deload) "${template.title} · Deload" else template.title
    val routineId get() = "auto:${template.name}"
}

object DailyPlanner {

    private val LATERAL = listOf("lateral_raise_cable", "lateral_raise", "incline_lateral", "seated_lateral_raise")
    private val REAR = listOf("reverse_pec_deck", "cable_rear_delt_fly", "face_pull", "rear_delt_fly")
    private val VERTICAL = listOf("lat_pulldown", "pull_up", "neutral_pull_up", "one_arm_pulldown")
    private val ROW = listOf("chest_supported_row", "machine_row", "tbar_lying", "db_row", "seated_row")
    private val BI_STRETCH = listOf("incline_curl", "preacher_curl", "cable_preacher")
    private val TRI_OVERHEAD = listOf("overhead_ext_cable", "overhead_ext", "skull_crusher")
    private val TRI_PUSHDOWN = listOf("triceps_pushdown", "triceps_rope", "vbar_pushdown")
    private val INCLINE = listOf("incline_bench_db", "incline_press_machine", "smith_incline", "incline_bench")
    private val FLAT = listOf("chest_press_machine", "bench_press_db", "bench_press")
    private val FLY = listOf("cable_crossover", "incline_cable_fly", "pec_deck", "chest_fly_db")
    private val BI_OTHER = listOf("hammer_curl", "ez_curl", "cable_curl")
    private val SQUAT = listOf("hack_squat", "squat", "smith_squat", "leg_press")
    private val HINGE = listOf("rdl", "stiff_bb", "rdl_db")
    private val LEG_CURL = listOf("leg_curl_seated", "leg_curl_lying")
    private val CALF = listOf("calf_standing", "calf_leg_press", "donkey_calf", "calf_seated")
    private val THRUST = listOf("hip_thrust", "glute_bridge_bb", "glute_bridge")
    private val ABS_LOADED = listOf("cable_crunch", "hanging_leg_raise", "ab_machine")

    /** Séries por músculo numa sessão, contando meia para o músculo secundário: acima disso o ganho extra quase some (Remmert, 2026). */
    const val SESSION_CAP = 11.0

    private fun slots(t: DayTemplate, focus: TrainingFocus): List<Slot> = when (t) {
        // Corpo inteiro: as três fichas juntas cobrem todos os padrões, e cada músculo treina em todas
        DayTemplate.FULL_A -> if (focus == TrainingFocus.GLUTES) listOf(
            Slot(MuscleGroup.GLUTES, THRUST, sets = 4),
            Slot(MuscleGroup.QUADS, SQUAT, sets = 3),
            Slot(MuscleGroup.BACK, VERTICAL, sets = 3),
            Slot(MuscleGroup.CHEST, INCLINE, sets = 3),
            Slot(MuscleGroup.HAMSTRINGS, LEG_CURL, sets = 3),
            Slot(MuscleGroup.SHOULDERS, LATERAL, sets = 3),
            Slot(MuscleGroup.TRICEPS, TRI_OVERHEAD, sets = 3),
            Slot(MuscleGroup.CALVES, CALF, sets = 3),
        ) else listOf(
            Slot(MuscleGroup.QUADS, SQUAT, sets = 4),
            Slot(MuscleGroup.CHEST, INCLINE, sets = 3),
            Slot(MuscleGroup.BACK, VERTICAL, sets = 4),
            Slot(MuscleGroup.HAMSTRINGS, LEG_CURL, sets = 3),
            Slot(MuscleGroup.SHOULDERS, LATERAL, sets = 3),
            Slot(MuscleGroup.TRICEPS, TRI_OVERHEAD, sets = 3),
            Slot(MuscleGroup.CALVES, CALF, sets = 4),
            Slot(MuscleGroup.ABS, ABS_LOADED, core = false, sets = 2),
        )
        DayTemplate.FULL_B -> if (focus == TrainingFocus.GLUTES) listOf(
            Slot(MuscleGroup.HAMSTRINGS, HINGE, sets = 3),
            Slot(MuscleGroup.BACK, ROW, sets = 3),
            Slot(MuscleGroup.QUADS, listOf("bulgarian_split", "walking_lunge", "lunge", "leg_press"), sets = 3),
            Slot(MuscleGroup.CHEST, FLAT, sets = 3),
            Slot(MuscleGroup.GLUTES, listOf("abductor", "glute_kickback"), sets = 3),
            Slot(MuscleGroup.SHOULDERS, REAR, sets = 3),
            Slot(MuscleGroup.BICEPS, BI_STRETCH, sets = 3),
            Slot(MuscleGroup.ABS, ABS_LOADED, sets = 3),
        ) else listOf(
            Slot(MuscleGroup.HAMSTRINGS, HINGE, sets = 4),
            Slot(MuscleGroup.BACK, ROW, sets = 4),
            Slot(MuscleGroup.CHEST, FLAT, sets = 4),
            Slot(MuscleGroup.QUADS, listOf("leg_extension", "bulgarian_split", "leg_press"), sets = 3),
            Slot(MuscleGroup.SHOULDERS, REAR, sets = 3),
            Slot(MuscleGroup.BICEPS, BI_STRETCH, sets = 3),
            Slot(MuscleGroup.ABS, ABS_LOADED, sets = 3),
            Slot(MuscleGroup.SHOULDERS, LATERAL, core = false, sets = 2),
        )
        DayTemplate.FULL_C -> if (focus == TrainingFocus.GLUTES) listOf(
            Slot(MuscleGroup.GLUTES, listOf("glute_bridge_bb", "hip_thrust", "glute_bridge"), sets = 4),
            Slot(MuscleGroup.QUADS, listOf("leg_press", "smith_squat", "hack_squat"), sets = 4),
            Slot(MuscleGroup.BACK, listOf("one_arm_pulldown", "lat_pulldown_close", "high_row_machine", "lat_pulldown"), sets = 4),
            Slot(MuscleGroup.HAMSTRINGS, listOf("leg_curl_lying", "leg_curl_seated"), sets = 3),
            Slot(MuscleGroup.GLUTES, listOf("glute_kickback", "abductor"), sets = 3),
            Slot(MuscleGroup.SHOULDERS, LATERAL, sets = 3),
            Slot(MuscleGroup.CHEST, FLY, sets = 2),
            Slot(MuscleGroup.CALVES, CALF, sets = 3),
        ) else listOf(
            Slot(MuscleGroup.QUADS, listOf("leg_press", "smith_squat", "hack_squat"), sets = 3),
            Slot(MuscleGroup.BACK, listOf("one_arm_pulldown", "lat_pulldown_close", "high_row_machine", "lat_pulldown"), sets = 3),
            Slot(MuscleGroup.CHEST, FLY, sets = 3),
            Slot(MuscleGroup.HAMSTRINGS, listOf("leg_curl_lying", "leg_curl_seated"), sets = 3),
            Slot(MuscleGroup.SHOULDERS, LATERAL, sets = 4),
            Slot(MuscleGroup.TRICEPS, TRI_PUSHDOWN, sets = 3),
            Slot(MuscleGroup.BICEPS, BI_OTHER, sets = 2),
            Slot(MuscleGroup.CALVES, CALF, sets = 4),
        )
        DayTemplate.V_PULL -> listOf(
            Slot(MuscleGroup.BACK, VERTICAL, sets = 4),
            Slot(MuscleGroup.BACK, ROW, sets = 3),
            Slot(MuscleGroup.BACK, listOf("pullover_cable", "one_arm_pulldown", "lat_pulldown_close", "high_row_machine"), sets = 3),
            Slot(MuscleGroup.SHOULDERS, REAR, sets = 3),
            Slot(MuscleGroup.SHOULDERS, LATERAL, sets = 3),
            Slot(MuscleGroup.BICEPS, BI_STRETCH),
            Slot(MuscleGroup.BICEPS, BI_OTHER, core = false, sets = 2),
        )
        DayTemplate.V_PUSH -> listOf(
            Slot(MuscleGroup.CHEST, INCLINE, sets = 3),
            Slot(MuscleGroup.CHEST, FLAT),
            Slot(MuscleGroup.SHOULDERS, LATERAL),
            Slot(MuscleGroup.CHEST, FLY),
            Slot(MuscleGroup.SHOULDERS, listOf("shoulder_press_machine", "ohp_db"), core = false, sets = 2),
            Slot(MuscleGroup.TRICEPS, TRI_OVERHEAD),
            Slot(MuscleGroup.TRICEPS, TRI_PUSHDOWN, sets = 2),
        )
        DayTemplate.LEGS -> listOf(
            Slot(MuscleGroup.QUADS, SQUAT, sets = 4),
            Slot(MuscleGroup.HAMSTRINGS, LEG_CURL),
            Slot(MuscleGroup.QUADS, listOf("bulgarian_split", "leg_press")),
            Slot(MuscleGroup.HAMSTRINGS, HINGE),
            Slot(MuscleGroup.CALVES, CALF),
            Slot(MuscleGroup.QUADS, listOf("leg_extension"), core = false, sets = 2),
            Slot(MuscleGroup.ABS, ABS_LOADED),
        )
        DayTemplate.LEGS_B -> listOf(
            Slot(MuscleGroup.HAMSTRINGS, HINGE),
            Slot(MuscleGroup.QUADS, listOf("leg_press", "smith_squat", "hack_squat")),
            Slot(MuscleGroup.GLUTES, THRUST, core = false),
            Slot(MuscleGroup.QUADS, listOf("leg_extension", "sissy_squat")),
            Slot(MuscleGroup.HAMSTRINGS, listOf("leg_curl_lying", "leg_curl_seated")),
            Slot(MuscleGroup.CALVES, listOf("calf_leg_press", "calf_standing", "calf_seated")),
            Slot(MuscleGroup.ABS, listOf("hanging_leg_raise", "cable_crunch", "ab_machine")),
        )
        DayTemplate.DELTS_ARMS -> listOf(
            Slot(MuscleGroup.SHOULDERS, LATERAL),
            Slot(MuscleGroup.SHOULDERS, REAR, sets = 3),
            Slot(MuscleGroup.SHOULDERS, listOf("shoulder_press_machine", "ohp_db"), sets = 3),
            Slot(MuscleGroup.BICEPS, BI_STRETCH),
            Slot(MuscleGroup.TRICEPS, TRI_OVERHEAD),
            Slot(MuscleGroup.BICEPS, BI_OTHER),
            Slot(MuscleGroup.TRICEPS, TRI_PUSHDOWN),
        )
        DayTemplate.GLUTES_LEGS -> listOf(
            Slot(MuscleGroup.GLUTES, THRUST, sets = 4),
            Slot(MuscleGroup.HAMSTRINGS, listOf("rdl", "rdl_db", "stiff_bb")),
            Slot(MuscleGroup.QUADS, listOf("bulgarian_split", "walking_lunge", "lunge", "leg_press")),
            Slot(MuscleGroup.GLUTES, listOf("abductor", "glute_kickback")),
            Slot(MuscleGroup.HAMSTRINGS, LEG_CURL),
            Slot(MuscleGroup.CALVES, CALF, sets = 3),
            Slot(MuscleGroup.ABS, listOf("cable_crunch", "ab_machine"), core = false),
        )
        DayTemplate.UPPER -> listOf(
            Slot(MuscleGroup.BACK, VERTICAL, sets = 4),
            Slot(MuscleGroup.CHEST, INCLINE, sets = 3),
            Slot(MuscleGroup.BACK, ROW, sets = 3),
            Slot(MuscleGroup.CHEST, FLAT, sets = 3),
            Slot(MuscleGroup.SHOULDERS, LATERAL, sets = 4),
            Slot(MuscleGroup.TRICEPS, TRI_OVERHEAD, sets = 3),
            Slot(MuscleGroup.BICEPS, BI_STRETCH, sets = 3),
        )
        DayTemplate.UPPER_B -> listOf(
            Slot(MuscleGroup.BACK, ROW, sets = 4),
            Slot(MuscleGroup.CHEST, FLAT, sets = 3),
            Slot(MuscleGroup.BACK, listOf("one_arm_pulldown", "lat_pulldown_close", "high_row_machine", "lat_pulldown"), sets = 3),
            Slot(MuscleGroup.CHEST, FLY, sets = 3),
            Slot(MuscleGroup.SHOULDERS, REAR, sets = 3),
            Slot(MuscleGroup.SHOULDERS, LATERAL, sets = 3),
            Slot(MuscleGroup.BICEPS, BI_OTHER, sets = 3),
            Slot(MuscleGroup.TRICEPS, TRI_PUSHDOWN, sets = 3),
        )
    }

    /** Exercícios do mesmo padrão de movimento (ex.: todas as puxadas verticais), usados nas trocas. */
    fun family(id: String): List<String> =
        TrainingFocus.entries.flatMap { f -> DayTemplate.entries.flatMap { slots(it, f) } }.filter { id in it.candidates }.flatMap { it.candidates }.distinct()

    /** Treinos que fazem sentido para a meta de dias: com até 3 dias, só o corpo inteiro treina cada músculo 2 a 3 vezes. */
    private fun templatesFor(s: Settings): List<DayTemplate> = when (s.split) {
        Split.FULL_BODY -> listOf(DayTemplate.FULL_A, DayTemplate.FULL_B, DayTemplate.FULL_C)
        Split.UPPER_LOWER -> listOf(DayTemplate.UPPER, DayTemplate.LEGS, DayTemplate.UPPER_B, if (s.focus == TrainingFocus.GLUTES) DayTemplate.GLUTES_LEGS else DayTemplate.LEGS_B)
        Split.PUSH_PULL_LEGS -> listOf(DayTemplate.V_PULL, DayTemplate.V_PUSH, DayTemplate.LEGS, if (s.focus == TrainingFocus.GLUTES) DayTemplate.GLUTES_LEGS else DayTemplate.LEGS_B) +
            // Com 5 dias o superior completo fecha a segunda vez de cada músculo; com 6, os três treinos já se repetem
            if (s.weeklyGoal == 5) listOf(DayTemplate.UPPER) else emptyList()
    }

    /**
     * Planos para hoje, do mais indicado para o menos indicado. A recuperação é a do horário em que a pessoa treina:
     * às 7h, quem treina às 18h precisa saber se vai treinar hoje, e a semana do coach responde o mesmo.
     */
    fun plans(
        workouts: List<Workout>,
        all: List<Exercise>,
        settings: Settings,
        now: Long = System.currentTimeMillis(),
        body: List<BodyEntry> = emptyList(),
        /** Check-in de hoje: sono, energia e dor ajustam o volume. */
        checkIn: CheckIn? = null,
    ): List<DailyPlan> = plansAt(
        trainingTime(workouts, now.toLocalDate(), now), workouts, all, settings, body,
        Adaptive.analyze(workouts, all.associateBy { it.id }, body, now, settings), checkIn, seenAt = now,
    )

    /** Quando a pessoa deve treinar em [date]: na hora do último treino, ou às 18h, e nunca antes de [now]. */
    fun trainingTime(workouts: List<Workout>, date: java.time.LocalDate, now: Long): Long {
        val zone = java.time.ZoneId.systemDefault()
        val hour = workouts.maxByOrNull { it.startedAt }?.let { java.time.Instant.ofEpochMilli(it.startedAt).atZone(zone).hour } ?: 18
        return date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli().coerceAtLeast(now)
    }

    /** Os planos num instante exato, com a análise do coach já pronta (a semana reaproveita a dos dados reais). */
    fun plansAt(
        now: Long,
        workouts: List<Workout>,
        all: List<Exercise>,
        settings: Settings,
        body: List<BodyEntry>,
        adapt: Adaptation,
        checkIn: CheckIn?,
        /** Quando a pessoa lê o plano: se um músculo só fica pronto até a hora do treino, o texto diz a hora. */
        seenAt: Long = now,
    ): List<DailyPlan> {
        val byId = all.associateBy { it.id }
        val resolve: (String) -> Exercise? = { byId[it] }
        val seen = if (seenAt == now) null else Recovery.compute(workouts, resolve, seenAt, settings.recoveryFactor())
        fun reasonFor(t: DayTemplate, rec: Map<MuscleGroup, MuscleRecovery>, week: Map<MuscleGroup, Double>, targets: Map<MuscleGroup, IntRange>): String {
            val later = seen != null && t.focus.any { (rec[it]?.percent ?: 1f) >= READY && (seen[it]?.percent ?: 1f) < READY }
            return reasonFor(t, rec, week, targets, if (later) " às ${java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).hour}h" else "")
        }
        val recovery = Recovery.compute(workouts, resolve, now, settings.recoveryFactor())
        val cycle = Periodization.current(workouts, settings, now)
        val targets = Hypertrophy.weeklyTargets(settings)
        val since = now - 7L * 24 * 3600 * 1000
        val weekSets = muscleSets(workouts.filter { it.startedAt >= since }, resolve)
        val lastTemplates = workouts.sortedByDescending { it.startedAt }.take(5).mapNotNull { it.routineId?.removePrefix("auto:") }
        val lastGroups = lastTemplates.map { n -> DayTemplate.entries.firstOrNull { it.name == n }?.group ?: n }
        val trainedToday = workouts.any { it.startedAt.toLocalDate() == now.toLocalDate() }
        val used = workouts.sortedByDescending { it.startedAt }.flatMap { w -> w.exercises.map { it.exerciseId } }.distinct()

        return templatesFor(settings).map { t ->
            val main = slots(t, settings.focus).filter { it.core }.map { it.muscle }.distinct()
            var score = 0.0
            var wsum = 0.0
            main.forEach { m ->
                val r = recovery[m]?.percent?.toDouble() ?: 1.0
                val target = targets[m] ?: (6..10)
                val mid = (target.first + target.last) / 2.0
                val need = ((mid - (weekSets[m] ?: 0.0)) / mid).coerceIn(0.15, 1.0)
                val readiness = if (r < 0.5) r * 0.3 else r
                val w = settings.muscleWeight(m) * (adapt.priorityBoost[m] ?: 1.0)
                score += w * readiness * (0.45 + 0.55 * need)
                wsum += settings.muscleWeight(m)
            }
            score /= wsum
            // Alterna os treinos: repetir o tipo do último é o pior caso; o penúltimo, só se nada melhor aparecer
            score *= when (lastGroups.indexOf(t.group)) { 0 -> 0.55; 1 -> if (settings.split == Split.UPPER_LOWER) 1.0 else 0.8; else -> 1.0 }
            if (settings.split == Split.UPPER_LOWER && lastTemplates.getOrNull(1) == t.name) score *= 0.8
            // A ficha feita há mais tempo ganha a vez, para a semana passar por todas elas
            score *= when (lastTemplates.indexOf(t.name)) { -1 -> 1.0; 4 -> 0.97; 3 -> 0.92; else -> 0.85 }
            build(t, recovery, weekSets, byId, used, workouts, settings, score, adapt, body, checkIn, cycle)
        }.sortedByDescending { it.score }.let { list ->
            val best = list.firstOrNull() ?: return@let list
            val avgReady = best.template.focus.map { recovery[it]?.percent ?: 1f }.average()
            val veryLow = checkIn?.readiness == Readiness.VERY_LOW
            val rest = trainedToday || avgReady < 0.6 || veryLow
            val reason = when {
                trainedToday -> "Você já treinou hoje. Descansar também faz crescer."
                veryLow -> "Pelo seu check-in, hoje o corpo pede descanso. Se treinar, o volume já vem reduzido."
                checkIn?.readiness == Readiness.LOW -> "Dia leve pelo check-in: uma série a menos por exercício. " + reasonFor(best.template, recovery, weekSets, targets)
                checkIn?.readiness == Readiness.HIGH -> "Dia forte pelo check-in: bom dia para recordes. " + reasonFor(best.template, recovery, weekSets, targets)
                avgReady < 0.6 -> "Seus músculos ainda estão se recuperando. Um dia de descanso agora rende mais amanhã."
                else -> reasonFor(best.template, recovery, weekSets, targets)
            }
            listOf(best.copy(restRecommended = rest, reason = reason)) + list.drop(1).map { it.copy(reason = reasonFor(it.template, recovery, weekSets, targets)) }
        }
    }

    /** A partir daqui o músculo conta como recuperado no texto do plano. */
    private const val READY = 0.95f

    private fun reasonFor(t: DayTemplate, rec: Map<MuscleGroup, MuscleRecovery>, week: Map<MuscleGroup, Double>, targets: Map<MuscleGroup, IntRange>, time: String): String {
        val ready = t.focus.filter { (rec[it]?.percent ?: 1f) >= READY }
        val behind = t.focus.filter { m -> (week[m] ?: 0.0) < (targets[m]?.first ?: 0) }
        val parts = mutableListOf<String>()
        if (ready.isNotEmpty()) parts += ready.joinToString(", ") { it.label.lowercase() }.replaceFirstChar { it.uppercase() } + (if (ready.size == 1) " recuperado" else " recuperados") + time
        if (behind.isNotEmpty()) parts += "abaixo da meta semanal: " + behind.joinToString(", ") { it.label.lowercase() }
        return if (parts.isEmpty()) t.subtitle else parts.joinToString(" · ")
    }

    private fun build(
        t: DayTemplate,
        rec: Map<MuscleGroup, MuscleRecovery>,
        week: Map<MuscleGroup, Double>,
        byId: Map<String, Exercise>,
        used: List<String>,
        workouts: List<Workout>,
        settings: Settings,
        score: Double,
        adapt: Adaptation,
        body: List<BodyEntry> = emptyList(),
        checkIn: CheckIn? = null,
        cycle: CycleWeek? = null,
    ): DailyPlan {
        val chosen = mutableSetOf<String>()
        val avoidHard = settings.avoidHardBodyweight(body)
        val coreFlags = mutableListOf<Boolean>()
        val seenMuscles = mutableSetOf<MuscleGroup>()
        val out = mutableListOf<PlannedExercise>()
        val targets = Hypertrophy.weeklyTargets(settings)
        /** Séries de cada músculo já postas neste treino; o secundário conta meia. */
        val session = mutableMapOf<MuscleGroup, Double>()
        slots(t, settings.focus).forEach { slot ->
            val r = rec[slot.muscle]?.percent ?: 1f
            if (r < 0.5f && !slot.core) return@forEach
            if (!slot.core && settings.experience == Experience.BEGINNER) return@forEach
            var options = slot.candidates.filter { it in byId && it !in chosen && settings.canDo(byId.getValue(it)) }
            if (avoidHard) options = options.filter { it !in HARD_BODYWEIGHT }.ifEmpty { options }
            var noEquipment = false
            if (options.isEmpty()) {
                // A academia não tem nenhum aparelho previsto: usa o melhor substituto do mesmo movimento
                val ref = slot.candidates.firstNotNullOfOrNull { byId[it] } ?: return@forEach
                val sub = Substitutes.suggest(ref, byId.values.toList(), settings, workouts, exclude = chosen, count = 1).firstOrNull()
                    ?: return@forEach
                options = listOf(sub.exercise.id)
                noEquipment = true
            }
            // Repetir o exercício que a pessoa já faz facilita a progressão de carga,
            // a menos que ele esteja travado: aí entra uma variação para renovar o estímulo.
            // Sem histórico, entra o exercício com maior potencial de hipertrofia do slot.
            fun stimulus(c: String) = byId[c]?.let { e -> Hypertrophy.rating(e)?.let { it.score * 10 + (if (it.vShape && slot.muscle in Hypertrophy.vPriority) 3 else 0) - (if (it.avoidForV) 20 else 0) } } ?: 0
            fun best(list: List<String>) = list.withIndex().maxByOrNull { (i, c) -> stimulus(c) * 100 - i }!!.value
            fun pick(list: List<String>) = list.minByOrNull { c -> used.indexOf(c).let { if (it < 0) Int.MAX_VALUE else it } }
                ?.takeIf { it in used } ?: best(list)
            val usual = pick(options)
            val id = if (usual in adapt.stalledExercises) pick(options.filter { it !in adapt.stalledExercises }.ifEmpty { options }) else usual
            val swapped = id != usual
            // Se o exercício de costume rende bem menos que o melhor disponível, o coach troca
            val top = best(options.filter { it !in adapt.stalledExercises }.ifEmpty { options })
            val upgrade = !swapped && !adapt.deload && stimulus(top) - stimulus(id) >= 20
            val finalId = if (upgrade) top else id
            val ex = byId.getValue(finalId)
            val base = Hypertrophy.prescription(ex, settings) ?: return@forEach
            val p = if (cycle != null && !adapt.deload) base.copy(rir = Periodization.shiftRir(base.rir, cycle.rirOffset)) else base
            val target = targets[slot.muscle]
            val shift = if (adapt.deload) 0 else settings.setStyle.shift
            var sets = ((slot.sets ?: Hypertrophy.prescription(ex)?.sets ?: p.sets) + shift).coerceIn(2, 5)
            var reduced = false
            if (r < 0.8f) { sets = (sets - 1).coerceAtLeast(2); reduced = true }
            if (target != null && (week[slot.muscle] ?: 0.0) > target.last) { sets = (sets - 1).coerceAtLeast(2); reduced = true }
            val before = sets
            sets = Adaptive.adjustSets(sets, slot.muscle, adapt, slot.muscle !in seenMuscles)
            val light = checkIn?.readiness.let { it == Readiness.LOW || it == Readiness.VERY_LOW }
            if (light && !adapt.deload) sets = (sets - 1).coerceAtLeast(2)
            if (!adapt.deload) when (settings.experience) {
                // No corpo inteiro o volume por treino já é baixo: cortar deixaria o iniciante abaixo do mínimo da semana
                Experience.BEGINNER -> sets = if (t.fullBody) sets.coerceAtMost(3 + shift) else (sets - 1).coerceAtLeast(2)
                Experience.ADVANCED -> if (slot.muscle in settings.focus.priority && slot.muscle !in seenMuscles) sets++
                Experience.INTERMEDIATE -> {}
            }
            val ramp = cycle != null && cycle.extraSets > 0 && !adapt.deload && !light &&
                slot.muscle in settings.focus.priority && slot.muscle !in seenMuscles && sets < 5
            if (ramp) sets += cycle!!.extraSets
            // Teto da semana: a série que passaria da faixa quase não rende e ainda atrapalha a recuperação
            if (target != null && !adapt.deload) {
                val over = (week[slot.muscle] ?: 0.0) + (session[slot.muscle] ?: 0.0) + sets - target.last
                if (over > 0 && sets > 2) sets = (sets - kotlin.math.ceil(over).toInt()).coerceAtLeast(2)
            }
            // Teto da sessão: o que passar dele rende mais em outro dia da semana
            val room = (SESSION_CAP - (session[slot.muscle] ?: 0.0)).toInt()
            if (sets > room && room < 2) return@forEach
            sets = sets.coerceAtMost(room)
            // Quem prefere mais séries por exercício não quer um segundo exercício com só 2: o músculo já treinou hoje
            if (shift > 0 && sets < 3 && slot.muscle in seenMuscles && slot.muscle != MuscleGroup.SHOULDERS && out.size >= 3) return@forEach
            seenMuscles += slot.muscle
            session[slot.muscle] = (session[slot.muscle] ?: 0.0) + sets
            ex.secondary.forEach { m -> session[m] = (session[m] ?: 0.0) + sets * 0.5 }
            val tag = when {
                adapt.deload -> "deload"
                ramp && sets > before -> "+${sets - before} série · ciclo"
                noEquipment -> "adaptado"
                swapped -> "variação nova"
                upgrade -> "mais estímulo"
                sets > before -> "+${sets - before} série"
                sets < before -> "−${before - sets} série"
                else -> null
            }
            val note = when {
                adapt.deload -> "Deload: $sets séries, mesma carga, pare com 3–4 repetições de reserva."
                ramp && sets > before -> "Ciclo semana ${cycle!!.week}: volume subindo em ${slot.muscle.label.lowercase()}, músculo prioritário do seu foco."
                noEquipment -> "Adaptado à sua academia: melhor opção disponível para ${slot.muscle.label.lowercase()}."
                swapped -> "Variação nova: o exercício anterior travou há 3 treinos."
                upgrade -> "Trocado por uma opção com mais potencial de hipertrofia para ${slot.muscle.label.lowercase()}."
                sets > before -> "Coach: +${sets - before} série para destravar ${slot.muscle.label.lowercase()}."
                sets < before -> "Coach: menos volume para ${slot.muscle.label.lowercase()} recuperar e voltar a evoluir."
                else -> ""
            }
            chosen += finalId
            val compound = ExerciseMeta.get(finalId)?.compound ?: ex.secondary.isNotEmpty()
            val warmups = when {
                out.isEmpty() && compound -> 2
                out.size == 1 && compound && slot.muscle != out.first().exercise.muscle -> 1
                else -> 0
            }
            val load = if (adapt.deload) Hypertrophy.deloadLoad(ex, workouts, settings) else Hypertrophy.nextLoad(ex, workouts, settings)
            out += PlannedExercise(ex, sets, if (adapt.deload) warmups.coerceAtMost(1) else warmups, p, load, reduced, tag, note)
            coreFlags += slot.core
        }
        fun secs(pe: PlannedExercise) = pe.sets * (45 + pe.prescription.restSec) + pe.warmups * 90
        val limit = settings.sessionMinutes * 60 - 5 * 60
        fun over() = out.sumOf { secs(it) } > limit
        // Pouco tempo: primeiro saem os exercícios extras, depois uma série dos exercícios do fim (2 séries ainda
        // fazem crescer) e só então um exercício inteiro. Assim nenhum músculo fica de fora à toa.
        while (over() && out.size > 3 && coreFlags.any { !it }) { val i = coreFlags.lastIndexOf(false); out.removeAt(i); coreFlags.removeAt(i) }
        // Quem prefere mais séries por exercício faz menos exercícios: sai a segunda opção do músculo que já está
        // mais perto do teto da semana. Nos ombros não, porque lateral e posterior são cabeças diferentes.
        // No corpo inteiro cada músculo tem um exercício só: descansa hoje o que já fez mais na semana, e a vez roda.
        if (settings.setStyle == SetStyle.MANY && !adapt.deload) while (over() && out.size > if (t.fullBody) 5 else 3) {
            fun filled(m: MuscleGroup) = ((week[m] ?: 0.0) + out.filter { it.exercise.muscle == m }.sumOf { it.sets }) / (targets[m]?.last ?: 10)
            val i = out.indices.filter { k ->
                val m = out[k].exercise.muscle
                if (t.fullBody) k >= 2 else m != MuscleGroup.SHOULDERS && out.take(k).any { it.exercise.muscle == m }
            }.maxByOrNull { filled(out[it].exercise.muscle) } ?: break
            out.removeAt(i); coreFlags.removeAt(i)
        }
        while (over()) {
            val most = out.maxOf { it.sets }
            if (most <= 2) break
            val i = out.indices.last { out[it].sets == most }
            out[i] = out[i].copy(sets = most - 1)
        }
        while (over() && out.size > 3) { out.removeAt(out.lastIndex); coreFlags.removeAt(coreFlags.lastIndex) }
        val working = out.sumOf { it.sets }
        val seconds = out.sumOf { pe -> pe.sets * (45 + pe.prescription.restSec) + pe.warmups * 90 } + 5 * 60
        return DailyPlan(t, out, (seconds / 60.0).roundToInt(), working, score, false, t.subtitle, adapt, checkIn?.readiness, cycle)
    }

    /** Monta o treino a partir do plano, com carga e repetições já preenchidas. */
    fun toWorkout(plan: DailyPlan, settings: Settings = Settings()): Workout {
        val exercises = plan.exercises.map { pe ->
            val p = pe.prescription
            val w = pe.suggestion?.weightKg
            val warm = (0 until pe.warmups).map { i ->
                WorkoutSet(type = SetType.WARMUP, weight = w?.let { Autoload.warmup(pe.exercise, it, i, pe.warmups, settings) }, reps = if (i == 0) 10 else 6)
            }
            val work = List(pe.sets) { WorkoutSet(weight = w, reps = pe.suggestion?.targetReps, auto = w != null) }
            WorkoutExercise(
                exerciseId = pe.exercise.id,
                sets = warm + work,
                restSeconds = p.restSec,
                repRange = "${p.repsLow}-${p.repsHigh}",
                notes = pe.note.ifBlank { if (pe.reduced) "Volume reduzido: músculo ainda se recuperando ou acima da meta da semana." else "" },
            )
        }
        return Workout(name = plan.title, routineId = plan.routineId, exercises = exercises)
    }


    /** Rotinas fixas para quem prefere seguir uma divisão: superior e inferior, cada músculo 2 vezes por semana. */
    fun starterRoutines(): List<Routine> = listOf(DayTemplate.UPPER, DayTemplate.LEGS, DayTemplate.UPPER_B, DayTemplate.LEGS_B)
        .mapIndexed { i, t ->
            Routine(
                name = "V · ${t.title}", folder = "Shape em V", colorIndex = i,
                notes = t.subtitle,
                exercises = slots(t, TrainingFocus.V_SHAPE).mapNotNull { slot ->
                    val ex = ExerciseLibrary.get(slot.candidates.first()) ?: return@mapNotNull null
                    val p = Hypertrophy.prescription(ex) ?: return@mapNotNull null
                    RoutineExercise(ex.id, List(slot.sets ?: p.sets) { PlannedSet() }, restSeconds = p.restSec, repRange = "${p.repsLow}-${p.repsHigh}")
                },
            )
        }

    fun minutesLabel(min: Int) = fmtDurationShort(min * 60_000L)
}
