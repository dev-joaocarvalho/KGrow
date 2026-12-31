package com.kgrow.app.data

import kotlinx.serialization.Serializable
import kotlin.math.pow
import kotlin.math.roundToInt

/** Quantas repetições ainda dava para fazer no fim da série, na resposta da pessoa. */
@Serializable
enum class Effort(val big: String, val small: String, val label: String, val reserve: Double?) {
    FAILED("0", "falhei", "Até a falha", 0.0),
    NEAR("1–2", "quase", "Sobraram 1 a 2", 1.5),
    SOME("3–4", "sobrou", "Sobraram 3 a 4", 3.5),
    EASY("5+", "leve", "Sobraram 5 ou mais", 6.0),
    UNKNOWN("?", "não sei", "Não sei", null);

    /** O mesmo esforço na escala RPE, que o histórico e o coach já usam. */
    val rpe: Double? get() = reserve?.let { 10 - it }
}

/** Faixa de repetições que a pessoa prefere. Todas fazem crescer igual quando a série chega perto da falha. */
@Serializable
enum class RepStyle(val label: String, val detail: String) {
    VARIED("Variado", "6 a 12 nos pesados e 10 a 20 nos isolados. É o que menos cansa e o mais fácil de progredir."),
    HEAVY("6 a 8", "Mais peso: o músculo cresce igual e a força sobe um pouco mais, mas exige mais das articulações. Ombro isolado, panturrilha e abdômen ficam em 8 a 12."),
    MEDIUM("8 a 12", "A mesma faixa em todos os exercícios. Cresce igual e é simples de seguir."),
    LIGHT("12 a 15", "Menos peso e mais ardência. Cresce igual, desde que você chegue perto da falha, e poupa as articulações."),
}

/** Quantas séries por exercício a pessoa prefere, em relação ao que o plano indica. */
@Serializable
enum class SetStyle(val label: String, val shift: Int) { FEW("Menos", -1), IDEAL("Ideal", 0), MANY("Mais", 1) }

/** Repetições que ainda sobravam no fim da série; nulo quando a pessoa não marcou ou não sabe. */
val WorkoutSet.reserve: Double?
    get() = effort?.reserve ?: rpe?.let { (10 - it).coerceAtLeast(0.0) } ?: if (type == SetType.FAILURE) 0.0 else null

/** "8-12", "8–12" ou "10" viram a faixa de repetições; texto que não é faixa vira nulo. */
fun repRangeOf(text: String): IntRange? {
    val n = Regex("\\d+").findAll(text).mapNotNull { it.value.toIntOrNull() }.filter { it in 1..100 }.toList()
    return when (n.size) {
        1 -> n[0]..n[0]
        2 -> minOf(n[0], n[1])..maxOf(n[0], n[1])
        else -> null
    }
}

/** O que fazer na próxima série. [change]: 1 subiu o peso, -1 baixou, 0 manteve. */
data class NextSet(val weightKg: Double?, val reps: Int, val change: Int)

/**
 * Peso no automático: estima com quanto começar um exercício novo e acerta a carga da próxima série
 * pelo que a pessoa acabou de fazer e por quanto ainda sobrava.
 */
object Autoload {

    /** Repetições que a próxima série deve deixar de reserva: perto da falha, sem chegar nela. */
    private const val KEEP = 1.0

    /** Sem resposta, vale supor uma série séria, com 1 a 2 repetições de sobra. */
    private const val ASSUMED = 1.5

    // ---------- Primeira vez no exercício ----------

    /** Carga máxima (1RM) em kg de quem pesa 70 kg (homem) ou 60 kg (mulher), do primeiro mês, de meses e de alguns anos de treino. */
    private class Standard(val man: List<Int>, val woman: List<Int>)

    private fun std(m1: Int, m2: Int, m3: Int, w1: Int, w2: Int, w3: Int) = Standard(listOf(m1, m2, m3), listOf(w1, w2, w3))

