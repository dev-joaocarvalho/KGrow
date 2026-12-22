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

    private val stretch = "Carga com o músculo alongado, um dos maiores estímulos de crescimento."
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
        "incline_curl" to r(5, "Bíceps no alongamento máximo. $stretch"),
        "preacher_curl" to r(5, "Carga com o bíceps alongado e sem roubo."),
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
        "hip_thrust" to r(4, "Contração máxima do glúteo com muita carga."),
        "glute_kickback" to r(4, "Isola o glúteo."),
        "abductor" to r(3, "Glúteo médio."),
        // Panturrilha
        "calf_standing" to r(5, "Gastrocnêmio com pausa no alongamento. $stretch"),
        "calf_leg_press" to r(5, "Carga alta e alongamento profundo."),
        "donkey_calf" to r(5, "Quadril flexionado aumenta o alongamento."),
        "calf_seated" to r(4, "Sóleo, que forma a parte de baixo da panturrilha."),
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

    /** Séries duras por semana para naturais buscando V, por músculo. */
    val weeklyTargets: Map<MuscleGroup, IntRange> = linkedMapOf(
        MuscleGroup.BACK to 14..20,
        MuscleGroup.SHOULDERS to 14..22,
        MuscleGroup.CHEST to 10..16,
        MuscleGroup.BICEPS to 8..14,
        MuscleGroup.TRICEPS to 8..14,
        MuscleGroup.QUADS to 10..16,
        MuscleGroup.HAMSTRINGS to 8..12,
        MuscleGroup.GLUTES to 6..12,
        MuscleGroup.CALVES to 8..12,
        MuscleGroup.TRAPS to 4..8,
        MuscleGroup.ABS to 4..8,
    )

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
        "smith_squat", "bulgarian_split", "hip_thrust", "pull_up", "chin_up", "neutral_pull_up", "dips_chest",
    )

    fun prescription(ex: Exercise): Prescription? {
        if (ex.muscle in setOf(MuscleGroup.MOBILITY, MuscleGroup.CARDIO)) return null
        if (ex.type == ExerciseType.DURATION || ex.type == ExerciseType.DISTANCE_DURATION) return Prescription(3, 30, 60, "perto do limite", 60)
        val compound = ExerciseMeta.get(ex.id)?.compound ?: (ex.secondary.isNotEmpty())
        val priority = rating(ex)?.vShape == true
        val sets = if (priority) 4 else 3
        return when {
            ex.id in heavyCompound -> Prescription(sets.coerceAtMost(4), 6, 10, "1–3", 180)
            ex.muscle == MuscleGroup.SHOULDERS && !compound -> Prescription(4, 12, 20, "0–2", 75)
            ex.muscle == MuscleGroup.CALVES -> Prescription(4, 10, 15, "0–2", 75)
            ex.muscle == MuscleGroup.ABS -> Prescription(3, 10, 15, "0–2", 60)
            ex.muscle == MuscleGroup.FOREARMS || ex.muscle == MuscleGroup.TRAPS -> Prescription(3, 10, 15, "0–2", 75)
            ex.muscle in setOf(MuscleGroup.BICEPS, MuscleGroup.TRICEPS) -> Prescription(3, 8, 12, "0–2", 90)
            compound -> Prescription(sets, 8, 12, "1–2", 120)
            else -> Prescription(sets, 10, 15, "0–2", 90)
        }
    }

    private fun roundTo(kg: Double, step: Double): Double = if (step <= 0) kg else floor(kg / step + 0.0001) * step

    /** Séries de trabalho da última sessão normal; as de deload são leves de propósito e só valem se não houver outra. */
    private fun lastWorkingSets(ex: Exercise, workouts: List<Workout>): List<WorkoutSet> =
        previousSets(ex.id, workouts.filterNot { it.isDeload }).ifEmpty { previousSets(ex.id, workouts) }
            .filter { it.type != SetType.WARMUP && (it.reps ?: 0) > 0 }

    /** Menor aumento de carga que faz sentido para o exercício, sempre em kg (em libras, de 5 em 5 ou de 2,5 em 2,5 lb). */
    private fun loadStep(ex: Exercise, s: Settings): Double {
        val small = ex.muscle == MuscleGroup.SHOULDERS && ExerciseMeta.get(ex.id)?.compound == false
        return when {
            s.unit == WeightUnit.LB -> (if (small) 2.5 else 5.0) / LB_PER_KG
            ex.equipment == Equipment.DUMBBELL -> s.weightStep.coerceAtMost(2.0)
            small -> s.weightStep.coerceAtMost(1.0)
            else -> s.weightStep
        }
    }

    /** Semana de deload: a mesma carga da última vez, parando 3 a 4 repetições antes da falha. */
    fun deloadLoad(ex: Exercise, workouts: List<Workout>, s: Settings): LoadSuggestion? {
        val normal = nextLoad(ex, workouts, s) ?: return null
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
     * depois sobe a carga e volta para a base da faixa.
     */
    fun nextLoad(ex: Exercise, workouts: List<Workout>, s: Settings): LoadSuggestion? {
        val p = prescription(ex) ?: return null
        if (!ex.type.usesReps) return null
        val last = lastWorkingSets(ex, workouts)
        val step = loadStep(ex, s)
        if (last.isEmpty()) {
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
        val top = working.maxOf { it.weight ?: 0.0 }
        val atTop = working.filter { (it.weight ?: 0.0) >= top - 0.01 }
        val reps = atTop.map { it.reps ?: 0 }
        val lastText = "Última vez: ${s.fmtWeight(top)} × ${reps.joinToString(", ")}"
        // Carga que rende a base da faixa com ~2 repetições de reserva.
        val e1rm = atTop.maxOf { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, OneRmFormula.EPLEY) }
        val fromE1rm = roundTo(e1rm / (1 + (p.repsLow + 2) / 30.0), step).coerceAtLeast(step)
        return when {
            reps.all { it >= p.repsHigh } -> {
                val next = if (reps.min() >= p.repsHigh + 4) maxOf(fromE1rm, top + step) else top + step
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
        "Volume" to "10 a 20 séries duras por músculo na semana. Dorsal e ombros (deltoide lateral e posterior) ficam no topo da faixa para alargar o V.",
        "Intensidade" to "Termine cada série com 0 a 3 repetições de reserva (RIR). Em isoladores pode ir até a falha; nos compostos pesados, pare 1 a 2 antes.",
        "Repetições" to "Entre 6 e 20 repetições funcionam igualmente bem. Compostos pesados de 6 a 10, máquinas de 8 a 12, isoladores de 10 a 20.",
        "Progressão" to "Progressão dupla: mantenha o peso até fazer o topo da faixa em todas as séries, depois aumente a carga.",
        "Descanso" to "2 a 3 min nos compostos pesados e 1 a 1,5 min nos isoladores. Descansar pouco demais reduz o volume e o ganho.",
        "Frequência" to "Treine cada músculo 2 vezes por semana para distribuir o volume com qualidade.",
        "Amplitude" to "Priorize exercícios e amplitudes que alongam o músculo sob carga (rosca inclinada, tríceps acima da cabeça, stiff, flexora sentada).",
        "Cintura fina" to "Evite carga pesada para oblíquos. Abdômen com crunch na polia e vácuo abdominal mantêm a cintura firme sem alargar.",
        "Recuperação" to "Proteína de 1,6 a 2,2 g/kg por dia, 7 a 9 horas de sono e leve superávit calórico (200–300 kcal) para ganhar massa com pouca gordura.",
        "Ciclos e deload" to "Blocos de 4 a 6 semanas (mais curtos para quem é avançado) com esforço e volume subindo aos poucos, seguidos de uma semana com metade das séries. O app monta e acompanha o ciclo sozinho.",
        "Expectativa natural" to "Iniciantes ganham cerca de 1 a 1,5% do peso em músculo por mês; intermediários metade disso; avançados um quarto. Constância por anos vale mais que qualquer técnica.",
        "Suplementos" to "Creatina (3 a 5 g por dia) é o único com efeito claro sobre massa muscular. Whey só ajuda a bater a proteína; o resto é dispensável para quem come bem.",
    )

    fun weeklyStatus(done: Double, target: IntRange): String = when {
        done < target.first -> "abaixo"
        done > target.last -> "acima"
        else -> "ideal"
    }

    fun roundSets(v: Double) = (v * 2).roundToInt() / 2.0
}
