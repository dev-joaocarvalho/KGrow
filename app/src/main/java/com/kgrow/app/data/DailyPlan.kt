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
private class Slot(val muscle: MuscleGroup, val candidates: List<String>, val core: Boolean = true)

enum class DayTemplate(val title: String, val subtitle: String, val focus: List<MuscleGroup>) {
    V_PULL("Costas e bíceps", "Largura do V: dorsal, deltoide posterior e bíceps", listOf(MuscleGroup.BACK, MuscleGroup.BICEPS, MuscleGroup.SHOULDERS)),
    V_PUSH("Peito, ombros e tríceps", "Peitoral superior e deltoide lateral para ombros largos", listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS)),
    LEGS("Pernas e abdômen", "Base forte e cintura firme", listOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES, MuscleGroup.ABS)),
    DELTS_ARMS("Ombros e braços", "Especialização em V: deltoides 3D e braços", listOf(MuscleGroup.SHOULDERS, MuscleGroup.BICEPS, MuscleGroup.TRICEPS)),
    UPPER("Superior em V", "Costas, peito e ombros no mesmo dia", listOf(MuscleGroup.BACK, MuscleGroup.CHEST, MuscleGroup.SHOULDERS)),
    GLUTES_LEGS("Glúteos e posterior", "Glúteos e posterior de coxa com prioridade", listOf(MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS, MuscleGroup.QUADS)),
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

    private fun slots(t: DayTemplate): List<Slot> = when (t) {
        DayTemplate.V_PULL -> listOf(
            Slot(MuscleGroup.BACK, VERTICAL),
            Slot(MuscleGroup.BACK, ROW),
            Slot(MuscleGroup.BACK, listOf("pullover_cable", "one_arm_pulldown", "lat_pulldown_close", "high_row_machine")),
            Slot(MuscleGroup.SHOULDERS, REAR),
            Slot(MuscleGroup.SHOULDERS, LATERAL),
            Slot(MuscleGroup.BICEPS, BI_STRETCH),
            Slot(MuscleGroup.BICEPS, listOf("hammer_curl", "ez_curl", "cable_curl"), core = false),
        )
        DayTemplate.V_PUSH -> listOf(
            Slot(MuscleGroup.CHEST, INCLINE),
            Slot(MuscleGroup.CHEST, listOf("chest_press_machine", "bench_press_db", "bench_press")),
            Slot(MuscleGroup.SHOULDERS, LATERAL),
            Slot(MuscleGroup.CHEST, listOf("cable_crossover", "incline_cable_fly", "pec_deck", "chest_fly_db")),
            Slot(MuscleGroup.SHOULDERS, listOf("shoulder_press_machine", "ohp_db"), core = false),
            Slot(MuscleGroup.TRICEPS, TRI_OVERHEAD),
            Slot(MuscleGroup.TRICEPS, TRI_PUSHDOWN),
        )
        DayTemplate.LEGS -> listOf(
            Slot(MuscleGroup.QUADS, listOf("hack_squat", "squat", "smith_squat", "leg_press")),
            Slot(MuscleGroup.HAMSTRINGS, listOf("rdl", "stiff_bb", "rdl_db")),
            Slot(MuscleGroup.QUADS, listOf("bulgarian_split", "leg_press")),
            Slot(MuscleGroup.HAMSTRINGS, listOf("leg_curl_seated", "leg_curl_lying")),
            Slot(MuscleGroup.QUADS, listOf("leg_extension"), core = false),
            Slot(MuscleGroup.CALVES, listOf("calf_standing", "calf_leg_press", "donkey_calf", "calf_seated")),
            Slot(MuscleGroup.ABS, listOf("cable_crunch", "hanging_leg_raise", "ab_machine")),
        )
        DayTemplate.DELTS_ARMS -> listOf(
            Slot(MuscleGroup.SHOULDERS, LATERAL),
            Slot(MuscleGroup.SHOULDERS, listOf("shoulder_press_machine", "ohp_db")),
            Slot(MuscleGroup.SHOULDERS, REAR),
            Slot(MuscleGroup.SHOULDERS, listOf("incline_lateral", "cable_upright_row", "seated_lateral_raise", "lateral_raise")),
            Slot(MuscleGroup.BICEPS, BI_STRETCH),
            Slot(MuscleGroup.TRICEPS, TRI_OVERHEAD),
            Slot(MuscleGroup.BICEPS, listOf("hammer_curl", "cable_curl", "ez_curl")),
            Slot(MuscleGroup.TRICEPS, TRI_PUSHDOWN),
        )
        DayTemplate.GLUTES_LEGS -> listOf(
            Slot(MuscleGroup.GLUTES, listOf("hip_thrust", "glute_bridge_bb", "glute_bridge")),
            Slot(MuscleGroup.HAMSTRINGS, listOf("rdl", "rdl_db", "stiff_bb")),
            Slot(MuscleGroup.QUADS, listOf("bulgarian_split", "walking_lunge", "lunge", "leg_press")),
            Slot(MuscleGroup.GLUTES, listOf("abductor", "glute_kickback")),
            Slot(MuscleGroup.HAMSTRINGS, listOf("leg_curl_seated", "leg_curl_lying")),
            Slot(MuscleGroup.GLUTES, listOf("cable_pull_through", "glute_kickback", "back_extension"), core = false),
            Slot(MuscleGroup.ABS, listOf("cable_crunch", "ab_machine"), core = false),
        )
        DayTemplate.UPPER -> listOf(
            Slot(MuscleGroup.BACK, VERTICAL),
            Slot(MuscleGroup.CHEST, INCLINE),
            Slot(MuscleGroup.BACK, ROW),
            Slot(MuscleGroup.SHOULDERS, LATERAL),
            Slot(MuscleGroup.CHEST, listOf("chest_press_machine", "cable_crossover", "bench_press_db"), core = false),
            Slot(MuscleGroup.SHOULDERS, REAR),
            Slot(MuscleGroup.BICEPS, BI_STRETCH, core = false),
            Slot(MuscleGroup.TRICEPS, TRI_OVERHEAD, core = false),
        )
    }

    /** Exercícios do mesmo padrão de movimento (ex.: todas as puxadas verticais), usados nas trocas. */
    fun family(id: String): List<String> =
        DayTemplate.entries.flatMap { slots(it) }.filter { id in it.candidates }.flatMap { it.candidates }.distinct()


    /** Planos para hoje, do mais indicado para o menos indicado. */
    fun plans(
        workouts: List<Workout>,
        all: List<Exercise>,
        settings: Settings,
        now: Long = System.currentTimeMillis(),
        body: List<BodyEntry> = emptyList(),
        /** Análise do coach já pronta (a semana planejada reaproveita a dos dados reais). */
        adaptation: Adaptation? = null,
        /** Check-in de hoje: sono, energia e dor ajustam o volume. */
        checkIn: CheckIn? = null,
    ): List<DailyPlan> {
        val byId = all.associateBy { it.id }
        val resolve: (String) -> Exercise? = { byId[it] }
        val adapt = adaptation ?: Adaptive.analyze(workouts, byId, body, now, settings)
        val recovery = Recovery.compute(workouts, resolve, now, settings.recoveryFactor())
        val cycle = Periodization.current(workouts, settings, now)
        val since = now - 7L * 24 * 3600 * 1000
        val weekSets = muscleSets(workouts.filter { it.startedAt >= since }, resolve)
        val lastTemplate = workouts.maxByOrNull { it.startedAt }?.routineId?.removePrefix("auto:")
        val trainedToday = workouts.any { it.startedAt.toLocalDate() == now.toLocalDate() }
        val used = workouts.sortedByDescending { it.startedAt }.flatMap { w -> w.exercises.map { it.exerciseId } }.distinct()

        val templates = DayTemplate.entries.filter { t ->
            // Com poucos dias na semana, o treino de superior completo rende mais.
            (t != DayTemplate.UPPER || settings.weeklyGoal <= 3 || workouts.none { it.startedAt >= since }) &&
                when (settings.focus) {
                    TrainingFocus.V_SHAPE -> t != DayTemplate.GLUTES_LEGS
                    TrainingFocus.GLUTES -> t != DayTemplate.DELTS_ARMS
                    TrainingFocus.BALANCED -> t != DayTemplate.DELTS_ARMS && t != DayTemplate.GLUTES_LEGS
                }
        }
        return templates.map { t ->
            val main = slots(t).filter { it.core }.map { it.muscle }.distinct()
            var score = 0.0
            var wsum = 0.0
            main.forEach { m ->
                val r = recovery[m]?.percent?.toDouble() ?: 1.0
                val target = Hypertrophy.weeklyTargets[m] ?: (6..10)
                val mid = (target.first + target.last) / 2.0
                val need = ((mid - (weekSets[m] ?: 0.0)) / mid).coerceIn(0.15, 1.0)
                val readiness = if (r < 0.5) r * 0.3 else r
                val w = settings.muscleWeight(m) * (if (settings.focus == TrainingFocus.V_SHAPE) adapt.priorityBoost[m] ?: 1.0 else 1.0)
                score += w * readiness * (0.45 + 0.55 * need)
                wsum += settings.muscleWeight(m)
            }
            score /= wsum
            if (t.name == lastTemplate) score *= 0.55
            if (t == DayTemplate.DELTS_ARMS) score *= 0.9
            build(t, recovery, weekSets, byId, used, workouts, settings, score, adapt, body, checkIn, cycle)
        }.sortedByDescending { it.score }.let { list ->
            val best = list.firstOrNull() ?: return@let list
            val avgReady = best.template.focus.map { recovery[it]?.percent ?: 1f }.average()
            val veryLow = checkIn?.readiness == Readiness.VERY_LOW
            val rest = trainedToday || avgReady < 0.6 || veryLow
            val reason = when {
                trainedToday -> "Você já treinou hoje. Descansar também faz crescer."
                veryLow -> "Pelo seu check-in, hoje o corpo pede descanso. Se treinar, o volume já vem reduzido."
                checkIn?.readiness == Readiness.LOW -> "Dia leve pelo check-in: uma série a menos por exercício. " + reasonFor(best.template, recovery, weekSets)
                checkIn?.readiness == Readiness.HIGH -> "Dia forte pelo check-in: bom dia para recordes. " + reasonFor(best.template, recovery, weekSets)
                avgReady < 0.6 -> "Seus músculos ainda estão se recuperando. Um dia de descanso agora rende mais amanhã."
                else -> reasonFor(best.template, recovery, weekSets)
            }
            listOf(best.copy(restRecommended = rest, reason = reason)) + list.drop(1).map { it.copy(reason = reasonFor(it.template, recovery, weekSets)) }
        }
    }

    private fun reasonFor(t: DayTemplate, rec: Map<MuscleGroup, MuscleRecovery>, week: Map<MuscleGroup, Double>): String {
        val ready = t.focus.filter { (rec[it]?.percent ?: 1f) >= 0.95f }
        val behind = t.focus.filter { m -> (week[m] ?: 0.0) < (Hypertrophy.weeklyTargets[m]?.first ?: 0) }
        val parts = mutableListOf<String>()
        if (ready.isNotEmpty()) parts += ready.joinToString(", ") { it.label.lowercase() }.replaceFirstChar { it.uppercase() } + if (ready.size == 1) " recuperado" else " recuperados"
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
        slots(t).forEach { slot ->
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
            val base = Hypertrophy.prescription(ex) ?: return@forEach
            val p = if (cycle != null && !adapt.deload) base.copy(rir = Periodization.shiftRir(base.rir, cycle.rirOffset)) else base
            val target = Hypertrophy.weeklyTargets[slot.muscle]
            var sets = p.sets
            var reduced = false
            if (r < 0.8f) { sets = (sets - 1).coerceAtLeast(2); reduced = true }
            if (target != null && (week[slot.muscle] ?: 0.0) > target.last) { sets = (sets - 1).coerceAtLeast(2); reduced = true }
            val before = sets
            sets = Adaptive.adjustSets(sets, slot.muscle, adapt, slot.muscle !in seenMuscles)
            val light = checkIn?.readiness.let { it == Readiness.LOW || it == Readiness.VERY_LOW }
            if (light && !adapt.deload) sets = (sets - 1).coerceAtLeast(2)
            if (!adapt.deload) when (settings.experience) {
                Experience.BEGINNER -> sets = (sets - 1).coerceAtLeast(2)
                Experience.ADVANCED -> if (slot.muscle in settings.focus.priority && slot.muscle !in seenMuscles) sets++
                Experience.INTERMEDIATE -> {}
            }
            val ramp = cycle != null && cycle.extraSets > 0 && !adapt.deload && !light &&
                slot.muscle in settings.focus.priority && slot.muscle !in seenMuscles && sets < 5
            if (ramp) sets += cycle!!.extraSets
            seenMuscles += slot.muscle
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
            out += PlannedExercise(ex, sets, if (adapt.deload) warmups.coerceAtMost(1) else warmups, p, Hypertrophy.nextLoad(ex, workouts, settings), reduced, tag, note)
            coreFlags += slot.core
        }
        fun secs(pe: PlannedExercise) = pe.sets * (45 + pe.prescription.restSec) + pe.warmups * 90
        val limit = settings.sessionMinutes * 60 - 5 * 60
        while (out.sumOf { secs(it) } > limit && out.size > 3) {
            val i = coreFlags.lastIndexOf(false).takeIf { it >= 0 } ?: out.lastIndex
            out.removeAt(i); coreFlags.removeAt(i)
        }
        while (out.sumOf { secs(it) } > limit) {
            val i = out.indices.lastOrNull { out[it].sets > 2 } ?: break
            out[i] = out[i].copy(sets = out[i].sets - 1)
        }
        val working = out.sumOf { it.sets }
        val seconds = out.sumOf { pe -> pe.sets * (45 + pe.prescription.restSec) + pe.warmups * 90 } + 5 * 60
        return DailyPlan(t, out, (seconds / 60.0).roundToInt(), working, score, false, t.subtitle, adapt, checkIn?.readiness, cycle)
    }

    /** Monta o treino a partir do plano, com carga e repetições já preenchidas. */
    fun toWorkout(plan: DailyPlan): Workout {
        val exercises = plan.exercises.map { pe ->
            val p = pe.prescription
            val w = pe.suggestion?.weightKg
            val warm = (1..pe.warmups).map { i ->
                val f = if (pe.warmups == 2) listOf(0.5, 0.7)[i - 1] else 0.6
                WorkoutSet(type = SetType.WARMUP, weight = w?.let { roundHalf(it * f) }, reps = if (i == 1) 10 else 6)
            }
            val work = List(pe.sets) { WorkoutSet(weight = w, reps = pe.suggestion?.targetReps) }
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

    private fun roundHalf(kg: Double) = (kg / 2.5).roundToInt() * 2.5

    /** Rotinas fixas equivalentes aos treinos do dia, para quem prefere seguir uma divisão. */
    fun starterRoutines(): List<Routine> = listOf(DayTemplate.V_PULL, DayTemplate.V_PUSH, DayTemplate.LEGS, DayTemplate.DELTS_ARMS)
        .mapIndexed { i, t ->
            Routine(
                name = "V · ${t.title}", folder = "Shape em V", colorIndex = i,
                notes = t.subtitle,
                exercises = slots(t).mapNotNull { slot ->
                    val ex = ExerciseLibrary.get(slot.candidates.first()) ?: return@mapNotNull null
                    val p = Hypertrophy.prescription(ex) ?: return@mapNotNull null
                    RoutineExercise(ex.id, List(p.sets) { PlannedSet() }, restSeconds = p.restSec, repRange = "${p.repsLow}-${p.repsHigh}")
                },
            )
        }

    fun minutesLabel(min: Int) = if (min >= 60) "${min / 60}h${(min % 60).toString().padStart(2, '0')}" else "$min min"
}
