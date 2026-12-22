package com.kgrow.app.ui.screens

import com.kgrow.app.ui.open
import androidx.compose.runtime.saveable.rememberSaveable
import com.kgrow.app.ui.back
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.Routes
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing
import com.kgrow.app.ui.theme.TagColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    var newFolder by remember { mutableStateOf(false) }
    var renameFolder by remember { mutableStateOf<String?>(null) }
    var deleteFolder by remember { mutableStateOf<String?>(null) }
    var deleteRoutine by remember { mutableStateOf<Routine?>(null) }
    val collapsed = remember { mutableStateListOf<String>() }

    val groups = remember(data.routines, data.folders) {
        val known = data.folders + data.routines.map { it.folder }.filter { it.isNotBlank() && it !in data.folders }.distinct()
        known.map { f -> f to data.routines.filter { it.folder == f } } +
            listOf("" to data.routines.filter { it.folder.isBlank() })
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TabHeader("Treinos") { IconButton(onClick = { newFolder = true }) { Icon(Icons.Outlined.CreateNewFolder, "Nova pasta") } }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.open(Routes.routine("new")) },
                icon = { Icon(Icons.Default.Add, null) }, text = { Text("Nova rotina") },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(bottom = LocalBottomInset.current),
            )
        },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, bottom = 88.dp + LocalBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(sp.gap)) {
                    QuickAction(Icons.Default.Add, "Treino vazio", Modifier.weight(1f)) {
                        vm.startEmptyWorkout(); nav.open(Routes.WORKOUT)
                    }
                    QuickAction(Icons.Outlined.History, "Histórico", Modifier.weight(1f)) { nav.open(Routes.HISTORY) }
                }
            }
            item {
                AppCard(onClick = { nav.open(Routes.PROGRAMS) }, color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Outlined.AutoAwesome)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Programas prontos", style = MaterialTheme.typography.titleMedium)
                            Text("Hipertrofia 3, 4 ou 5 dias · Shape em V", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            groups.forEach { (folder, routines) ->
                if (folder.isBlank() && routines.isEmpty()) return@forEach
                item(key = "folder_$folder") {
                    val isCollapsed = folder in collapsed
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                            .clickable { if (isCollapsed) collapsed.remove(folder) else collapsed.add(folder) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (isCollapsed) Icons.Default.ChevronRight else Icons.Default.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            (if (folder.isBlank()) "Sem pasta" else folder) + " (${routines.size})",
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (folder.isNotBlank()) {
                            var menu by remember { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreHoriz, "Opções da pasta") }
                                DropdownMenu(menu, { menu = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                    DropdownMenuItem(text = { Text("Renomear") }, onClick = { menu = false; renameFolder = folder })
                                    DropdownMenuItem(text = { Text("Excluir pasta") }, onClick = { menu = false; deleteFolder = folder })
                                }
                            }
                        }
                    }
                }
                if (folder !in collapsed) {
                    if (routines.isEmpty()) item(key = "empty_$folder") {
                        Text("Nenhuma rotina nesta pasta", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 30.dp))
                    }
                    items(routines, key = { it.id }) { r ->
                        RoutineCard(
                            vm, r, data,
                            onStart = { vm.startRoutine(r); nav.open(Routes.WORKOUT) },
                            onEdit = { nav.open(Routes.routine(r.id)) },
                            onDuplicate = { vm.duplicateRoutine(r.id) },
                            onDelete = { deleteRoutine = r },
                            onMove = { vm.moveRoutine(r.id, it) },
                            canStart = data.active == null,
                        )
                    }
                }
            }
            if (data.routines.isEmpty()) item {
                EmptyState(Icons.Outlined.FitnessCenter, "Sem rotinas", "Crie rotinas para iniciar treinos com um toque.")
            }
        }
    }

    if (newFolder) TextInputDialog("Nova pasta", "", "Nome da pasta", onConfirm = vm::addFolder, onDismiss = { newFolder = false })
    renameFolder?.let { f -> TextInputDialog("Renomear pasta", f, "Nome", onConfirm = { vm.renameFolder(f, it) }, onDismiss = { renameFolder = null }) }
    deleteFolder?.let { f ->
        ConfirmDialog("Excluir pasta?", "As rotinas de \"$f\" não serão apagadas, só ficarão sem pasta.", "Excluir",
            onConfirm = { vm.deleteFolder(f) }, onDismiss = { deleteFolder = null }, destructive = true)
    }
    deleteRoutine?.let { r ->
        ConfirmDialog("Excluir rotina?", "\"${r.name}\" será removida. O histórico de treinos continua salvo.", "Excluir",
            onConfirm = { vm.deleteRoutine(r.id) }, onDismiss = { deleteRoutine = null }, destructive = true)
    }
}

