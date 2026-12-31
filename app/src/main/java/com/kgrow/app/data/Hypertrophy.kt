package com.kgrow.app.data

import kotlin.math.floor
import kotlin.math.roundToInt

/** Nota de 1 a 5 para hipertrofia, com o motivo, e se ajuda o shape em V. */
data class HyperRating(val score: Int, val why: String, val vShape: Boolean = false, val avoidForV: Boolean = false)

/** Prescrição para hipertrofia de quem treina natural. */
data class Prescription(
    val sets: Int,
    val repsLow: Int,
    val repsHigh: Int,
    val rir: String,
    val restSec: Int,
) {
    val repsLabel get() = "$repsLow–$repsHigh"
}

/** Um estudo por trás de uma regra do app, com o achado em uma frase. */
data class Study(val topic: String, val source: String, val finding: String, val doi: String) {
    val url get() = "https://doi.org/$doi"
}

/** Sugestão para a próxima vez que o exercício for feito. */
data class LoadSuggestion(
    val weightKg: Double?,
    val reps: String,
    val headline: String,
    val reason: String,
    val firstTime: Boolean = false,
    val targetReps: Int? = null,
)

/**
 * Regras de treino para hipertrofia natural, baseadas na literatura atual:
 * 10 a 20 séries duras por músculo na semana, séries entre 5 e 30 repetições levadas
 * perto da falha (0 a 3 repetições de reserva), descanso suficiente para manter o
 * desempenho e preferência por exercícios estáveis que alongam o músculo sob carga.
 */
object Hypertrophy {

    private fun r(score: Int, why: String, v: Boolean = false, avoid: Boolean = false) = HyperRating(score, why, v, avoid)

    private val stretch = "Carrega o músculo alongado, o que ajuda no crescimento."
    private val stable = "Estável, permite chegar perto da falha com segurança."

