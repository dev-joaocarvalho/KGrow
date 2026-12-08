package com.kgrow.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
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
import com.kgrow.app.ui.theme.TagColors
import java.time.LocalDate

@Composable
fun HomeScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    val workouts = data.workouts
    val today = LocalDate.now()
    val weekStart = settings.startOfWeek(today)
    val thisWeek = remember(workouts, weekStart) { workouts.filter { !it.startedAt.toLocalDate().isBefore(weekStart) } }
    val streak = remember(workouts, settings.weekStartsMonday) { weekStreak(workouts, settings) }
    val weekVolume = thisWeek.sumOf { it.volume(settings.countWarmupInVolume) }
    val nextRoutine = remember(data.routines) {
        data.routines.filter { it.exercises.isNotEmpty() }.minByOrNull { it.lastUsedAt ?: 0L }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = sp.screen, end = 4.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(fmtFullDate(System.currentTimeMillis()), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (settings.userName.isBlank()) greeting() else "${greeting()}, ${settings.userName}",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
                IconButton(onClick = { nav.navigate(Routes.HISTORY) }) { Icon(Icons.Outlined.CalendarMonth, "Histórico") }
                IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) { Icon(Icons.Outlined.Settings, "Configurações") }
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = 8.dp, bottom = 8.dp + LocalBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            // Card principal
            item {
                val active = data.active
                AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
                    if (active != null) {
                        Text("Treino em andamento", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(active.name, style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { nav.navigate(Routes.WORKOUT) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                            Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Continuar treino")
                        }
                    } else {
                        if (nextRoutine != null) {
                            Text("Sugestão para hoje", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(nextRoutine.name, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                nextRoutine.exercises.mapNotNull { vm.exercise(it.exerciseId, data)?.name }.take(4).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2,
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { vm.startRoutine(nextRoutine); nav.navigate(Routes.WORKOUT) },
                                    modifier = Modifier.weight(1f).height(52.dp),
                                ) { Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Iniciar") }
                                OutlinedButton(
                                    onClick = { vm.startEmptyWorkout(); nav.navigate(Routes.WORKOUT) },
                                    modifier = Modifier.weight(1f).height(52.dp),
                                ) { Text("Treino livre") }
                            }
                        } else {
                            Text("Pronto pra treinar?", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { vm.startEmptyWorkout(); nav.navigate(Routes.WORKOUT) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                                Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Começar treino vazio")
                            }
                        }
                    }
                }
            }

            // Meta semanal
            item {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProgressRing(thisWeek.size / settings.weeklyGoal.coerceAtLeast(1).toFloat(), Modifier.size(92.dp)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${thisWeek.size}", style = MaterialTheme.typography.headlineMedium)
                                Text("de ${settings.weeklyGoal}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.width(18.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Meta da semana", style = MaterialTheme.typography.titleMedium)
                            MiniStat(Icons.Outlined.LocalFireDepartment, "Sequência", "$streak ${if (streak == 1) "semana" else "semanas"}")
                            MiniStat(Icons.Outlined.FitnessCenter, "Volume", settings.fmtVolume(weekVolume))
                            MiniStat(Icons.Outlined.Timer, "Tempo", fmtDurationShort(thisWeek.sumOf { it.durationMillis() }))
                        }
                    }
                }
            }

            if (settings.homeShowWater) item {
                val water = remember(data.water) { data.waterToday().sumOf { it.ml } }
                val goal = settings.waterGoalMl.coerceAtLeast(250)
                AppCard(onClick = { nav.navigate(Routes.WATER) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WaterGlass(water / goal.toFloat(), Modifier.width(40.dp).height(54.dp), corner = 12.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Água", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (water >= goal) "${fmtWater(water)} · meta batida" else "${fmtWater(water)} de ${fmtWater(goal)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (water >= goal) WaterBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        settings.waterCups.take(2).forEach { ml ->
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (ml >= 1000) "+${fmtWater(ml)}" else "+$ml",
                                color = WaterBlue, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(WaterBlue.copy(alpha = 0.15f))
                                    .clickable { vm.addWater(ml) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }

            if (settings.homeShowWeekChart) item {
                val weeks = remember(workouts, weekStart) {
                    (7 downTo 0).map { i ->
                        val ws = weekStart.minusWeeks(i.toLong())
                        val count = workouts.count { val d = it.startedAt.toLocalDate(); !d.isBefore(ws) && d.isBefore(ws.plusWeeks(1)) }
                        (if (i == 0) "Atual" else ws.dayOfMonth.toString() + "/" + ws.monthValue) to count.toDouble()
                    }
                }
                AppCard {
                    Text("Treinos por semana", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    BarChart(weeks, goal = settings.weeklyGoal.toDouble())
                }
            }

            if (settings.homeShowMuscles) item {
                WeeklyVolumeCard(workouts, { vm.exercise(it, data) }) { nav.navigate(Routes.HYPERTROPHY) }
            }

            if (settings.homeShowBody) item {
                val last = data.body.lastOrNull { it.weightKg != null }
                AppCard(onClick = { nav.navigate(Routes.BODY) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Outlined.MonitorWeight)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Peso corporal", style = MaterialTheme.typography.titleSmall)
                            Text(
                                last?.let { "${settings.fmtWeight(it.weightKg!!)} · ${fmtShort(it.date)}" } ?: "Registre seu peso e medidas",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (settings.homeShowRecent) {
                item {
                    SectionTitle("Treinos recentes") {
                        if (workouts.isNotEmpty()) TextButton(onClick = { nav.navigate(Routes.HISTORY) }) { Text("Ver tudo") }
                    }
                }
                val recent = workouts.sortedByDescending { it.startedAt }.take(3)
                if (recent.isEmpty()) item {
                    AppCard { EmptyState(Icons.Outlined.History, "Nenhum treino ainda", "Seus treinos concluídos aparecem aqui.") }
                }
                items(recent, key = { it.id }) { w -> WorkoutCard(vm, w, data, settings) { nav.navigate(Routes.workoutDetail(w.id)) } }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

private fun greeting(): String = when (java.time.LocalTime.now().hour) {
    in 5..11 -> "Bom dia"
    in 12..17 -> "Boa tarde"
    else -> "Boa noite"
}

@Composable
fun MiniStat(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun WorkoutCard(vm: AppViewModel, w: Workout, data: AppData, settings: Settings, onClick: () -> Unit) {
    val prs = remember(w, data.workouts) { prsInWorkout(w, data.workouts, settings.oneRmFormula) }
    val routineColor = data.routines.firstOrNull { it.id == w.routineId }?.colorIndex
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(w.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(fmtDay(w.startedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (prs > 0) Pill("🏆 $prs PR", color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), textColor = MaterialTheme.colorScheme.primary)
            else if (routineColor != null) Pill("Rotina", color = TagColors[routineColor % TagColors.size].copy(alpha = 0.15f), textColor = TagColors[routineColor % TagColors.size])
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            InlineStat(Icons.Outlined.Timer, fmtDurationShort(w.durationMillis()))
            InlineStat(Icons.Outlined.FitnessCenter, settings.fmtVolume(w.volume(settings.countWarmupInVolume)))
            InlineStat(Icons.Outlined.Layers, "${w.setCount()} séries")
        }
        Spacer(Modifier.height(10.dp))
        w.exercises.take(4).forEach { ex ->
            val e = vm.exercise(ex.exerciseId, data)
            val best = ex.sets.filter { it.type != SetType.WARMUP }.maxByOrNull { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, settings.oneRmFormula) + (it.reps ?: 0) * 0.001 }
            Row(Modifier.padding(vertical = 2.dp)) {
                Text("${ex.sets.size} × ${e?.name ?: "Exercício removido"}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                if (best != null && e != null) Text(settings.describeSet(best, e.type), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (w.exercises.size > 4) Text("+${w.exercises.size - 4} exercícios", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun InlineStat(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}
