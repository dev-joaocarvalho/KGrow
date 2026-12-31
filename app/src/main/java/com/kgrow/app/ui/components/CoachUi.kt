package com.kgrow.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kgrow.app.data.*

fun readinessColor(r: Readiness?): Color = when (r) {
    Readiness.VERY_LOW -> TiredRed
    Readiness.LOW -> AlmostYellow
    Readiness.HIGH -> VShapeColor
    else -> ReadyGreen
}

/** Botão do check-in no cartão do treino de hoje: convite quando vazio, resultado quando feito. */
@Composable
fun CheckInChip(checkIn: CheckIn?, onClick: () -> Unit) {
    val r = checkIn?.readiness
    val c = if (checkIn == null) MaterialTheme.colorScheme.onSurfaceVariant else readinessColor(r)
    Row(
        Modifier.clip(CircleShape)
            .background(if (checkIn == null) MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.8f) else c.copy(alpha = 0.15f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (checkIn == null) Icons.Outlined.FavoriteBorder else Icons.Outlined.Favorite, null, Modifier.size(15.dp), tint = c)
        Spacer(Modifier.width(6.dp))
        FitText(
            if (checkIn == null) "Como você está hoje?" else "Check-in: ${r!!.label}",
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            color = if (checkIn == null) MaterialTheme.colorScheme.onSurface else c,
        )
    }
}

