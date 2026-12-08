package com.kgrow.app.data

enum class Force(val label: String) { PUSH("Empurrar"), PULL("Puxar"), STATIC("Isométrico") }

data class ExerciseInfo(val level: Int?, val compound: Boolean?, val force: Force?) {
    val levelLabel: String? get() = when (level) { 1 -> "Iniciante"; 2 -> "Intermediário"; 3 -> "Avançado"; else -> null }
    val mechanicLabel: String? get() = compound?.let { if (it) "Composto" else "Isolado" }
}

object ExerciseMeta {
    private val cache: Map<String, ExerciseInfo> by lazy {
        exerciseMetaRaw.mapValues { (_, raw) ->
            val (l, m, f) = raw.split('|')
            ExerciseInfo(
                level = l.toIntOrNull(),
                compound = when (m) { "c" -> true; "i" -> false; else -> null },
                force = when (f) { "push" -> Force.PUSH; "pull" -> Force.PULL; "static" -> Force.STATIC; else -> null },
            )
        }
    }

    fun get(id: String): ExerciseInfo? = cache[id]

    /** Orientação de respiração a partir do tipo de movimento. */
    fun breathing(ex: Exercise): String {
        if (ex.muscle == MuscleGroup.MOBILITY) return "Respire fundo e devagar. A cada expiração, relaxe e aprofunde um pouco o alongamento."
        if (ex.muscle == MuscleGroup.CARDIO || ex.type == ExerciseType.DISTANCE_DURATION) return "Respire em ritmo constante, pelo nariz quando der. Se não conseguir falar frases curtas, a intensidade está alta."
        return when (get(ex.id)?.force ?: if (ex.type == ExerciseType.DURATION) Force.STATIC else null) {
            Force.PUSH -> "Puxe o ar na descida e solte ao empurrar. Em cargas altas, encha o abdômen de ar antes de descer para estabilizar o tronco."
            Force.PULL -> "Solte o ar ao puxar o peso e puxe o ar ao voltar à posição inicial, controlando a volta."
            Force.STATIC -> "Respire curto e contínuo, sem prender o ar, mantendo o abdômen contraído."
            null -> "Solte o ar na fase de esforço e puxe na volta, sem prender a respiração."
        }
    }
}
