package com.kgrow.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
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
import com.kgrow.app.ui.components.Pill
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

    val showTabs = route in tabs.map { it.route }
    val active = data.active

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column {
                AnimatedVisibility(active != null && route != Routes.WORKOUT, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    if (active != null) ActiveWorkoutBar(vm, onClick = { nav.navigate(Routes.WORKOUT) { launchSingleTop = true } }, padBottom = !showTabs)
                }
                if (showTabs) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.background,
                        tonalElevation = 0.dp,
                    ) {
                        tabs.forEach { t ->
                            val sel = route == t.route
                            NavigationBarItem(
                                selected = sel,
                                onClick = { nav.navigateTab(t.route) },
                                icon = { Icon(if (sel) t.selectedIcon else t.icon, t.label) },
                                label = { Text(t.label, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { pad ->
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier
                .padding(bottom = pad.calculateBottomPadding())
                .consumeWindowInsets(PaddingValues(bottom = pad.calculateBottomPadding())),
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

    if (!settings.onboarded) OnboardingDialog(vm)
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
