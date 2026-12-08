package com.kgrow.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.filled.MenuBook as MenuBookFilled
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.durationMillis
import com.kgrow.app.data.fmtDuration
import com.kgrow.app.ui.screens.*
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalAmoled
import androidx.compose.foundation.border
import kotlinx.coroutines.delay

object Routes {
    const val HOME = "home"
    const val ROUTINES = "routines"
    const val EXERCISES = "exercises"
    const val PROGRESS = "progress"
    const val SETTINGS = "settings"
    const val WORKOUT = "workout"
    const val HISTORY = "history"
    const val BODY = "body"
    const val PROGRAMS = "programs"
    const val WATER = "water"
    const val HYPERTROPHY = "hypertrophy"
    const val ROUTINE = "routine/{id}"
    const val WORKOUT_DETAIL = "workoutDetail/{id}"
    const val EXERCISE = "exercise/{id}"
    const val EXERCISE_EDIT = "exerciseEdit/{id}"
    fun routine(id: String) = "routine/$id"
    fun workoutDetail(id: String) = "workoutDetail/$id"
    fun exercise(id: String) = "exercise/$id"
    fun exerciseEdit(id: String) = "exerciseEdit/$id"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Início", Icons.Outlined.Home, Icons.Filled.Home),
    Tab(Routes.ROUTINES, "Treinos", Icons.Outlined.FitnessCenter, Icons.Filled.FitnessCenter),
    Tab(Routes.EXERCISES, "Exercícios", Icons.AutoMirrored.Outlined.MenuBook, Icons.AutoMirrored.Filled.MenuBookFilled),
    Tab(Routes.PROGRESS, "Progresso", Icons.Outlined.Insights, Icons.Filled.Insights),
)

fun NavHostController.navigateTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun KGrowApp(vm: AppViewModel) {
    val nav = rememberNavController()
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it, withDismissAction = true) } }
    val openRoute by vm.openRoute.collectAsStateWithLifecycle()
    LaunchedEffect(openRoute, backStack != null) {
        val r = openRoute ?: return@LaunchedEffect
        if (backStack == null) return@LaunchedEffect
        vm.openRoute.value = null
        if (route != r) { if (tabs.any { it.route == r }) nav.navigateTab(r) else nav.navigate(r) { launchSingleTop = true } }
    }

    val showTabs = route in tabs.map { it.route }
    val active = data.active
    val backdrop = rememberBackdrop()

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column {
                AnimatedVisibility(active != null && route != Routes.WORKOUT, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    if (active != null) ActiveWorkoutBar(vm, onClick = { nav.navigate(Routes.WORKOUT) { launchSingleTop = true } }, padBottom = !showTabs)
                }
                if (showTabs) FloatingNavBar(route, backdrop) { nav.navigateTab(it) }
            }
        },
    ) { pad ->
        val bottom = pad.calculateBottomPadding()
        // Nas abas o conteúdo corre por trás da barra flutuante, que o mostra desfocado.
        CompositionLocalProvider(LocalBottomInset provides if (showTabs) bottom else 0.dp) {
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier
                .then(if (showTabs) Modifier else Modifier.padding(bottom = bottom))
                .consumeWindowInsets(PaddingValues(bottom = bottom))
                .backdropSource(backdrop),
            enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 12 } },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(260)) { it / 12 } },
        ) {
            composable(Routes.HOME) { HomeScreen(vm, nav) }
            composable(Routes.ROUTINES) { RoutinesScreen(vm, nav) }
            composable(Routes.EXERCISES) { ExercisesScreen(vm, nav) }
            composable(Routes.PROGRESS) { ProgressScreen(vm, nav) }
            composable(Routes.SETTINGS) { SettingsScreen(vm, nav) }
            composable(Routes.HISTORY) { HistoryScreen(vm, nav) }
            composable(Routes.BODY) { BodyScreen(vm, nav) }
            composable(Routes.PROGRAMS) { ProgramsScreen(vm, nav) }
            composable(Routes.WATER) { WaterScreen(vm, nav) }
            composable(Routes.HYPERTROPHY) { HypertrophyScreen(vm, nav) }
            composable(
                Routes.WORKOUT,
                enterTransition = { slideInVertically(tween(320)) { it } + fadeIn() },
                popExitTransition = { slideOutVertically(tween(300)) { it } + fadeOut() },
                exitTransition = { fadeOut(tween(150)) },
            ) { ActiveWorkoutScreen(vm, nav) }
            composable(Routes.ROUTINE) { RoutineEditorScreen(vm, nav, it.arguments?.getString("id") ?: "new") }
            composable(Routes.WORKOUT_DETAIL) { WorkoutDetailScreen(vm, nav, it.arguments?.getString("id") ?: "") }
            composable(Routes.EXERCISE) { ExerciseDetailScreen(vm, nav, it.arguments?.getString("id") ?: "") }
            composable(Routes.EXERCISE_EDIT) { ExerciseEditScreen(vm, nav, it.arguments?.getString("id") ?: "new") }
        }
        }
    }

    CelebrationOverlay(vm.celebrations, MaterialTheme.colorScheme.primary)
    }

    if (!settings.onboarded) OnboardingDialog(vm)
}

