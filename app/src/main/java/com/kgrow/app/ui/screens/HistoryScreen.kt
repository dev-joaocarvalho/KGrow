package com.kgrow.app.ui.screens

import com.kgrow.app.ui.open
import com.kgrow.app.ui.closeIfStillOn
import com.kgrow.app.ui.back
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.Routes
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun HistoryScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selectedDay by remember { mutableStateOf<LocalDate?>(null) }
    val byDay = remember(data.workouts) { data.workouts.groupBy { it.startedAt.toLocalDate() } }
    val list = remember(data.workouts, month, selectedDay) {
        data.workouts.filter {
            val d = it.startedAt.toLocalDate()
            if (selectedDay != null) d == selectedDay else YearMonth.from(d) == month
        }.sortedByDescending { it.startedAt }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Histórico", onBack = { nav.back() }) },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(horizontal = sp.screen, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            item {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { month = month.minusMonths(1); selectedDay = null }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mês anterior") }
                        FitText(fmtMonth(month.atDay(1)), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        IconButton(onClick = { month = month.plusMonths(1); selectedDay = null }, enabled = month < YearMonth.now()) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo mês") }
                    }
                    CalendarGrid(month, settings, byDay.mapValues { it.value.size }, selectedDay) { d -> selectedDay = if (selectedDay == d) null else d }
                    val monthWorkouts = data.workouts.filter { YearMonth.from(it.startedAt.toLocalDate()) == month }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        InlineStat(Icons.Outlined.FitnessCenter, plural(monthWorkouts.size, "treino", "treinos"))
                        InlineStat(Icons.Outlined.Timer, fmtDurationShort(monthWorkouts.sumOf { it.durationMillis() }))
                        InlineStat(Icons.Outlined.BarChart, settings.fmtVolume(monthWorkouts.sumOf { it.volume(settings.countWarmupInVolume) }))
                    }
                }
            }
            if (list.isEmpty()) item {
                EmptyState(Icons.Outlined.EventBusy, "Nenhum treino", if (selectedDay != null) "Nada registrado neste dia." else "Nada registrado neste mês.")
            }
            items(list, key = { it.id }) { w -> WorkoutCard(vm, w, data, settings) { nav.open(Routes.workoutDetail(w.id)) } }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun CalendarGrid(month: YearMonth, settings: Settings, counts: Map<LocalDate, Int>, selected: LocalDate?, onClick: (LocalDate) -> Unit) {
    val first = month.atDay(1)
    val start = settings.startOfWeek(first)
    val names = if (settings.weekStartsMonday) listOf("S", "T", "Q", "Q", "S", "S", "D") else listOf("D", "S", "T", "Q", "Q", "S", "S")
    val today = LocalDate.now()
    Column {
        Row(Modifier.fillMaxWidth()) {
            names.forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Spacer(Modifier.height(4.dp))
        var d = start
        while (d.isBefore(month.atEndOfMonth().plusDays(1))) {
            Row(Modifier.fillMaxWidth()) {
                repeat(7) {
                    val day = d
                    val inMonth = YearMonth.from(day) == month
                    val count = counts[day] ?: 0
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                        if (inMonth) {
                            val bg = when {
                                count > 0 -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                            }
                            Box(
                                Modifier.fillMaxSize().clip(CircleShape).background(bg)
                                    .then(if (day == selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else if (day == today) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                                    .clickable(enabled = count > 0) { onClick(day) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${day.dayOfMonth}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (count > 0) FontWeight.Black else FontWeight.Normal,
                                    color = if (count > 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    d = d.plusDays(1)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutDetailScreen(vm: AppViewModel, nav: NavHostController, id: String) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val w = data.workouts.firstOrNull { it.id == id }
    if (w == null) {
        LaunchedEffect(Unit) { nav.closeIfStillOn(Routes.WORKOUT_DETAIL) }
        return
    }
    val sp = LocalSpacing.current
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    val prs = remember(w, data.workouts) { prsInWorkout(w, data.workouts, settings.oneRmFormula) }
    val isFresh = w.endedAt != null && System.currentTimeMillis() - w.endedAt < 60_000

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(if (isFresh) "Resumo do treino" else "Treino", onBack = { nav.back() }) {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Opções") }
                    DropdownMenu(menu, { menu = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        DropdownMenuItem(text = { Text("Renomear") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, onClick = { menu = false; rename = true })
                        DropdownMenuItem(text = { Text("Repetir treino") }, leadingIcon = { Icon(Icons.Default.Replay, null) }, enabled = data.active == null,
                            onClick = { menu = false; vm.repeatWorkout(w); nav.open(Routes.WORKOUT) })
                        DropdownMenuItem(text = { Text("Salvar como rotina") }, leadingIcon = { Icon(Icons.Outlined.BookmarkAdd, null) }, onClick = { menu = false; vm.saveWorkoutAsRoutine(w) })
                        DropdownMenuItem(
                            text = { Text("Excluir", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; confirmDelete = true },
                        )
                    }
                }
            }
        },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(horizontal = sp.screen, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            if (isFresh) item {
                AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
                    Text("🎉 Treino concluído!", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Esse foi seu treino nº ${data.workouts.count { it.startedAt <= w.startedAt }}." + if (prs > 0) " Você bateu $prs ${if (prs == 1) "recorde" else "recordes"}!" else "",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            item {
                Text(w.name, style = MaterialTheme.typography.headlineSmall)
                Text(fmtFullDate(w.startedAt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                val review = remember(w, data.workouts, settings) { Coach.review(w, data.workouts, { vm.exercise(it, data) }, settings) }
                WorkoutReviewCard(review)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Duração", fmtDurationShort(w.durationMillis()), Modifier.weight(1f), Icons.Outlined.Timer)
                    StatTile("Volume", settings.fmtVolume(w.volume(settings.countWarmupInVolume)), Modifier.weight(1f), Icons.Outlined.FitnessCenter)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Séries", "${w.setCount()}", Modifier.weight(1f), Icons.Outlined.Layers)
                    StatTile("Recordes", "$prs", Modifier.weight(1f), Icons.Default.EmojiEvents, accent = prs > 0)
                }
            }
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Text("Como foi?", style = MaterialTheme.typography.titleSmall)
                    Row {
                        (1..5).forEach { i ->
                            IconButton(onClick = { vm.updateWorkout(w.copy(rating = if (w.rating == i) 0 else i)) }) {
                                Icon(if (i <= w.rating) Icons.Default.Star else Icons.Outlined.StarOutline, "$i", tint = if (i <= w.rating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (w.notes.isNotBlank()) Text(w.notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(w.exercises, key = { it.id }) { ex ->
                val info = vm.exercise(ex.exerciseId, data)
                val type = info?.type ?: ExerciseType.WEIGHT_REPS
                val prevBest = remember(data.workouts) { bestOneRmBefore(ex.exerciseId, data.workouts, w.startedAt, settings.oneRmFormula) }
                AppCard(onClick = { nav.open(Routes.exercise(ex.exerciseId)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExerciseAvatar(info, 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(info?.name ?: "Exercício removido", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    if (ex.notes.isNotBlank()) Text(ex.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(8.dp))
                    var n = 0
                    ex.sets.forEach { s ->
                        val label = if (s.type == SetType.NORMAL) "${++n}" else s.type.short
                        val orm = oneRepMax(s.weight ?: 0.0, s.reps ?: 0, settings.oneRmFormula)
                        val isPr = s.type != SetType.WARMUP && prevBest > 0 && orm > prevBest
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(label, Modifier.width(28.dp), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(settings.describeSet(s, type), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            val effort = s.effort?.takeIf { it != Effort.UNKNOWN }?.label ?: s.rpe?.let { "RPE ${fmtNum(it)}" }
                            if (effort != null) Text("$effort  ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (isPr) Pill("PR", color = MaterialTheme.colorScheme.primary, textColor = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
    if (confirmDelete) ConfirmDialog("Excluir treino?", "Este treino será removido do histórico e das estatísticas.", "Excluir",
        onConfirm = { vm.deleteWorkout(w.id); nav.popBackStack() }, onDismiss = { confirmDelete = false }, destructive = true)
    if (rename) TextInputDialog("Renomear treino", w.name, "Nome", onConfirm = { vm.updateWorkout(w.copy(name = it)) }, onDismiss = { rename = false })
}