/** Três perguntas rápidas que ajustam o treino do dia. */
@Composable
fun CheckInDialog(current: CheckIn?, onSave: (CheckIn) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit) {
    var sleep by remember { mutableIntStateOf(current?.sleep ?: -1) }
    var energy by remember { mutableIntStateOf(current?.energy ?: -1) }
    var soreness by remember { mutableIntStateOf(current?.soreness ?: -1) }
    val complete = sleep >= 0 && energy >= 0 && soreness >= 0
    val preview = if (complete) CheckIn(sleep = sleep, energy = energy, soreness = soreness).readiness else null
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.FavoriteBorder, null) },
        title = { Text("Como você está hoje?") },
        text = {
            Column {
                Question("Como você dormiu?", listOf("Mal", "Ok", "Bem"), sleep) { sleep = it }
                Question("Energia agora", listOf("Baixa", "Normal", "Alta"), energy) { energy = it }
                Question("Dor muscular", listOf("Nenhuma", "Leve", "Forte"), soreness, reversed = true) { soreness = it }
                Spacer(Modifier.height(6.dp))
                AnimatedContent(preview, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "res") { p ->
                    if (p == null) Text("Responda as três para o coach ajustar o treino.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else {
                        val c = readinessColor(p)
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.copy(alpha = 0.12f)).padding(12.dp)) {
                            Text(p.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = c)
                            Text(p.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(CheckIn(sleep = sleep, energy = energy, soreness = soreness)) }, enabled = complete) { Text("Ajustar treino") }
        },
        dismissButton = {
            if (current != null) TextButton(onClick = onClear) { Text("Apagar") } else TextButton(onClick = onDismiss) { Text("Agora não") }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Composable
private fun Question(title: String, options: List<String>, value: Int, reversed: Boolean = false, onPick: (Int) -> Unit) {
    Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 12.dp)) {
        options.forEachIndexed { i, label ->
            val sel = value == i
            // Para dor, 0 é o melhor; para o resto, 2 é o melhor
            val good = if (reversed) 2 - i else i
            val tone = when (good) { 0 -> TiredRed; 1 -> AlmostYellow; else -> ReadyGreen }
            val bg by animateColorAsState(if (sel) tone.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHighest, label = "bg")
            Box(
                Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(12.dp)).background(bg).clickable { onPick(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) tone else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/** Análise do coach depois do treino: nota, o que evoluiu e as cargas do próximo treino. */
@Composable
fun WorkoutReviewCard(review: WorkoutReview) {
    val primary = MaterialTheme.colorScheme.primary
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScoreRing(review.score)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("ANÁLISE DO COACH", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = primary)
                Text(review.headline, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text(review.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (review.items.isNotEmpty()) Spacer(Modifier.height(8.dp))
        review.items.forEachIndexed { i, it ->
            val (icon, c) = when (it.kind) {
                ReviewKind.PR -> Icons.Outlined.EmojiEvents to AlmostYellow
                ReviewKind.UP -> Icons.AutoMirrored.Filled.TrendingUp to ReadyGreen
                ReviewKind.DOWN -> Icons.AutoMirrored.Filled.TrendingDown to TiredRed
                ReviewKind.RECOVERY -> Icons.Outlined.Bedtime to VShapeColor
                else -> Icons.Outlined.Info to MaterialTheme.colorScheme.onSurfaceVariant
            }
            ReviewRow(icon, c, it.title, it.detail, Modifier.popIn(80 + i * 50))
        }
        if (review.next.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("PRÓXIMO TREINO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            review.next.forEach { (name, sug) ->
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) {
                    Text(name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.45f))
                    Text(sug, style = MaterialTheme.typography.bodySmall, color = primary, modifier = Modifier.weight(0.55f), textAlign = TextAlign.End)
                }
            }
        }
    }
}

@Composable
private fun ReviewRow(icon: ImageVector, c: Color, title: String, detail: String, modifier: Modifier) {
    Row(modifier.padding(top = 10.dp)) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(c.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(16.dp), tint = c)
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ScoreRing(score: Int) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(score) { anim.animateTo(score / 100f, tween(1100, easing = FastOutSlowInEasing)) }
    val c = when {
        score >= 85 -> ReadyGreen
        score >= 65 -> MaterialTheme.colorScheme.primary
        else -> AlmostYellow
    }
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val st = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            val inset = st.width / 2
            val sz = androidx.compose.ui.geometry.Size(size.width - st.width, size.height - st.width)
            val tl = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, -90f, 360f, false, tl, sz, style = st)
            drawArc(c, -90f, 360f * anim.value, false, tl, sz, style = st)
        }
        Text("${(anim.value * 100).toInt()}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
    }
}

/** Selo compacto da semana do ciclo. */
@Composable
fun CycleChip(c: CycleWeek, short: Boolean = false) {
    val color = if (c.deload) VShapeColor else MaterialTheme.colorScheme.primary
    Row(
        Modifier.clip(CircleShape).background(color.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (c.deload) Icons.Outlined.Spa else Icons.Outlined.Timeline, null, Modifier.size(15.dp), tint = color)
        Spacer(Modifier.width(6.dp))
        Text(
            (if (c.deload) "Deload" else "Ciclo ${c.week}/${c.length}") + if (short) "" else " · reserva ${if (c.deload) "3–4" else c.rirTarget}",
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = color,
        )
    }
}

/** Mesociclo: as semanas do bloco, onde a pessoa está e o que muda em cada fase. */
@Composable
fun CycleCard(c: CycleWeek) {
    val primary = MaterialTheme.colorScheme.primary
    AppCard {
        Text("SEU CICLO DE TREINO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = primary)
        Text("${c.label} · ${c.phase}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..c.length).forEach { w ->
                val isDeload = w == c.length
                val current = w == c.week
                val past = w < c.week
                val tone = if (isDeload) VShapeColor else primary
                val bg by animateColorAsState(
                    when {
                        current -> tone
                        past -> tone.copy(alpha = 0.35f)
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    }, label = "sem",
                )
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(if (current) 10.dp else 6.dp).clip(CircleShape).background(bg))
                    Spacer(Modifier.height(5.dp))
                    Text(
                        if (isDeload) "D" else "$w",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                        color = if (current) tone else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(c.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CycleStat("Reserva", "${c.rirTarget} reps", Modifier.weight(1f))
            CycleStat("Volume", if (c.deload) "−50%" else if (c.extraSets > 0) "+1 série" else "base", Modifier.weight(1f))
            CycleStat("Deload", if (c.deload) "agora" else "em ${c.length - c.week} sem.", Modifier.weight(1f))
        }
    }
}

@Composable
fun CycleStat(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)).padding(10.dp)) {
        FitText(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FitText(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

/** Relatório dos últimos 7 dias com nota e o que ajustar. */
@Composable
fun WeeklyReportCard(r: WeeklyReport, compact: Boolean = false, onClick: (() -> Unit)? = null) {
    val primary = MaterialTheme.colorScheme.primary
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScoreRing(r.score)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("RELATÓRIO DA SEMANA", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = primary)
                Text(r.headline, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text("Últimos 7 dias", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onClick != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CycleStat("Treinos", "${r.workouts}/${r.goal}", Modifier.weight(1f))
            CycleStat("Séries", "${r.hardSets}", Modifier.weight(1f))
            CycleStat("Recordes", "${r.prs}", Modifier.weight(1f))
            CycleStat("Proteína", r.proteinPct?.let { "$it%" } ?: "—", Modifier.weight(1f))
        }
        val list = if (compact) r.actions.take(2) else r.actions
        list.forEachIndexed { i, a ->
            val (icon, c) = when (a.tone) {
                ReportTone.GOOD -> Icons.Outlined.CheckCircle to ReadyGreen
                ReportTone.WARN -> Icons.Outlined.Tune to AlmostYellow
                ReportTone.BAD -> Icons.Outlined.ErrorOutline to TiredRed
                ReportTone.INFO -> Icons.Outlined.Info to VShapeColor
            }
            ReviewRow(icon, c, a.title, a.detail, Modifier.popIn(60 + i * 50))
        }
        if (compact && r.actions.size > 2) Text(
            "Ver relatório completo", style = MaterialTheme.typography.labelLarge, color = primary, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/** Ícone de cada regra do plano. */
private fun ruleIcon(title: String): ImageVector = when (title) {
    "Volume" -> Icons.Outlined.BarChart
    "Esforço" -> Icons.Outlined.LocalFireDepartment
    "Repetições" -> Icons.Outlined.Repeat
    "Progressão" -> Icons.Outlined.Insights
    "Descanso" -> Icons.Outlined.Timer
    "Ciclo" -> Icons.Outlined.Autorenew
    "Dieta" -> Icons.Outlined.Restaurant
    "Passos" -> Icons.Outlined.Hiking
    "Sono" -> Icons.Outlined.Bedtime
    else -> Icons.Outlined.Science
}

/** As regras do plano recomendado: o que a pessoa precisa seguir para crescer. */
@Composable
fun PlanRulesCard(rules: List<PlanRule>, title: String = "SIGA SÓ ISTO", subtitle: String? = "O resto o app faz sozinho.") {
    val primary = MaterialTheme.colorScheme.primary
    AppCard {
        Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = primary)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        rules.forEachIndexed { i, r -> ReviewRow(ruleIcon(r.title), primary, r.title, r.text, Modifier.popIn(40 + i * 40)) }
    }
}