/** Barra de navegacao em capsula flutuante de vidro fosco, contornada pela cor de destaque. */
@Composable
private fun FloatingNavBar(route: String?, backdrop: Backdrop, onSelect: (String) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val amoled = LocalAmoled.current
    val base = if (amoled) Color(0xFF16161A) else MaterialTheme.colorScheme.surfaceContainer
    val glassTint = base.copy(alpha = if (supportsBlur) (if (amoled) 0.58f else 0.68f) else 0.96f)
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .border(BorderStroke(1.dp, Brush.verticalGradient(listOf(primary.copy(alpha = 0.75f), primary.copy(alpha = 0.35f)))), CircleShape),
        ) {
            Box(Modifier.matchParentSize().backdropBlur(backdrop, CircleShape))
            Box(Modifier.matchParentSize().background(glassTint).background(glassSheen()).frostGrain())
            Row(
                Modifier.fillMaxWidth().height(62.dp).padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { t ->
                    val sel = route == t.route
                    val weight by animateFloatAsState(if (sel) 1.9f else 1f, spring(dampingRatio = 0.75f, stiffness = 500f), label = "w")
                    val bg by animateColorAsState(if (sel) primary.copy(alpha = 0.16f) else Color.Transparent, label = "bg")
                    val tint by animateColorAsState(if (sel) primary else MaterialTheme.colorScheme.onSurfaceVariant, label = "tint")
                    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
                    LaunchedEffect(sel) {
                        if (sel) {
                            pop.snapTo(0.7f)
                            pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 420f))
                        }
                    }
                    Box(
                        Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(bg)
                            .clickable { onSelect(t.route) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (sel) t.selectedIcon else t.icon, t.label, tint = tint,
                                modifier = Modifier.size(24.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                            )
                            AnimatedVisibility(sel, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                                Text(
                                    t.label, color = tint, fontWeight = FontWeight.Bold, maxLines = 1,
                                    style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveWorkoutBar(vm: AppViewModel, onClick: () -> Unit, padBottom: Boolean) {
    val data by vm.data.collectAsStateWithLifecycle()
    val rest by vm.rest.collectAsStateWithLifecycle()
    val w = data.active ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(500) } }
    val r = rest
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (padBottom) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(w.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                val done = w.exercises.sumOf { e -> e.sets.count { it.done } }
                val total = w.exercises.sumOf { it.sets.size }
                Text("${fmtDuration(w.durationMillis(now))} · $done/$total séries", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (r != null) {
                val left = ((r.endsAt - now) / 1000).coerceAtLeast(0)
                Pill("Descanso ${fmtDuration(left * 1000)}", color = MaterialTheme.colorScheme.primary, textColor = MaterialTheme.colorScheme.onPrimary)
            } else {
                Icon(Icons.Default.KeyboardArrowUp, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
