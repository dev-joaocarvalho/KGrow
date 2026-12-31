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
import kotlinx.coroutines.launch
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import kotlin.math.sign
import androidx.compose.foundation.interaction.collectIsPressedAsState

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
    const val GYM = "gym"
    const val NUTRITION = "nutrition"
    const val DIET_CALC = "diet-calc"
    const val WIDGETS = "widgets"
    const val TODAY = "today"
    const val RECOVERY = "recovery"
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
    Tab(Routes.NUTRITION, "Dieta", Icons.Outlined.Restaurant, Icons.Filled.Restaurant),
    Tab(Routes.PROGRESS, "Progresso", Icons.Outlined.Insights, Icons.Filled.Insights),
)

// ---------- Transicoes entre telas ----------

private typealias NavScope = AnimatedContentTransitionScope<NavBackStackEntry>

private val slideSpring = spring<IntOffset>(dampingRatio = 0.92f, stiffness = 380f)
private val sheetSpring = spring<IntOffset>(dampingRatio = 0.86f, stiffness = 320f)
private val depthIn = tween<Float>(340, easing = LinearOutSlowInEasing)
private val depthOut = tween<Float>(300, easing = FastOutSlowInEasing)

private fun tabIndex(route: String?) = tabs.indexOfFirst { it.route == route }

/** Direcao entre abas (+1 para a direita, -1 para a esquerda), ou null se nao for troca de aba. */
private fun NavScope.tabDirection(): Int? {
    val from = tabIndex(initialState.destination.route)
    val to = tabIndex(targetState.destination.route)
    return if (from >= 0 && to >= 0 && from != to) (to - from).sign else null
}

private fun NavScope.toWorkout() = targetState.destination.route == Routes.WORKOUT
private fun NavScope.fromWorkout() = initialState.destination.route == Routes.WORKOUT

/** Entrar numa tela: entre abas desliza no sentido do menu pilula; nas demais vem por cima com profundidade. */
private fun NavScope.screenEnter(): EnterTransition {
    tabDirection()?.let { d -> return fadeIn(tween(240, 50)) + slideInHorizontally(slideSpring) { d * it / 4 } }
    return fadeIn(tween(260, 60)) + slideInHorizontally(slideSpring) { it / 3 } + scaleIn(depthIn, initialScale = 0.97f)
}

/** Sair de uma tela: a anterior recua um pouco e escurece, dando a sensacao de camadas. */
private fun NavScope.screenExit(): ExitTransition {
    tabDirection()?.let { d -> return fadeOut(tween(170)) + slideOutHorizontally(slideSpring) { -d * it / 4 } }
    if (toWorkout()) return fadeOut(tween(320)) + scaleOut(depthOut, targetScale = 0.92f)
    return fadeOut(tween(220)) + slideOutHorizontally(slideSpring) { -it / 8 } + scaleOut(depthOut, targetScale = 0.94f)
}

private fun NavScope.screenPopEnter(): EnterTransition {
    tabDirection()?.let { d -> return fadeIn(tween(240, 50)) + slideInHorizontally(slideSpring) { d * it / 4 } }
    if (fromWorkout()) return fadeIn(tween(300)) + scaleIn(depthIn, initialScale = 0.92f)
    return fadeIn(tween(260, 40)) + slideInHorizontally(slideSpring) { -it / 8 } + scaleIn(depthIn, initialScale = 0.94f)
}

private fun NavScope.screenPopExit(): ExitTransition {
    tabDirection()?.let { d -> return fadeOut(tween(170)) + slideOutHorizontally(slideSpring) { -d * it / 4 } }
    return fadeOut(tween(200)) + slideOutHorizontally(slideSpring) { it / 3 } + scaleOut(depthOut, targetScale = 0.97f)
}

/** Últimos toques de navegação, para um toque duplo valer como um só. */
private object NavTaps {
    var route = ""
    var openedAt = 0L
    var backAt = -10_000L
}

/**
 * Abre uma tela. Tocar duas vezes no mesmo item abre só uma, em vez de empilhar cópias.
 * [closing] é a tela que não deve voltar depois (a escolha do treino, quando ele já começou).
 */
fun NavHostController.open(route: String, closing: String? = null) {
    val now = android.os.SystemClock.uptimeMillis()
    if (route == NavTaps.route && now - NavTaps.openedAt in 0..600) return
    NavTaps.route = route
    NavTaps.openedAt = now
    navigate(route) { if (closing != null) popUpTo(closing) { inclusive = true } }
}

/** Volta uma tela. O segundo toque rápido fecharia também a tela de trás e deixaria o app vazio. */
fun NavHostController.back() {
    val now = android.os.SystemClock.uptimeMillis()
    if (previousBackStackEntry == null || now - NavTaps.backAt in 0..350) return
    NavTaps.backAt = now
    NavTaps.route = ""
    popBackStack()
}

/**
 * Fecha uma tela cujo conteúdo deixou de existir (treino concluído, item excluído). Enquanto a animação de saída
 * roda, a tela antiga ainda está montada: sem conferir o destino, ela fecharia a tela que acabou de abrir.
 */
fun NavHostController.closeIfStillOn(route: String) {
    if (currentDestination?.route == route) popBackStack()
}

/**
 * Abre uma aba vindo de fora (widget, notificação) ou de um botão. As telas abertas por cima são fechadas antes:
 * guardadas junto com a aba, elas voltariam no lugar dela.
 */
