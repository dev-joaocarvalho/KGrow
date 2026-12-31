package com.kgrow.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.Routes
import com.kgrow.app.ui.back
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.open
import com.kgrow.app.ui.theme.LocalSpacing

/** O que o coach calculou para hoje, igual no início, na tela do treino e na aba de treinos. */
class CoachDay(val recovery: Map<MuscleGroup, MuscleRecovery>, val plans: List<DailyPlan>, val week: List<PlannedDay>) {
    /** Motivo do descanso, quando o dia de hoje é para descansar. */
    val restReason = week.firstOrNull()?.takeIf { it.rest }?.reason
}

@Composable
fun rememberCoachDay(vm: AppViewModel, data: AppData, settings: Settings): CoachDay {
    val checkIn = data.checkInToday()
    return remember(data.workouts, data.body, data.customExercises, settings, checkIn) {
        val all = vm.allExercises(data)
        val byId = all.associateBy { it.id }
        CoachDay(
            Recovery.compute(data.workouts, { byId[it] }, factor = settings.recoveryFactor()),
            DailyPlanner.plans(data.workouts, all, settings, body = data.body, checkIn = checkIn),
            WeekPlanner.plan(data.workouts, all, settings, data.body, checkIn = checkIn),
        )
    }
}

/** O treino de hoje por inteiro, com o botão de começar sempre à mão. */
@Composable
fun TodayScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    val coach = rememberCoachDay(vm, data, settings)
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val plan = coach.plans.firstOrNull { it.template.name == picked } ?: coach.plans.firstOrNull()
    val best = plan == coach.plans.firstOrNull()
    fun start(create: () -> Unit) { create(); nav.open(Routes.WORKOUT, closing = Routes.TODAY) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Treino de hoje", onBack = { nav.back() }) },
        bottomBar = {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = sp.screen, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    data.active != null -> StartButton("Continuar treino", Icons.Default.PlayArrow) { start {} }
                    plan != null -> {
                        val rest = best && (plan.restRecommended || coach.restReason != null)
                        StartButton(
                            if (rest) "Treinar mesmo assim" else "Começar treino", if (rest) Icons.Outlined.Bedtime else Icons.Default.PlayArrow, quiet = rest,
                        ) { start { vm.startPlan(plan) } }
                        TextButton(onClick = { start { vm.startEmptyWorkout() } }) { Text("Prefiro um treino livre", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        },
    ) { pad ->
        FadingList(
            Modifier.padding(bottom = pad.calculateBottomPadding()).fillMaxSize(), pad = PaddingValues(top = pad.calculateTopPadding()),
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = 8.dp, bottom = 16.dp),
        ) {
            if (plan != null) item {
                PlanDetails(
                    coach.plans, plan, coach.recovery, settings, coach.restReason,
                    personal = remember(settings, data.body) { settings.profileSummary(data.body) },
                    onPick = { picked = it.template.name }, onOpenExercise = { nav.open(Routes.exercise(it)) },
                )
            }
        }
    }
}

/** Recuperação de cada músculo em detalhe: o mapa grande, a porcentagem e quando fica pronto. */
@Composable
fun RecoveryScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    val coach = rememberCoachDay(vm, data, settings)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Recuperação", onBack = { nav.back() }) },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            item { RecoveryCard(coach.recovery) }
            item {
                AppCard {
                    Text("Como ler", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Verde já pode treinar, amarelo está quase e vermelho ainda precisa de descanso. " +
                            "A conta usa as séries de cada treino, sua idade, sexo e objetivo.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
