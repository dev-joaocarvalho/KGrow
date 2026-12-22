package com.kgrow.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kgrow.app.data.*

/** Semana planejada pelo coach: em quais dias treinar, o foco de cada um e quando descansar. */
@Composable
fun WeekPlanCard(days: List<PlannedDay>, onOpenToday: (() -> Unit)? = null) {
    if (days.isEmpty()) return
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val day = days.getOrElse(selected) { days.first() }
    val primary = MaterialTheme.colorScheme.primary
    val trainDays = days.count { !it.rest }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Sua semana com o coach", style = MaterialTheme.typography.titleMedium)
                Text(
                    plural(trainDays, "treino", "treinos") + " e " + plural(days.size - trainDays, "descanso", "descansos") + " nos próximos ${days.size} dias",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEachIndexed { i, d ->
                val sel = i == selected
                val c = if (d.rest) AlmostYellow.legible() else primary
                val bg by androidx.compose.animation.animateColorAsState(if (sel) c.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f), label = "dia")
                val lift by androidx.compose.animation.core.animateFloatAsState(if (sel) 1.06f else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 500f), label = "lift")
                Column(
                    Modifier.weight(1f).graphicsLayer { scaleX = lift; scaleY = lift }.clip(RoundedCornerShape(14.dp))
                        .background(bg)
                        .then(if (sel) Modifier.border(1.dp, c.copy(alpha = 0.6f), RoundedCornerShape(14.dp)) else Modifier)
                        .clickable { selected = i }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (i == 0) "Hoje" else d.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.forLanguageTag("pt-BR")).take(3).replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelSmall, maxLines = 1,
                        color = if (sel) c else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Icon(
                        if (d.rest) Icons.Outlined.Bedtime else Icons.Outlined.FitnessCenter, null,
                        Modifier.size(18.dp), tint = if (d.rest) c.copy(alpha = if (sel) 1f else 0.7f) else c,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text("${d.date.dayOfMonth}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        AnimatedContent(day, label = "diaSel", transitionSpec = { (fadeIn(tween(220)) + slideInVertically { it / 6 }) togetherWith fadeOut(tween(120)) using androidx.compose.animation.SizeTransform(clip = false) }) { day ->
        Column {
        Text(
            "${day.label} · ${day.plan?.title ?: "Descanso"}",
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
            color = if (day.rest) AlmostYellow.legible() else MaterialTheme.colorScheme.onSurface,
        )
        Text(day.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        day.plan?.let { p ->
            Text(
                plural(p.exercises.size, "exercício", "exercícios") + " · ${DailyPlanner.minutesLabel(p.minutes)}",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (onOpenToday != null && selected == 0 && !day.rest) {
            TextButton(onClick = onOpenToday, contentPadding = PaddingValues(0.dp)) { Text("Ver o treino de hoje") }
        }
        }
        }
    }
}

/** Convite para cadastrar a academia, para o coach só sugerir o que existe lá. */
@Composable
fun GymSetupCard(onOpen: () -> Unit) {
    AppCard(onClick = onOpen, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Outlined.Store, tint = VShapeColor)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Configure sua academia", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Diga o que tem na sua academia e o coach só monta treinos com o que existe lá.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Faixa no topo do treino ao vivo com a próxima série recomendada. */
@Composable
fun NextUpBanner(text: String?, detail: String?, onGo: () -> Unit) {
    AnimatedVisibility(text != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        val primary = MaterialTheme.colorScheme.primary
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(16.dp)).background(primary.copy(alpha = 0.12f))
                .clickable(onClick = onGo).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(primary))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(text.orEmpty(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!detail.isNullOrBlank()) Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, "Ir", tint = primary, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * Troca inteligente: a pessoa diz se o aparelho está ocupado ou se a academia não tem,
 * e o coach mostra as melhores alternativas para o mesmo músculo e movimento.
 */
@Composable
fun SmartSwapDialog(
    exerciseName: String,
    suggestions: List<Substitute>,
    onPick: (exerciseId: String, noEquipment: Boolean) -> Unit,
    onBrowse: () -> Unit,
    onDismiss: () -> Unit,
) {
    var noEquipment by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.SwapHoriz, null) },
        title = { Text("Trocar $exerciseName", maxLines = 2) },
        text = {
            Column(Modifier.fadingScroll(rememberScrollState())) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(!noEquipment, { noEquipment = false }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Ocupado agora") }
                    SegmentedButton(noEquipment, { noEquipment = true }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Não tenho") }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (noEquipment) "O coach troca agora e deixa de sugerir esse aparelho nos próximos treinos."
                    else "Troca só neste treino. Melhores opções para o mesmo músculo e movimento:",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                if (suggestions.isEmpty()) Text("Nenhuma alternativa disponível com os equipamentos da sua academia.", style = MaterialTheme.typography.bodyMedium)
                suggestions.forEachIndexed { i, s ->
                    Row(
                        Modifier.popIn(delayMs = 60 + i * 60).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (i == 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable { onPick(s.exercise.id, noEquipment) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExerciseThumb(s.exercise, 44.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(s.exercise.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false))
                                if (i == 0) {
                                    Spacer(Modifier.width(6.dp))
                                    Text("melhor", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text("${s.exercise.equipment.label} · ${s.reason}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onBrowse) { Text("Ver todos") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}
