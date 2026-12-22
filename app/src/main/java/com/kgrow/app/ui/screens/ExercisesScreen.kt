package com.kgrow.app.ui.screens

import com.kgrow.app.ui.open
import com.kgrow.app.ui.closeIfStillOn
import com.kgrow.app.ui.back
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.Routes
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisesScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    var query by rememberSaveableString()
    var muscle by remember { mutableStateOf<MuscleGroup?>(null) }
    var equipment by remember { mutableStateOf<Equipment?>(null) }
    var onlyFav by remember { mutableStateOf(false) }
    var byHypertrophy by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val all = remember(data.customExercises) { vm.allExercises(data) }
    val filtered = remember(all, query, muscle, equipment, onlyFav, data.favoriteExercises, byHypertrophy) {
        val list = filterExercises(all, query, muscle, equipment, onlyFav, data.favoriteExercises)
        if (!byHypertrophy) list
        else list.sortedWith(compareByDescending<Exercise> { Hypertrophy.rating(it)?.score ?: 0 }.thenByDescending { Hypertrophy.rating(it)?.vShape == true })
    }
    val usage = remember(data.workouts) {
        data.workouts.flatMap { w -> w.exercises.map { it.exerciseId } }.groupingBy { it }.eachCount()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TabHeader("Exercícios")
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.open(Routes.exerciseEdit("new")) },
                icon = { Icon(Icons.Default.Add, null) }, text = { Text("Criar") },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(bottom = LocalBottomInset.current),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            ExerciseFilters(query, { query = it }, muscle, { muscle = it }, equipment, { equipment = it }, onlyFav, { onlyFav = it })
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    plural(filtered.size, "exercício", "exercícios"),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                AppChip(
                    byHypertrophy, { byHypertrophy = !byHypertrophy },
                    label = { Text("Mais hipertrofia") },
                    leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp)) },
                )
            }
            FadingList(contentPadding = PaddingValues(start = 4.dp, end = 4.dp, bottom = 88.dp + LocalBottomInset.current)) {
                if (query.isBlank()) item(key = "hyper_entry") {
                    AppCard(onClick = { nav.open(Routes.HYPERTROPHY) }, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), padding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(Icons.Outlined.AutoAwesome)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Ranking de hipertrofia natural", style = MaterialTheme.typography.titleSmall)
                                Text("Melhores exercícios, séries, cargas e descanso para o shape em V", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                items(filtered, key = { it.id }) { ex ->
                    val n = usage[ex.id] ?: 0
                    val rating = if (byHypertrophy) Hypertrophy.rating(ex) else null
                    ExerciseRow(
                        ex,
                        subtitle = (rating?.let { "${"★".repeat(it.score)}${if (it.vShape) " · V" else ""} · " } ?: "") +
                            "${ex.muscle.label} · ${ex.equipment.label}" + if (n > 0) " · " + plural(n, "treino", "treinos") else "",
                        favorite = ex.id in data.favoriteExercises,
                        onClick = { nav.open(Routes.exercise(ex.id)) },
                        trailing = { Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    )
                }
                if (filtered.isEmpty()) item {
                    EmptyState(Icons.Default.SearchOff, "Nada encontrado", "Crie um exercício personalizado com o botão abaixo.")
                }
            }
        }
    }
}

