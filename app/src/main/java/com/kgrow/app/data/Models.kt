package com.kgrow.app.data

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

@Serializable
enum class MuscleGroup(val label: String) {
    CHEST("Peito"),
    BACK("Costas"),
    SHOULDERS("Ombros"),
    BICEPS("Bíceps"),
    TRICEPS("Tríceps"),
    FOREARMS("Antebraço"),
    TRAPS("Trapézio"),
    ABS("Abdômen"),
    QUADS("Quadríceps"),
    HAMSTRINGS("Posterior"),
    GLUTES("Glúteos"),
    CALVES("Panturrilha"),
    ADDUCTORS("Adutores"),
    FULL_BODY("Corpo todo"),
    MOBILITY("Mobilidade"),
    CARDIO("Cardio"),
    OTHER("Outro"),
}

@Serializable
enum class Equipment(val label: String) {
    BARBELL("Barra"),
    DUMBBELL("Halter"),
    MACHINE("Máquina"),
    CABLE("Polia"),
    BODYWEIGHT("Peso corporal"),
    SMITH("Smith"),
    KETTLEBELL("Kettlebell"),
    BAND("Elástico"),
    EZ_BAR("Barra W"),
    OTHER("Outro"),
}

@Serializable
enum class ExerciseType(val label: String) {
    WEIGHT_REPS("Peso e repetições"),
    REPS_ONLY("Só repetições"),
    WEIGHTED_BODYWEIGHT("Peso corporal + carga"),
    DURATION("Tempo"),
    DISTANCE_DURATION("Distância e tempo"),
}

val ExerciseType.usesWeight get() = this == ExerciseType.WEIGHT_REPS || this == ExerciseType.WEIGHTED_BODYWEIGHT
val ExerciseType.usesReps get() = this == ExerciseType.WEIGHT_REPS || this == ExerciseType.REPS_ONLY || this == ExerciseType.WEIGHTED_BODYWEIGHT
val ExerciseType.usesDuration get() = this == ExerciseType.DURATION || this == ExerciseType.DISTANCE_DURATION
val ExerciseType.usesDistance get() = this == ExerciseType.DISTANCE_DURATION

@Serializable
enum class SetType(val short: String, val label: String) {
    NORMAL("", "Normal"),
    WARMUP("A", "Aquecimento"),
    DROP("D", "Drop set"),
    FAILURE("F", "Até a falha"),
}

@Serializable
data class Exercise(
    val id: String,
    val name: String,
    val muscle: MuscleGroup,
    val secondary: List<MuscleGroup> = emptyList(),
    val equipment: Equipment = Equipment.OTHER,
    val type: ExerciseType = ExerciseType.WEIGHT_REPS,
    val notes: String = "",
    val custom: Boolean = false,
)

@Serializable
data class PlannedSet(
    val type: SetType = SetType.NORMAL,
    val weight: Double? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
    val distanceKm: Double? = null,
)

@Serializable
data class RoutineExercise(
    val exerciseId: String,
    val sets: List<PlannedSet> = listOf(PlannedSet(), PlannedSet(), PlannedSet()),
    val restSeconds: Int? = null,
    val notes: String = "",
    val supersetGroup: Int? = null,
    val repRange: String = "",
)

@Serializable
data class Routine(
    val id: String = newId(),
    val name: String,
    val folder: String = "",
    val notes: String = "",
    val exercises: List<RoutineExercise> = emptyList(),
    val colorIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val lastUsedAt: Long? = null,
)

@Serializable
data class WorkoutSet(
    val id: String = newId(),
    val type: SetType = SetType.NORMAL,
    val weight: Double? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
    val distanceKm: Double? = null,
    val rpe: Double? = null,
    val done: Boolean = false,
    /** O que a pessoa marcou no fim da série. */
    val effort: Effort? = null,
    /** Peso posto pelo app, que ele ainda pode acertar durante o treino. */
    val auto: Boolean = false,
)

@Serializable
data class WorkoutExercise(
    val id: String = newId(),
    val exerciseId: String,
    val sets: List<WorkoutSet> = emptyList(),
    val notes: String = "",
    val restSeconds: Int? = null,
    val supersetGroup: Int? = null,
    val repRange: String = "",
)

@Serializable
data class Workout(
    val id: String = newId(),
    val name: String,
    val routineId: String? = null,
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long? = null,
    val exercises: List<WorkoutExercise> = emptyList(),
    val notes: String = "",
    val rating: Int = 0,
    /** Séries de trabalho previstas quando o treino foi concluído; as que ficaram sem fazer não são guardadas. */
    val plannedSets: Int = 0,
)

@Serializable
data class BodyEntry(
    val id: String = newId(),
    val date: Long = System.currentTimeMillis(),
    val weightKg: Double? = null,
    val bodyFat: Double? = null,
    val waistCm: Double? = null,
    val note: String = "",
)

@Serializable
data class WaterEntry(
    val id: String = newId(),
    val time: Long = System.currentTimeMillis(),
    val ml: Int,
)

@Serializable
data class AppData(
    val customExercises: List<Exercise> = emptyList(),
    val exerciseNotes: Map<String, String> = emptyMap(),
    val exerciseRest: Map<String, Int> = emptyMap(),
    val favoriteExercises: Set<String> = emptySet(),
    val routines: List<Routine> = emptyList(),
    val folders: List<String> = emptyList(),
    val workouts: List<Workout> = emptyList(),
    val body: List<BodyEntry> = emptyList(),
    val water: List<WaterEntry> = emptyList(),
    val checkIns: List<CheckIn> = emptyList(),
    val food: List<FoodEntry> = emptyList(),
    /** Dias (epochDay) em que a creatina foi tomada. */
    val creatineDays: Set<Long> = emptySet(),
    val active: Workout? = null,
)