    private val ratings: Map<String, HyperRating> = mapOf(
        // Peito
        "incline_bench_db" to r(5, "Peitoral superior com grande amplitude. $stretch", v = true),
        "bench_press_db" to r(5, "Amplitude maior que a barra e alongamento profundo do peito."),
        "chest_press_machine" to r(5, "$stable Ótimo para levar o peito à falha."),
        "incline_press_machine" to r(5, "Peitoral superior com estabilidade total. $stable", v = true),
        "smith_incline" to r(5, "Peitoral superior com carga alta e segura.", v = true),
        "bench_press" to r(4, "Permite muita carga, mas o ombro e o tríceps limitam antes do peito."),
        "incline_bench" to r(4, "Peitoral superior, essencial para o peito cheio do shape em V.", v = true),
        "smith_bench" to r(4, stable),
        "chest_fly_db" to r(4, "Isola o peito no alongamento. $stretch"),
        "incline_fly_db" to r(4, "Peitoral superior alongado.", v = true),
        "cable_crossover" to r(4, "Tensão constante e contração forte."),
        "low_cable_crossover" to r(4, "Peitoral superior com tensão constante.", v = true),
        "incline_cable_fly" to r(4, "Peitoral superior alongado com tensão constante.", v = true),
        "cable_fly_flat" to r(4, "Tensão no alongamento e na contração."),
        "pec_deck" to r(4, stable),
        "dips_chest" to r(4, "Alongamento forte do peito inferior; cuidado com os ombros."),
        "neutral_db_press" to r(4, "Amigável para os ombros, ótimo volume de peito e tríceps."),
        "decline_bench" to r(3, "Foca a parte inferior, que já é bem trabalhada nos outros supinos."),
        "push_up" to r(3, "Bom estímulo, mas difícil de progredir carga."),
        // Costas
        "lat_pulldown" to r(5, "Dorsal largo é a base do shape em V. Fácil de progredir.", v = true),
        "pull_up" to r(5, "Rei da largura das costas.", v = true),
        "neutral_pull_up" to r(5, "Grande amplitude para o dorsal com conforto para os ombros.", v = true),
        "one_arm_pulldown" to r(5, "Alongamento máximo do dorsal, um lado por vez. $stretch", v = true),
        "pullover_cable" to r(5, "Isola o dorsal sem o bíceps limitar.", v = true),
        "chest_supported_row" to r(5, "Remada sem roubo e sem cansar a lombar. $stable", v = true),
        "tbar_lying" to r(5, stable, v = true),
        "machine_row" to r(5, stable, v = true),
        "high_row_machine" to r(5, "Puxada e remada juntas, ótima para largura.", v = true),
        "db_row" to r(5, "Grande amplitude e alongamento do dorsal.", v = true),
        "chin_up" to r(4, "Dorsal e bíceps; ótimo para largura.", v = true),
        "lat_pulldown_close" to r(4, "Dorsal inferior e grande amplitude.", v = true),
        "underhand_pulldown" to r(4, "Dorsal inferior e bíceps.", v = true),
        "seated_row" to r(4, "Espessura das costas com tensão constante.", v = true),
        "one_arm_cable_row" to r(4, "Bom alongamento, um lado por vez.", v = true),
        "barbell_row" to r(4, "Espessura, mas cansa a lombar."),
        "tbar_row" to r(4, "Muita carga para espessura das costas."),
        "db_row_two" to r(4, "Boa remada, mas exige a lombar."),
        "deadlift" to r(3, "Ótimo para força, mas gera muito cansaço para o estímulo de hipertrofia."),
        "rack_pull" to r(3, "Trapézio e costas altas, muito cansativo."),
        "inverted_row" to r(3, "Bom para iniciantes, difícil de progredir."),
        // Ombros
        "lateral_raise_cable" to r(5, "Deltoide lateral com tensão no alongamento. O exercício nº 1 para ombros largos.", v = true),
        "lateral_raise" to r(5, "Deltoide lateral: é o que deixa os ombros largos e a cintura parecer fina.", v = true),
        "incline_lateral" to r(5, "Deltoide lateral alongado desde o início do movimento.", v = true),
        "seated_lateral_raise" to r(4, "Deltoide lateral sem roubo.", v = true),
        "lying_lateral" to r(4, "Tensão no começo do movimento.", v = true),
        "cable_upright_row" to r(4, "Deltoide lateral e trapézio com carga alta.", v = true),
        "reverse_pec_deck" to r(5, "Deltoide posterior: dá volume 3D e largura vista de trás.", v = true),
        "cable_rear_delt_fly" to r(5, "Deltoide posterior com tensão constante.", v = true),
        "rear_delt_fly" to r(4, "Deltoide posterior.", v = true),
        "seated_rear_delt" to r(4, "Deltoide posterior sem roubo.", v = true),
        "face_pull" to r(4, "Deltoide posterior e saúde do ombro.", v = true),
        "ohp_db" to r(4, "Desenvolvimento com amplitude; trabalha mais o deltoide anterior."),
        "shoulder_press_machine" to r(4, stable),
        "smith_ohp" to r(4, stable),
        "ohp" to r(3, "Ótimo para força; o deltoide anterior já é muito trabalhado nos supinos."),
        "arnold_press" to r(3, "Variação interessante, mas difícil de progredir."),
        "upright_row" to r(3, "Funciona para o lateral, mas pode irritar o ombro com barra."),
        "front_raise" to r(2, "O deltoide anterior já recebe muito estímulo dos supinos."),
        "cable_front_raise" to r(2, "O deltoide anterior já recebe muito estímulo dos supinos."),
        "plate_front_raise" to r(2, "O deltoide anterior já recebe muito estímulo dos supinos."),
        "push_press" to r(2, "Treina potência, não hipertrofia."),
        // Trapézio
        "shrug" to r(3, "Trapézio superior. Excesso pode estreitar visualmente os ombros."),
        "shrug_bb" to r(3, "Trapézio superior. Excesso pode estreitar visualmente os ombros."),
        "machine_shrug" to r(3, "Trapézio superior com estabilidade."),
        // Bíceps
        "incline_curl" to r(5, "A que mais cresce o bíceps em si. Junto com a Scott cobre o braço todo."),
        "preacher_curl" to r(5, "Sem roubo; cresce mais o braquial, que empurra o bíceps para cima."),
        "cable_preacher" to r(5, "Scott com tensão constante."),
        "barbell_curl" to r(4, "Permite muita carga."),
        "ez_curl" to r(4, "Muita carga com conforto para os punhos."),
        "db_curl" to r(4, "Bom volume e supinação completa."),
        "cable_curl" to r(4, "Tensão constante."),
        "hammer_curl" to r(4, "Braquial e antebraço: deixa o braço mais grosso."),
        "spider_curl" to r(4, "Contração máxima."),
        "db_preacher" to r(4, "Alongamento e foco unilateral."),
        "machine_curl" to r(4, stable),
        "high_cable_curl" to r(4, "Boa contração com braço elevado."),
        "concentration_curl" to r(3, "Bom pico de contração, pouca carga."),
        // Tríceps
        "overhead_ext_cable" to r(5, "Cabeça longa do tríceps alongada: maior parte do braço. $stretch"),
        "overhead_ext" to r(5, "Cabeça longa alongada. $stretch"),
        "skull_crusher" to r(5, "Muita carga com a cabeça longa alongada."),
        "cable_lying_ext" to r(5, "Tríceps testa com tensão constante."),
        "one_arm_overhead_db" to r(4, "Cabeça longa alongada, um lado por vez."),
        "triceps_pushdown" to r(4, "Fácil de progredir e de levar à falha."),
        "triceps_rope" to r(4, "Boa contração no final."),
        "vbar_pushdown" to r(4, "Permite mais carga que a corda."),
        "close_grip_bench" to r(4, "Muita carga para o tríceps."),
        "dip_machine" to r(4, stable),
        "jm_press" to r(4, "Muita carga e alongamento."),
        "lying_db_ext" to r(4, "Alongamento confortável."),
        "machine_triceps" to r(4, stable),
        "dips_triceps" to r(3, "Bom, mas pode forçar o ombro."),
        "kickback" to r(3, "Pouca tensão no alongamento."),
        // Quadríceps
        "hack_squat" to r(5, "Quadríceps com profundidade e estabilidade. $stable"),
        "squat" to r(5, "Amplitude total sob muita carga."),
        "bulgarian_split" to r(5, "Quadríceps e glúteos alongados. Excelente estímulo por perna."),
        "smith_squat" to r(4, stable),
        "leg_press" to r(4, "Muita carga com segurança; desça bastante."),
        "leg_extension" to r(4, "Isola o quadríceps, especialmente o reto femoral."),
        "front_squat" to r(4, "Quadríceps em destaque, tronco ereto."),
        "narrow_hack" to r(4, "Ênfase no vasto lateral."),
        "sissy_squat" to r(4, "Alongamento do reto femoral."),
        "lunge" to r(4, "Unilateral, ótimo para quadríceps e glúteos."),
        "walking_lunge" to r(4, "Unilateral com grande amplitude."),
        "goblet_squat" to r(3, "Ótimo para aprender, mas limitado pela carga que você segura."),
        // Posterior
        "rdl" to r(5, "Posterior e glúteos alongados sob carga. $stretch"),
        "leg_curl_seated" to r(5, "Sentado alonga mais o posterior do que deitado: mais hipertrofia."),
        "stiff_bb" to r(5, "Alongamento máximo do posterior."),
        "leg_curl_lying" to r(4, "Isola o posterior."),
        "rdl_db" to r(4, "Posterior alongado com halteres."),
        "nordic_curl" to r(4, "Fase excêntrica muito intensa."),
        "glute_ham_raise" to r(4, "Posterior nas duas articulações."),
        "good_morning" to r(3, "Bom, mas exige muito da lombar."),
        // Glúteos
        "hip_thrust" to r(5, "Muita carga direto no glúteo: cresce tanto quanto no agachamento, sem cansar as pernas."),
        "glute_kickback" to r(4, "Isola o glúteo."),
        "abductor" to r(3, "Glúteo médio."),
        // Panturrilha
        "calf_standing" to r(5, "Gastrocnêmio com pausa no alongamento. $stretch"),
        "calf_leg_press" to r(5, "Carga alta e alongamento profundo."),
        "donkey_calf" to r(5, "Quadril flexionado aumenta o alongamento."),
        "calf_seated" to r(3, "Só trabalha o sóleo. Em pé a panturrilha cresce bem mais."),
        "smith_calf" to r(4, stable),
        // Abdômen
        "cable_crunch" to r(5, "Abdômen com carga progressiva, sem engrossar a cintura."),
        "ab_machine" to r(4, "Carga progressiva para o reto abdominal."),
        "hanging_leg_raise" to r(4, "Reto abdominal inferior."),
        "ab_wheel" to r(4, "Muito estímulo com o abdômen alongado."),
        "decline_crunch" to r(4, "Permite adicionar carga."),
        "stomach_vacuum" to r(3, "Não gera hipertrofia, mas treina o transverso e ajuda a manter a cintura firme.", v = true),
        "plank" to r(2, "Ótimo para estabilidade, pouco estímulo de hipertrofia."),
        "russian_twist" to r(2, "Oblíquos com carga engrossam a cintura.", avoid = true),
        "db_side_bend" to r(1, "Hipertrofia dos oblíquos alarga a cintura e atrapalha o V.", avoid = true),
        "woodchop" to r(2, "Oblíquos; use sem carga alta se busca cintura fina.", avoid = true),
    )

