package com.kgrow.app.ui.screens

import com.kgrow.app.ui.open
import com.kgrow.app.ui.closeIfStillOn
import com.kgrow.app.ui.back
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import com.kgrow.app.AppViewModel
import com.kgrow.app.rest.RestTimer
import com.kgrow.app.data.*
import com.kgrow.app.ui.Routes
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing
import com.kgrow.app.ui.theme.TagColors
import kotlinx.coroutines.delay

fun parseNum(s: String): Double? = s.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val rest by vm.rest.collectAsStateWithLifecycle()
    val w = data.active
    val cycle = remember(data.workouts, settings) { Periodization.current(data.workouts, settings) }
    val deloadWorkout = w?.isDeload == true
    val rirAdjust: (String) -> String = { r -> if (deloadWorkout) "3–4" else Periodization.shiftRir(r, cycle.rirOffset) }
    val sp = LocalSpacing.current

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(250) } }

    var showPicker by remember { mutableStateOf(false) }
    var replaceTarget by remember { mutableStateOf<String?>(null) }
    var restSound by remember { mutableStateOf(false) }
    var showFinish by remember { mutableStateOf(false) }
    var showDiscard by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var restDialogFor by remember { mutableStateOf<WorkoutExercise?>(null) }
    var notesFor by remember { mutableStateOf<WorkoutExercise?>(null) }
    var showPlates by remember { mutableStateOf<Double?>(null) }
    var smartSwapFor by remember { mutableStateOf<WorkoutExercise?>(null) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = rememberCoroutineScope()

    if (w == null) {
        LaunchedEffect(Unit) { nav.closeIfStillOn(Routes.WORKOUT) }
        return
    }

    val recentIds = remember(data.workouts) {
        data.workouts.sortedByDescending { it.startedAt }.flatMap { it.exercises.map { e -> e.exerciseId } }.distinct()
    }
    val doneSets = w.exercises.sumOf { e -> e.sets.count { it.done } }
    val totalSets = w.exercises.sumOf { it.sets.size }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // A lista corre por trás da barra de navegação transparente e termina acima dela
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = { nav.back() }) { Icon(Icons.Default.KeyboardArrowDown, "Minimizar") } },
                title = {
                    Column(Modifier.clickable { showRename = true }) {
                        Text(w.name, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                        Text(fmtDuration(w.durationMillis(now)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                },
                actions = {
                    // Em tela estreita o nome do treino fica com o espaço; as anilhas seguem no menu de cada série
                    if (LocalConfiguration.current.screenWidthDp >= 380) IconButton(onClick = { showPlates = 60.0 }) { Icon(Icons.Outlined.Calculate, "Calculadora de anilhas") }
                    IconButton(onClick = { vm.startRest("Descanso", settings.defaultRest) }) { Icon(Icons.Outlined.Timer, "Timer") }
                    Button(onClick = { showFinish = true }, contentPadding = PaddingValues(horizontal = 16.dp), modifier = Modifier.padding(end = 8.dp)) {
                        Text("Concluir")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            // progresso geral
            val progress by androidx.compose.animation.core.animateFloatAsState(
                if (totalSets == 0) 0f else doneSets / totalSets.toFloat(),
                androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 120f), label = "progresso",
            )
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                drawStopIndicator = {},
            )
            AnimatedVisibility(rest != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                rest?.let { RestCard(it, now, vm) { restSound = true } }
            }
            val nextUp = remember(w.exercises, data.workouts) { nextSetOf(w, vm, settings) }
            NextUpBanner(if (rest == null) nextUp?.first else null, nextUp?.second) {
                val i = nextUp?.third ?: return@NextUpBanner
                scope.launch { listState.animateScrollToItem(1 + i) }
            }
            FadingList(
                Modifier.fillMaxSize().imePadding(),
                state = listState,
                contentPadding = PaddingValues(
                    start = sp.screen, end = sp.screen, top = 12.dp,
                    bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(sp.gap),
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Volume", settings.fmtVolume(w.volume(settings.countWarmupInVolume)), Modifier.weight(1f), Icons.Outlined.FitnessCenter)
                        StatTile("Séries", "$doneSets/$totalSets", Modifier.weight(1f), Icons.Outlined.Layers)
                    }
                }
                if (w.exercises.isEmpty()) item {
                    EmptyState(Icons.Outlined.FitnessCenter, "Treino vazio", "Adicione exercícios para começar a registrar suas séries.")
                }
                items(w.exercises, key = { it.id }) { ex ->
                    val idx = w.exercises.indexOf(ex)
                    val next = w.exercises.getOrNull(idx + 1)
                    val linkedNext = ex.supersetGroup != null && next?.supersetGroup == ex.supersetGroup
                    Box(Modifier.animateItem(fadeInSpec = tween(220), placementSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f), fadeOutSpec = tween(180))) {
                    ActiveExerciseCard(
                        vm = vm, ex = ex, data = data, settings = settings,
                        isLast = idx == w.exercises.lastIndex, isFirst = idx == 0, linkedNext = linkedNext,
                        onOpen = { nav.open(Routes.exercise(ex.exerciseId)) },
                        onReplace = { smartSwapFor = ex },
                        onRest = { restDialogFor = ex },
                        onNotes = { notesFor = ex },
                        onPlates = { kg -> showPlates = kg },
                        rirAdjust = rirAdjust, deload = deloadWorkout,
                    )
                    }
                }
                item {
                    Button(
                        onClick = { showPicker = true },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.primary),
                    ) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Adicionar exercício") }
                }
                item {
                    OutlinedTextField(
                        value = w.notes, onValueChange = vm::setActiveNotes,
                        label = { Text("Notas do treino") },
                        modifier = Modifier.fillMaxWidth(), minLines = 2,
                    )
                }
                item {
                    TextButton(onClick = { showDiscard = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Descartar treino", color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(80.dp))
                }
            }
        }
    }

    if (showPicker || replaceTarget != null) {
        ExercisePickerDialog(
            exercises = vm.allExercises(data),
            favorites = data.favoriteExercises,
            recentIds = recentIds,
            multiSelect = replaceTarget == null,
            title = if (replaceTarget != null) "Substituir exercício" else "Adicionar exercícios",
            onDismiss = { showPicker = false; replaceTarget = null },
            onPicked = { ids ->
                val target = replaceTarget
                if (target != null) vm.smartReplace(target, ids.first(), noEquipment = false) else vm.addExercisesToActive(ids)
                showPicker = false; replaceTarget = null
            },
        )
    }
    if (showRename) TextInputDialog("Nome do treino", w.name, "Nome", onConfirm = vm::renameActive, onDismiss = { showRename = false })
    if (showDiscard) ConfirmDialog(
        "Descartar treino?", "Tudo que foi registrado neste treino será perdido.", "Descartar",
        onConfirm = { vm.discardWorkout(); nav.popBackStack() }, onDismiss = { showDiscard = false }, destructive = true,
    )
    restDialogFor?.let { ex ->
        RestPickerDialog(
            current = vm.restFor(ex.exerciseId, ex.restSeconds),
            onPick = { sec -> vm.setExerciseRestActive(ex.id, sec); vm.setExerciseRest(ex.exerciseId, sec) },
            onDismiss = { restDialogFor = null },
        )
    }
    notesFor?.let { ex ->
        var text by remember(ex.id) { mutableStateOf(ex.notes) }
        AlertDialog(
            onDismissRequest = { notesFor = null },
            title = { Text("Notas") },
            text = { OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), minLines = 3, placeholder = { Text("Ex.: banco no 3, pegada fechada") }) },
            confirmButton = { TextButton(onClick = { vm.setExerciseNotesActive(ex.id, text); notesFor = null }) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { notesFor = null }) { Text("Cancelar") } },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
    showPlates?.let { kg -> PlateCalculatorDialog(settings, kg) { showPlates = null } }
    smartSwapFor?.let { ex ->
        val name = vm.exercise(ex.exerciseId, data)?.name ?: "exercício"
        val options = remember(ex.exerciseId, settings.gymEquipment, settings.unavailableExercises) { vm.substitutesFor(ex.exerciseId) }
        SmartSwapDialog(
            exerciseName = name,
            suggestions = options,
            onPick = { id, noEquipment -> vm.smartReplace(ex.id, id, noEquipment); smartSwapFor = null },
            onBrowse = { replaceTarget = ex.id; smartSwapFor = null },
            onDismiss = { smartSwapFor = null },
        )
    }
    if (restSound) RestSoundSheet(settings, vm::updateSettings) { restSound = false }
    if (showFinish) FinishDialog(vm, w, settings, onDismiss = { showFinish = false }) { updateRoutine ->
        showFinish = false
        val id = vm.finishWorkout(updateRoutine)
        nav.popBackStack()
        if (id != null) nav.navigate(Routes.workoutDetail(id)) { launchSingleTop = true }
        else vm.toast("Nenhuma série concluída — treino descartado")
    }
}

