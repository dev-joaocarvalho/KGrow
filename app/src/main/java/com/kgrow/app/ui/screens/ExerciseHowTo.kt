package com.kgrow.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kgrow.app.data.*
import com.kgrow.app.ui.art.BodyMap
import com.kgrow.app.ui.components.*

/** Músculos que o mapa do corpo sabe mostrar. */
private val mapped = MuscleGroup.entries.toSet() - setOf(MuscleGroup.FULL_BODY, MuscleGroup.CARDIO, MuscleGroup.MOBILITY, MuscleGroup.OTHER)

/** Conteúdo da aba Execução: animação, ficha técnica, músculos, passo a passo, respiração, dicas, erros e alternativas. */
fun LazyListScope.exerciseHowTo(
    ex: Exercise,
    guide: Guide?,
    alternatives: List<Exercise>,
    coach: (@Composable () -> Unit)? = null,
    onOpen: (String) -> Unit,
) {
    val info = ExerciseMeta.get(ex.id)
    if (!ex.custom) item(key = "anim") { ExerciseAnimation(ex) }

    item(key = "chips") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            info?.levelLabel?.let { lvl ->
                val c = when (info.level) { 1 -> Color(0xFF4ADE80); 2 -> Color(0xFFFFB347); else -> Color(0xFFFF6B6B) }
                InfoChip(Icons.Outlined.SignalCellularAlt, lvl, c)
            }
            info?.mechanicLabel?.let { InfoChip(Icons.Outlined.Hub, it) }
            info?.force?.let { InfoChip(if (it == Force.PULL) Icons.Outlined.SouthWest else if (it == Force.PUSH) Icons.Outlined.NorthEast else Icons.Outlined.PauseCircle, it.label) }
            InfoChip(Icons.Outlined.FitnessCenter, ex.equipment.label)
            InfoChip(Icons.Outlined.Straighten, ex.type.label)
        }
    }

    if (coach != null) item(key = "coach") { coach() }

    item(key = "muscles") {
        AppCard {
            Text("Músculos trabalhados", style = MaterialTheme.typography.titleMedium)
            if (ex.muscle in mapped) {
                Spacer(Modifier.height(14.dp))
                val main = muscleColor(ex.muscle)
                BodyMap(Modifier.fillMaxWidth().height(190.dp)) { m ->
                    when (m) {
                        ex.muscle -> main
                        in ex.secondary -> main.copy(alpha = 0.42f)
                        else -> null
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            MuscleBar(ex.muscle, 1f, "Principal")
            ex.secondary.forEachIndexed { i, m -> MuscleBar(m, 0.55f - i * 0.08f, "Secundário", delay = 120 * (i + 1)) }
        }
    }

    if (guide != null) {
        item(key = "steps") {
            AppCard {
                Text("Passo a passo", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                guide.steps.forEachIndexed { i, step -> StepRow(i, step, last = i == guide.steps.lastIndex) }
            }
        }
    }

    item(key = "breath") {
        AdviceCard(Icons.Outlined.Air, "Respiração", listOf(ExerciseMeta.breathing(ex)), Color(0xFF7DD3FC), bullets = false)
    }

    if (guide != null && guide.tips.isNotEmpty()) item(key = "tips") {
        AdviceCard(Icons.Outlined.Lightbulb, "Dicas", guide.tips, MaterialTheme.colorScheme.primary)
    }
    if (guide != null && guide.mistakes.isNotEmpty()) item(key = "mistakes") {
        AdviceCard(Icons.Outlined.ReportProblem, "Erros comuns", guide.mistakes, Color(0xFFFF6B6B))
    }

    if (alternatives.isNotEmpty()) item(key = "alts") {
        Column {
            SectionTitle("Alternativas para ${ex.muscle.label.lowercase()}")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                alternatives.forEach { alt ->
                    Column(
                        Modifier
                            .width(116.dp)
                            .pressScale()
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickable { onOpen(alt.id) }
                            .padding(8.dp),
                    ) {
                        ExerciseThumb(alt, 100.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(alt.name, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(alt.equipment.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Exercícios do mesmo músculo, priorizando equipamentos diferentes para dar opções reais de troca. */
fun exerciseAlternatives(ex: Exercise, all: List<Exercise>, limit: Int = 10): List<Exercise> =
    all.asSequence()
        .filter { it.id != ex.id && it.muscle == ex.muscle }
        .sortedWith(compareBy<Exercise>({ if (it.custom) 1 else 0 }, { if (it.equipment == ex.equipment) 1 else 0 }, { it.name }))
        .take(limit)
        .toList()

@Composable
private fun InfoChip(icon: ImageVector, text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val tint = color.legible()
    Row(
        Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(15.dp), tint = tint)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (color == MaterialTheme.colorScheme.onSurfaceVariant) MaterialTheme.colorScheme.onSurface else tint)
    }
}

@Composable
private fun MuscleBar(m: MuscleGroup, amount: Float, role: String, delay: Int = 0) {
    val color = muscleColor(m)
    val anim = remember { Animatable(0f) }
    LaunchedEffect(m) { anim.animateTo(amount.coerceIn(0.15f, 1f), tween(700, delayMillis = delay, easing = FastOutSlowInEasing)) }
    Column(Modifier.padding(vertical = 5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(8.dp))
            Text(m.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(role, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            Box(Modifier.fillMaxWidth(anim.value).fillMaxHeight().clip(CircleShape).background(color))
        }
    }
}

@Composable
private fun StepRow(index: Int, text: String, last: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(380, delayMillis = 70 * index, easing = FastOutSlowInEasing)) }
    Row(
        Modifier
            .height(IntrinsicSize.Min)
            .appearOffset(appear.value),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) { Text("${index + 1}", color = primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge) }
            if (!last) Box(Modifier.width(2.dp).weight(1f).background(primary.copy(alpha = 0.22f)))
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp, bottom = if (last) 0.dp else 14.dp))
    }
}

@Composable
private fun AdviceCard(icon: ImageVector, title: String, lines: List<String>, color: Color, bullets: Boolean = true) {
    val tint = color.legible()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(tint.copy(alpha = 0.09f))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(18.dp), tint = tint)
            }
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = tint, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        lines.forEach { l ->
            Row(Modifier.padding(vertical = 3.dp)) {
                if (bullets) {
                    Box(Modifier.padding(top = 8.dp).size(5.dp).clip(CircleShape).background(tint))
                    Spacer(Modifier.width(10.dp))
                }
                Text(l, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
