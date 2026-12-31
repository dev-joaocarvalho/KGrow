package com.kgrow.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kgrow.app.data.*

val VShapeColor = Color(0xFF38BDF8)

@Composable
fun ScoreStars(score: Int, size: Dp = 16.dp, animate: Boolean = true) {
    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        repeat(5) { i ->
            val on = i < score
            val scale = remember { Animatable(if (animate) 0f else 1f) }
            LaunchedEffect(Unit) {
                if (animate) {
                    kotlinx.coroutines.delay(60L * i)
                    scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
                }
            }
            Icon(
                if (on) Icons.Filled.Star else Icons.Outlined.StarOutline, null,
                Modifier.size(size).graphicsLayer { scaleX = scale.value; scaleY = scale.value },
                tint = if (on) Color(0xFFFFC53D) else MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
fun VBadge(modifier: Modifier = Modifier, text: String = "Shape em V") {
    Pill(text, modifier, color = VShapeColor.copy(alpha = 0.16f), textColor = VShapeColor)
}

@Composable
private fun PrescriptionCell(label: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedText(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.onSurface)
        FitText(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PrescriptionRow(p: Prescription) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrescriptionCell("Séries", "${p.sets}", Modifier.weight(1f))
        PrescriptionCell("Reps", p.repsLabel, Modifier.weight(1.2f))
        PrescriptionCell("Reserva", p.rir, Modifier.weight(1f))
        PrescriptionCell("Descanso", Hypertrophy.fmtRest(p.restSec), Modifier.weight(1.1f))
    }
}

/** Cartão com a nota de hipertrofia, a prescrição e a carga sugerida para a próxima vez. */
@Composable
fun HypertrophyCoachCard(ex: Exercise, workouts: List<Workout>, settings: Settings, onGuide: (() -> Unit)? = null) {
    val rating = remember(ex.id) { Hypertrophy.rating(ex) }
    val p = remember(ex.id, settings) { Hypertrophy.prescription(ex, settings) } ?: return
    val next = remember(ex.id, workouts, settings) { Hypertrophy.nextLoad(ex, workouts, settings) }
    val primary = MaterialTheme.colorScheme.primary
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(primary.copy(alpha = 0.35f), VShapeColor.copy(alpha = 0.25f)))),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(20.dp), tint = primary) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Hipertrofia natural", style = MaterialTheme.typography.titleMedium)
                if (rating != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    ScoreStars(rating.score, 14.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(scoreLabel(rating.score), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (rating?.vShape == true) VBadge()
            if (rating?.avoidForV == true) Pill("Evite p/ V", color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f), textColor = MaterialTheme.colorScheme.error)
        }
        if (rating != null) {
            Spacer(Modifier.height(10.dp))
            Text(rating.why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        PrescriptionRow(p)
        if (next != null) {
            Spacer(Modifier.height(12.dp))
            SuggestionBox(next)
        }
        if (onGuide != null) {
            TextButton(onClick = onGuide, contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.offset(x = (-12).dp)) { Text("Como funciona e ranking por músculo") }
        }
    }
}

@Composable
private fun SuggestionBox(next: LoadSuggestion) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(primary.copy(alpha = 0.10f)).padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Outlined.TrendingUp, null, Modifier.size(20.dp), tint = primary)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(if (next.firstTime) next.headline else "Próximo treino: ${next.headline.replaceFirstChar { it.lowercase() }}", style = MaterialTheme.typography.titleSmall, color = primary)
            Spacer(Modifier.height(2.dp))
            Text(next.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun scoreLabel(score: Int) = when (score) {
    5 -> "Excelente"
    4 -> "Muito bom"
    3 -> "Bom"
    2 -> "Fraco"
    else -> "Evitar"
}

/** Faixa compacta no card do treino em andamento. */
@Composable
fun CoachStrip(
    ex: Exercise,
    workouts: List<Workout>,
    settings: Settings,
    /** Ajuste da reserva pela semana do ciclo (ou deload). */
    rirAdjust: (String) -> String = { it },
    /** Treino de deload: a sugestão segura a carga em vez de pedir recorde. */
    deload: Boolean = false,
    /** O exercício como está no treino: séries, faixa de repetições e pesos já postos. */
    inWorkout: WorkoutExercise? = null,
    onApply: (LoadSuggestion) -> Unit,
) {
    val base = remember(ex.id, settings) { Hypertrophy.prescription(ex, settings) } ?: return
    val work = inWorkout?.sets.orEmpty().filter { it.type != SetType.WARMUP }
    val range = inWorkout?.let { Autoload.rangeOf(it, ex, settings) }
    val p = base.copy(
        rir = rirAdjust(base.rir), sets = work.size.takeIf { it > 0 } ?: base.sets,
        repsLow = range?.first ?: base.repsLow, repsHigh = range?.last ?: base.repsHigh,
    )
    val next = remember(ex.id, workouts, deload, range, settings) {
        if (deload) Hypertrophy.deloadLoad(ex, workouts, settings, range) else Hypertrophy.nextLoad(ex, workouts, settings, range)
    }
    val primary = MaterialTheme.colorScheme.primary
    // Com o peso já posto não há o que aplicar; o botão só aparece quando a pessoa está usando outro
    val started = work.any { it.done }
    // Na primeira vez a estimativa pode ter mudado com a força de hoje: vale o que já está nas séries
    val start = next?.takeIf { it.firstTime && it.weightKg != null }?.let { n ->
        val set = work.firstOrNull { it.auto && it.weight != null }
        "Comece com ${settings.fmtWeight(set?.weight ?: n.weightKg ?: 0.0)} × ${set?.reps ?: n.targetReps}"
    }
    val differs = next?.weightKg != null && !started && work.any { it.type == SetType.NORMAL && it.weight != next.weightKg && !it.auto }
    Row(
        Modifier.padding(horizontal = 12.dp).padding(top = 8.dp).fillMaxWidth()
            .clip(RoundedCornerShape(12.dp)).background(primary.copy(alpha = 0.08f))
            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp), tint = primary)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                start ?: next?.takeIf { !it.firstTime }?.headline ?: "${p.sets} × ${p.repsLabel} · reserva ${p.rir}",
                style = MaterialTheme.typography.labelLarge, color = primary, maxLines = 2,
            )
            val first = next?.firstTime == true && next.weightKg != null && !started
            Text(
                if (first) "Estimado para você${if (Autoload.perHand(ex)) ", em cada mão" else ""}. Marque como foi e o app ajusta."
                else "${p.sets} × ${p.repsLabel} · reserva ${p.rir}",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (first) 2 else 1,
            )
        }
        if (differs && next != null) TextButton(onClick = { onApply(next) }) { Text("Aplicar") }
    }
}