    // Médias de milhões de registros reais (strengthlevel.com, março de 2026). Halteres: peso de cada um.
    private val bench = std(47, 64, 85, 19, 31, 47)
    private val incline = std(41, 56, 75, 14, 25, 39)
    private val dbBench = std(16, 24, 35, 7, 12, 19)
    private val chestPress = std(33, 53, 80, 11, 21, 36)
    private val pecDeck = std(36, 55, 79, 13, 23, 37)
    private val cableFly = std(6, 16, 31, 3, 9, 18)
    private val squat = std(62, 86, 116, 32, 49, 72)
    private val hack = std(52, 88, 135, 24, 50, 87)
    private val legPress = std(90, 139, 202, 49, 87, 140)
    private val legExtension = std(42, 65, 95, 22, 38, 59)
    private val seatedCurl = std(34, 52, 76, 19, 31, 47)
    private val lyingCurl = std(25, 40, 59, 15, 24, 36)
    private val splitSquat = std(11, 19, 29, 7, 12, 20)
    private val deadlift = std(75, 103, 137, 40, 60, 86)
    private val romanian = std(54, 79, 110, 31, 47, 67)
    private val hipThrust = std(44, 80, 129, 35, 63, 100)
    private val calf = std(40, 76, 126, 21, 47, 84)
    private val pulldown = std(42, 57, 77, 23, 33, 46)
    private val row = std(40, 56, 77, 18, 29, 43)
    private val cableRow = std(40, 57, 78, 21, 32, 45)
    private val dbRow = std(16, 25, 38, 9, 14, 21)
    private val press = std(27, 39, 54, 12, 20, 31)
    private val dbPress = std(12, 19, 27, 6, 10, 15)
    private val lateral = std(4, 9, 15, 3, 6, 9)
    private val reverseFly = std(24, 39, 59, 10, 18, 29)
    private val curl = std(18, 28, 41, 8, 14, 23)
    private val dbCurl = std(7, 12, 20, 4, 7, 12)
    private val pushdown = std(18, 31, 50, 9, 17, 28)
    private val lyingExt = std(16, 25, 38, 7, 12, 20)
    private val crunch = std(22, 39, 62, 15, 29, 47)

