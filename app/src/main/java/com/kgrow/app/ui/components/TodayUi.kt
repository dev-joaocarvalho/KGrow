package com.kgrow.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kgrow.app.data.*

val ReadyGreen = Color(0xFF4ADE80)
val AlmostYellow = Color(0xFFFFC53D)
val TiredRed = Color(0xFFFF6B6B)

fun recoveryColor(p: Float) = when {
    p >= 0.95f -> ReadyGreen
    p >= 0.6f -> AlmostYellow
    else -> TiredRed
}

/** Cartão principal do início: o treino ideal de hoje, pronto para começar. */
@Composable
fun TodayPlanCard(
    plans: List<DailyPlan>,
    recovery: Map<MuscleGroup, MuscleRecovery>,
    settings: Settings,
    onStart: (DailyPlan) -> Unit,
    onFree: () -> Unit,
    onOpenExercise: (String) -> Unit,
) {
    if (plans.isEmpty()) return
    var selected by rememberSaveable(plans.first().template) { mutableStateOf(plans.first().template.name) }
    val plan = plans.firstOrNull { it.template.name == selected } ?: plans.first()
    val rest = plan.restRecommended && plan == plans.first()
    val primary = MaterialTheme.colorScheme.primary

    AppCard(padding = 0.dp) {
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(primary.copy(alpha = 0.20f), VShapeColor.copy(alpha = 0.06f), Color.Transparent)))
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (rest) "DESCANSO RECOMENDADO" else "TREINO DE HOJE",
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = if (rest) AlmostYellow else primary, modifier = Modifier.weight(1f),
                )
                VBadge(text = "Natural · V")
            }
            Spacer(Modifier.height(4.dp))
            AnimatedContent(
                plan.template,
                transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) },
                label = "plan",
            ) { t ->
                Column {
                    Text(t.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text(
                        if (plan.template == t) plan.reason else t.subtitle,
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                plan.template.focus.forEach { m ->
                    val r = recovery[m]?.percent ?: 1f
                    Row(
                        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(recoveryColor(r)))
                        Spacer(Modifier.width(6.dp))
                        Text("${m.label} ${(r * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (plan.adaptation.insights.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                CoachInsights(plan.adaptation.insights)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(
                    "≈ ${DailyPlanner.minutesLabel(plan.minutes)} · ${plan.workingSets} séries · ${plan.exercises.size} exercícios",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            plan.exercises.forEachIndexed { i, pe -> PlanRow(i + 1, pe, settings) { onOpenExercise(pe.exercise.id) } }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { onStart(plan) },
                modifier = Modifier.fillMaxWidth().height(56.dp).pressScale(),
                colors = if (rest) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(),
            ) {
                Icon(if (rest) Icons.Outlined.Bedtime else Icons.Default.PlayArrow, null)
                Spacer(Modifier.width(8.dp))
                Text(if (rest) "Treinar mesmo assim" else "Iniciar treino de hoje", fontWeight = FontWeight.Bold)
            }
            if (plans.size > 1) {
                Spacer(Modifier.height(10.dp))
                Text("Trocar o foco", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    plans.forEach { p ->
                        FilterChip(
                            p.template.name == plan.template.name, { selected = p.template.name },
                            label = { Text(p.template.title) },
                        )
                    }
                }
            }
            TextButton(onClick = onFree, modifier = Modifier.fillMaxWidth()) { Text("Prefiro um treino livre") }
        }
    }
}

/** O que o coach adaptativo mudou no plano e por quê. */
@Composable
private fun CoachInsights(insights: List<Insight>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shown = if (expanded) insights else insights.take(2)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp), tint = VShapeColor)
            Spacer(Modifier.width(6.dp))
            Text("Coach adaptativo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = VShapeColor)
        }
        shown.forEach { ins ->
            val c = when (ins.kind) {
                InsightKind.VOLUME_UP, InsightKind.GOOD -> ReadyGreen
                InsightKind.VOLUME_DOWN, InsightKind.DELOAD, InsightKind.NUTRITION -> AlmostYellow
                InsightKind.SWAP, InsightKind.PRIORITY -> VShapeColor
            }
            Row(Modifier.padding(top = 8.dp)) {
                Box(Modifier.padding(top = 6.dp).size(7.dp).clip(CircleShape).background(c))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(ins.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(ins.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (insights.size > 2) {
            Text(
                if (expanded) "Mostrar menos" else "Ver mais ${insights.size - 2} ajustes",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp).clip(CircleShape).clickable { expanded = !expanded }.padding(vertical = 4.dp, horizontal = 2.dp),
            )
        }
    }
}

@Composable
private fun PlanRow(n: Int, pe: PlannedExercise, settings: Settings, onClick: () -> Unit) {
    val p = pe.prescription
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(muscleColor(pe.exercise.muscle).copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) { Text("$n", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = muscleColor(pe.exercise.muscle)) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(pe.exercise.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                buildString {
                    append("${pe.sets} × ${p.repsLabel}")
                    append(" · descanso ${Hypertrophy.fmtRest(p.restSec)}")
                    if (pe.warmups > 0) append(" · +${pe.warmups} aquec.")
                },
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
            )
        }
        pe.tag?.let { tag ->
            val c = when {
                tag.startsWith("+") -> ReadyGreen
                tag.startsWith("−") || tag == "deload" -> AlmostYellow
                else -> VShapeColor
            }
            Text(
                tag, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c, maxLines = 1,
                modifier = Modifier.padding(end = 8.dp).clip(CircleShape).background(c.copy(alpha = 0.14f)).padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        val w = pe.suggestion?.weightKg
        if (w != null) Text(settings.fmtWeight(w), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        else if (pe.suggestion?.firstTime == true) Text("novo", style = MaterialTheme.typography.labelMedium, color = VShapeColor)
    }
}

/** Painel de recuperação de cada músculo. */
@Composable
fun RecoveryCard(recovery: Map<MuscleGroup, MuscleRecovery>, onClick: (() -> Unit)? = null) {
    val list = Recovery.tracked.mapNotNull { recovery[it] }
    val ready = list.count { it.ready }
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Recuperação muscular", style = MaterialTheme.typography.titleMedium)
                Text("$ready de ${list.size} prontos para treinar", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Legend(ReadyGreen, "pronto"); Legend(AlmostYellow, "quase"); Legend(TiredRed, "cansado")
            }
        }
        Spacer(Modifier.height(10.dp))
        list.chunked(2).forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEachIndexed { col, r -> RecoveryCell(r, Modifier.weight(1f), delay = (row * 2 + col) * 45) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Legend(c: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(3.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RecoveryCell(r: MuscleRecovery, modifier: Modifier, delay: Int) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(r.percent) {
        kotlinx.coroutines.delay(delay.toLong())
        anim.animateTo(r.percent, tween(650, easing = FastOutSlowInEasing))
    }
    val c = recoveryColor(r.percent)
    Column(modifier.padding(vertical = 5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.muscle.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), maxLines = 1)
            Text(
                if (r.ready) "100%" else Recovery.fmtReady(r.readyAt),
                style = MaterialTheme.typography.labelSmall, color = if (r.ready) c else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            Box(Modifier.fillMaxWidth(anim.value.coerceAtLeast(0.02f)).fillMaxHeight().clip(CircleShape).background(c))
        }
    }
}