    /** Músculos prioritários para o shape em V, com mais volume semanal. */
    val vPriority = setOf(MuscleGroup.BACK, MuscleGroup.SHOULDERS)

    /*
     * Séries duras por semana, contando meia para o músculo secundário (a conta que melhor explica os estudos).
     * O piso fica em volta de 10, de onde o ganho passa a ser claro; o teto é onde cada série extra já rende pouco.
     */
    private val vTargets: Map<MuscleGroup, IntRange> = linkedMapOf(
        MuscleGroup.BACK to 14..20,
        // São três cabeças: lateral e posterior com trabalho direto, a anterior já nos supinos
        MuscleGroup.SHOULDERS to 14..24,
        MuscleGroup.CHEST to 10..16,
        MuscleGroup.BICEPS to 10..16,
        MuscleGroup.TRICEPS to 10..16,
        MuscleGroup.QUADS to 10..16,
        MuscleGroup.HAMSTRINGS to 10..14,
        MuscleGroup.GLUTES to 6..12,
        MuscleGroup.CALVES to 8..12,
        MuscleGroup.TRAPS to 3..8,
        MuscleGroup.ABS to 3..8,
    )

    private val balancedTargets: Map<MuscleGroup, IntRange> = linkedMapOf(
        MuscleGroup.BACK to 12..18,
        MuscleGroup.CHEST to 10..18,
        MuscleGroup.SHOULDERS to 12..22,
        MuscleGroup.QUADS to 10..18,
        MuscleGroup.HAMSTRINGS to 10..15,
        MuscleGroup.GLUTES to 7..14,
        MuscleGroup.BICEPS to 10..16,
        MuscleGroup.TRICEPS to 10..16,
        MuscleGroup.CALVES to 8..12,
        MuscleGroup.TRAPS to 3..8,
        MuscleGroup.ABS to 3..8,
    )