@Composable
private fun RestCard(r: RestTimer, now: Long, vm: AppViewModel, onSound: () -> Unit) {
    val left = ((r.endsAt - now) / 1000.0).coerceAtLeast(0.0)
    val sec = kotlin.math.ceil(left).toInt()
    val progress = (left / r.total).toFloat().coerceIn(0f, 1f)
    val scheme = MaterialTheme.colorScheme
    // Nos 3 segundos finais o número pulsa junto com os toques
    val pulse = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(sec) {
        if (sec in 1..3) {
            pulse.snapTo(1.16f)
            pulse.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 200f))
        } else pulse.snapTo(1f)
    }
    Surface(
        color = scheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(88.dp).drawBehind {
                    val w = 5.dp.toPx()
                    val box = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
                    val at = androidx.compose.ui.geometry.Offset(w / 2, w / 2)
                    val line = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawArc(scheme.surfaceContainerHighest, -90f, 360f, false, at, box, style = line)
                    if (progress > 0f) drawArc(scheme.primary, -90f, 360f * progress, false, at, box, style = line)
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    fmtSeconds(sec), maxLines = 1, softWrap = false,
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier.graphicsLayer { scaleX = pulse.value; scaleY = pulse.value },
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Descanso", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    IconButton(onClick = onSound, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.AutoMirrored.Outlined.VolumeUp, "Som do descanso", Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                    }
                }
                // No mesmo exercício o nome sobra: o que importa ver é o peso da próxima série
                val sub = r.next.removePrefix("Próxima: ").removePrefix("${r.exerciseName} · ").ifBlank { r.exerciseName }.replaceFirstChar { it.uppercase() }
                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val pad = PaddingValues(horizontal = 4.dp)
                    FilledTonalButton(onClick = { vm.adjustRest(-15) }, contentPadding = pad, modifier = Modifier.weight(1f).height(36.dp)) { Text("−15", maxLines = 1) }
                    FilledTonalButton(onClick = { vm.adjustRest(15) }, contentPadding = pad, modifier = Modifier.weight(1f).height(36.dp)) { Text("+15", maxLines = 1) }
                    Button(onClick = vm::skipRest, contentPadding = pad, modifier = Modifier.weight(1.2f).height(36.dp)) { Text("Pular", maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun ActiveExerciseCard(
    vm: AppViewModel,
    ex: WorkoutExercise,
    data: AppData,
    settings: Settings,
    isFirst: Boolean,
    isLast: Boolean,
    linkedNext: Boolean,
    onOpen: () -> Unit,
    onReplace: () -> Unit,
    onRest: () -> Unit,
    onNotes: () -> Unit,
    onPlates: (Double) -> Unit,
    rirAdjust: (String) -> String = { it },
    deload: Boolean = false,
) {
    val info = vm.exercise(ex.exerciseId, data)
    val type = info?.type ?: ExerciseType.WEIGHT_REPS
    val previous = remember(ex.exerciseId, data.workouts) { previousSets(ex.exerciseId, data.workouts) }
    var menu by remember { mutableStateOf(false) }
    val groupColor = ex.supersetGroup?.let { TagColors[it % TagColors.size] }
    val permanentNote = data.exerciseNotes[ex.exerciseId]

    Column {
        AppCard(padding = 0.dp) {
            // Faixa colorada na lateral marca os exercícios do mesmo superset
            Row(Modifier.drawBehind { groupColor?.let { drawRect(it, size = size.copy(width = 4.dp.toPx())) } }) {
                Column(Modifier.animateContentSize(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 400f)).padding(vertical = 12.dp)) {
                    Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically) {
                            AnimatedContent(
                                info, label = "troca",
                                transitionSpec = { (scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 400f), 0.6f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.6f) + fadeOut()) },
                            ) { ExerciseAvatar(it, 40.dp) }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(info?.name ?: "Exercício removido", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, maxLines = 2)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                                    if (groupColor != null) Pill("Superset", color = groupColor.copy(alpha = 0.18f), textColor = groupColor)
                                    if (ex.repRange.isNotBlank()) Pill("${ex.repRange} reps")
                                    Pill("⏱ ${fmtSeconds(vm.restFor(ex.exerciseId, ex.restSeconds))}", modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape).clickable(onClick = onRest))
                                }
                            }
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Opções") }
                            DropdownMenu(menu, { menu = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                DropdownMenuItem(text = { Text("Notas") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.Notes, null) }, onClick = { menu = false; onNotes() })
                                DropdownMenuItem(text = { Text("Tempo de descanso") }, leadingIcon = { Icon(Icons.Outlined.Timer, null) }, onClick = { menu = false; onRest() })
                                DropdownMenuItem(text = { Text("Substituir") }, leadingIcon = { Icon(Icons.Default.SwapHoriz, null) }, onClick = { menu = false; onReplace() })
                                if (!isLast) DropdownMenuItem(
                                    text = { Text(if (linkedNext) "Desfazer superset" else "Superset com o próximo") },
                                    leadingIcon = { Icon(Icons.Default.Link, null) },
                                    onClick = { menu = false; vm.toggleSuperset(ex.id) },
                                )
                                if (!isFirst) DropdownMenuItem(text = { Text("Mover para cima") }, leadingIcon = { Icon(Icons.Default.ArrowUpward, null) }, onClick = { menu = false; vm.moveExercise(ex.id, -1) })
                                if (!isLast) DropdownMenuItem(text = { Text("Mover para baixo") }, leadingIcon = { Icon(Icons.Default.ArrowDownward, null) }, onClick = { menu = false; vm.moveExercise(ex.id, 1) })
                                DropdownMenuItem(
                                    text = { Text("Remover", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = { menu = false; vm.removeExercise(ex.id) },
                                )
                            }
                        }
                    }
                    if (!permanentNote.isNullOrBlank()) NoteLine(permanentNote, pinned = true)
                    if (ex.notes.isNotBlank()) NoteLine(ex.notes, pinned = false)
                    if (settings.hypertrophyCoach && info != null) CoachStrip(info, data.workouts, settings, rirAdjust, deload, ex) { vm.applySuggestion(ex.id, it) }

                    Spacer(Modifier.height(8.dp))
                    SetHeader(type, settings)
                    var normalIndex = 0
                    // A pergunta do esforço acompanha a última série feita; as anteriores já serviram para acertar o peso
                    val asked = if (settings.askEffort && type.usesReps) ex.sets.lastOrNull { it.done && it.type != SetType.WARMUP }?.takeIf { it.type == SetType.NORMAL }?.id else null
                    ex.sets.forEachIndexed { i, set ->
                        val label = if (set.type == SetType.NORMAL) "${++normalIndex}" else set.type.short
                        val prev = matchingPrevious(ex.sets, i, previous)
                        key(set.id) {
                            Column(Modifier.popIn()) {
                                SetRow(vm, ex, set, label, prev, type, settings, onPlates)
                                AnimatedVisibility(set.id == asked, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                                    EffortBar(set.effort, Autoload.explain(ex, set, settings).takeIf { settings.hypertrophyCoach }, { vm.markEffort(ex.id, set.id, it) })
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = { vm.addSet(ex.id) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    ) { Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Adicionar série") }
                }
            }
        }
        if (linkedNext && groupColor != null) {
            Box(Modifier.padding(start = 28.dp).width(3.dp).height(12.dp).background(groupColor))
        }
    }
}

@Composable
private fun NoteLine(text: String, pinned: Boolean) {
    Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp), verticalAlignment = Alignment.Top) {
        Icon(if (pinned) Icons.Outlined.PushPin else Icons.AutoMirrored.Filled.Notes, null, Modifier.size(14.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val colSet = 34.dp
private val colCheck = 40.dp

@Composable
private fun SetHeader(type: ExerciseType, settings: Settings) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        val st = MaterialTheme.typography.labelSmall
        val c = MaterialTheme.colorScheme.onSurfaceVariant
        FitText("SÉRIE", Modifier.width(colSet), style = st, color = c, textAlign = TextAlign.Center)
        if (settings.showPrevious) FitText("ANTERIOR", Modifier.weight(1.3f), style = st, color = c, textAlign = TextAlign.Center)
        if (type.usesWeight) Text(if (type == ExerciseType.WEIGHTED_BODYWEIGHT) "+${settings.unit.label.uppercase()}" else settings.unit.label.uppercase(), Modifier.weight(1f), style = st, color = c, textAlign = TextAlign.Center)
        if (type.usesDistance) Text("KM", Modifier.weight(1f), style = st, color = c, textAlign = TextAlign.Center)
        if (type.usesReps) Text("REPS", Modifier.weight(1f), style = st, color = c, textAlign = TextAlign.Center)
        if (type.usesDuration) Text(if (type == ExerciseType.DURATION) "SEG" else "MIN", Modifier.weight(1f), style = st, color = c, textAlign = TextAlign.Center)
        if (settings.showRpe) Text("RPE", Modifier.width(48.dp), style = st, color = c, textAlign = TextAlign.Center)
        Spacer(Modifier.width(colCheck))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetRow(
    vm: AppViewModel,
    ex: WorkoutExercise,
    set: WorkoutSet,
    label: String,
    prev: WorkoutSet?,
    type: ExerciseType,
    settings: Settings,
    onPlates: (Double) -> Unit,
) {
    val sp = LocalSpacing.current
    var typeMenu by remember { mutableStateOf(false) }
    val dismiss = rememberSwipeToDismissBoxState(confirmValueChange = {
        if (it == SwipeToDismissBoxValue.EndToStart) { vm.removeSet(ex.id, set.id); true } else false
    })
    val rowBg by animateColorAsState(
        if (set.done) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f) else Color.Transparent, tween(320), label = "rowBg",
    )
    val checkBg by animateColorAsState(
        if (set.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest, tween(220), label = "checkBg",
    )
    val checkScale = remember { Animatable(1f) }
    LaunchedEffect(set.done) {
        if (set.done) {
            checkScale.snapTo(0.6f)
            checkScale.animateTo(1f, spring(dampingRatio = 0.32f, stiffness = 500f))
        }
    }

    SwipeToDismissBox(
        state = dismiss,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.error).padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Icon(Icons.Default.Delete, "Excluir", tint = MaterialTheme.colorScheme.onError) }
        },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .background(rowBg)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // tipo da serie
            Box(Modifier.width(colSet)) {
                val tColor = when (set.type) {
                    SetType.WARMUP -> Color(0xFFFFB347)
                    SetType.DROP -> Color(0xFF38BDF8)
                    SetType.FAILURE -> Color(0xFFFF5C5C)
                    SetType.NORMAL -> MaterialTheme.colorScheme.onSurface
                }
                Box(
                    Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (set.type == SetType.NORMAL) MaterialTheme.colorScheme.surfaceContainerHighest else tColor.copy(alpha = 0.18f))
                        .clickable { typeMenu = true },
                    contentAlignment = Alignment.Center,
                ) { Text(label, fontWeight = FontWeight.Black, color = tColor, fontSize = 14.sp) }
                DropdownMenu(typeMenu, { typeMenu = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    SetType.entries.forEach { t ->
                        DropdownMenuItem(
                            text = { Text(t.label) },
                            leadingIcon = { Text(t.short.ifEmpty { "#" }, fontWeight = FontWeight.Black) },
                            onClick = { typeMenu = false; vm.updateSet(ex.id, set.id) { it.copy(type = t) } },
                        )
                    }
                    if (type.usesWeight && (set.weight ?: 0.0) > 0) DropdownMenuItem(
                        text = { Text("Calcular anilhas") }, leadingIcon = { Icon(Icons.Outlined.Calculate, null) },
                        onClick = { typeMenu = false; onPlates(set.weight ?: 0.0) },
                    )
                    DropdownMenuItem(
                        text = { Text("Excluir série", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { typeMenu = false; vm.removeSet(ex.id, set.id) },
                    )
                }
            }
            // anterior
            if (settings.showPrevious) {
                FitText(
                    prev?.let { settings.describeSet(it, type) } ?: "—",
                    modifier = Modifier.weight(1.3f).clip(MaterialTheme.shapes.small).clickable(enabled = prev != null) {
                        prev?.let { p -> vm.updateSet(ex.id, set.id) { it.copy(weight = p.weight, reps = p.reps, durationSec = p.durationSec, distanceKm = p.distanceKm) } }
                    }.padding(vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            val cellMod = Modifier.padding(horizontal = 3.dp)
            if (type.usesWeight) {
                NumberCell(
                    value = set.weight?.let { fmtNum(settings.toDisplay(it)) } ?: "",
                    onValueChange = { v -> vm.updateSet(ex.id, set.id) { it.copy(weight = parseNum(v)?.let(settings::fromDisplay)) } },
                    placeholder = prev?.weight?.let { fmtNum(settings.toDisplay(it)) } ?: "0",
                    modifier = cellMod.weight(1f), highlighted = set.done, height = sp.row - 6.dp,
                )
            }
            if (type.usesDistance) {
                NumberCell(
                    value = set.distanceKm?.let { fmtNum(it) } ?: "",
                    onValueChange = { v -> vm.updateSet(ex.id, set.id) { it.copy(distanceKm = parseNum(v)) } },
                    placeholder = prev?.distanceKm?.let { fmtNum(it) } ?: "0",
                    modifier = cellMod.weight(1f), highlighted = set.done, height = sp.row - 6.dp,
                )
            }
            if (type.usesReps) {
                NumberCell(
                    value = set.reps?.toString() ?: "",
                    onValueChange = { v -> vm.updateSet(ex.id, set.id) { it.copy(reps = v.toIntOrNull()) } },
                    placeholder = prev?.reps?.toString() ?: ex.repRange.substringAfterLast('-').ifBlank { "0" },
                    modifier = cellMod.weight(1f), decimal = false, highlighted = set.done, height = sp.row - 6.dp,
                )
            }
            if (type.usesDuration) {
                val isMin = type == ExerciseType.DISTANCE_DURATION
                NumberCell(
                    value = set.durationSec?.let { if (isMin) fmtNum(it / 60.0) else it.toString() } ?: "",
                    onValueChange = { v ->
                        vm.updateSet(ex.id, set.id) { it.copy(durationSec = parseNum(v)?.let { n -> if (isMin) (n * 60).toInt() else n.toInt() }) }
                    },
                    placeholder = prev?.durationSec?.let { if (isMin) fmtNum(it / 60.0) else it.toString() } ?: "0",
                    modifier = cellMod.weight(1f), decimal = isMin, highlighted = set.done, height = sp.row - 6.dp,
                )
            }
            if (settings.showRpe) {
                NumberCell(
                    value = set.rpe?.let { fmtNum(it) } ?: "",
                    onValueChange = { v -> vm.updateSet(ex.id, set.id) { it.copy(rpe = parseNum(v)?.coerceIn(1.0, 10.0), effort = null) } },
                    placeholder = "–",
                    modifier = cellMod.width(48.dp), highlighted = set.done, height = sp.row - 6.dp,
                )
            }
            // check
            Box(
                Modifier.padding(start = 4.dp).size(colCheck - 4.dp)
                    .graphicsLayer { scaleX = checkScale.value; scaleY = checkScale.value }
                    .clip(RoundedCornerShape(10.dp))
                    .background(checkBg)
                    .clickable { vm.toggleSetDone(ex.id, set.id) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Check, if (set.done) "Série feita, toque para desmarcar" else "Concluir série", tint = if (set.done) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun RestPickerDialog(current: Int, onPick: (Int?) -> Unit, onDismiss: () -> Unit) {
    val options = listOf(0, 30, 45, 60, 75, 90, 105, 120, 150, 180, 240, 300)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tempo de descanso") },
        text = {
            Column {
                Text("Vale para este exercício nos próximos treinos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                options.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        row.forEach { sec ->
                            AppChip(
                                selected = sec == current,
                                onClick = { onPick(sec); onDismiss() },
                                label = { Text(if (sec == 0) "Off" else fmtSeconds(sec), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(null); onDismiss() }) { Text("Usar padrão") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Composable
private fun FinishDialog(vm: AppViewModel, w: Workout, settings: Settings, onDismiss: () -> Unit, onFinish: (Boolean) -> Unit) {
    val pending = w.exercises.sumOf { e -> e.sets.count { !it.done } }
    val changed = remember { vm.routineChanged() }
    var updateRoutine by remember { mutableStateOf(true) }
    if (!settings.confirmFinish && pending == 0 && !changed) {
        LaunchedEffect(Unit) { onFinish(false) }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.EmojiEvents, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Concluir treino?") },
        text = {
            Column {
                Text("${fmtDurationShort(w.durationMillis())} · ${settings.fmtVolume(w.volume(settings.countWarmupInVolume))} · ${plural(w.setCount(), "série", "séries")}")
                if (pending > 0) {
                    Spacer(Modifier.height(8.dp))
                    Text("$pending ${if (pending == 1) "série não concluída será descartada" else "séries não concluídas serão descartadas"}.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (changed) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { updateRoutine = !updateRoutine }) {
                        Checkbox(updateRoutine, { updateRoutine = it })
                        Text("Atualizar a rotina com as mudanças deste treino")
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onFinish(changed && updateRoutine) }) { Text("Concluir") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Voltar") } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Composable
fun PlateCalculatorDialog(settings: Settings, initialKg: Double, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(fmtNum(settings.toDisplay(initialKg))) }
    val totalKg = parseNum(text)?.let(settings::fromDisplay) ?: 0.0
    val (plates, rest) = platesPerSide(totalKg, settings.barWeight, settings.plates)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Calculadora de anilhas") },
        text = {
            Column {
                OutlinedTextField(
                    text, { text = it }, label = { Text("Peso total (${settings.unit.label})") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text("Barra: ${settings.fmtWeight(settings.barWeight)} · por lado:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                PlateVisual(plates)
                Spacer(Modifier.height(12.dp))
                if (plates.isEmpty()) Text("Só a barra.", style = MaterialTheme.typography.bodyMedium)
                else Text(plates.groupBy { it }.entries.joinToString("  ·  ") { "${it.value.size}× ${settings.fmtWeight(it.key)}" }, style = MaterialTheme.typography.titleSmall)
                if (rest > 0.01) Text("Faltam ${settings.fmtWeight(rest)} para fechar o peso exato.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Composable
fun PlateVisual(plates: List<Double>) {
    val maxP = plates.maxOrNull() ?: 25.0
    val thick = (170 / plates.size.coerceAtLeast(1)).coerceIn(5, 12).dp
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(90.dp)) {
        Box(Modifier.width(40.dp).height(10.dp).background(MaterialTheme.colorScheme.outline))
        Box(Modifier.width(8.dp).height(26.dp).background(MaterialTheme.colorScheme.outline))
        plates.forEach { p ->
            val h = (40 + 50 * (p / maxP.coerceAtLeast(25.0))).dp
            val c = when {
                p >= 25 -> Color(0xFFFF5C5C)
                p >= 20 -> Color(0xFF38BDF8)
                p >= 15 -> Color(0xFFFFD43B)
                p >= 10 -> Color(0xFF4ADE80)
                p >= 5 -> Color(0xFFE5E5E5)
                else -> Color(0xFF9CA3AF)
            }
            Box(Modifier.padding(horizontal = 1.dp).width(thick).height(h).clip(RoundedCornerShape(3.dp)).background(c))
        }
        Box(Modifier.weight(1f).height(10.dp).background(MaterialTheme.colorScheme.outline))
    }
}

/** Próxima série pendente: texto principal, detalhe (carga e reps) e posição do exercício na lista. */
private fun nextSetOf(w: Workout, vm: AppViewModel, s: Settings): Triple<String, String, Int>? {
    w.exercises.forEachIndexed { i, ex ->
        val work = ex.sets.filter { it.type != SetType.WARMUP }
        val idx = ex.sets.indexOfFirst { !it.done }
        if (idx < 0) return@forEachIndexed
        val set = ex.sets[idx]
        val name = vm.exercise(ex.exerciseId)?.name ?: return@forEachIndexed
        val label = if (set.type == SetType.WARMUP) "aquecimento" else "série ${work.indexOf(set) + 1} de ${work.size}"
        val load = buildString {
            if ((set.weight ?: 0.0) > 0) append(s.fmtWeight(set.weight ?: 0.0))
            if (set.reps != null) { if (isNotEmpty()) append(" × "); append("${set.reps} reps") }
            if (ex.repRange.isNotBlank()) { if (isNotEmpty()) append(" · "); append("faixa ${ex.repRange}") }
        }
        return Triple("Próximo: $name · $label", load, i)
    }
    return null
}