    /** Cada exercício aponta para o padrão do movimento mais parecido e a fração dele que costuma render. */
    private val table: Map<String, Pair<Standard, Double>> = mapOf(
        // Peito
        "bench_press" to (bench to 1.0), "wide_bench" to (bench to 0.95), "smith_bench" to (bench to 1.0), "decline_bench" to (bench to 1.0),
        "incline_bench" to (incline to 1.0), "smith_incline" to (incline to 1.0),
        "bench_press_db" to (dbBench to 1.0), "incline_bench_db" to (dbBench to 0.9), "decline_bench_db" to (dbBench to 1.0), "neutral_db_press" to (dbBench to 0.95),
        "chest_press_machine" to (chestPress to 1.0), "incline_press_machine" to (chestPress to 0.9),
        "chest_fly_db" to (dbBench to 0.5), "incline_fly_db" to (dbBench to 0.45), "pec_deck" to (pecDeck to 1.0),
        "cable_crossover" to (cableFly to 1.0), "cable_fly_flat" to (cableFly to 0.9), "incline_cable_fly" to (cableFly to 0.8), "low_cable_crossover" to (cableFly to 0.75),
        "db_pullover" to (dbRow to 0.8), "svend_press" to (lateral to 1.0),
        // Costas
        "lat_pulldown" to (pulldown to 1.0), "lat_pulldown_close" to (pulldown to 1.0), "underhand_pulldown" to (pulldown to 1.0),
        "one_arm_pulldown" to (pulldown to 0.5), "pullover_cable" to (pulldown to 0.5), "high_row_machine" to (pulldown to 0.95),
        "barbell_row" to (row to 1.0), "reverse_grip_row" to (row to 1.0), "smith_row" to (row to 1.0), "landmine_row" to (row to 0.55),
        "tbar_row" to (row to 0.9), "tbar_lying" to (row to 0.8), "machine_row" to (cableRow to 1.0), "seated_row" to (cableRow to 1.0), "one_arm_cable_row" to (cableRow to 0.5),
        "db_row" to (dbRow to 1.0), "db_row_two" to (dbRow to 0.85), "chest_supported_row" to (dbRow to 0.75), "renegade_row" to (dbRow to 0.5),
        "deadlift" to (deadlift to 1.0), "deficit_deadlift" to (deadlift to 0.9), "rack_pull" to (deadlift to 1.05), "trap_bar_deadlift" to (deadlift to 1.0), "sumo_deadlift" to (deadlift to 0.95),
        // Ombros
        "ohp" to (press to 1.0), "ohp_seated" to (press to 1.0), "smith_ohp" to (press to 1.0), "push_press" to (press to 1.15), "shoulder_press_machine" to (chestPress to 0.75),
        "ohp_db" to (dbPress to 1.0), "ohp_db_standing" to (dbPress to 0.9), "arnold_press" to (dbPress to 0.8), "one_arm_db_press" to (dbPress to 0.9),
        "lateral_raise" to (lateral to 1.0), "seated_lateral_raise" to (lateral to 0.9), "lateral_raise_cable" to (lateral to 0.75), "incline_lateral" to (lateral to 0.7),
        "lying_lateral" to (lateral to 0.65), "lateral_to_front" to (lateral to 0.7), "scaption" to (lateral to 0.8), "front_raise" to (lateral to 1.0),
        "cable_front_raise" to (lateral to 1.0), "plate_front_raise" to (lateral to 1.4), "rear_delt_fly" to (lateral to 0.9), "seated_rear_delt" to (lateral to 0.9),
        "cable_rear_delt_fly" to (lateral to 0.7), "cuban_press" to (lateral to 0.6), "external_rotation_cable" to (lateral to 0.7),
        "reverse_pec_deck" to (reverseFly to 1.0), "face_pull" to (cableRow to 0.45), "rope_rear_delt_row" to (cableRow to 0.45),
        "upright_row" to (press to 0.85), "cable_upright_row" to (press to 0.8), "db_upright_row" to (dbPress to 0.75),
        // Trapézio
        "shrug" to (dbRow to 1.0), "shrug_bb" to (deadlift to 0.6), "behind_back_shrug" to (deadlift to 0.5), "cable_shrug" to (cableRow to 0.9), "machine_shrug" to (deadlift to 0.6),
        // Bíceps e antebraço
        "barbell_curl" to (curl to 1.0), "ez_curl" to (curl to 1.0), "wide_bb_curl" to (curl to 0.95), "close_ez_curl" to (curl to 0.95), "drag_curl" to (curl to 0.85),
        "preacher_curl" to (curl to 0.85), "spider_curl" to (curl to 0.75), "machine_curl" to (curl to 0.95), "cable_curl" to (curl to 0.95), "cable_preacher" to (curl to 0.8),
        "cable_hammer" to (curl to 0.9), "high_cable_curl" to (curl to 0.4), "one_arm_cable_curl" to (curl to 0.45), "reverse_curl" to (curl to 0.65),
        "db_curl" to (dbCurl to 1.0), "seated_db_curl" to (dbCurl to 0.95), "hammer_curl" to (dbCurl to 1.05), "cross_body_hammer" to (dbCurl to 1.05), "incline_hammer" to (dbCurl to 0.9),
        "incline_curl" to (dbCurl to 0.8), "concentration_curl" to (dbCurl to 0.9), "db_preacher" to (dbCurl to 0.8), "zottman_curl" to (dbCurl to 0.75), "db_reverse_curl" to (dbCurl to 0.6),
        "wrist_curl" to (curl to 0.7), "reverse_wrist_curl" to (curl to 0.4), "cable_wrist_curl" to (curl to 0.6), "db_wrist_curl" to (dbCurl to 0.8),
        // Tríceps
        "triceps_pushdown" to (pushdown to 1.0), "vbar_pushdown" to (pushdown to 1.0), "triceps_rope" to (pushdown to 0.85), "reverse_pushdown" to (pushdown to 0.7),
        "one_arm_pushdown" to (pushdown to 0.4), "overhead_ext_cable" to (pushdown to 0.8), "cable_lying_ext" to (pushdown to 0.8), "machine_triceps" to (pushdown to 1.0),
        "skull_crusher" to (lyingExt to 1.0), "overhead_ext" to (lyingExt to 0.7), "lying_db_ext" to (lyingExt to 0.38), "one_arm_overhead_db" to (lyingExt to 0.3),
        "tate_press" to (lyingExt to 0.35), "kickback" to (lyingExt to 0.25), "close_grip_bench" to (bench to 0.88), "smith_close_grip" to (bench to 0.88), "floor_press" to (bench to 0.9),
        "jm_press" to (bench to 0.5), "db_floor_press" to (dbBench to 0.9), "close_db_press" to (dbBench to 0.8), "dip_machine" to (chestPress to 0.9),
        // Pernas
        "squat" to (squat to 1.0), "smith_squat" to (squat to 1.0), "wide_squat" to (squat to 1.0), "box_squat" to (squat to 0.95), "front_squat" to (squat to 0.8),
        "zercher_squat" to (squat to 0.65), "bb_hack_squat" to (squat to 0.65), "overhead_squat" to (squat to 0.4), "bb_lunge" to (squat to 0.45), "walking_lunge" to (squat to 0.45),
        "smith_split_squat" to (squat to 0.5), "hack_squat" to (hack to 1.0), "narrow_hack" to (hack to 0.9), "leg_press" to (legPress to 1.0), "narrow_leg_press" to (legPress to 0.85),
        "leg_extension" to (legExtension to 1.0), "single_leg_extension" to (legExtension to 0.48),
        "bulgarian_split" to (splitSquat to 1.0), "lunge" to (splitSquat to 1.0), "db_rear_lunge" to (splitSquat to 1.0), "db_step_up" to (splitSquat to 0.8), "db_squat" to (splitSquat to 1.2),
        "goblet_squat" to (splitSquat to 1.3), "sumo_squat_db" to (splitSquat to 1.4),
        "rdl" to (romanian to 1.0), "stiff_bb" to (romanian to 0.9), "smith_stiff" to (romanian to 0.95), "rdl_db" to (romanian to 0.38), "single_leg_rdl" to (romanian to 0.22), "good_morning" to (romanian to 0.5),
        "leg_curl_seated" to (seatedCurl to 1.0), "leg_curl_lying" to (lyingCurl to 1.0), "standing_leg_curl" to (lyingCurl to 0.5),
        "hip_thrust" to (hipThrust to 1.0), "glute_bridge_bb" to (hipThrust to 1.05), "cable_pull_through" to (hipThrust to 0.35), "reverse_hyper" to (hipThrust to 0.25), "glute_kickback" to (hipThrust to 0.15),
        "abductor" to (legExtension to 0.85), "adductor" to (legExtension to 0.85), "cable_hip_adduction" to (legExtension to 0.2),
        "calf_standing" to (calf to 1.0), "calf_leg_press" to (calf to 1.0), "calf_seated" to (calf to 0.6), "smith_calf" to (calf to 0.8), "donkey_calf" to (calf to 0.8),
        "standing_db_calf" to (calf to 0.2), "single_calf_db" to (calf to 0.2),
        // Abdômen
        "cable_crunch" to (crunch to 1.0), "ab_machine" to (crunch to 0.8), "woodchop" to (crunch to 0.35), "pallof_press" to (crunch to 0.3), "db_side_bend" to (dbRow to 0.7),
        "kb_windmill" to (dbPress to 0.5), "wrist_roller" to (curl to 0.2),
        // Corpo todo
        "clean" to (squat to 0.55), "hang_clean" to (squat to 0.5), "clean_and_jerk" to (squat to 0.45), "snatch" to (squat to 0.35), "clean_and_press" to (press to 0.9), "kb_swing" to (dbRow to 0.9),
        "kb_thruster" to (dbPress to 0.8), "kb_snatch" to (dbPress to 0.8), "kb_clean" to (dbPress to 0.9), "turkish_get_up" to (dbPress to 0.6),
    )

