package com.kgrow.app.ui.screens

import com.kgrow.app.ui.open
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.Routes
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    val workouts = data.workouts
    var period by remember { mutableIntStateOf(1) }
    val periods = listOf("4 sem" to 4L, "12 sem" to 12L, "6 meses" to 26L, "1 ano" to 52L)
    val weeksBack = periods[period].second
    val weekStart = settings.startOfWeek(LocalDate.now())

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TabHeader("Progresso") { IconButton(onClick = { nav.open(Routes.BODY) }) { Icon(Icons.Outlined.MonitorWeight, "Corpo") } }
        },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, bottom = 16.dp + LocalBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            if (workouts.isEmpty()) {
                item { EmptyState(Icons.Outlined.Insights, "Seu progresso aparece aqui", "Conclua treinos para ver gráficos, recordes e a distribuição por músculo.") }
                return@FadingList
            }
            item {
                val report = remember(data, settings) {
                    val all = vm.allExercises(data).associateBy { it.id }
                    WeeklyReporter.build(data, { all[it] }, settings, Adaptive.analyze(workouts, all, data.body, settings = settings))
                }
                WeeklyReportCard(report, compact = true) { nav.open(Routes.HYPERTROPHY) }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Treinos", "${workouts.size}", Modifier.weight(1f), Icons.Outlined.FitnessCenter)
                    StatTile("Sequência", "${weekStreak(workouts, settings)} sem", Modifier.weight(1f), Icons.Outlined.LocalFireDepartment, accent = true)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Volume total", settings.fmtVolume(workouts.sumOf { it.volume(settings.countWarmupInVolume) }), Modifier.weight(1f))
                    StatTile("Tempo médio", fmtDurationShort(workouts.sumOf { it.durationMillis() } / workouts.size), Modifier.weight(1f))
                }
            }
            item {
                val cols = 18
                val start = weekStart.minusWeeks((cols - 1).toLong())
                val counts = remember(workouts) { workouts.groupingBy { it.startedAt.toLocalDate() }.eachCount() }
                val days = (0 until cols * 7).map { i -> start.plusDays(i.toLong()).let { it to (counts[it] ?: 0) } }
                    .map { (d, c) -> d to if (d.isAfter(LocalDate.now())) 0 else c }
                AppCard {
                    Text("Frequência · 18 semanas", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    ActivityHeatmap(days, cols)
                }
            }
            item {
                val weeks = remember(workouts, weekStart) {
                    (7 downTo 0).map { i ->
                        val ws = weekStart.minusWeeks(i.toLong())
                        val count = workouts.count { val d = it.startedAt.toLocalDate(); !d.isBefore(ws) && d.isBefore(ws.plusWeeks(1)) }
                        (if (i == 0) "Atual" else "${ws.dayOfMonth}/${ws.monthValue}") to count.toDouble()
                    }
                }
                AppCard {
                    Text("Treinos por semana", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    BarChart(weeks, goal = settings.weeklyGoal.toDouble())
                }
            }
            item {
                val chips = rememberLazyListState()
                LazyRow(Modifier.fadingSides(chips), chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(periods.size) { i -> AppChip(period == i, { period = i }, label = { Text(periods[i].first) }) }
                }
            }
            item {
                val points = remember(workouts, weeksBack, settings) {
                    (weeksBack - 1 downTo 0).map { i ->
                        val ws = weekStart.minusWeeks(i)
                        val vol = workouts.filter { val d = it.startedAt.toLocalDate(); !d.isBefore(ws) && d.isBefore(ws.plusWeeks(1)) }
                            .sumOf { it.volume(settings.countWarmupInVolume) }
                        ChartPoint(ws.toEpochDay(), settings.toDisplay(vol), "Semana de ${ws.dayOfMonth}/${ws.monthValue}")
                    }
                }
                AppCard {
                    Text("Volume semanal", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    LineChart(points, valueFormatter = { "${fmtNum(it / 1000.0, 1)}k ${settings.unit.label}" })
                }
            }
            item {
                val since = System.currentTimeMillis() - weeksBack * 7 * 24 * 3600 * 1000
                val muscles = remember(workouts, weeksBack) {
                    muscleSets(workouts.filter { it.startedAt >= since }) { vm.exercise(it, data) }
                        .entries.sortedByDescending { it.value }.map { it.key.label to it.value / weeksBack }
                }
                AppCard {
                    Text("Séries semanais por músculo (média)", style = MaterialTheme.typography.titleMedium)
                    Text("Secundários contam meia série", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    if (muscles.isEmpty()) Text("Sem dados no período.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else HorizontalBars(muscles) { fmtNum(it, 1) }
                }
            }
            item {
                val top = remember(workouts) {
                    workouts.flatMap { w -> w.exercises.map { it.exerciseId } }.groupingBy { it }.eachCount()
                        .entries.sortedByDescending { it.value }.take(8)
                }
                AppCard {
                    Text("Exercícios mais feitos", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    top.forEach { (id, n) ->
                        val ex = vm.exercise(id, data) ?: return@forEach
                        val st = exerciseStats(id, workouts, settings.oneRmFormula)
                        ExerciseRow(
                            ex,
                            subtitle = plural(n, "treino", "treinos") + (st.bestOneRm?.let { " · 1RM ${settings.fmtEstimate(oneRepMax(it.set.weight ?: 0.0, it.set.reps ?: 0, settings.oneRmFormula))}" } ?: ""),
                            onClick = { nav.open(Routes.exercise(id)) },
                            trailing = { Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        )
                    }
                }
            }
            item {
                val recentPrs = remember(workouts) {
                    workouts.sortedByDescending { it.startedAt }.take(30).flatMap { w ->
                        w.exercises.mapNotNull { ex ->
                            val prev = bestOneRmBefore(ex.exerciseId, workouts, w.startedAt, settings.oneRmFormula)
                            val best = ex.sets.filter { it.type != SetType.WARMUP }.maxByOrNull { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, settings.oneRmFormula) }
                            val v = best?.let { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, settings.oneRmFormula) } ?: 0.0
                            if (prev > 0 && v > prev) Triple(w, ex.exerciseId, best!!) else null
                        }
                    }.take(8)
                }
                AppCard {
                    Text("Recordes recentes", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    if (recentPrs.isEmpty()) Text("Continue progredindo — seus PRs aparecem aqui.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    recentPrs.forEach { (w, id, set) ->
                        val ex = vm.exercise(id, data) ?: return@forEach
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("🏆", Modifier.padding(end = 10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ex.name, style = MaterialTheme.typography.titleSmall)
                                Text(fmtDay(w.startedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(settings.describeSet(set, ex.type), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