fun NavHostController.openTab(route: String) {
    while (tabIndex(currentDestination?.route) < 0 && previousBackStackEntry != null && popBackStack()) Unit
    if (currentDestination?.route != route) navigateTab(route)
}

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
        if (route != r) { if (tabs.any { it.route == r }) nav.openTab(r) else nav.navigate(r) { launchSingleTop = true } }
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
                // No início, o próprio cartão do dia mostra o treino em andamento
                AnimatedVisibility(active != null && route != Routes.WORKOUT && route != Routes.HOME, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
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
            enterTransition = { screenEnter() },
            exitTransition = { screenExit() },
            popEnterTransition = { screenPopEnter() },
            popExitTransition = { screenPopExit() },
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
            composable(Routes.GYM) { GymScreen(vm, nav) }
            composable(Routes.NUTRITION) { NutritionScreen(vm, nav) }
            composable(Routes.DIET_CALC) { DietCalculatorScreen(vm, nav) }
            composable(Routes.WIDGETS) { WidgetsScreen(vm, nav) }
            composable(Routes.TODAY) { TodayScreen(vm, nav) }
            composable(Routes.RECOVERY) { RecoveryScreen(vm, nav) }
            composable(
                Routes.WORKOUT,
                enterTransition = { slideInVertically(sheetSpring) { it } + fadeIn(tween(200)) },
                popExitTransition = { slideOutVertically(tween(280, easing = FastOutLinearInEasing)) { it } + fadeOut(tween(220, 60)) },
                exitTransition = { screenExit() },
                popEnterTransition = { screenPopEnter() },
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
            PillTabs(route, primary, onSelect)
        }
    }
}

/**
 * Abas do menu pilula. A bolha de destaque desliza ate a aba tocada como um liquido:
 * a borda da frente corre na frente e a de tras alcanca depois, entao ela estica no
 * caminho, achata um pouco e volta ao formato com um leve quique.
 */
@Composable
private fun PillTabs(route: String?, primary: Color, onSelect: (String) -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val idx = tabs.indexOfFirst { it.route == route }
    // Ultima aba ocupada, guardada sem disparar recomposicao; a direcao fica fixa por destino
    val lastTab = remember { intArrayOf(idx.coerceAtLeast(0)) }
    val target = if (idx >= 0) idx else lastTab[0]
    val toRight = remember(target) { (target >= lastTab[0]).also { lastTab[0] = target } }
    val lead = spring<Float>(dampingRatio = 0.62f, stiffness = 520f)
    val tail = spring<Float>(dampingRatio = 0.8f, stiffness = 170f)
    val left by animateFloatAsState(target.toFloat(), if (toRight) tail else lead, label = "left")
    val right by animateFloatAsState(target + 1f, if (toRight) lead else tail, label = "right")
    val shown by animateFloatAsState(if (idx >= 0) 1f else 0f, tween(180), label = "shown")

    BoxWithConstraints(Modifier.fillMaxWidth().height(62.dp).padding(6.dp)) {
        val tabW = maxWidth / tabs.size
        val stretch = (right - left).coerceAtLeast(1f)
        Box(
            Modifier
                .offset(x = tabW * left)
                .width(tabW * (right - left))
                .fillMaxHeight()
                .graphicsLayer {
                    // Quanto mais estica, mais achata: da a sensacao de massa em movimento
                    scaleY = 1f - ((stretch - 1f) * 0.14f).coerceAtMost(0.22f)
                    alpha = shown
                }
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(primary.copy(alpha = 0.26f), primary.copy(alpha = 0.14f))))
                .border(1.dp, primary.copy(alpha = 0.45f), CircleShape),
        )
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEachIndexed { i, t ->
                val sel = i == idx
                val tint by animateColorAsState(if (sel) primary else MaterialTheme.colorScheme.onSurfaceVariant, tween(220), label = "tint")
                val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val pressed by press.collectIsPressedAsState()
                val squeeze by animateFloatAsState(if (pressed) 0.86f else 1f, spring(dampingRatio = 0.5f, stiffness = 700f), label = "squeeze")
                val pop = remember { androidx.compose.animation.core.Animatable(1f) }
                val lift = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(sel) {
                    if (sel) {
                        launch {
                            pop.snapTo(0.6f)
                            pop.animateTo(1.12f, spring(dampingRatio = 0.4f, stiffness = 380f))
                        }
                        lift.animateTo(-3f, spring(dampingRatio = 0.45f, stiffness = 420f))
                    } else {
                        launch { pop.animateTo(1f, spring(stiffness = 400f)) }
                        lift.animateTo(0f, spring(stiffness = 400f))
                    }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(interactionSource = press, indication = null) {
                            if (!sel) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            onSelect(t.route)
                        }
                        .graphicsLayer { scaleX = squeeze; scaleY = squeeze },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            if (sel) t.selectedIcon else t.icon, t.label, tint = tint,
                            modifier = Modifier.size(24.dp).graphicsLayer {
                                scaleX = pop.value; scaleY = pop.value
                                translationY = lift.value.dp.toPx()
                            },
                        )
                        AnimatedVisibility(
                            sel,
                            enter = fadeIn(tween(220, delayMillis = 60)) + expandVertically(spring(dampingRatio = 0.7f, stiffness = 500f)) +
                                slideInVertically(spring(dampingRatio = 0.6f, stiffness = 500f)) { it / 2 },
                            exit = fadeOut(tween(120)) + shrinkVertically(tween(180)),
                        ) {
                            FitText(
                                t.label, Modifier.padding(horizontal = 8.dp), color = tint, fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                            )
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