    private val oneDumbbell = setOf("goblet_squat", "overhead_ext", "db_pullover", "db_side_bend", "sumo_squat_db", "db_row", "one_arm_overhead_db", "concentration_curl", "db_preacher", "one_arm_db_press")

    /** O peso é o de cada halter, e a pessoa segura dois. */
    fun perHand(ex: Exercise) = ex.equipment == Equipment.DUMBBELL && ex.id !in oneDumbbell

    /** Exercício criado pela pessoa: o mais leve do app para o mesmo músculo e equipamento, com folga. */
    private fun standardOf(ex: Exercise): Pair<Standard, Double>? = table[ex.id]
        ?: ExerciseLibrary.all.filter { it.muscle == ex.muscle && it.equipment == ex.equipment }.mapNotNull { table[it.id] }
            .minByOrNull { (std, part) -> std.man[1] * part }?.let { (std, part) -> std to part * 0.9 }

    /** Carga máxima esperada para o corpo, a idade e a experiência da pessoa. */
    private fun expectedMax(ex: Exercise, s: Settings): Double? {
        val (standard, part) = standardOf(ex) ?: return null
        val woman = s.sex == Sex.FEMALE
        // "1 a 3 anos" usa a coluna de quem treina há meses: começar leve é seguro, e o app sobe na série seguinte
        val base = (if (woman) standard.woman else standard.man)[s.experience.ordinal].toDouble()
        val ref = if (woman) 60.0 else 70.0
        // A força cresce menos do que o peso do corpo
        val size = ((s.profileWeightKg ?: ref).coerceIn(40.0, 130.0) / ref).pow(0.67)
        val age = when (val a = s.age) {
            null -> 1.0
            in 0..17 -> 0.85
            in 18..49 -> 1.0
            in 50..59 -> 0.9
            else -> 0.8
        }
        // Sem saber o sexo, fica no meio do caminho
        val unknown = if (s.sex == null) 0.8 else 1.0
        return base * part * size * age * unknown
    }