@Composable
private fun QuickAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    AppCard(modifier, onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, size = 34.dp)
            Spacer(Modifier.width(10.dp))
            FitText(label, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun RoutineCard(
    vm: AppViewModel, r: Routine, data: AppData,
    onStart: () -> Unit, onEdit: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit, onMove: (Int) -> Unit,
    canStart: Boolean,
) {
    var menu by remember { mutableStateOf(false) }
    val color = TagColors[r.colorIndex % TagColors.size]
    AppCard(onClick = onEdit, modifier = Modifier.animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(10.dp))
            Text(r.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1)
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Opções") }
                DropdownMenu(menu, { menu = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    DropdownMenuItem(text = { Text("Editar") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, onClick = { menu = false; onEdit() })
                    DropdownMenuItem(text = { Text("Duplicar") }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) }, onClick = { menu = false; onDuplicate() })
                    DropdownMenuItem(text = { Text("Mover para cima") }, leadingIcon = { Icon(Icons.Default.ArrowUpward, null) }, onClick = { menu = false; onMove(-1) })
                    DropdownMenuItem(text = { Text("Mover para baixo") }, leadingIcon = { Icon(Icons.Default.ArrowDownward, null) }, onClick = { menu = false; onMove(1) })
                    DropdownMenuItem(
                        text = { Text("Excluir", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
        Text(
            r.exercises.mapNotNull { vm.exercise(it.exerciseId, data)?.name }.joinToString(", ").ifBlank { "Sem exercícios" },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2,
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                plural(r.exercises.size, "exercício", "exercícios") + " · " + plural(r.exercises.sumOf { it.sets.size }, "série", "séries") +
                    (r.lastUsedAt?.let { " · ${fmtShort(it)}" } ?: ""),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onStart, enabled = canStart && r.exercises.isNotEmpty(), contentPadding = PaddingValues(horizontal = 18.dp)) {
                Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Iniciar")
            }
        }
    }
}

private val RoutineSaver = androidx.compose.runtime.saveable.Saver<Routine, String>(
    save = { kotlinx.serialization.json.Json.encodeToString(Routine.serializer(), it) },
    restore = { kotlinx.serialization.json.Json.decodeFromString(Routine.serializer(), it) },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineEditorScreen(vm: AppViewModel, nav: NavHostController, id: String) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val original = remember(id) { data.routines.firstOrNull { it.id == id } }
    // Guardada como texto: girar a tela ou trocar de app no meio da edição não perde o que foi feito
    var routine by rememberSaveable(id, key = "rotina-$id", stateSaver = RoutineSaver) { mutableStateOf(original ?: Routine(name = "", colorIndex = data.routines.size % TagColors.size)) }
    var showPicker by remember { mutableStateOf(false) }
    var replaceIdx by remember { mutableStateOf<Int?>(null) }
    var restIdx by remember { mutableStateOf<Int?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    val sp = LocalSpacing.current
    val dirty = routine != (original ?: Routine(id = routine.id, name = "", colorIndex = routine.colorIndex, createdAt = routine.createdAt))

    fun save() {
        vm.saveRoutine(routine.copy(name = routine.name.ifBlank { "Rotina sem nome" }))
        nav.popBackStack()
    }
    fun updateEx(i: Int, block: (RoutineExercise) -> RoutineExercise) {
        routine = routine.copy(exercises = routine.exercises.mapIndexed { j, e -> if (j == i) block(e) else e })
    }

    androidx.activity.compose.BackHandler(dirty) { confirmLeave = true }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(if (original == null) "Nova rotina" else "Editar rotina", onBack = { if (dirty) confirmLeave = true else nav.back() }) {
                Button(onClick = ::save, modifier = Modifier.padding(end = 8.dp)) { Text("Salvar") }
            }
        },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize().imePadding(), pad = pad,
            contentPadding = PaddingValues(horizontal = sp.screen, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            item {
                OutlinedTextField(
                    routine.name, { routine = routine.copy(name = it) },
                    label = { Text("Nome da rotina") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.titleMedium,
                )
            }
            item {
                Text("Pasta", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { AppChip(routine.folder.isBlank(), { routine = routine.copy(folder = "") }, label = { Text("Nenhuma") }) }
                    items(data.folders) { f -> AppChip(routine.folder == f, { routine = routine.copy(folder = f) }, label = { Text(f) }) }
                }
            }
            item {
                Text("Cor", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TagColors.forEachIndexed { i, c -> ColorDot(c, routine.colorIndex == i, 30.dp) { routine = routine.copy(colorIndex = i) } }
                }
            }
            item {
                OutlinedTextField(
                    routine.notes, { routine = routine.copy(notes = it) },
                    label = { Text("Observações") }, modifier = Modifier.fillMaxWidth(), minLines = 2,
                )
            }
            item { SectionTitle("Exercícios (${routine.exercises.size})") }
            routine.exercises.forEachIndexed { i, re ->
                item(key = "ex_$i" + re.exerciseId) {
                    val info = vm.exercise(re.exerciseId, data)
                    val groupColor = re.supersetGroup?.let { TagColors[it % TagColors.size] }
                    var menu by remember { mutableStateOf(false) }
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExerciseAvatar(info, 38.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(info?.name ?: "Exercício removido", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(info?.muscle?.label ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (groupColor != null) Text("· Superset", style = MaterialTheme.typography.bodySmall, color = groupColor)
                                }
                            }
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Opções") }
                                DropdownMenu(menu, { menu = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                    DropdownMenuItem(text = { Text("Substituir") }, onClick = { menu = false; replaceIdx = i })
                                    DropdownMenuItem(text = { Text("Descanso") }, onClick = { menu = false; restIdx = i })
                                    if (i < routine.exercises.lastIndex) DropdownMenuItem(
                                        text = { Text(if (re.supersetGroup != null && routine.exercises[i + 1].supersetGroup == re.supersetGroup) "Desfazer superset" else "Superset com o próximo") },
                                        onClick = {
                                            menu = false
                                            val list = routine.exercises.toMutableList()
                                            val next = list[i + 1]
                                            if (re.supersetGroup != null && next.supersetGroup == re.supersetGroup) list[i + 1] = next.copy(supersetGroup = null)
                                            else {
                                                val g = re.supersetGroup ?: ((list.mapNotNull { it.supersetGroup }.maxOrNull() ?: 0) + 1)
                                                list[i] = re.copy(supersetGroup = g); list[i + 1] = next.copy(supersetGroup = g)
                                            }
                                            routine = routine.copy(exercises = list)
                                        },
                                    )
                                    if (i > 0) DropdownMenuItem(text = { Text("Mover para cima") }, onClick = {
                                        menu = false
                                        val l = routine.exercises.toMutableList(); val t = l[i]; l[i] = l[i - 1]; l[i - 1] = t
                                        routine = routine.copy(exercises = l)
                                    })
                                    if (i < routine.exercises.lastIndex) DropdownMenuItem(text = { Text("Mover para baixo") }, onClick = {
                                        menu = false
                                        val l = routine.exercises.toMutableList(); val t = l[i]; l[i] = l[i + 1]; l[i + 1] = t
                                        routine = routine.copy(exercises = l)
                                    })
                                    DropdownMenuItem(
                                        text = { Text("Remover", color = MaterialTheme.colorScheme.error) },
                                        onClick = { menu = false; routine = routine.copy(exercises = routine.exercises.filterIndexed { j, _ -> j != i }) },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Stepper("Séries", re.sets.size, Modifier.weight(1f),
                                onMinus = { if (re.sets.size > 1) updateEx(i) { it.copy(sets = it.sets.dropLast(1)) } },
                                onPlus = { updateEx(i) { it.copy(sets = it.sets + PlannedSet()) } })
                            OutlinedTextField(
                                re.repRange, { v -> updateEx(i) { it.copy(repRange = v.filter { c -> c.isDigit() || c == '-' }.take(7)) } },
                                label = { Text("Reps") }, placeholder = { Text("8-12") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.width(96.dp),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val warm = re.sets.count { it.type == SetType.WARMUP }
                            AppChip(
                                selected = warm > 0,
                                onClick = {
                                    updateEx(i) {
                                        if (warm > 0) it.copy(sets = it.sets.filter { s -> s.type != SetType.WARMUP })
                                        else it.copy(sets = listOf(PlannedSet(type = SetType.WARMUP)) + it.sets)
                                    }
                                },
                                label = { Text(if (warm > 0) "Aquecimento ($warm)" else "+ Aquecimento") },
                            )
                            AssistChip(onClick = { restIdx = i }, label = { Text("⏱ " + fmtSeconds(re.restSeconds ?: data.exerciseRest[re.exerciseId] ?: settings.defaultRest)) })
                        }
                        OutlinedTextField(
                            re.notes, { v -> updateEx(i) { it.copy(notes = v) } },
                            placeholder = { Text("Notas do exercício") }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            textStyle = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            item {
                Button(
                    onClick = { showPicker = true },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.primary),
                ) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Adicionar exercícios") }
            }
            if (original != null) item {
                TextButton(onClick = { vm.deleteRoutine(original.id); nav.popBackStack() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Excluir rotina", color = MaterialTheme.colorScheme.error)
                }
            }
            item { Spacer(Modifier.height(40.dp)) }
        }
    }

    if (showPicker || replaceIdx != null) {
        ExercisePickerDialog(
            exercises = vm.allExercises(data),
            favorites = data.favoriteExercises,
            recentIds = data.workouts.sortedByDescending { it.startedAt }.flatMap { w -> w.exercises.map { it.exerciseId } }.distinct(),
            multiSelect = replaceIdx == null,
            onDismiss = { showPicker = false; replaceIdx = null },
            onCreateCustom = { showPicker = false; replaceIdx = null; nav.open(Routes.exerciseEdit("new")) },
            onPicked = { ids ->
                val ri = replaceIdx
                routine = if (ri != null) routine.copy(exercises = routine.exercises.mapIndexed { j, e -> if (j == ri) e.copy(exerciseId = ids.first()) else e })
                else routine.copy(exercises = routine.exercises + ids.map { RoutineExercise(it) })
                showPicker = false; replaceIdx = null
            },
        )
    }
    restIdx?.let { i ->
        val re = routine.exercises.getOrNull(i)
        if (re != null) RestPickerDialog(
            current = re.restSeconds ?: data.exerciseRest[re.exerciseId] ?: settings.defaultRest,
            onPick = { sec -> updateEx(i) { it.copy(restSeconds = sec) } },
            onDismiss = { restIdx = null },
        )
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Salvar alterações?") },
            text = { Text("Você tem alterações não salvas nesta rotina.") },
            confirmButton = { TextButton(onClick = { confirmLeave = false; save() }) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { confirmLeave = false; nav.popBackStack() }) { Text("Descartar", color = MaterialTheme.colorScheme.error) } },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

@Composable
fun Stepper(label: String, value: Int, modifier: Modifier = Modifier, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        modifier.clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onMinus, modifier = Modifier.size(36.dp)) { Icon(Icons.Default.Remove, "Menos") }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$value", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onPlus, modifier = Modifier.size(36.dp)) { Icon(Icons.Default.Add, "Mais") }
    }
}