/** Barra de volume semanal com a faixa ideal destacada. */
@Composable
fun VolumeTargetBar(muscle: MuscleGroup, done: Double, target: IntRange, delay: Int = 0) {
    val max = (target.last * 1.35).coerceAtLeast(done + 1)
    val anim = remember { Animatable(0f) }
    LaunchedEffect(done) {
        kotlinx.coroutines.delay(delay.toLong())
        anim.animateTo((done / max).toFloat().coerceIn(0f, 1f), tween(700, easing = FastOutSlowInEasing))
    }
    val status = Hypertrophy.weeklyStatus(done, target)
    val color = when (status) { "ideal" -> Color(0xFF4ADE80); "acima" -> Color(0xFFFFB347); else -> muscleColor(muscle) }
    Column(Modifier.padding(vertical = 5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(muscle.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            if (muscle in Hypertrophy.vPriority) { VBadge(text = "V"); Spacer(Modifier.width(6.dp)) }
            Text(
                "${fmtNum(Hypertrophy.roundSets(done), 1)} / ${target.first}–${target.last}",
                style = MaterialTheme.typography.labelMedium, color = if (status == "ideal") color else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            Row(Modifier.fillMaxSize()) {
                Spacer(Modifier.weight((target.first / max).toFloat().coerceAtLeast(0.001f)))
                Box(Modifier.weight(((target.last - target.first) / max).toFloat().coerceAtLeast(0.001f)).fillMaxHeight().background(Color(0xFF4ADE80).copy(alpha = 0.18f)))
                Spacer(Modifier.weight((1 - target.last / max).toFloat().coerceAtLeast(0.001f)))
            }
            Box(Modifier.fillMaxWidth(anim.value).fillMaxHeight().clip(CircleShape).background(color))
        }
    }
}

/** Séries duras por músculo nos últimos 7 dias comparadas com a meta para naturais. */
@Composable
fun WeeklyVolumeCard(workouts: List<Workout>, settings: Settings, resolve: (String) -> Exercise?, onClick: (() -> Unit)? = null) {
    val targets = Hypertrophy.weeklyTargets(settings)
    val done = remember(workouts) {
        val since = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
        muscleSets(workouts.filter { it.startedAt >= since }, resolve)
    }
    val ideal = targets.count { (m, r) -> Hypertrophy.weeklyStatus(done[m] ?: 0.0, r) == "ideal" }
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Volume para hipertrofia · 7 dias", style = MaterialTheme.typography.titleMedium)
                Text(
                    "$ideal de ${targets.size} músculos na faixa ideal",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (settings.focus == TrainingFocus.V_SHAPE) VBadge()
        }
        Spacer(Modifier.height(10.dp))
        targets.entries.forEachIndexed { i, (m, r) -> VolumeTargetBar(m, done[m] ?: 0.0, r, delay = 40 * i) }
        Spacer(Modifier.height(6.dp))
        Text(
            "Séries duras (0–3 de reserva). Exercício secundário conta meia série.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