    /**
     * Peso para a primeira vez no exercício. Se a pessoa já registrou outros, a força real dela corrige a estimativa:
     * os do mesmo músculo contam inteiros, os demais pela metade.
     */
    fun starting(ex: Exercise, workouts: List<Workout>, s: Settings, reps: Int): Double? {
        if (!ex.type.usesWeight || ex.type == ExerciseType.WEIGHTED_BODYWEIGHT) return null
        val expected = expectedMax(ex, s) ?: return null
        val since = System.currentTimeMillis() - 120L * 86_400_000
        val real = workouts.filter { it.startedAt >= since }.flatMap { it.exercises }
            .filter { it.exerciseId != ex.id }.groupBy { it.exerciseId }
            .mapNotNull { (id, list) ->
                val other = ExerciseLibrary.get(id) ?: return@mapNotNull null
                val max = expectedMax(other, s) ?: return@mapNotNull null
                val best = list.flatMap { it.sets }.filter { it.done && it.type != SetType.WARMUP && (it.weight ?: 0.0) > 0 && (it.reps ?: 0) > 0 }
                    .maxOfOrNull { ability(it.weight ?: 0.0, (it.reps ?: 0) + (it.reserve ?: 0.0)) } ?: return@mapNotNull null
                (other.muscle == ex.muscle) to best / max
            }
        val same = real.filter { it.first }.map { it.second }
        val personal = when {
            same.isNotEmpty() -> same.average()
            real.isNotEmpty() -> (1 + real.map { it.second }.average()) / 2
            else -> 1.0
        }.coerceIn(0.5, 2.2)
        val kg = expected * personal / (1 + (reps + 2) / 30.0)
        return round(ex, kg, s)
    }

    /** 1RM estimado contando as repetições que sobraram. */
    private fun ability(kg: Double, reps: Double) = kg * (1 + reps.coerceAtMost(30.0) / 30)