    private val gluteTargets: Map<MuscleGroup, IntRange> = linkedMapOf(
        MuscleGroup.GLUTES to 14..22,
        MuscleGroup.HAMSTRINGS to 11..18,
        MuscleGroup.QUADS to 10..16,
        MuscleGroup.BACK to 10..16,
        MuscleGroup.SHOULDERS to 9..20,
        MuscleGroup.CHEST to 7..16,
        MuscleGroup.BICEPS to 6..14,
        MuscleGroup.TRICEPS to 6..16,
        MuscleGroup.CALVES to 6..12,
        MuscleGroup.TRAPS to 3..8,
        MuscleGroup.ABS to 3..8,
    )

    /** Meta de séries por semana de cada músculo para o foco da pessoa. Quem começa cresce com menos volume. */
    fun weeklyTargets(s: Settings): Map<MuscleGroup, IntRange> {
        val t = when (s.focus) {
            TrainingFocus.V_SHAPE -> vTargets
            TrainingFocus.GLUTES -> gluteTargets
            TrainingFocus.BALANCED -> balancedTargets
        }
        if (s.experience != Experience.BEGINNER) return t
        val small = setOf(MuscleGroup.CALVES, MuscleGroup.ABS, MuscleGroup.TRAPS)
        return t.mapValues { (m, r) -> (r.first * if (m in small) 0.5 else 0.7).roundToInt()..(r.last * 0.8).roundToInt() }
    }

    fun rating(ex: Exercise): HyperRating? {
        ratings[ex.id]?.let { return it }
        if (ex.muscle in setOf(MuscleGroup.MOBILITY, MuscleGroup.CARDIO, MuscleGroup.FULL_BODY, MuscleGroup.OTHER)) return null
        val info = ExerciseMeta.get(ex.id)
        var score = 3
        val notes = mutableListOf<String>()
        if (ex.equipment in setOf(Equipment.MACHINE, Equipment.CABLE, Equipment.SMITH)) { score++; notes += "estável e fácil de progredir" }
        if (ex.type == ExerciseType.REPS_ONLY || ex.type == ExerciseType.DURATION) { score--; notes += "difícil de aumentar a carga" }
        if (ex.equipment == Equipment.BAND || ex.equipment == Equipment.KETTLEBELL) { score--; notes += "carga limitada" }
        if (info?.level == 3) { score--; notes += "técnico, mais força e potência do que hipertrofia" }
        val v = ex.muscle in vPriority && ex.id !in setOf("ohp", "front_raise")
        val why = if (notes.isEmpty()) "Bom exercício para ${ex.muscle.label.lowercase()}." else notes.joinToString(", ").replaceFirstChar { it.uppercase() } + "."
        return HyperRating(score.coerceIn(1, 5), why, v)
    }

    private val heavyCompound = setOf(
        "squat", "front_squat", "deadlift", "bench_press", "incline_bench", "barbell_row", "ohp", "rdl", "stiff_bb",
        "hack_squat", "leg_press", "tbar_row", "close_grip_bench", "sumo_deadlift", "trap_bar_deadlift", "rack_pull",
        "smith_squat", "hip_thrust", "pull_up", "chin_up", "neutral_pull_up", "dips_chest",
    )

