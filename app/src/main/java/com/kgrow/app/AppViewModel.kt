package com.kgrow.app

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kgrow.app.data.*
import com.kgrow.app.rest.RestController
import com.kgrow.app.rest.RestTimer
import com.kgrow.app.water.WaterReminder
import com.kgrow.app.ui.components.Celebration
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {

    val repo = Repository.get(app)
    val data: StateFlow<AppData> = repo.data
    val settings: StateFlow<Settings> = repo.settings

    val rest: StateFlow<RestTimer?> = RestController.state

    init {
        RestController.init(app)
        addVProgramOnce()
        viewModelScope.launch {
            settings.collect {
                RestController.configure(it)
            }
        }
        viewModelScope.launch {
            settings.collect { WaterReminder.schedule(app, it) }
        }
        viewModelScope.launch {
            // O horário do lembrete acompanha quando a pessoa costuma treinar
            kotlinx.coroutines.flow.combine(settings, data) { s, a -> s to a.workouts }
                .collect { (s, w) -> com.kgrow.app.reminder.CoachReminder.schedule(app, s, w) }
        }
    }

    private val _celebrations = MutableSharedFlow<Celebration>(extraBufferCapacity = 2)
    val celebrations: SharedFlow<Celebration> = _celebrations

    /** Tela pedida por uma notificação. */
    val openRoute = MutableStateFlow<String?>(null)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages

    private val s get() = settings.value
    private val d get() = data.value

    // ---------- Exercicios ----------

    fun allExercises(data: AppData = d): List<Exercise> =
        (ExerciseLibrary.all + data.customExercises).sortedBy { it.name.lowercase(ptBR) }

    fun exercise(id: String, data: AppData = d): Exercise? =
        data.customExercises.firstOrNull { it.id == id } ?: ExerciseLibrary.get(id)

    fun saveCustomExercise(ex: Exercise) = repo.updateData { a ->
        val list = a.customExercises.filterNot { it.id == ex.id } + ex.copy(custom = true)
        a.copy(customExercises = list)
    }

    fun deleteCustomExercise(id: String) = repo.updateData { a ->
        a.copy(customExercises = a.customExercises.filterNot { it.id == id })
    }

    fun toggleFavorite(id: String) = repo.updateData { a ->
        a.copy(favoriteExercises = if (id in a.favoriteExercises) a.favoriteExercises - id else a.favoriteExercises + id)
    }

    fun setExerciseNote(id: String, note: String) = repo.updateData { a ->
        a.copy(exerciseNotes = if (note.isBlank()) a.exerciseNotes - id else a.exerciseNotes + (id to note))
    }

    fun setExerciseRest(id: String, sec: Int?) = repo.updateData { a ->
        a.copy(exerciseRest = if (sec == null) a.exerciseRest - id else a.exerciseRest + (id to sec))
    }

    fun restFor(exerciseId: String, override: Int?): Int = override ?: d.exerciseRest[exerciseId]
        ?: (if (s.smartRest) exercise(exerciseId)?.let { Hypertrophy.prescription(it, s)?.restSec } else null)
        ?: s.defaultRest

    /** Preenche as séries ainda não feitas com a carga e as repetições sugeridas. */
    fun applySuggestion(exId: String, sug: LoadSuggestion) = updateExercise(exId) { ex ->
        exercise(ex.exerciseId)?.let { ex.copy(sets = Autoload.fill(it, ex.sets, sug, s)) } ?: ex
    }

    /**
     * A sugestão do coach para as séries de um exercício que está entrando no treino. Fica de fora quando a pessoa
     * desligou o coach ou quando ela mesma montou uma pirâmide da última vez: aí valem os pesos dela, série a série.
     */
    private fun suggestionFor(info: Exercise?, range: String): LoadSuggestion? {
        if (info == null || !s.hypertrophyCoach || !s.prefillFromPrevious) return null
        val last = previousSets(info.id, d.workouts).filter { it.type != SetType.WARMUP }
        if (last.mapNotNull { it.weight }.distinct().size > 1 && last.none { it.auto }) return null
        return Hypertrophy.nextLoad(info, d.workouts, s, repRangeOf(range))
    }

    /** Marca quantas repetições ainda dava e já acerta o que falta do treino. */
    fun markEffort(exId: String, setId: String, effort: Effort) {
        editSet(exId, setId) { it.copy(effort = effort, rpe = effort.rpe) }
        retune(exId)
    }

    private fun retune(exId: String) {
        updateActive { w -> Autoload.retune(w, exId, d.workouts, { exercise(it) }, s) }
        // O descanso já em andamento mostra a próxima série com o peso novo
        if (rest.value != null) RestController.updateNext(nextUp(exId))
    }

    // ---------- Rotinas ----------

    fun saveRoutine(r: Routine) = repo.updateData { a ->
        val exists = a.routines.any { it.id == r.id }
        val folders = if (r.folder.isNotBlank() && r.folder !in a.folders) a.folders + r.folder else a.folders
        a.copy(
            routines = if (exists) a.routines.map { if (it.id == r.id) r else it } else a.routines + r,
            folders = folders,
        )
    }

    fun deleteRoutine(id: String) = repo.updateData { a -> a.copy(routines = a.routines.filterNot { it.id == id }) }

    fun duplicateRoutine(id: String) = repo.updateData { a ->
        val r = a.routines.firstOrNull { it.id == id } ?: return@updateData a
        a.copy(routines = a.routines + r.copy(id = newId(), name = r.name + " (cópia)", lastUsedAt = null))
    }

    fun moveRoutine(id: String, delta: Int) = repo.updateData { a ->
        val list = a.routines.toMutableList()
        val i = list.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in list.indices) return@updateData a
        val tmp = list[i]; list[i] = list[j]; list[j] = tmp
        a.copy(routines = list)
    }

    fun addFolder(name: String) = repo.updateData { a ->
        val folder = name.trim()
        if (folder.isEmpty() || folder in a.folders) a else a.copy(folders = a.folders + folder)
    }

    fun renameFolder(old: String, new: String) = repo.updateData { a ->
        val folder = new.trim()
        if (folder.isEmpty()) a else a.copy(
            folders = a.folders.map { if (it == old) folder else it }.distinct(),
            routines = a.routines.map { if (it.folder == old) it.copy(folder = folder) else it },
        )
    }

    fun deleteFolder(name: String) = repo.updateData { a ->
        a.copy(folders = a.folders - name, routines = a.routines.map { if (it.folder == name) it.copy(folder = "") else it })
    }

    // ---------- Treino ativo ----------

    /** Quem já usava o app ganha as rotinas do shape em V uma vez, sem perder as próprias. */
    private fun addVProgramOnce() {
        if (s.vProgramAdded) return
        repo.updateData { a ->
            if (a.routines.any { it.folder == "Shape em V" }) a
            else a.copy(
                routines = a.routines + DailyPlanner.starterRoutines(),
                folders = if ("Shape em V" in a.folders) a.folders else a.folders + "Shape em V",
            )
        }
        repo.updateSettings { it.copy(vProgramAdded = true, smartRest = true, hypertrophyCoach = true) }
    }

    fun startPlan(plan: DailyPlan) {
        if (d.active != null) return
        repo.updateData { it.copy(active = DailyPlanner.toWorkout(plan, s)) }
    }

    fun startEmptyWorkout() {
        if (d.active != null) return
        repo.updateData { it.copy(active = Workout(name = defaultWorkoutName())) }
    }

    fun startRoutine(routine: Routine) {
        if (d.active != null) return
        val exercises = routine.exercises.map { re ->
            val prev = previousSets(re.exerciseId, d.workouts).filter { it.type != SetType.WARMUP }
            var normalIdx = 0
            val info = exercise(re.exerciseId)
            val range = info?.let { Hypertrophy.repRangeFor(it, re.repRange, s) } ?: re.repRange
            val base = WorkoutExercise(
                exerciseId = re.exerciseId,
                notes = re.notes,
                restSeconds = re.restSeconds,
                supersetGroup = re.supersetGroup,
                repRange = range,
                sets = re.sets.map { ps ->
                    val p = if (ps.type != SetType.WARMUP) prev.getOrNull(normalIdx++) else null
                    val fill = s.prefillFromPrevious && p != null
                    WorkoutSet(
                        type = ps.type,
                        weight = ps.weight ?: if (fill) p?.weight else null,
                        reps = ps.reps ?: if (fill) p?.reps else null,
                        durationSec = ps.durationSec ?: if (fill) p?.durationSec else null,
                        distanceKm = ps.distanceKm ?: if (fill) p?.distanceKm else null,
                    )
                },
            )
            val sug = suggestionFor(info, range)
            if (info == null || sug == null) base
            // O que a pessoa fixou na rotina vale mais do que a sugestão
            else base.copy(sets = Autoload.fill(info, base.sets, sug, s).zip(re.sets) { set, ps ->
                if (ps.weight == null) set.copy(reps = ps.reps ?: set.reps) else set.copy(weight = ps.weight, reps = ps.reps ?: set.reps, auto = false)
            })
        }
        repo.updateData { a ->
            a.copy(
                active = Workout(name = routine.name, routineId = routine.id, exercises = exercises),
                routines = a.routines.map { if (it.id == routine.id) it.copy(lastUsedAt = System.currentTimeMillis()) else it },
            )
        }
    }

    fun repeatWorkout(w: Workout) {
        if (d.active != null) return
        val copy = w.copy(
            id = newId(), startedAt = System.currentTimeMillis(), endedAt = null, rating = 0, notes = "", plannedSets = 0,
            exercises = w.exercises.map { ex ->
                val sets = ex.sets.map { it.copy(id = newId(), done = false, rpe = null, effort = null, auto = false) }
                val info = exercise(ex.exerciseId)
                val sug = suggestionFor(info, ex.repRange)
                ex.copy(id = newId(), sets = if (info != null && sug != null) Autoload.fill(info, sets, sug, s) else sets)
            },
        )
        repo.updateData { it.copy(active = copy) }
    }

    private fun defaultWorkoutName(): String {
        val h = java.time.LocalTime.now().hour
        return when (h) {
            in 5..11 -> "Treino da manhã"
            in 12..17 -> "Treino da tarde"
            else -> "Treino da noite"
        }
    }

    private fun updateActive(block: (Workout) -> Workout) = repo.updateData { a ->
        a.active?.let { a.copy(active = block(it)) } ?: a
    }

    private fun updateExercise(exId: String, block: (WorkoutExercise) -> WorkoutExercise) = updateActive { w ->
        w.copy(exercises = w.exercises.map { if (it.id == exId) block(it) else it })
    }

    fun renameActive(name: String) = updateActive { it.copy(name = name) }
    fun setActiveNotes(notes: String) = updateActive { it.copy(notes = notes) }

    fun addExercisesToActive(ids: List<String>) = updateActive { w ->
        w.copy(exercises = w.exercises + ids.map { id ->
            val prev = previousSets(id, d.workouts).filter { it.type != SetType.WARMUP }
            val info = exercise(id)
            val p = info?.takeIf { s.hypertrophyCoach }?.let { Hypertrophy.prescription(it, s) }
            val count = prev.size.coerceIn(1, 6).takeIf { prev.isNotEmpty() } ?: p?.sets ?: 3
            val range = if (p != null && info.type.usesReps) "${p.repsLow}-${p.repsHigh}" else ""
            // O treino aberto também conta: na primeira vez, a força mostrada hoje já corrige a estimativa
            val sug = suggestionFor(info, range)?.let { if (it.firstTime && info != null) Hypertrophy.nextLoad(info, d.workouts + w, s) else it }
            val base = WorkoutExercise(
                exerciseId = id,
                repRange = range,
                sets = List(count) { i ->
                    val p = prev.getOrNull(i)
                    if (s.prefillFromPrevious && p != null)
                        WorkoutSet(weight = p.weight, reps = p.reps, durationSec = p.durationSec, distanceKm = p.distanceKm)
                    else WorkoutSet()
                },
            )
            if (info != null && sug != null) base.copy(sets = Autoload.fill(info, base.sets, sug, s)) else base
        })
    }

    fun removeExercise(exId: String) = updateActive { w -> w.copy(exercises = w.exercises.filterNot { it.id == exId }) }


    /** Alternativas para um exercício do treino, já filtradas pelo que a academia tem. */
    fun substitutesFor(exerciseId: String): List<Substitute> {
        val ex = exercise(exerciseId) ?: return emptyList()
        val inWorkout = d.active?.exercises?.map { it.exerciseId }?.toSet().orEmpty()
        return Substitutes.suggest(ex, allExercises(), s, d.workouts, exclude = inWorkout)
    }

    /**
     * Troca o exercício mantendo as séries, mas com carga e repetições do novo exercício.
     * Com [noEquipment], a academia passa a não ter esse aparelho e o coach não o sugere mais.
     */
    fun smartReplace(exId: String, newExerciseId: String, noEquipment: Boolean) {
        val w = d.active ?: return
        val old = w.exercises.firstOrNull { it.id == exId } ?: return
        val newEx = exercise(newExerciseId) ?: return
        if (noEquipment) repo.updateSettings { it.copy(unavailableExercises = it.unavailableExercises + old.exerciseId) }
        val p = Hypertrophy.prescription(newEx, s)
        val sug = Hypertrophy.nextLoad(newEx, d.workouts + w, s)?.takeIf { s.hypertrophyCoach }
        updateExercise(exId) { e ->
            e.copy(
                exerciseId = newExerciseId,
                restSeconds = p?.restSec ?: e.restSeconds,
                repRange = p?.let { "${it.repsLow}-${it.repsHigh}" } ?: e.repRange,
                sets = e.sets.map { set ->
                    if (set.done) set
                    else set.copy(weight = null, reps = if (set.type == SetType.WARMUP) set.reps else null, auto = false)
                }.let { sets -> if (sug == null) sets else Autoload.fill(newEx, sets, sug, s) },
            )
        }
        val name = newEx.name
        toast(if (noEquipment) "Trocado por $name. O coach não vai mais sugerir o aparelho anterior." else "Trocado por $name")
    }

    fun setEquipment(eq: Equipment, available: Boolean) = repo.updateSettings {
        it.copy(gymEquipment = if (available) it.gymEquipment + eq else it.gymEquipment - eq, gymConfigured = true)
    }

    fun setExerciseAvailable(exerciseId: String, available: Boolean) = repo.updateSettings {
        it.copy(unavailableExercises = if (available) it.unavailableExercises - exerciseId else it.unavailableExercises + exerciseId)
    }

    fun moveExercise(exId: String, delta: Int) = updateActive { w ->
        val list = w.exercises.toMutableList()
        val i = list.indexOfFirst { it.id == exId }
        val j = i + delta
        if (i < 0 || j !in list.indices) return@updateActive w
        val tmp = list[i]; list[i] = list[j]; list[j] = tmp
        w.copy(exercises = list)
    }

    fun toggleSuperset(exId: String) = updateActive { w ->
        val i = w.exercises.indexOfFirst { it.id == exId }
        if (i < 0 || i >= w.exercises.lastIndex) return@updateActive w
        val cur = w.exercises[i]
        val next = w.exercises[i + 1]
        val list = w.exercises.toMutableList()
        if (cur.supersetGroup != null && cur.supersetGroup == next.supersetGroup) {
            list[i + 1] = next.copy(supersetGroup = null)
        } else {
            val g = cur.supersetGroup ?: ((w.exercises.mapNotNull { it.supersetGroup }.maxOrNull() ?: 0) + 1)
            list[i] = cur.copy(supersetGroup = g)
            list[i + 1] = next.copy(supersetGroup = g)
        }
        w.copy(exercises = list)
    }

    fun setExerciseNotesActive(exId: String, notes: String) = updateExercise(exId) { it.copy(notes = notes) }
    fun setExerciseRestActive(exId: String, sec: Int?) = updateExercise(exId) { it.copy(restSeconds = sec) }

    fun addSet(exId: String) {
        updateExercise(exId) { ex ->
            val last = ex.sets.lastOrNull()
            ex.copy(sets = ex.sets + WorkoutSet(
                type = if (last?.type == SetType.WARMUP) SetType.NORMAL else (last?.type ?: SetType.NORMAL),
                weight = last?.weight, reps = last?.reps, durationSec = last?.durationSec, distanceKm = last?.distanceKm,
                auto = last?.auto == true,
            ))
        }
        // A série extra já nasce com o peso acertado pela última que foi feita
        retune(exId)
    }

    fun removeSet(exId: String, setId: String) = updateExercise(exId) { ex -> ex.copy(sets = ex.sets.filterNot { it.id == setId }) }

    private fun editSet(exId: String, setId: String, block: (WorkoutSet) -> WorkoutSet) = updateExercise(exId) { ex ->
        ex.copy(sets = ex.sets.map { if (it.id == setId) block(it) else it })
    }

    /** Mudança feita à mão numa série: o peso digitado passa a ser da pessoa, e corrigir uma série já feita refaz as próximas. */
    fun updateSet(exId: String, setId: String, block: (WorkoutSet) -> WorkoutSet) {
        editSet(exId, setId) { old -> block(old).let { if (it.weight != old.weight) it.copy(auto = false) else it } }
        val done = d.active?.exercises?.firstOrNull { it.id == exId }?.sets?.firstOrNull { it.id == setId }?.done == true
        if (done) retune(exId)
    }

    fun toggleSetDone(exId: String, setId: String) {
        val w = d.active ?: return
        val ex = w.exercises.firstOrNull { it.id == exId } ?: return
        val set = ex.sets.firstOrNull { it.id == setId } ?: return
        val info = exercise(ex.exerciseId)
        val nowDone = !set.done
        val p = matchingPrevious(ex.sets, ex.sets.indexOf(set), previousSets(ex.exerciseId, d.workouts))
        editSet(exId, setId) {
            // Ao concluir com campos vazios, vale o valor da última vez, que é o que a tela mostra em cinza
            if (nowDone && p != null) it.copy(
                done = true, weight = it.weight ?: p.weight, reps = it.reps ?: p.reps,
                durationSec = it.durationSec ?: p.durationSec, distanceKm = it.distanceKm ?: p.distanceKm,
            )
            else if (nowDone) it.copy(done = true)
            // Desmarcou: a resposta era sobre uma série que não vale mais
            else it.copy(done = false, effort = null, rpe = if (it.effort != null) null else it.rpe)
        }
        retune(exId)
        if (!nowDone) return
        if (s.vibrate) vibrate(30)

        // Detecta PR
        if (s.showPrNotifications && set.type != SetType.WARMUP && info != null) {
            val now = d.active?.exercises.orEmpty().filter { it.exerciseId == ex.exerciseId }.flatMap { it.sets }
            val done = now.firstOrNull { it.id == setId }
            if (done != null && (done.weight ?: 0.0) > 0 && (done.reps ?: 0) > 0) {
                // O recorde só conta uma vez: as séries já feitas hoje também entram na comparação
                val today = now.filter { it.done && it.id != setId && it.type != SetType.WARMUP }
                    .maxOfOrNull { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, s.oneRmFormula) } ?: 0.0
                val past = bestOneRmBefore(ex.exerciseId, d.workouts, Long.MAX_VALUE, s.oneRmFormula)
                val best = if (past > 0) maxOf(past, today) else 0.0
                val cur = oneRepMax(done.weight ?: 0.0, done.reps ?: 0, s.oneRmFormula)
                if (best > 0 && cur > best + 0.01) {
                    _messages.tryEmit("Novo recorde em ${info.name}! 1RM est. ${s.fmtEstimate(cur)}")
                    _celebrations.tryEmit(Celebration.SMALL)
                }
            }
        }

        // Superset: so descansa depois do ultimo exercicio do grupo
        val group = ex.supersetGroup
        if (group != null) {
            val members = w.exercises.filter { it.supersetGroup == group }
            if (members.lastOrNull()?.id != ex.id) return
        }
        if (s.autoStartRest) RestController.start(info?.name ?: "", restFor(ex.exerciseId, ex.restSeconds), nextUp(exId))
    }

    fun startRest(name: String, seconds: Int) = RestController.start(name, seconds)

    /** Texto da proxima serie pendente para a notificacao de descanso. */
    private fun nextUp(fromExId: String): String {
        val w = d.active ?: return ""
        val start = w.exercises.indexOfFirst { it.id == fromExId }.coerceAtLeast(0)
        val order = w.exercises.drop(start) + w.exercises.take(start)
        for (ex in order) {
            val idx = ex.sets.indexOfFirst { !it.done }
            if (idx < 0) continue
            val set = ex.sets[idx]
            val name = exercise(ex.exerciseId)?.name ?: continue
            val prev = matchingPrevious(ex.sets, idx, previousSets(ex.exerciseId, d.workouts))
            val warmup = set.type == SetType.WARMUP
            val work = ex.sets.filter { it.type != SetType.WARMUP }
            val label = if (warmup) "aquecimento" else "série ${work.indexOf(set) + 1} de ${work.size}"
            val kg = set.weight ?: prev?.weight
            val reps = set.reps ?: prev?.reps
            val target = when {
                kg != null && kg > 0 && reps != null -> " · ${s.fmtWeight(kg)} × $reps"
                reps != null -> " · $reps reps"
                else -> ""
            }
            return "Próxima: $name · $label$target"
        }
        return "Última série feita · finalize o treino"
    }

    fun adjustRest(deltaSec: Int) = RestController.adjust(deltaSec)

    fun skipRest() = RestController.skip()

    fun discardWorkout() {
        skipRest()
        repo.updateData { it.copy(active = null) }
    }

    /** Finaliza o treino; retorna o id salvo ou null se nada foi concluido. */
    fun finishWorkout(updateRoutine: Boolean): String? {
        val w = d.active ?: return null
        skipRest()
        val cleaned = w.copy(
            endedAt = System.currentTimeMillis(),
            plannedSets = w.exercises.sumOf { ex -> ex.sets.count { it.type != SetType.WARMUP } },
            exercises = w.exercises.map { ex -> ex.copy(sets = ex.sets.filter { it.done }) }.filter { it.sets.isNotEmpty() },
        )
        if (cleaned.exercises.isEmpty()) {
            repo.updateData { it.copy(active = null) }
            return null
        }
        repo.updateData { a ->
            var routines = a.routines
            if (updateRoutine && w.routineId != null) {
                routines = routines.map { r ->
                    if (r.id != w.routineId) r else r.copy(exercises = w.exercises.map { ex ->
                        val old = r.exercises.firstOrNull { it.exerciseId == ex.exerciseId }
                        RoutineExercise(
                            exerciseId = ex.exerciseId,
                            // Carga e repetições fixadas na rotina continuam valendo
                            sets = ex.sets.mapIndexed { i, set -> old?.sets?.getOrNull(i)?.copy(type = set.type) ?: PlannedSet(type = set.type) },
                            restSeconds = ex.restSeconds,
                            notes = ex.notes,
                            supersetGroup = ex.supersetGroup,
                            repRange = ex.repRange,
                        )
                    })
                }
            }
            a.copy(active = null, workouts = a.workouts + cleaned, routines = routines)
        }
        if (s.healthConnectSync) sendToHealth(cleaned)
        _celebrations.tryEmit(Celebration.BIG)
        return cleaned.id
    }

    fun routineChanged(): Boolean {
        val w = d.active ?: return false
        val r = d.routines.firstOrNull { it.id == w.routineId } ?: return false
        if (r.exercises.map { it.exerciseId } != w.exercises.map { it.exerciseId }) return true
        return r.exercises.zip(w.exercises).any { (a, b) -> a.sets.size != b.sets.size }
    }

    /** Cria uma pasta com as rotinas do programa. */
    fun importProgram(p: Program) {
        var folder = p.name
        var n = 2
        while (folder in d.folders) folder = "${p.name} ($n)".also { n++ }
        val base = d.routines.size
        repo.updateData { a ->
            a.copy(
                folders = a.folders + folder,
                routines = a.routines + p.days.mapIndexed { i, day ->
                    Routine(name = day.name, folder = folder, notes = day.focus, exercises = day.exercises, colorIndex = (base + i) % 8)
                },
            )
        }
        _messages.tryEmit("${p.days.size} rotinas adicionadas na pasta \"$folder\"")
    }

    // ---------- Historico ----------

    fun updateWorkout(w: Workout) = repo.updateData { a -> a.copy(workouts = a.workouts.map { if (it.id == w.id) w else it }) }
    fun deleteWorkout(id: String) {
        repo.updateData { a -> a.copy(workouts = a.workouts.filterNot { it.id == id }) }
        if (s.healthConnectSync) viewModelScope.launch {
            runCatching { HealthSync.deleteWorkout(getApplication(), id) }
        }
    }

    // ---------- Agua ----------

    // ---------- Check-in e alimentação ----------

    fun saveCheckIn(c: CheckIn) = repo.updateData { a ->
        a.copy(checkIns = (a.checkIns.filterNot { it.day == c.day } + c).takeLast(120))
    }

    fun clearCheckInToday() = repo.updateData { a ->
        a.copy(checkIns = a.checkIns.filterNot { it.day == java.time.LocalDate.now().toEpochDay() })
    }

    fun addFood(f: FoodEntry) {
        repo.updateData { it.copy(food = (it.food + f.copy(id = newId(), date = System.currentTimeMillis())).takeLast(3000)) }
        toast("+${f.kcal} kcal · ${fmtNum(f.proteinG, 0)} g de proteína")
    }

    fun removeFood(id: String) = repo.updateData { a -> a.copy(food = a.food.filterNot { it.id == id }) }

    // ---------- Refeição por foto ----------

    /** Chave grátis do Gemini (Google AI Studio), guardada só no aparelho. */
    val visionKey = MutableStateFlow(ApiKeys.gemini(app))

    fun setVisionKey(key: String?) {
        ApiKeys.setGemini(getApplication(), key)
        visionKey.value = ApiKeys.gemini(getApplication())
    }

    val mealScan = MutableStateFlow<MealScan>(MealScan.Idle)
    private var mealPhoto: ByteArray? = null
    private var mealJob: Job? = null

    fun analyzeMeal(uri: android.net.Uri) {
        val app = getApplication<Application>()
        mealJob?.cancel()
        mealScan.value = MealScan.Loading(null)
        mealJob = viewModelScope.launch {
            val jpeg = withContext(Dispatchers.IO) { FoodVision.prepareJpeg(app, uri) }
            if (jpeg == null) {
                mealScan.value = MealScan.Failed("Não deu para abrir essa foto. Tente outra.", null, canRetry = false)
                return@launch
            }
            mealPhoto = jpeg
            runMealAnalysis(null)
        }
    }

    /** Analisa a mesma foto de novo, com a correção que a pessoa escreveu. */
    fun reanalyzeMeal(note: String?) {
        mealJob?.cancel()
        mealJob = viewModelScope.launch { runMealAnalysis(note) }
    }

    private suspend fun runMealAnalysis(note: String?) {
        val jpeg = mealPhoto ?: return
        val key = visionKey.value
        if (key == null) {
            mealScan.value = MealScan.Failed("Configure a chave grátis em Ajustes > Análise por foto.", jpeg, canRetry = false)
            return
        }
        mealScan.value = MealScan.Loading(jpeg)
        mealScan.value = try {
            val r = withContext(Dispatchers.IO) { FoodVision.analyze(key, jpeg, note) }
            if (!r.isFood || r.items.isEmpty()) MealScan.Failed("Não encontrei comida nesta foto. Tente uma foto mais de perto, de cima.", jpeg, canRetry = true)
            else MealScan.Done(r, jpeg)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: FoodVision.VisionException) {
            MealScan.Failed(e.message ?: "Não deu para analisar agora. Tente de novo.", jpeg, canRetry = true)
        } catch (e: Exception) {
            MealScan.Failed("Não deu para analisar agora. Tente de novo.", jpeg, canRetry = true)
        }
    }

    fun addMeal(name: String, items: List<FoodItem>) {
        if (items.isEmpty()) return
        addFood(items.toEntry(name.ifBlank { "Refeição" }))
        closeMealScan()
    }

    fun closeMealScan() {
        mealJob?.cancel()
        mealJob = null
        mealPhoto = null
        mealScan.value = MealScan.Idle
    }

    fun toggleCreatine() {
        val today = java.time.LocalDate.now().toEpochDay()
        repo.updateData { a ->
            val days = if (today in a.creatineDays) a.creatineDays - today else a.creatineDays + today
            // Guarda só o último ano
            a.copy(creatineDays = days.filter { it > today - 366 }.toSet())
        }
    }

    fun addWater(ml: Int) {
        if (ml <= 0) return
        val before = d.waterOn(java.time.LocalDate.now())
        repo.updateData { it.copy(water = it.water + WaterEntry(ml = ml)) }
        val goal = s.waterGoalMl
        if (before < goal && before + ml >= goal) {
            toast("Meta de água batida!")
            _celebrations.tryEmit(Celebration.WATER)
        }
    }

    fun removeWater(id: String) = repo.updateData { a -> a.copy(water = a.water.filterNot { it.id == id }) }

    fun undoWater() {
        val today = java.time.LocalDate.now()
        val last = d.water.lastOrNull { it.time.toLocalDate() == today } ?: return
        removeWater(last.id)
        toast("Removido ${fmtWater(last.ml)}")
    }

    // ---------- Health Connect ----------

    private fun sendToHealth(w: Workout) = viewModelScope.launch {
        val app = getApplication<Application>()
        runCatching {
            if (!HealthSync.hasPermissions(app)) error("sem permissão")
            HealthSync.writeWorkout(app, w) { exercise(it)?.name ?: it }
        }.onSuccess { _messages.tryEmit("Treino enviado ao Health Connect") }
            .onFailure { _messages.tryEmit("Não foi possível enviar ao Health Connect") }
    }

    fun sendLastWorkoutToHealth() {
        val w = d.workouts.maxByOrNull { it.startedAt }
        if (w == null) toast("Nenhum treino concluído ainda") else sendToHealth(w)
    }

    fun saveWorkoutAsRoutine(w: Workout) {
        val r = Routine(
            name = w.name,
            exercises = w.exercises.map { ex ->
                RoutineExercise(ex.exerciseId, ex.sets.map { PlannedSet(type = it.type) }, ex.restSeconds, ex.notes, ex.supersetGroup, ex.repRange)
            },
        )
        saveRoutine(r)
        _messages.tryEmit("Rotina \"${r.name}\" criada")
    }

    // ---------- Corpo ----------

    fun saveBody(e: BodyEntry) = repo.updateData { a ->
        val exists = a.body.any { it.id == e.id }
        a.copy(body = (if (exists) a.body.map { if (it.id == e.id) e else it } else a.body + e).sortedBy { it.date })
    }

    fun deleteBody(id: String) = repo.updateData { a -> a.copy(body = a.body.filterNot { it.id == id }) }

    // ---------- Configuracoes ----------

    fun updateSettings(block: (Settings) -> Settings) = repo.updateSettings(block)

    fun exportJson() = repo.exportJson()
    fun importJson(text: String): Boolean = runCatching { repo.importJson(text) }.isSuccess
    fun resetAll() { skipRest(); repo.resetAll() }

    fun toast(msg: String) { _messages.tryEmit(msg) }

    // ---------- Haptica ----------

    private fun vibrator(): Vibrator? {
        val ctx = getApplication<Application>()
        return if (Build.VERSION.SDK_INT >= 31) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun vibrate(ms: Long) = runCatching {
        vibrator()?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    fun flush() = repo.flush()
}