@Serializable
enum class WeightUnit(val label: String) { KG("kg"), LB("lb") }

@Serializable
enum class OneRmFormula(val label: String) { EPLEY("Epley"), BRZYCKI("Brzycki"), LOMBARDI("Lombardi") }

@Serializable
enum class ThemeMode(val label: String) { AMOLED("AMOLED (preto puro)"), DARK("Escuro"), LIGHT("Claro") }

@Serializable
enum class Density(val label: String) { COMPACT("Compacto"), COMFORTABLE("Confortável"), SPACIOUS("Espaçoso") }

/** Cor de destaque padrão: branco (a opção "Prata" das configurações). */
const val WHITE_ACCENT = 0xFFE5E5E5

/** Sons do fim do descanso. Cada um tem um arquivo próprio em res/raw, criado para o app. */
enum class RestSound(val label: String, val detail: String) {
    MARIMBA("Marimba", "Quatro notas subindo"),
    SINO("Sino", "Duas notas claras"),
    CRISTAL("Cristal", "Agudo e leve"),
    SUAVE("Suave", "Acorde calmo"),
    DIGITAL("Digital", "Bipes de cronômetro"),
    BOXE("Ringue", "Três toques de gongo de luta"),
    GONGO("Gongo", "Grave e longo"),
    SYSTEM("Padrão do celular", "O som das suas notificações"),
    NONE("Sem som", "Só vibração e notificação"),
}

/** Verde-limão, o padrão das versões antigas. */
const val LIME_ACCENT = 0xFFB6FF3B

@Serializable
data class Settings(
    val userName: String = "",
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val accent: Long = WHITE_ACCENT,
    val dynamicColor: Boolean = false,
    val cornerRadius: Int = 20,
    val density: Density = Density.COMFORTABLE,
    val unit: WeightUnit = WeightUnit.KG,
    val weightStep: Double = 2.5,
    val defaultRest: Int = 90,
    val autoStartRest: Boolean = true,
    val smartRest: Boolean = true,
    val hypertrophyCoach: Boolean = true,
    val restNotification: Boolean = true,
    /** Som do fim do descanso. */
    val restSound: RestSound = RestSound.MARIMBA,
    /** Três toques curtos nos 3 segundos finais do descanso. */
    val restCountdown: Boolean = true,
    val vibrate: Boolean = true,
    val keepScreenOn: Boolean = true,
    val showRpe: Boolean = false,
    val showPrevious: Boolean = true,
    val prefillFromPrevious: Boolean = true,
    val showPrNotifications: Boolean = true,
    val confirmFinish: Boolean = true,
    val countWarmupInVolume: Boolean = false,
    val weekStartsMonday: Boolean = false,
    val weeklyGoal: Int = 4,
    val oneRmFormula: OneRmFormula = OneRmFormula.EPLEY,
    val barWeight: Double = 20.0,
    val plates: List<Double> = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25),
    val showExerciseImages: Boolean = true,
    /** Mostra as fotos no lugar dos desenhos. */
    val exercisePhotos: Boolean = false,
    val healthConnectSync: Boolean = false,
    val waterGoalMl: Int = 2500,
    val waterCups: List<Int> = listOf(200, 300, 500),
    val waterReminders: Boolean = false,
    val waterReminderEveryMin: Int = 120,
    val waterReminderStart: Int = 8,
    val waterReminderEnd: Int = 22,
    val homeShowRecovery: Boolean = true,
    val onboarded: Boolean = false,
    /** Já passou pela troca única do verde antigo para o branco. */
    val whiteDefault: Boolean = false,
    val vProgramAdded: Boolean = false,
    /** Equipamentos que existem na academia da pessoa. */
    val gymEquipment: Set<Equipment> = Equipment.entries.toSet(),
    /** Aparelhos específicos que a academia não tem (ids de exercício). */
    val unavailableExercises: Set<String> = emptySet(),
    val gymConfigured: Boolean = false,
    // Perfil para as metas de nutrição
    val sex: Sex? = null,
    val birthYear: Int? = null,
    val heightCm: Int? = null,
    /** Peso informado no perfil; o registro de peso corporal mais recente tem prioridade. */
    val profileWeightKg: Double? = null,
    val activity: ActivityLevel = ActivityLevel.LIGHT,
    val goal: BodyGoal = BodyGoal.RECOMP,
    // Perfil de treino
    val experience: Experience = Experience.INTERMEDIATE,
    val focus: TrainingFocus = TrainingFocus.V_SHAPE,
    val sessionMinutes: Int = 75,
    /** Repetições por série e séries por exercício que a pessoa prefere. */
    val repStyle: RepStyle = RepStyle.VARIED,
    val setStyle: SetStyle = SetStyle.IDEAL,
    /** Pergunta no fim da série quantas repetições ainda dava. */
    val askEffort: Boolean = true,
    /** Notificação diária com o treino do dia (ou o descanso). */
    val coachReminders: Boolean = true,
    /** Hora do lembrete; nulo = 1 hora antes do horário em que a pessoa costuma treinar. */
    val reminderHour: Int? = null,
    /** Refeições por dia, para dividir a proteína. */
    val mealsPerDay: Int = 4,
)

const val LB_PER_KG = 2.20462262
