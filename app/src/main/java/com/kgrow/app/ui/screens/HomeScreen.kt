package com.kgrow.app.ui.screens

import com.kgrow.app.ui.open
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.graphicsLayer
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
    val allExercises = remember(data.customExercises) { vm.allExercises(data) }
    val recovery = remember(workouts, allExercises, settings) {
        val byId = allExercises.associateBy { it.id }
        Recovery.compute(workouts, { byId[it] }, factor = settings.recoveryFactor())
    }
    val checkIn = data.checkInToday()
    var showCheckIn by remember { mutableStateOf(false) }
    var keyDialog by remember { mutableStateOf(false) }
    val mealPhoto = rememberMealPhoto(vm) { keyDialog = true }
    val plans = remember(workouts, data.body, allExercises, settings, checkIn) {
        DailyPlanner.plans(workouts, allExercises, settings, body = data.body, checkIn = checkIn)
    }
    val week = remember(workouts, data.body, allExercises, settings, checkIn) {
        WeekPlanner.plan(workouts, allExercises, settings, data.body, checkIn = checkIn)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = sp.screen, end = 4.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    FitText(fmtFullDate(System.currentTimeMillis()), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (settings.userName.isBlank()) greeting() else "${greeting()}, ${settings.userName}",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
                IconButton(onClick = { nav.open(Routes.HISTORY) }) { Icon(Icons.Outlined.CalendarMonth, "Histórico") }
                IconButton(onClick = { nav.open(Routes.SETTINGS) }) { Icon(Icons.Outlined.Settings, "Configurações") }
            }
        },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = 8.dp, bottom = 8.dp + LocalBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            // Card principal
            item {
                val active = data.active
                if (active != null) {
                    AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
                        Text("Treino em andamento", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(active.name, style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { nav.open(Routes.WORKOUT) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                            Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Continuar treino")
                        }
                    }
                } else {
                    TodayPlanCard(
                        plans, recovery, settings,
                        onStart = { vm.startPlan(it); nav.open(Routes.WORKOUT) },
                        onFree = { vm.startEmptyWorkout(); nav.open(Routes.WORKOUT) },
                        onOpenExercise = { nav.open(Routes.exercise(it)) },
                        personal = remember(settings, data.body) { settings.profileSummary(data.body) },
                        checkIn = checkIn,
                        onCheckIn = { showCheckIn = true },
                        restReason = week.firstOrNull()?.takeIf { it.rest }?.reason,
                    )
                }
            }

            if (settings.homeShowRecovery) item { RecoveryCard(recovery) { nav.open(Routes.HYPERTROPHY) } }
            if (!settings.gymConfigured) item { GymSetupCard { nav.open(Routes.GYM) } }
            if (data.active == null) item { WeekPlanCard(week) }
            // No começo da semana, o relatório dos últimos 7 dias aparece no início
            val dayOfWeek = java.time.temporal.ChronoUnit.DAYS.between(settings.startOfWeek(LocalDate.now()), LocalDate.now())
            if (data.active == null && dayOfWeek <= 1 && workouts.isNotEmpty()) item {
                val report = remember(data, settings, plans) {
                    WeeklyReporter.build(data, { vm.exercise(it, data) }, settings, plans.firstOrNull()?.adaptation ?: Adaptation.NONE)
                }
                WeeklyReportCard(report, compact = true) { nav.open(Routes.HYPERTROPHY) }
            }

            // Resumo do dia em blocos compactos
            item {
                val water = remember(data.water) { data.waterToday().sumOf { it.ml } }
                val waterGoal = settings.waterGoalMl.coerceAtLeast(250)
                val macros = remember(settings, data.body) { Nutrition.targets(settings, data.body) }
                val eaten = remember(data.food) { data.foodOn(LocalDate.now()).totals() }
                val lastWeight = data.body.lastOrNull { it.weightKg != null }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickTile(
                            Icons.Outlined.Flag, "Semana", "${thisWeek.size}/${settings.weeklyGoal}",
                            if (streak > 0) "$streak ${if (streak == 1) "semana" else "semanas"} seguidas" else "treinos",
                            thisWeek.size / settings.weeklyGoal.coerceAtLeast(1).toFloat(), MaterialTheme.colorScheme.primary, Modifier.weight(1f),
                        ) { nav.open(Routes.HISTORY) }
                        QuickTile(
                            Icons.Outlined.WaterDrop, "Água", fmtWater(water), "de ${fmtWater(waterGoal)}",
                            water / waterGoal.toFloat(), WaterBlue, Modifier.weight(1f),
                            action = "+${settings.waterCups.firstOrNull() ?: 250}" to { vm.addWater(settings.waterCups.firstOrNull() ?: 250) },
                        ) { nav.open(Routes.WATER) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickTile(
                            Icons.Outlined.Restaurant, "Nutrição",
                            if (macros == null) "Configurar" else "${eaten.kcal} kcal",
                            if (macros == null) settings.goal.label else "de ${macros.kcal} · P ${eaten.protein.toInt()}/${macros.proteinG} g",
                            macros?.let { eaten.kcal / it.kcal.coerceAtLeast(1).toFloat() }, ProteinColor, Modifier.weight(1f),
                            action = "Foto" to mealPhoto.camera,
                        ) { nav.open(Routes.NUTRITION) }
                        QuickTile(
                            Icons.Outlined.MonitorWeight, "Peso", lastWeight?.let { settings.fmtWeight(it.weightKg!!) } ?: "Registrar",
                            lastWeight?.let { fmtShort(it.date) } ?: "peso e medidas",
                            null, VShapeColor, Modifier.weight(1f),
                        ) { nav.open(Routes.BODY) }
                    }
                }
            }

            // Análises ficam recolhidas para a tela não ficar poluída
            item {
                var open by rememberSaveable { mutableStateOf(false) }
                val rot by animateFloatAsState(if (open) 180f else 0f, label = "seta")
                Column(Modifier.animateContentSize(spring(dampingRatio = 0.85f, stiffness = 380f))) {
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable { open = !open }.padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Análises", style = MaterialTheme.typography.titleMedium)
                            Text("Volume por músculo e frequência", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Default.KeyboardArrowDown, null, Modifier.graphicsLayer { rotationZ = rot })
                    }
                    if (open) Column(verticalArrangement = Arrangement.spacedBy(sp.gap)) {
                        if (settings.homeShowMuscles) WeeklyVolumeCard(workouts, settings, { vm.exercise(it, data) }) { nav.open(Routes.HYPERTROPHY) }
                        if (settings.homeShowWeekChart) {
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
                        AppCard {
                            Text("Esta semana", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            MiniStat(Icons.Outlined.FitnessCenter, "Volume", settings.fmtVolume(weekVolume))
                            MiniStat(Icons.Outlined.Timer, "Tempo", fmtDurationShort(thisWeek.sumOf { it.durationMillis() }))
                        }
                    }
                }
            }

            if (settings.homeShowRecent) {
                item {
                    SectionTitle("Treinos recentes") {
                        if (workouts.isNotEmpty()) TextButton(onClick = { nav.open(Routes.HISTORY) }) { Text("Ver tudo") }
                    }
                }
                val recent = workouts.sortedByDescending { it.startedAt }.take(2)
                if (recent.isEmpty()) item {
                    AppCard { EmptyState(Icons.Outlined.History, "Nenhum treino ainda", "Seus treinos concluídos aparecem aqui.") }
                }
                items(recent, key = { it.id }) { w -> WorkoutCard(vm, w, data, settings) { nav.open(Routes.workoutDetail(w.id)) } }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
    if (showCheckIn) CheckInDialog(
        current = checkIn,
        onSave = { vm.saveCheckIn(it); showCheckIn = false },
        onClear = { vm.clearCheckInToday(); showCheckIn = false },
        onDismiss = { showCheckIn = false },
    )
    MealScanHost(vm)
    if (keyDialog) ApiKeyDialogHost(vm) { keyDialog = false }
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
                Text(w.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(fmtDay(w.startedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (prs > 0) Pill("🏆 $prs PR", color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), textColor = MaterialTheme.colorScheme.primary)
            else if (routineColor != null) Pill("Rotina", color = TagColors[routineColor % TagColors.size].copy(alpha = 0.15f), textColor = TagColors[routineColor % TagColors.size])
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            InlineStat(Icons.Outlined.Timer, fmtDurationShort(w.durationMillis()))
            InlineStat(Icons.Outlined.FitnessCenter, settings.fmtVolume(w.volume(settings.countWarmupInVolume)))
            InlineStat(Icons.Outlined.Layers, plural(w.setCount(), "série", "séries"))
        }
        Spacer(Modifier.height(10.dp))
        w.exercises.take(4).forEach { ex ->
            val e = vm.exercise(ex.exerciseId, data)
            val best = ex.sets.filter { it.type != SetType.WARMUP }.maxByOrNull { oneRepMax(it.weight ?: 0.0, it.reps ?: 0, settings.oneRmFormula) + (it.reps ?: 0) * 0.001 }
            Row(Modifier.padding(vertical = 2.dp)) {
                Text("${ex.sets.size} × ${e?.name ?: "Exercício removido"}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (best != null && e != null) Text(settings.describeSet(best, e.type), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (w.exercises.size > 4) Text("+" + plural(w.exercises.size - 4, "exercício", "exercícios"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun InlineStat(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Bloco compacto da tela inicial: um número principal, contexto e, opcionalmente, progresso e uma ação rápida. */
@Composable
private fun QuickTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    sub: String,
    progress: Float?,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
    action: Pair<String, () -> Unit>? = null,
    onClick: () -> Unit,
) {
    AppCard(onClick = onClick, modifier = modifier, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(16.dp), tint = color)
            }
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1)
            action?.let { (text, run) ->
                Text(
                    text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color.legible(),
                    modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.15f)).clickable(onClick = run).padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        AnimatedText(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        if (progress != null) {
            Spacer(Modifier.height(8.dp))
            val p by animateFloatAsState(progress.coerceIn(0f, 1f), spring(dampingRatio = 0.8f, stiffness = 120f), label = "p")
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(color.copy(alpha = 0.15f))) {
                Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(CircleShape).background(color))
            }
        }
    }
}