    /** Peso que existe na academia mais perto do pedido. */
    fun round(ex: Exercise, kg: Double, s: Settings): Double {
        val lb = s.unit == WeightUnit.LB
        val step = when {
            lb -> (if (kg < 10) 2.5 else 5.0) / LB_PER_KG
            ex.equipment == Equipment.DUMBBELL -> if (kg < 10) 1.0 else 2.0
            ex.equipment == Equipment.KETTLEBELL -> 4.0
            ex.equipment == Equipment.MACHINE -> if (kg < 20) 2.5 else 5.0
            else -> if (kg < 10) 1.0.coerceAtMost(s.weightStep.takeIf { it > 0 } ?: 1.0) else s.weightStep.takeIf { it > 0 } ?: 2.5
        }
        // Abaixo da barra olímpica existem as barras prontas, a partir de uns 8 kg
        val min = if (ex.equipment == Equipment.BARBELL || ex.equipment == Equipment.EZ_BAR) 8.0 else step
        val steps = (kg / step).roundToInt()
        return maxOf(steps * step, min)
    }

    // ---------- Durante o treino ----------

    /**
     * A próxima série, pelo que acabou de acontecer: conta quantas repetições a pessoa aguentaria agora, já um pouco
     * cansada, e só mexe no peso quando isso cai fora da faixa. Nulo quando não há o que mudar.
     */
    fun next(ex: Exercise, done: WorkoutSet, range: IntRange, s: Settings, deload: Boolean = false): NextSet? {
        val reps = done.reps?.takeIf { it > 0 } ?: return null
        val weight = done.weight?.takeIf { it > 0 && ex.type.usesWeight }
        val known = done.reserve
        if (deload) {
            // Semana leve: nunca sobe, e baixa se nem assim ficou longe da falha
            if (weight == null || known == null || known >= 2) return null
            val lower = shift(ex, weight, weight * 0.9, s, down = true)
            return if (lower < weight) NextSet(lower, reps, -1) else null
        }
        val left = known ?: ASSUMED
        val tired = if (left < 1) 1.0 else if (left < 3) 0.5 else 0.0
        val limit = reps + left - tired
        val expected = limit - KEEP
        if (weight == null) return NextSet(null, expected.roundToInt().coerceIn(1, 30), 0)
        val keep = NextSet(weight, expected.roundToInt().coerceIn(range), 0)
        val aim = when {
            expected > range.last + 0.49 -> (range.first + range.last) / 2.0
            expected < range.first - 0.49 -> (range.first + 1.0).coerceAtMost(range.last.toDouble())
            else -> return keep
        }
        val up = expected > range.last
        val max = ability(weight, limit)
        // Mesmo quando sobrou muito, sobe no máximo 30% de uma vez: a série seguinte corrige o resto
        val target = (max / (1 + (aim + KEEP) / 30)).coerceIn(weight * 0.7, weight * 1.3)
        val kg = shift(ex, weight, target, s, down = !up)
        val then = (max / kg - 1) * 30 - KEEP
        return when {
            kg == weight -> keep
            // O próximo peso da academia já é pesado demais: melhor somar repetições com este
            up && then < range.first - 0.5 -> keep
            else -> NextSet(kg, then.roundToInt().coerceIn(range), if (up) 1 else -1)
        }
    }

    /** Anda de [from] até perto de [to] em passos que existem na academia, sempre pelo menos um. */
    private fun shift(ex: Exercise, from: Double, to: Double, s: Settings, down: Boolean): Double {
        val step = Hypertrophy.loadStep(ex, s, from)
        if (step <= 0) return from
        val steps = ((to - from) / step).roundToInt()
        val moved = from + step * if (down) steps.coerceAtMost(-1) else steps.coerceAtLeast(1)
        return if (moved < step - 0.001) from else moved
    }

    /** Põe a sugestão nas séries que faltam, aquecimento incluído. */
    fun fill(ex: Exercise, sets: List<WorkoutSet>, sug: LoadSuggestion, s: Settings): List<WorkoutSet> {
        val warmups = sets.count { it.type == SetType.WARMUP }
        var w = 0
        return sets.map { set ->
            when {
                set.type == SetType.WARMUP -> {
                    val i = w++
                    if (set.done || sug.weightKg == null) set
                    else set.copy(weight = warmup(ex, sug.weightKg, i, warmups, s), reps = set.reps ?: if (i == 0) 10 else 6)
                }
                set.done || set.type == SetType.DROP -> set
                else -> set.copy(weight = sug.weightKg ?: set.weight, reps = sug.targetReps ?: set.reps, auto = sug.weightKg != null)
            }
        }
    }

