package com.kgrow.app.data

import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
enum class Experience(val label: String, val detail: String) {
    BEGINNER("Iniciante", "Menos de 1 ano treinando com constância"),
    INTERMEDIATE("Intermediário", "De 1 a 3 anos de treino"),
    ADVANCED("Avançado", "Mais de 3 anos, já perto do seu limite natural"),
}

@Serializable
enum class TrainingFocus(val label: String, val detail: String, val priority: Set<MuscleGroup>) {
    V_SHAPE("Shape em V", "Costas largas e ombros 3D, cintura fina", setOf(MuscleGroup.BACK, MuscleGroup.SHOULDERS)),
    GLUTES("Glúteos e pernas", "Glúteos, posterior e pernas como prioridade", setOf(MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS)),
    BALANCED("Equilibrado", "Corpo todo por igual", emptySet()),
}

val Settings.age: Int? get() = birthYear?.let { LocalDate.now().year - it }

/** Índice de massa corporal, quando há peso e altura. */
fun Settings.bmi(body: List<BodyEntry>): Double? {
    val h = heightCm ?: return null
    val w = Nutrition.currentWeight(this, body) ?: return null
    return w / ((h / 100.0) * (h / 100.0))
}

/**
 * Quanto mais tempo a pessoa leva para recuperar do que a média.
 * Com a idade a recuperação muscular fica mais lenta; mulheres tendem a recuperar um pouco mais rápido.
 */
fun Settings.recoveryFactor(): Double {
    var f = when (val a = age) {
        null -> 1.0
        in 0..29 -> 1.0
        in 30..39 -> 1.05
        in 40..49 -> 1.15
        else -> 1.3
    }
    if (sex == Sex.FEMALE) f *= 0.92
    if (goal == BodyGoal.CUT) f *= 1.08
    return f
}

/** Peso de cada músculo na escolha do treino do dia, conforme o foco escolhido. */
fun Settings.muscleWeight(m: MuscleGroup): Double = when (focus) {
    TrainingFocus.V_SHAPE -> when (m) {
        MuscleGroup.BACK, MuscleGroup.SHOULDERS -> 1.4
        MuscleGroup.CHEST, MuscleGroup.QUADS -> 1.0
        MuscleGroup.HAMSTRINGS -> 0.8
        MuscleGroup.BICEPS, MuscleGroup.TRICEPS -> 0.7
        MuscleGroup.GLUTES -> 0.6
        MuscleGroup.CALVES -> 0.5
        MuscleGroup.ABS -> 0.4
        else -> 0.5
    }
    TrainingFocus.GLUTES -> when (m) {
        MuscleGroup.GLUTES -> 1.6
        MuscleGroup.HAMSTRINGS -> 1.25
        MuscleGroup.QUADS -> 1.1
        MuscleGroup.BACK, MuscleGroup.SHOULDERS -> 0.9
        MuscleGroup.CHEST -> 0.6
        MuscleGroup.BICEPS, MuscleGroup.TRICEPS -> 0.5
        MuscleGroup.CALVES, MuscleGroup.ABS -> 0.5
        else -> 0.5
    }
    TrainingFocus.BALANCED -> when (m) {
        MuscleGroup.BACK, MuscleGroup.CHEST, MuscleGroup.QUADS, MuscleGroup.SHOULDERS -> 1.0
        MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES -> 0.9
        MuscleGroup.BICEPS, MuscleGroup.TRICEPS -> 0.7
        else -> 0.5
    }
}

/** Exercícios com o peso do corpo que pedem força relativa alta: evitados para iniciantes e IMC alto. */
val HARD_BODYWEIGHT = setOf("pull_up", "neutral_pull_up", "chin_up", "dips", "hanging_leg_raise", "nordic_curl")

fun Settings.avoidHardBodyweight(body: List<BodyEntry>): Boolean =
    experience == Experience.BEGINNER || (bmi(body) ?: 0.0) >= 30

/** Resumo do que o perfil mudou no treino, para mostrar à pessoa. */
fun Settings.profileSummary(body: List<BodyEntry>): List<String> = buildList {
    when (experience) {
        Experience.BEGINNER -> add("Iniciante: menos séries e foco em técnica nas máquinas")
        Experience.ADVANCED -> add("Avançado: +1 série nos músculos prioritários")
        Experience.INTERMEDIATE -> {}
    }
    age?.takeIf { it >= 40 }?.let { add("$it anos: mais tempo de recuperação entre treinos") }
    if (goal == BodyGoal.CUT) add("Cutting: recuperação mais lenta no déficit")
    if ((bmi(body) ?: 0.0) >= 30 && experience != Experience.BEGINNER) add("Barra fixa e paralelas trocadas por máquinas")
    add("Cabe em ${sessionMinutes} min")
}
