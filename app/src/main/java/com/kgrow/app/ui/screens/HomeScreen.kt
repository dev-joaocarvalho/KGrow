package com.kgrow.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.Routes
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.open
import com.kgrow.app.ui.openTab
import com.kgrow.app.ui.theme.LocalSpacing
import com.kgrow.app.ui.theme.TagColors
import java.time.LocalDate

/** Início numa tela só, sem rolar: o treino de hoje, a recuperação e três atalhos. O resto mora nas outras abas. */
@Composable
fun HomeScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val rest by vm.rest.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    val coach = rememberCoachDay(vm, data, settings)
    val checkIn = data.checkInToday()
    var showCheckIn by remember { mutableStateOf(false) }
    var keyDialog by remember { mutableStateOf(false) }
    val mealPhoto = rememberMealPhoto(vm) { keyDialog = true }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = sp.screen, end = 4.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    FitText(fmtFullDate(System.currentTimeMillis()), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FitText(
                        if (settings.userName.isBlank()) greeting() else "${greeting()}, ${settings.userName}",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
                IconButton(onClick = { nav.open(Routes.HISTORY) }) { Icon(Icons.Outlined.CalendarMonth, "Histórico") }
                IconButton(onClick = { nav.open(Routes.SETTINGS) }) { Icon(Icons.Outlined.Settings, "Configurações") }
            }
        },
    ) { pad ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding())) {
            val dock = LocalBottomInset.current
            val room = maxHeight - dock - 16.dp
            val font = LocalDensity.current.fontScale
            // Celular baixo ou letra grande: os mesmos blocos, mais enxutos
            val fit = when {
                room / font < 420.dp -> HomeFit.TINY
                room / font < 500.dp -> HomeFit.COMPACT
                else -> HomeFit.ROOMY
            }
            val compact = fit != HomeFit.ROOMY
            val scroll = rememberScrollState()
            Box(
                Modifier.fillMaxSize()
                    // Só rola se nem assim couber (letra muito grande num celular pequeno)
                    .fadingEdges(top = { scroll.value / 70f }, bottom = { (scroll.maxValue - scroll.value) / 90f }, dock = dock)
                    .verticalScroll(scroll)
                    .padding(start = sp.screen, end = sp.screen, top = 6.dp, bottom = 10.dp + dock),
            ) {
                OneScreen(
                    room, gap = if (compact) 10.dp else sp.gap, middle = (50.dp * font)..560.dp,
                    top = {
                        val active = data.active
                        val plan = coach.plans.firstOrNull()
                        if (active != null) ActiveWorkoutCard(active, rest, fit) { nav.open(Routes.WORKOUT) }
                        else if (plan != null) TodayCard(
                            plan, coach.recovery, coach.restReason, checkIn, fit,
                            onStart = { vm.startPlan(plan); nav.open(Routes.WORKOUT) },
                            onCheckIn = { showCheckIn = true },
                            onOpen = { nav.open(Routes.TODAY) },
                        )
                    },
                    flexible = { if (settings.homeShowRecovery) RecoverySummary(coach.recovery) { nav.open(Routes.RECOVERY) } },
                    bottom = { HomeTiles(vm, nav, data, settings, compact, onPhoto = mealPhoto.camera) },
                )
            }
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

/**
 * Empilha três blocos em [height]: o de cima e o de baixo ficam do tamanho deles e o do meio ocupa o que sobra,
 * dentro dos limites de [middle].
 */
@Composable
private fun OneScreen(height: Dp, gap: Dp, middle: ClosedRange<Dp>, top: @Composable () -> Unit, flexible: @Composable () -> Unit, bottom: @Composable () -> Unit) {
    Layout(contents = listOf(top, flexible, bottom), modifier = Modifier.fillMaxWidth()) { (t, m, b), c ->
        val natural = Constraints(minWidth = c.maxWidth, maxWidth = c.maxWidth)
        val tops = t.map { it.measure(natural) }
        val bottoms = b.map { it.measure(natural) }
        val space = gap.roundToPx()
        val used = (tops + bottoms).sumOf { it.height + space }
        val left = (height.roundToPx() - used).coerceIn(middle.start.roundToPx(), middle.endInclusive.roundToPx())
        val middles = m.map { it.measure(Constraints.fixed(c.maxWidth, left)) }
        val all = tops + middles + bottoms
        layout(c.maxWidth, (all.sumOf { it.height + space } - space).coerceAtLeast(0)) {
            var y = 0
            all.forEach { it.place(0, y); y += it.height + space }
        }
    }
}

/** Semana, água e dieta: o número do dia, a meta e um atalho em um toque. */
@Composable
private fun HomeTiles(vm: AppViewModel, nav: NavHostController, data: AppData, settings: Settings, compact: Boolean, onPhoto: () -> Unit) {
    val weekStart = settings.startOfWeek(LocalDate.now())
    val thisWeek = remember(data.workouts, weekStart) { data.workouts.count { !it.startedAt.toLocalDate().isBefore(weekStart) } }
    val macros = remember(settings, data.body) { Nutrition.targets(settings, data.body) }
    val eaten = remember(data.food) { data.foodOn(LocalDate.now()).totals() }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickTile(
            Icons.Outlined.Flag, "Semana", "$thisWeek de ${settings.weeklyGoal}",
            thisWeek / settings.weeklyGoal.coerceAtLeast(1).toFloat(), MaterialTheme.colorScheme.primary, Modifier.weight(1f), compact,
        ) { nav.open(Routes.HISTORY) }
        WaterTile(vm, nav, data, settings, Modifier.weight(1f), compact)
        QuickTile(
            Icons.Outlined.Restaurant, "Dieta", if (macros == null) "Configurar" else "${eaten.kcal} kcal",
            macros?.let { eaten.kcal / it.kcal.coerceAtLeast(1).toFloat() } ?: 0f, ProteinColor, Modifier.weight(1f), compact,
            action = Triple(Icons.Outlined.PhotoCamera, "Fotografar refeição", onPhoto),
        ) { nav.openTab(Routes.NUTRITION) }
    }
}

/** Água de hoje, com o copo mais usado a um toque. */
@Composable
fun WaterTile(vm: AppViewModel, nav: NavHostController, data: AppData, settings: Settings, modifier: Modifier, compact: Boolean = false) {
    val water = remember(data.water) { data.waterToday().sumOf { it.ml } }
    val cup = settings.waterCups.firstOrNull() ?: 250
    QuickTile(
        Icons.Outlined.WaterDrop, "Água", fmtWater(water), water / settings.waterGoalMl.coerceAtLeast(250).toFloat(), WaterBlue, modifier, compact,
        action = Triple(Icons.Default.Add, "Somar $cup ml de água") { vm.addWater(cup) },
    ) { nav.open(Routes.WATER) }
}

private fun greeting(): String = when (java.time.LocalTime.now().hour) {
    in 5..11 -> "Bom dia"
    in 12..17 -> "Boa tarde"
    else -> "Boa noite"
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