    /** Carga do aquecimento [index]: metade e depois 70% do peso de trabalho; se for um só, 60%. */
    fun warmup(ex: Exercise, kg: Double, index: Int, count: Int, s: Settings): Double {
        val part = if (count >= 2) listOf(0.5, 0.7).getOrElse(index) { 0.8 } else 0.6
        return round(ex, kg * part, s).coerceAtMost(kg)
    }

    /**
     * Refaz o que falta do treino depois de uma série: as próximas do mesmo exercício e, na primeira vez em outros
     * do mesmo músculo, a estimativa deles, que agora conta com a força mostrada hoje.
     * O peso que a pessoa digitou à mão, diferente do que ela usou, fica como está.
     */
    fun retune(w: Workout, exId: String, history: List<Workout>, resolve: (String) -> Exercise?, s: Settings): Workout {
        if (!s.hypertrophyCoach) return w
        val cur = w.exercises.firstOrNull { it.id == exId } ?: return w
        val info = resolve(cur.exerciseId) ?: return w
        val done = cur.sets.lastOrNull { it.done && it.type != SetType.WARMUP && it.type != SetType.DROP } ?: return w
        val next = rangeOf(cur, info, s)?.let { next(info, done, it, s, w.isDeload) }
        val seen by lazy { history + w }
        return w.copy(exercises = w.exercises.map { ex ->
            when {
                ex.id == exId -> if (next == null) ex else ex.copy(sets = ex.sets.map { set ->
                    if (!waits(set, done)) set
                    else set.copy(weight = next.weightKg ?: set.weight, reps = next.reps, auto = true)
                })
                ex.sets.any { it.done } || ex.sets.none { it.auto } || w.isDeload -> ex
                else -> {
                    val other = resolve(ex.exerciseId)
                    if (other == null || other.muscle != info.muscle || previousSets(other.id, history).isNotEmpty()) ex
                    else Hypertrophy.nextLoad(other, seen, s, rangeOf(ex, other, s))?.let { sug ->
                        if (ex.sets.any { it.type == SetType.NORMAL && !it.auto }) null else ex.copy(sets = fill(other, ex.sets, sug, s))
                    } ?: ex
                }
            }
        })
    }

    /** Série de trabalho que ainda falta e cujo peso o app pode mudar. */
    private fun waits(set: WorkoutSet, done: WorkoutSet) =
        !set.done && set.type != SetType.WARMUP && set.type != SetType.DROP && (set.auto || set.weight == null || set.weight == done.weight)

    /** Faixa de repetições do exercício no treino: a da ficha ou, sem ela, a do coach. */
    fun rangeOf(ex: WorkoutExercise, info: Exercise, s: Settings): IntRange? =
        repRangeOf(ex.repRange) ?: Hypertrophy.prescription(info, s)?.takeIf { info.type.usesReps }?.let { it.repsLow..it.repsHigh }

    /** Frase curta do que mudou para a próxima série; nulo quando não há próxima. */
    fun explain(ex: WorkoutExercise, done: WorkoutSet, s: Settings): String? {
        val next = ex.sets.firstOrNull { !it.done && it.type != SetType.WARMUP && it.type != SetType.DROP } ?: return null
        val a = done.weight ?: 0.0
        val b = next.weight ?: 0.0
        val reps = next.reps?.let { " × $it" } ?: ""
        return when {
            b <= 0 -> next.reps?.let { "próxima: $it repetições" }
            b > a + 0.01 -> "próxima sobe para ${s.fmtWeight(b)}$reps"
            b < a - 0.01 -> "próxima baixa para ${s.fmtWeight(b)}$reps"
            else -> "próxima com o mesmo peso$reps"
        }
    }
}