    fun prescription(ex: Exercise): Prescription? {
        if (ex.muscle in setOf(MuscleGroup.MOBILITY, MuscleGroup.CARDIO)) return null
        if (ex.type == ExerciseType.DURATION || ex.type == ExerciseType.DISTANCE_DURATION) return Prescription(3, 30, 60, "perto do limite", 60)
        val compound = ExerciseMeta.get(ex.id)?.compound ?: (ex.secondary.isNotEmpty())
        val priority = rating(ex)?.vShape == true
        val sets = if (priority) 4 else 3
        return when {
            ex.id in heavyCompound -> Prescription(sets.coerceAtMost(4), 6, 10, "1–3", 150)
            ex.muscle == MuscleGroup.SHOULDERS && !compound -> Prescription(4, 12, 20, "0–2", 90)
            ex.muscle == MuscleGroup.CALVES -> Prescription(4, 10, 15, "0–2", 90)
            ex.muscle == MuscleGroup.ABS -> Prescription(3, 10, 15, "0–2", 75)
            ex.muscle == MuscleGroup.FOREARMS || ex.muscle == MuscleGroup.TRAPS -> Prescription(3, 10, 15, "0–2", 90)
            ex.muscle in setOf(MuscleGroup.BICEPS, MuscleGroup.TRICEPS) -> Prescription(3, 8, 12, "0–2", 90)
            compound -> Prescription(sets, 8, 12, "1–2", 120)
            else -> Prescription(sets, 10, 15, "0–2", 90)
        }
    }

    /** A prescrição com a preferência da pessoa de repetições por série e de séries por exercício. */
    fun prescription(ex: Exercise, s: Settings): Prescription? {
        val p = prescription(ex) ?: return null
        val sets = (p.sets + s.setStyle.shift).coerceIn(2, 5)
        if (!ex.type.usesReps || s.repStyle == RepStyle.VARIED) return p.copy(sets = sets)
        val isolated = !(ExerciseMeta.get(ex.id)?.compound ?: ex.secondary.isNotEmpty())
        val delicate = ex.muscle == MuscleGroup.SHOULDERS && isolated
        val small = ex.muscle in setOf(MuscleGroup.CALVES, MuscleGroup.ABS, MuscleGroup.FOREARMS, MuscleGroup.TRAPS)
        val (low, high) = when (s.repStyle) {
            RepStyle.HEAVY -> if (delicate || small) 8 to 12 else 6 to 8
            RepStyle.MEDIUM -> 8 to 12
            RepStyle.LIGHT -> if (delicate) 15 to 20 else 12 to 15
            RepStyle.VARIED -> p.repsLow to p.repsHigh
        }
        // Com mais peso o descanso é o que mantém as repetições na série seguinte
        val rest = if (high <= 8) maxOf(p.restSec, if (isolated) 120 else 150) else p.restSec
        return p.copy(sets = sets, repsLow = low, repsHigh = high, restSec = rest)
    }

    /** Faixa que o próprio app pôs na ficha acompanha a preferência; a que a pessoa escreveu fica como está. */
    fun repRangeFor(ex: Exercise, saved: String, s: Settings): String {
        val own = prescription(ex) ?: return saved
        return if (saved.isBlank() || saved == "${own.repsLow}-${own.repsHigh}") prescription(ex, s)?.let { "${it.repsLow}-${it.repsHigh}" } ?: saved else saved
    }

    private fun roundTo(kg: Double, step: Double): Double = if (step <= 0) kg else floor(kg / step + 0.0001) * step

    /** Séries de trabalho da última sessão normal; as de deload são leves de propósito e só valem se não houver outra. */
    private fun lastWorkingSets(ex: Exercise, workouts: List<Workout>): List<WorkoutSet> =
        previousSets(ex.id, workouts.filterNot { it.isDeload }).ifEmpty { previousSets(ex.id, workouts) }
            .filter { it.type != SetType.WARMUP && (it.reps ?: 0) > 0 }

    /** Menor aumento de carga que faz sentido para o exercício, sempre em kg (em libras, de 5 em 5 ou de 2,5 em 2,5 lb). */
    fun loadStep(ex: Exercise, s: Settings, current: Double = 0.0): Double {
        val small = ex.muscle == MuscleGroup.SHOULDERS && ExerciseMeta.get(ex.id)?.compound == false
        return when {
            s.unit == WeightUnit.LB -> (if (small) 2.5 else 5.0) / LB_PER_KG
            // Halteres leves sobem de 1 em 1: de 5 para 7 kg seria um salto de 40%
            ex.equipment == Equipment.DUMBBELL -> s.weightStep.coerceAtMost(if (current > 0 && current < 10) 1.0 else 2.0)
            small -> s.weightStep.coerceAtMost(1.0)
            else -> s.weightStep
        }
    }

