package com.kgrow.app.data

import com.kgrow.app.data.Equipment.*
import com.kgrow.app.data.ExerciseType.*
import com.kgrow.app.data.MuscleGroup.*

object ExerciseLibrary {

    private fun e(
        id: String,
        name: String,
        muscle: MuscleGroup,
        equipment: Equipment,
        vararg secondary: MuscleGroup,
        type: ExerciseType = WEIGHT_REPS,
    ) = Exercise(id, name, muscle, secondary.toList(), equipment, type)

    private val base: List<Exercise> = listOf(
        // Peito
        e("bench_press", "Supino reto", CHEST, BARBELL, TRICEPS, SHOULDERS),
        e("bench_press_db", "Supino reto com halteres", CHEST, DUMBBELL, TRICEPS, SHOULDERS),
        e("incline_bench", "Supino inclinado", CHEST, BARBELL, SHOULDERS, TRICEPS),
        e("incline_bench_db", "Supino inclinado com halteres", CHEST, DUMBBELL, SHOULDERS, TRICEPS),
        e("decline_bench", "Supino declinado", CHEST, BARBELL, TRICEPS),
        e("chest_press_machine", "Supino máquina", CHEST, MACHINE, TRICEPS),
        e("smith_incline", "Supino inclinado no Smith", CHEST, SMITH, SHOULDERS),
        e("chest_fly_db", "Crucifixo com halteres", CHEST, DUMBBELL),
        e("pec_deck", "Voador (peck deck)", CHEST, MACHINE),
        e("cable_crossover", "Crossover", CHEST, CABLE),
        e("push_up", "Flexão de braço", CHEST, BODYWEIGHT, TRICEPS, SHOULDERS, type = REPS_ONLY),
        e("dips_chest", "Paralelas (peito)", CHEST, BODYWEIGHT, TRICEPS, type = WEIGHTED_BODYWEIGHT),
        // Costas
        e("deadlift", "Levantamento terra", BACK, BARBELL, HAMSTRINGS, GLUTES, TRAPS),
        e("pull_up", "Barra fixa", BACK, BODYWEIGHT, BICEPS, type = WEIGHTED_BODYWEIGHT),
        e("chin_up", "Barra fixa supinada", BACK, BODYWEIGHT, BICEPS, type = WEIGHTED_BODYWEIGHT),
        e("lat_pulldown", "Puxada frontal", BACK, CABLE, BICEPS),
        e("lat_pulldown_close", "Puxada triângulo", BACK, CABLE, BICEPS),
        e("barbell_row", "Remada curvada", BACK, BARBELL, BICEPS, TRAPS),
        e("db_row", "Remada unilateral", BACK, DUMBBELL, BICEPS, TRAPS),
        e("seated_row", "Remada baixa", BACK, CABLE, BICEPS, TRAPS),
        e("tbar_row", "Remada cavalinho", BACK, MACHINE, BICEPS, TRAPS),
        e("machine_row", "Remada máquina", BACK, MACHINE, BICEPS, TRAPS),
        e("pullover_cable", "Pullover na polia", BACK, CABLE, CHEST),
        e("back_extension", "Hiperextensão lombar", BACK, BODYWEIGHT, GLUTES, HAMSTRINGS, type = REPS_ONLY),
        // Ombros
        e("ohp", "Desenvolvimento militar", SHOULDERS, BARBELL, TRICEPS),
        e("ohp_db", "Desenvolvimento com halteres", SHOULDERS, DUMBBELL, TRICEPS),
        e("shoulder_press_machine", "Desenvolvimento máquina", SHOULDERS, MACHINE, TRICEPS),
        e("arnold_press", "Desenvolvimento Arnold", SHOULDERS, DUMBBELL, TRICEPS),
        e("lateral_raise", "Elevação lateral", SHOULDERS, DUMBBELL),
        e("lateral_raise_cable", "Elevação lateral na polia", SHOULDERS, CABLE),
        e("front_raise", "Elevação frontal", SHOULDERS, DUMBBELL),
        e("rear_delt_fly", "Crucifixo inverso", SHOULDERS, DUMBBELL, TRAPS),
        e("reverse_pec_deck", "Voador invertido", SHOULDERS, MACHINE, TRAPS),
        e("face_pull", "Face pull", SHOULDERS, CABLE, TRAPS),
        e("upright_row", "Remada alta", SHOULDERS, BARBELL, TRAPS),
        e("shrug", "Encolhimento", TRAPS, DUMBBELL),
        e("shrug_bb", "Encolhimento com barra", TRAPS, BARBELL),
        // Bíceps
        e("barbell_curl", "Rosca direta", BICEPS, BARBELL, FOREARMS),
        e("ez_curl", "Rosca direta barra W", BICEPS, EZ_BAR, FOREARMS),
        e("db_curl", "Rosca alternada", BICEPS, DUMBBELL, FOREARMS),
        e("hammer_curl", "Rosca martelo", BICEPS, DUMBBELL, FOREARMS),
        e("preacher_curl", "Rosca Scott", BICEPS, EZ_BAR),
        e("incline_curl", "Rosca inclinada", BICEPS, DUMBBELL),
        e("cable_curl", "Rosca na polia", BICEPS, CABLE),
        e("concentration_curl", "Rosca concentrada", BICEPS, DUMBBELL),
        // Tríceps
        e("triceps_pushdown", "Tríceps pulley", TRICEPS, CABLE),
        e("triceps_rope", "Tríceps corda", TRICEPS, CABLE),
        e("skull_crusher", "Tríceps testa", TRICEPS, EZ_BAR),
        e("overhead_ext", "Tríceps francês", TRICEPS, DUMBBELL),
        e("overhead_ext_cable", "Tríceps francês na polia", TRICEPS, CABLE),
        e("close_grip_bench", "Supino fechado", TRICEPS, BARBELL, CHEST),
        e("dips_triceps", "Mergulho no banco", TRICEPS, BODYWEIGHT, type = REPS_ONLY),
        e("kickback", "Tríceps coice", TRICEPS, DUMBBELL),
        // Antebraço
        e("wrist_curl", "Rosca punho", FOREARMS, BARBELL),
        e("reverse_curl", "Rosca inversa", FOREARMS, EZ_BAR, BICEPS),
        e("farmer_walk", "Caminhada do fazendeiro", FOREARMS, DUMBBELL, TRAPS, type = DURATION),
        // Pernas
        e("squat", "Agachamento livre", QUADS, BARBELL, GLUTES, HAMSTRINGS),
        e("front_squat", "Agachamento frontal", QUADS, BARBELL, GLUTES, ABS),
        e("smith_squat", "Agachamento no Smith", QUADS, SMITH, GLUTES),
        e("hack_squat", "Agachamento hack", QUADS, MACHINE, GLUTES),
        e("leg_press", "Leg press 45°", QUADS, MACHINE, GLUTES, HAMSTRINGS),
        e("leg_extension", "Cadeira extensora", QUADS, MACHINE),
        e("bulgarian_split", "Agachamento búlgaro", QUADS, DUMBBELL, GLUTES),
        e("lunge", "Afundo", QUADS, DUMBBELL, GLUTES),
        e("goblet_squat", "Agachamento goblet", QUADS, DUMBBELL, GLUTES),
        e("rdl", "Stiff", HAMSTRINGS, BARBELL, GLUTES, BACK),
        e("rdl_db", "Stiff com halteres", HAMSTRINGS, DUMBBELL, GLUTES),
        e("leg_curl_lying", "Mesa flexora", HAMSTRINGS, MACHINE),
        e("leg_curl_seated", "Cadeira flexora", HAMSTRINGS, MACHINE),
        e("good_morning", "Bom dia", HAMSTRINGS, BARBELL, BACK),
        e("hip_thrust", "Elevação pélvica", GLUTES, BARBELL, HAMSTRINGS),
        e("glute_kickback", "Glúteo na polia", GLUTES, CABLE),
        e("abductor", "Cadeira abdutora", GLUTES, MACHINE),
        e("adductor", "Cadeira adutora", ADDUCTORS, MACHINE),
        e("calf_standing", "Panturrilha em pé", CALVES, MACHINE),
        e("calf_seated", "Panturrilha sentado", CALVES, MACHINE),
        e("calf_leg_press", "Panturrilha no leg press", CALVES, MACHINE),
        // Abdômen
        e("crunch", "Abdominal supra", ABS, BODYWEIGHT, type = REPS_ONLY),
        e("cable_crunch", "Abdominal na polia", ABS, CABLE),
        e("hanging_leg_raise", "Elevação de pernas na barra", ABS, BODYWEIGHT, type = REPS_ONLY),
        e("plank", "Prancha", ABS, BODYWEIGHT, type = DURATION),
        e("side_plank", "Prancha lateral", ABS, BODYWEIGHT, type = DURATION),
        e("russian_twist", "Giro russo", ABS, BODYWEIGHT, type = REPS_ONLY),
        e("stomach_vacuum", "Vácuo abdominal", ABS, BODYWEIGHT, type = DURATION),
        e("ab_wheel", "Roda abdominal", ABS, Equipment.OTHER, type = REPS_ONLY),
        // Corpo todo / cardio
        e("clean", "Power clean", FULL_BODY, BARBELL, QUADS, TRAPS),
        e("kb_swing", "Swing com kettlebell", FULL_BODY, KETTLEBELL, GLUTES, HAMSTRINGS),
        e("burpee", "Burpee", FULL_BODY, BODYWEIGHT, type = REPS_ONLY),
        e("treadmill", "Esteira", CARDIO, MACHINE, type = DISTANCE_DURATION),
        e("bike", "Bicicleta ergométrica", CARDIO, MACHINE, type = DISTANCE_DURATION),
        e("elliptical", "Elíptico", CARDIO, MACHINE, type = DISTANCE_DURATION),
        e("rowing_machine", "Remo ergômetro", CARDIO, MACHINE, BACK, type = DISTANCE_DURATION),
        e("stairs", "Escada", CARDIO, MACHINE, type = DURATION),
        e("jump_rope", "Pular corda", CARDIO, Equipment.OTHER, type = DURATION),
    )