@Composable
private fun rememberSaveableString() = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailScreen(vm: AppViewModel, nav: NavHostController, id: String) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val ex = vm.exercise(id, data)
    if (ex == null) {
        LaunchedEffect(Unit) { nav.closeIfStillOn(Routes.EXERCISE) }
        return
    }
    val stats = remember(data.workouts, settings.oneRmFormula) { exerciseStats(id, data.workouts, settings.oneRmFormula) }
    val guide = remember(id) { ExerciseGuide.get(id) }
    val alternatives = remember(id, data.customExercises) { exerciseAlternatives(ex, vm.allExercises(data)) }
    val hasHowTo = guide != null || !ex.custom
    var tab by remember { mutableIntStateOf(if (hasHowTo && stats.sessions == 0) 3 else 0) }
    var metric by remember { mutableIntStateOf(0) }
    var editNote by remember { mutableStateOf(false) }
    var restDialog by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val sp = LocalSpacing.current
    val fav = id in data.favoriteExercises

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(ex.name, onBack = { nav.back() }) {
                IconButton(onClick = { vm.toggleFavorite(id) }) {
                    Icon(if (fav) Icons.Default.Star else Icons.Outlined.StarOutline, "Favorito", tint = if (fav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                }
                if (ex.custom) IconButton(onClick = { nav.open(Routes.exerciseEdit(id)) }) { Icon(Icons.Outlined.Edit, "Editar") }
            }
        },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(horizontal = sp.screen, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExerciseAvatar(ex, 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(ex.muscle.label, style = MaterialTheme.typography.titleMedium, color = muscleColor(ex.muscle).legible())
                        Text(
                            listOfNotNull(ex.equipment.label, ex.type.label, ex.secondary.takeIf { it.isNotEmpty() }?.joinToString { it.label }?.let { "Secundários: $it" }).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                TabRow(
                    selectedTabIndex = if (hasHowTo) (if (tab == 3) 0 else tab + 1) else tab, containerColor = MaterialTheme.colorScheme.background,
                    divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
                ) {
                    val tabs = buildList { if (hasHowTo) add(3 to "Execução"); add(0 to "Resumo"); add(1 to "Histórico"); add(2 to "Recordes") }
                    tabs.forEach { (i, t) ->
                        Tab(tab == i, { tab = i }) {
                            Box(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                FitText(t, style = MaterialTheme.typography.titleSmall, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                }
            }
            when (tab) {
                3 -> {
                    exerciseHowTo(
                        ex, guide, alternatives,
                        coach = if (settings.hypertrophyCoach) ({ HypertrophyCoachCard(ex, data.workouts, settings) { nav.open(Routes.HYPERTROPHY) } }) else null,
                    ) { nav.open(Routes.exercise(it)) }
                }
                0 -> {
                    if (settings.hypertrophyCoach && !hasHowTo) item(key = "coach") {
                        HypertrophyCoachCard(ex, data.workouts, settings) { nav.open(Routes.HYPERTROPHY) }
                    }
                    if (stats.sessions == 0) item {
                        EmptyState(Icons.Outlined.Insights, "Sem dados ainda", "Faça este exercício em um treino para ver gráficos e recordes.")
                    } else {
                        item {
                            val metrics = buildList {
                                if (ex.type.usesWeight) { add("1RM est."); add("Maior peso"); add("Volume") }
                                if (ex.type.usesReps) add("Reps")
                                if (ex.type.usesDuration) add("Tempo")
                                if (ex.type.usesDistance) add("Distância")
                            }
                            val m = metrics.getOrElse(metric) { metrics.first() }
                            val points = stats.history.reversed().map { (w, we) ->
                                val sets = we.sets.filter { it.done && it.type != SetType.WARMUP }
                                val v = when (m) {
                                    "1RM est." -> sets.maxOfOrNull { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, settings.oneRmFormula) } ?: 0.0
                                    "Maior peso" -> sets.maxOfOrNull { it.weight ?: 0.0 } ?: 0.0
                                    "Volume" -> sets.sumOf { it.volume() }
                                    "Reps" -> sets.sumOf { it.reps ?: 0 }.toDouble()
                                    "Tempo" -> sets.sumOf { it.durationSec ?: 0 } / 60.0
                                    else -> sets.sumOf { it.distanceKm ?: 0.0 }
                                }
                                ChartPoint(w.startedAt, if (m in listOf("1RM est.", "Maior peso", "Volume")) settings.toDisplay(v) else v, fmtShort(w.startedAt))
                            }.takeLast(30)
                            AppCard {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(metrics.size) { i -> AppChip(metrics.getOrElse(metric) { metrics.first() } == metrics[i], { metric = i }, label = { Text(metrics[i]) }) }
                                }
                                Spacer(Modifier.height(12.dp))
                                LineChart(points, valueFormatter = { v ->
                                    when (m) {
                                        "1RM est.", "Maior peso", "Volume" -> "${fmtNum(v, 1)} ${settings.unit.label}"
                                        "Tempo" -> "${fmtNum(v, 1)} min"
                                        "Distância" -> "${fmtNum(v)} km"
                                        else -> "${v.toInt()} reps"
                                    }
                                })
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatTile("Treinos", "${stats.sessions}", Modifier.weight(1f))
                                StatTile("Séries", "${stats.totalSets}", Modifier.weight(1f))
                                stats.bestOneRm?.let {
                                    StatTile("1RM est.", settings.fmtEstimate(oneRepMax(it.set.weight ?: 0.0, it.set.reps ?: 0, settings.oneRmFormula)), Modifier.weight(1.3f), accent = true)
                                }
                            }
                        }
                        if (ex.type.usesWeight && stats.bestOneRm != null) item {
                            val orm = oneRepMax(stats.bestOneRm.set.weight ?: 0.0, stats.bestOneRm.set.reps ?: 0, settings.oneRmFormula)
                            AppCard {
                                Text("Tabela de repetições (estimada)", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(8.dp))
                                val pct = listOf(1 to 1.0, 2 to 0.97, 3 to 0.94, 5 to 0.89, 8 to 0.81, 10 to 0.75, 12 to 0.71, 15 to 0.65)
                                pct.chunked(4).forEach { row ->
                                    Row(Modifier.fillMaxWidth()) {
                                        row.forEach { (reps, p) ->
                                            Column(Modifier.weight(1f).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                FitText(settings.fmtEstimate(orm * p), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text("$reps rep${if (reps > 1) "s" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        AppCard(onClick = { editNote = true }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.PushPin, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Nota fixa", style = MaterialTheme.typography.titleSmall)
                                    Text(data.exerciseNotes[id] ?: "Ex.: ajuste do banco, pegada… aparece em todo treino", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    item {
                        AppCard(onClick = { restDialog = true }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Timer, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Text("Descanso padrão", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text(fmtSeconds(vm.restFor(id, null)), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (ex.custom) item {
                        TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) { Text("Excluir exercício", color = MaterialTheme.colorScheme.error) }
                    }
                }
                1 -> {
                    if (stats.history.isEmpty()) item { EmptyState(Icons.Outlined.History, "Sem histórico", "Nenhum treino com este exercício ainda.") }
                    items(stats.history, key = { it.first.id }) { (w, we) ->
                        AppCard(onClick = { nav.open(Routes.workoutDetail(w.id)) }) {
                            Text(w.name, style = MaterialTheme.typography.titleSmall)
                            Text(fmtDay(w.startedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            var n = 0
                            we.sets.forEach { s ->
                                val label = if (s.type == SetType.NORMAL) "${++n}" else s.type.short
                                Row(Modifier.padding(vertical = 2.dp)) {
                                    Text(label, Modifier.width(28.dp), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(settings.describeSet(s, ex.type), Modifier.weight(1f))
                                    if (ex.type.usesWeight && (s.reps ?: 0) > 0) Text(
                                        "1RM ${settings.fmtWeight(oneRepMax(s.weight ?: 0.0, s.reps ?: 0, settings.oneRmFormula))}",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                else -> {
                    fun rec(title: String, r: SetRecord?, value: (SetRecord) -> String) = item {
                        AppCard(onClick = r?.let { { nav.open(Routes.workoutDetail(it.workout.id)) } }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(Icons.Default.EmojiEvents)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(r?.let(value) ?: "—", style = MaterialTheme.typography.titleMedium)
                                }
                                if (r != null) Text(fmtShort(r.workout.startedAt), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (ex.type.usesWeight) {
                        rec("Maior 1RM estimado", stats.bestOneRm) { settings.fmtEstimate(oneRepMax(it.set.weight ?: 0.0, it.set.reps ?: 0, settings.oneRmFormula)) + " (" + settings.describeSet(it.set, ex.type) + ")" }
                        rec("Maior peso", stats.heaviest) { settings.describeSet(it.set, ex.type) }
                        rec("Maior volume em uma série", stats.bestVolumeSet) { settings.fmtVolume(it.set.volume()) + " (" + settings.describeSet(it.set, ex.type) + ")" }
                    }
                    if (ex.type.usesReps) rec("Mais repetições", stats.mostReps) { "${it.set.reps} reps" }
                    if (ex.type.usesDuration) rec("Maior duração", stats.longest) { fmtSeconds(it.set.durationSec ?: 0) }
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }

    if (editNote) TextInputDialog("Nota fixa", data.exerciseNotes[id] ?: "", "Nota", onConfirm = { vm.setExerciseNote(id, it) }, onDismiss = { editNote = false })
    if (restDialog) RestPickerDialog(vm.restFor(id, null), onPick = { vm.setExerciseRest(id, it) }, onDismiss = { restDialog = false })
    if (confirmDelete) ConfirmDialog("Excluir exercício?", "O histórico de treinos com ele continuará salvo, mas sem nome.", "Excluir",
        onConfirm = { vm.deleteCustomExercise(id); nav.popBackStack() }, onDismiss = { confirmDelete = false }, destructive = true)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExerciseEditScreen(vm: AppViewModel, nav: NavHostController, id: String) {
    val data by vm.data.collectAsStateWithLifecycle()
    val existing = remember(id) { data.customExercises.firstOrNull { it.id == id } }
    var ex by remember { mutableStateOf(existing ?: Exercise(id = "custom_" + newId(), name = "", muscle = MuscleGroup.CHEST, custom = true)) }
    val sp = LocalSpacing.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(if (existing == null) "Novo exercício" else "Editar exercício", onBack = { nav.back() }) {
                Button(
                    onClick = { vm.saveCustomExercise(ex.copy(name = ex.name.trim())); nav.popBackStack() },
                    enabled = ex.name.isNotBlank(), modifier = Modifier.padding(end = 8.dp),
                ) { Text("Salvar") }
            }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScrollCompat().padding(horizontal = sp.screen),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(ex.name, { ex = ex.copy(name = it) }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Tipo", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExerciseType.entries.forEach { t -> AppChip(ex.type == t, { ex = ex.copy(type = t) }, label = { Text(t.label) }) }
            }
            Text("Músculo principal", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MuscleGroup.entries.forEach { m -> AppChip(ex.muscle == m, { ex = ex.copy(muscle = m, secondary = ex.secondary - m) }, label = { Text(m.label) }) }
            }
            Text("Músculos secundários", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MuscleGroup.entries.filter { it != ex.muscle }.forEach { m ->
                    AppChip(m in ex.secondary, { ex = ex.copy(secondary = if (m in ex.secondary) ex.secondary - m else ex.secondary + m) }, label = { Text(m.label) })
                }
            }
            Text("Equipamento", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Equipment.entries.forEach { e -> AppChip(ex.equipment == e, { ex = ex.copy(equipment = e) }, label = { Text(e.label) }) }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
fun Modifier.verticalScrollCompat(): Modifier = this.fadingScroll(rememberScrollState())
