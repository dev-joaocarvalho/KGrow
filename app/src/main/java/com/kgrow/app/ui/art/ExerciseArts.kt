package com.kgrow.app.ui.art

import com.kgrow.app.data.Equipment
import com.kgrow.app.data.Exercise
import com.kgrow.app.data.MuscleGroup
import com.kgrow.app.data.MuscleGroup.*

/** Encontra o desenho de cada exercício. */
internal object ExerciseArts {
    private val makers: Arts = chestArt + backArt + shoulderArt + bicepsArt + tricepsArt + forearmArt +
        quadArt + hamArt + gluteArt + calfArt + coreArt + fullBodyArt + cardioArt + mobilityArt
    private val ready = java.util.concurrent.ConcurrentHashMap<String, ExerciseArt>()

    fun has(id: String) = id in makers

    /** Exercícios criados pela pessoa usam o movimento mais parecido, pelo músculo e equipamento. */
    fun of(ex: Exercise): ExerciseArt {
        val id = if (has(ex.id)) ex.id else similar(ex.muscle, ex.equipment)
        return ready.getOrPut(id) { makers.getValue(id)() }
    }

    /** Músculos pintados: o principal forte e os secundários suaves. */
    fun muscles(ex: Exercise, art: ExerciseArt): Pair<List<MuscleGroup>, List<MuscleGroup>> = when {
        art.muscles != null -> art.muscles to ex.secondary.filter { it !in art.muscles }
        ex.muscle in listOf(FULL_BODY, CARDIO, MOBILITY) -> ex.secondary to emptyList()
        else -> listOf(ex.muscle) to ex.secondary
    }

    private fun similar(m: MuscleGroup, e: Equipment): String {
        val cable = e == Equipment.CABLE || e == Equipment.BAND
        val machine = e == Equipment.MACHINE || e == Equipment.SMITH
        val bar = e == Equipment.BARBELL
        val body = e == Equipment.BODYWEIGHT
        return when (m) {
            CHEST -> when { bar -> "bench_press"; cable -> "cable_crossover"; machine -> "chest_press_machine"; body -> "push_up"; else -> "bench_press_db" }
            BACK -> when { bar -> "barbell_row"; cable -> "lat_pulldown"; machine -> "machine_row"; body -> "pull_up"; else -> "db_row" }
            SHOULDERS -> when { bar -> "ohp"; cable -> "lateral_raise_cable"; machine -> "shoulder_press_machine"; else -> "lateral_raise" }
            TRAPS -> if (bar) "shrug_bb" else "shrug"
            BICEPS -> when { bar -> "barbell_curl"; cable -> "cable_curl"; machine -> "machine_curl"; else -> "db_curl" }
            TRICEPS -> when { cable -> "triceps_pushdown"; machine -> "machine_triceps"; bar -> "skull_crusher"; body -> "dips_triceps"; else -> "overhead_ext" }
            FOREARMS -> if (cable) "cable_wrist_curl" else "wrist_curl"
            QUADS -> when { machine -> "leg_press"; body -> "bw_squat"; bar -> "squat"; else -> "goblet_squat" }
            HAMSTRINGS -> when { machine -> "leg_curl_seated"; bar -> "rdl"; else -> "rdl_db" }
            GLUTES -> when { cable -> "glute_kickback"; body -> "glute_bridge"; else -> "hip_thrust" }
            ADDUCTORS -> "adductor"
            CALVES -> if (machine) "calf_standing" else "standing_db_calf"
            ABS -> if (cable) "cable_crunch" else "crunch"
            FULL_BODY -> if (bar) "clean" else "burpee"
            CARDIO -> "treadmill"
            MOBILITY -> "cat_cow"
            else -> "bw_squat"
        }
    }
}