    /** Semana de deload: a mesma carga da última vez, parando 3 a 4 repetições antes da falha. */
    fun deloadLoad(ex: Exercise, workouts: List<Workout>, s: Settings, range: IntRange? = null): LoadSuggestion? {
        val normal = nextLoad(ex, workouts, s, range) ?: return null
        val last = lastWorkingSets(ex, workouts)
        if (last.isEmpty()) return normal
        val top = last.maxOf { it.weight ?: 0.0 }.takeIf { it > 0 && ex.type.usesWeight }
        val reps = (last.filter { top == null || (it.weight ?: 0.0) >= top - 0.01 }.minOf { it.reps ?: 0 } - 3).coerceAtLeast(3)
        return LoadSuggestion(
            top, normal.reps,
            if (top != null) "Deload: ${s.fmtWeight(top)} × $reps" else "Deload: $reps repetições",
            "Semana leve: mesma carga, menos repetições e longe da falha. O corpo se recupera e a força volta maior.",
            targetReps = reps,
        )
    }

    /**
     * Progressão dupla: mantém o peso até todas as séries atingirem o topo da faixa,
     * depois sobe a carga e volta para a base da faixa. [range] é a faixa da ficha, quando ela tem a sua.
     */
    fun nextLoad(ex: Exercise, workouts: List<Workout>, s: Settings, range: IntRange? = null): LoadSuggestion? {
        if (!ex.type.usesReps) return null
        val p = prescription(ex, s)?.let { if (range == null) it else it.copy(repsLow = range.first, repsHigh = range.last) } ?: return null
        val last = lastWorkingSets(ex, workouts)
        if (last.isEmpty()) {
            val reps = (p.repsLow + p.repsHigh) / 2
            val kg = if (s.hypertrophyCoach) Autoload.starting(ex, workouts, s, reps) else null
            if (kg != null) return LoadSuggestion(
                kg, p.repsLabel, "Comece com ${s.fmtWeight(kg)} × $reps",
                "Estimado pelo seu corpo e nível${if (Autoload.perHand(ex)) ", em cada mão" else ""}. No fim da série, marque como foi e o app acerta o peso.",
                firstTime = true, targetReps = reps,
            )
            return LoadSuggestion(
                null, p.repsLabel,
                "Primeira vez: ${p.sets} × ${p.repsLabel}",
                "Escolha um peso que você aguentaria umas ${p.repsHigh + 2} vezes e pare em ${p.repsHigh}. A partir do registro o app calcula a próxima carga.",
                firstTime = true,
            )
        }
        if (!ex.type.usesWeight || last.all { (it.weight ?: 0.0) <= 0.0 }) {
            val reps = last.map { it.reps ?: 0 }
            return if (reps.all { it >= p.repsHigh }) LoadSuggestion(
                null, p.repsLabel, "Hora de adicionar carga",
                "Você fez ${reps.joinToString(", ")} repetições. Use um cinto ou colete com carga, ou uma variação mais difícil.",
            ) else LoadSuggestion(
                null, "${(reps.maxOrNull() ?: 0) + 1}", "Tente ${(reps.minOrNull() ?: 0) + 1}+ repetições por série",
                "Última vez: ${reps.joinToString(", ")}. Some uma repetição por série até chegar em ${p.repsHigh}.",
            )
        }
        val working = last.filter { (it.weight ?: 0.0) > 0 }
        // A base é o maior peso que rendeu a faixa: se o primeiro foi alto demais e o app baixou, vale o que funcionou
        val byWeight = working.groupBy { it.weight ?: 0.0 }.toSortedMap(reverseOrder())
        val top = byWeight.entries.firstOrNull { (_, l) -> l.map { it.reps ?: 0 }.average() >= p.repsLow }?.key ?: byWeight.firstKey()
        val step = loadStep(ex, s, top)
        val atTop = working.filter { (it.weight ?: 0.0) >= top - 0.01 }
        val reps = atTop.map { it.reps ?: 0 }
        val lastText = "Última vez: ${s.fmtWeight(top)} × ${reps.joinToString(", ")}"
        // Carga que rende a base da faixa com ~2 repetições de reserva.
        val e1rm = atTop.maxOf { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, OneRmFormula.EPLEY) }
        val fromE1rm = roundTo(e1rm / (1 + (p.repsLow + 2) / 30.0), step).coerceAtLeast(step)
        // A última série marcada como folgada diz que cabia mais peso, mesmo sem chegar ao topo da faixa
        val easy = atTop.last().takeIf { (it.reserve ?: 0.0) >= 3 && reps.min() >= p.repsLow }
            ?.let { Autoload.next(ex, it, p.repsLow..p.repsHigh, s) }?.takeIf { it.change > 0 }
        return when {
            easy != null -> LoadSuggestion(easy.weightKg, p.repsLabel, "Suba para ${s.fmtWeight(easy.weightKg ?: top)} × ${easy.reps}",
                "$lastText, e ainda sobravam repetições. Dá para subir a carga.", targetReps = easy.reps)
            reps.all { it >= p.repsHigh } -> {
                val next = if (reps.min() >= p.repsHigh + 3) maxOf(fromE1rm, top + step) else top + step
                LoadSuggestion(next, p.repsLabel, "Suba para ${s.fmtWeight(next)} × ${p.repsLow}+",
                    "$lastText. Todas as séries chegaram em ${p.repsHigh}: hora de aumentar a carga.", targetReps = p.repsLow)
            }
            reps.average() < p.repsLow - 1.5 && fromE1rm < top -> LoadSuggestion(fromE1rm, p.repsLabel, "Use ${s.fmtWeight(fromE1rm)} × ${p.repsLabel}",
                "$lastText. O peso ficou pesado demais para a faixa de hipertrofia; reduza um pouco para render mais repetições com qualidade.",
                targetReps = p.repsLow)
            else -> {
                val goal = ((reps.minOrNull() ?: p.repsLow) + 1).coerceIn(p.repsLow, p.repsHigh)
                LoadSuggestion(top, p.repsLabel, "Mantenha ${s.fmtWeight(top)} e busque $goal+ repetições",
                    "$lastText. Repita o peso e tente uma repetição a mais em cada série até chegar em ${p.repsHigh}.", targetReps = goal)
            }
        }
    }

    /** Ranking de um músculo, do maior para o menor potencial. */
    fun ranking(muscle: MuscleGroup, all: List<Exercise>): List<Pair<Exercise, HyperRating>> =
        all.filter { it.muscle == muscle }
            .mapNotNull { e -> rating(e)?.let { e to it } }
            .sortedWith(compareByDescending<Pair<Exercise, HyperRating>> { it.second.score }.thenByDescending { it.second.vShape }.thenBy { it.first.name })

    fun fmtRest(sec: Int) = if (sec % 60 == 0) "${sec / 60} min" else "${sec / 60}:${"%02d".format(sec % 60)}"

    val principles: List<Pair<String, String>> = listOf(
        "Volume" to "É o que mais muda o resultado: a partir de umas 10 séries por músculo na semana o ganho fica claro, e perto de 20 cada série extra já rende pouco. O músculo secundário conta meia série. Os músculos do seu foco ficam no topo da faixa.",
        "Repetições" to "De 5 a 30 repetições o músculo cresce igual, desde que a série chegue perto da falha. Fazer 6 não é melhor que 12, nem 12 melhor que 20. O app usa 6 a 12 nos pesados e 10 a 20 nos isolados porque cansa menos e é mais fácil de progredir. Peso leve demais, de fazer mais de 40 vezes, rende perto da metade.",
        "Esforço" to "Quanto mais perto da falha, mais o músculo cresce, mas parar com 1 ou 2 repetições de reserva dá praticamente o mesmo ganho com menos cansaço. Nos isolados pode ir até a falha; nos pesados, pare 1 a 2 antes.",
        "Progressão" to "Mantenha o peso até fazer o topo da faixa em todas as séries, depois aumente a carga. O app faz essa conta sozinho: na primeira vez estima o peso pelo seu corpo e nível, e no fim de cada série a sua resposta de quantas repetições ainda dava acerta o peso da próxima. Não sabe dizer? Marque \"não sei\" e ele usa só as repetições.",
        "Descanso" to "Menos de 1 minuto atrapalha um pouco o ganho; acima de 1,5 min a diferença some. O app usa 1,5 min nos isolados e 2 a 2,5 min nos pesados, onde o fôlego também limita.",
        "Frequência" to "Com o mesmo total de séries, treinar o músculo 1, 2 ou 3 vezes por semana dá quase o mesmo. A vantagem de dividir é não passar de umas 11 séries por músculo num treino só, de onde o extra quase não rende. Por isso o app divide em 2 ou mais dias.",
        "Exercícios" to "Máquina, barra ou halter fazem crescer igual. O que ajuda é carregar o músculo alongado: tríceps acima da cabeça, panturrilha em pé, flexora sentada e stiff. Use a amplitude completa; meia repetição não é melhor.",
        "Cintura fina" to "Evite carga pesada para oblíquos. Abdômen com crunch na polia e vácuo abdominal mantêm a cintura firme sem alargar.",
        "Recuperação" to "Proteína de 1,6 a 2,2 g/kg por dia, 7 a 9 horas de sono e leve superávit calórico (200–300 kcal) para ganhar massa com pouca gordura.",
        "Ciclos e deload" to "Blocos de 4 a 6 semanas com esforço e volume subindo aos poucos, seguidos de uma semana com metade das séries. A semana leve não faz crescer mais, mas também não faz perder nada: ela serve para baixar o cansaço e poupar as articulações. O app monta e acompanha o ciclo sozinho.",
        "Expectativa natural" to "Iniciantes ganham cerca de 1 a 1,5% do peso em músculo por mês; intermediários metade disso; avançados um quarto. Constância por anos vale mais que qualquer técnica.",
        "Suplementos" to "Creatina (3 a 5 g por dia) é o único com efeito claro sobre massa muscular. Whey só ajuda a bater a proteína; o resto é dispensável para quem come bem.",
    )

    /** Estudos que sustentam as regras do app, para quem quiser conferir na fonte. */
    val studies: List<Study> = listOf(
        Study("Repetições", "Lopez e col., 2021", "28 estudos, 747 pessoas: até 8, de 9 a 15 ou mais de 15 repetições até a falha deram o mesmo crescimento. Para força, a carga alta ganha.", "10.1249/mss.0000000000002585"),
        Study("Peso leve demais", "Lasevicius e col., 2018", "Com 20% da carga máxima o músculo cresceu cerca de metade do que cresceu com 40%, 60% ou 80%.", "10.1080/17461391.2018.1450898"),
        Study("Volume na semana", "Pelland e col., 2026", "67 estudos, 2.058 pessoas: mais séries, mais músculo, com retorno cada vez menor. Contar meia série para o músculo secundário explica melhor os resultados.", "10.1007/s40279-025-02344-w"),
        Study("Volume mínimo", "Colégio Americano de Medicina do Esporte, 2026", "137 revisões, mais de 30 mil pessoas: o ganho de músculo é maior com 10 séries ou mais por semana. Tipo de aparelho e periodização mudam pouco.", "10.1249/mss.0000000000003897"),
        Study("Séries por treino", "Remmert e col., 2026", "Depois de cerca de 11 séries por músculo no mesmo treino, o ganho extra fica pequeno demais para medir.", "10.1007/s40279-026-02590-6"),
        Study("Frequência", "Schoenfeld e col., 2019", "25 estudos: com o mesmo total de séries, o número de dias por músculo quase não muda o crescimento.", "10.1080/02640414.2018.1555906"),
        Study("Perto da falha", "Robinson e col., 2024", "O músculo cresce mais quando a série termina mais perto da falha. Para força, isso quase não importa.", "10.1007/s40279-024-02069-2"),
        Study("Falha ou 1 a 2 de reserva", "Refalo e col., 2024", "Em pessoas treinadas, ir até a falha ou parar 1 a 2 repetições antes deu o mesmo crescimento, com menos cansaço para quem parou antes.", "10.1080/02640414.2024.2321021"),
        Study("Descanso entre séries", "Singer e col., 2024", "Descansar mais de 60 segundos traz uma pequena vantagem; acima de 90 não apareceu diferença.", "10.3389/fspor.2024.1429789"),
        Study("Tríceps", "Maeo e col., 2023", "Acima da cabeça o tríceps cresceu 1,4 vez mais do que na polia com o braço ao lado do corpo.", "10.1080/17461391.2022.2100279"),
        Study("Panturrilha", "Kinoshita e col., 2023", "Em pé o gastrocnêmio cresceu de 9 a 12%; sentado, menos de 2%.", "10.3389/fphys.2023.1272106"),
        Study("Bíceps", "Kobayashi e col., 2026", "Rosca inclinada cresceu mais o bíceps e a Scott, o braquial. No total do braço, empate.", "10.1080/02640414.2026.2741751"),
        Study("Glúteos", "Plotkin e col., 2023", "Elevação pélvica e agachamento cresceram o glúteo por igual; o agachamento também cresce as coxas.", "10.3389/fphys.2023.1279170"),
        Study("Máquina ou peso livre", "Haugen e col., 2023", "13 estudos: nenhuma diferença no crescimento. Escolha o que você faz melhor.", "10.1186/s13102-023-00713-4"),
        Study("Semana leve", "Coleman e col., 2024", "Parar uma semana no meio de nove não mudou o ganho de músculo, mas custou um pouco de força. Por isso o app reduz as séries em vez de parar.", "10.7717/peerj.16777"),
    )

    fun weeklyStatus(done: Double, target: IntRange): String = when {
        done < target.first -> "abaixo"
        done > target.last -> "acima"
        else -> "ideal"
    }

    fun roundSets(v: Double) = (v * 2).roundToInt() / 2.0
}