    val all: List<Exercise> = base + extraExercises

    private val byId = all.associateBy { it.id }
    fun get(id: String): Exercise? = byId[id]

    /** Rotinas iniciais para quem abre o app pela primeira vez. */
    fun starterRoutines(): List<Routine> {
        fun re(id: String, sets: Int, range: String) =
            RoutineExercise(id, List(sets) { PlannedSet() }, repRange = range)
        return listOf(
            Routine(
                name = "Push (empurrar)", folder = "PPL", colorIndex = 0,
                exercises = listOf(
                    re("bench_press", 4, "6-8"), re("incline_bench_db", 3, "8-10"),
                    re("ohp_db", 3, "8-10"), re("lateral_raise", 4, "12-15"),
                    re("triceps_rope", 3, "10-12"),
                ),
            ),
            Routine(
                name = "Pull (puxar)", folder = "PPL", colorIndex = 1,
                exercises = listOf(
                    re("pull_up", 3, "6-10"), re("barbell_row", 4, "6-8"),
                    re("seated_row", 3, "10-12"), re("face_pull", 3, "12-15"),
                    re("hammer_curl", 3, "10-12"),
                ),
            ),
            Routine(
                name = "Legs (pernas)", folder = "PPL", colorIndex = 2,
                exercises = listOf(
                    re("squat", 4, "5-8"), re("rdl", 3, "8-10"),
                    re("leg_press", 3, "10-12"), re("leg_curl_seated", 3, "10-12"),
                    re("calf_standing", 4, "12-15"),
                ),
            ),
        )
    }
}
