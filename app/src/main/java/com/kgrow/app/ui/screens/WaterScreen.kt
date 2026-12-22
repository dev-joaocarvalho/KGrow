package com.kgrow.app.ui.screens

import com.kgrow.app.ui.back
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

val WaterBlue = Color(0xFF3BA7FF)
private val WaterDeep = Color(0xFF1565D8)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaterScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    val ctx = LocalContext.current
    val today = remember(data.water) { data.waterToday() }
    val total = today.sumOf { it.ml }
    val goal = s.waterGoalMl.coerceAtLeast(250)
    val week = remember(data.water) { data.waterByDay(7) }
    val streak = remember(data.water, goal) { data.waterStreak(goal) }
    val lastWeight = data.body.lastOrNull { it.weightKg != null }?.weightKg
    var custom by remember { mutableStateOf(false) }
    var editCups by remember { mutableStateOf(false) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) vm.toast("Sem permissão de notificação, os lembretes não aparecem")
    }
    fun setReminders(on: Boolean) {
        vm.updateSettings { it.copy(waterReminders = on) }
        if (on && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Água", onBack = { nav.back() }) },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            item {
                AppCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        WaterGlass(total / goal.toFloat(), Modifier.width(150.dp).height(200.dp))
                        Spacer(Modifier.height(14.dp))
                        AnimatedText(fmtWater(total), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold))
                        val pct = (total * 100f / goal).toInt()
                        if (total >= goal) Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, null, tint = WaterBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Meta de ${fmtWater(goal)} batida · $pct%", color = WaterBlue.legible(), style = MaterialTheme.typography.bodyMedium)
                        } else Text(
                            "de ${fmtWater(goal)} · $pct% · faltam ${fmtWater(goal - total)}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            s.waterCups.take(3).forEach { ml ->
                                CupButton(ml, Modifier.weight(1f).pressScale(0.93f)) { vm.addWater(ml) }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { custom = true }, modifier = Modifier.weight(1.5f), contentPadding = PaddingValues(horizontal = 12.dp)) {
                                Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); FitText("Outra quantidade")
                            }
                            OutlinedButton(onClick = vm::undoWater, enabled = today.isNotEmpty(), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 10.dp)) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); FitText("Desfazer")
                            }
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(sp.gap)) {
                    StatTile("Sequência", "$streak ${if (streak == 1) "dia" else "dias"}", Modifier.weight(1f), Icons.Outlined.LocalFireDepartment)
                    val avg = week.map { it.second }.filter { it > 0 }.let { if (it.isEmpty()) 0 else it.average().toInt() }
                    StatTile("Média 7 dias", fmtWater(avg), Modifier.weight(1f), Icons.Outlined.WaterDrop)
                    StatTile("Copos hoje", "${today.size}", Modifier.weight(1f), Icons.Outlined.LocalDrink)
                }
            }

            item {
                AppCard {
                    Text("Últimos 7 dias", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    BarChart(
                        week.map { (d, ml) -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("pt-BR")).take(3) to ml / 1000.0 },
                        goal = goal / 1000.0,
                    )
                }
            }

            item { SectionTitle("Hoje") }
            if (today.isEmpty()) item {
                AppCard { EmptyState(Icons.Outlined.WaterDrop, "Nenhum copo ainda", "Toque em um dos botões acima para registrar.") }
            } else item {
                AppCard(padding = 0.dp) {
                    today.forEach { e ->
                        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.WaterDrop, null, tint = WaterBlue, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(fmtWater(e.ml), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(
                                java.time.Instant.ofEpochMilli(e.time).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
                                    .let { "%02d:%02d".format(it.hour, it.minute) },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            IconButton(onClick = { vm.removeWater(e.id) }) {
                                Icon(Icons.Outlined.Close, "Remover", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            item { SectionTitle("Meta e lembretes") }
            item {
                AppCard {
                    Text("Meta diária", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Stepper(
                        "ml por dia", goal, Modifier.fillMaxWidth(),
                        onMinus = { vm.updateSettings { it.copy(waterGoalMl = (it.waterGoalMl - 250).coerceAtLeast(500)) } },
                        onPlus = { vm.updateSettings { it.copy(waterGoalMl = (it.waterGoalMl + 250).coerceAtMost(8000)) } },
                    )
                    if (lastWeight != null) {
                        val suggestion = suggestedWaterGoal(lastWeight)
                        if (suggestion != goal) TextButton(onClick = { vm.updateSettings { it.copy(waterGoalMl = suggestion) } }) {
                            Text("Usar ${fmtWater(suggestion)} (35 ml × ${s.fmtWeight(lastWeight)})")
                        }
                    } else Text(
                        "Dica: registre seu peso em Corpo para receber uma sugestão de meta.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )

                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Copos rápidos", style = MaterialTheme.typography.titleSmall)
                            Text(s.waterCups.joinToString(" · ") { fmtWater(it) }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { editCups = true }) { Text("Editar") }
                    }

                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Row(Modifier.fillMaxWidth().clickable { setReminders(!s.waterReminders) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Lembretes", style = MaterialTheme.typography.titleSmall)
                            Text("Avisa enquanto a meta não for batida, com botões para registrar o copo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(s.waterReminders, ::setReminders)
                    }
                    if (s.waterReminders) {
                        Text("A cada", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(60 to "1 h", 90 to "1h30", 120 to "2 h", 180 to "3 h").forEach { (min, label) ->
                                AppChip(
                                    selected = s.waterReminderEveryMin == min,
                                    onClick = { vm.updateSettings { it.copy(waterReminderEveryMin = min) } },
                                    label = { Text(label) },
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Stepper(
                                "começa (hora)", s.waterReminderStart, Modifier.weight(1f),
                                onMinus = { vm.updateSettings { it.copy(waterReminderStart = (it.waterReminderStart - 1).coerceAtLeast(0)) } },
                                onPlus = { vm.updateSettings { it.copy(waterReminderStart = (it.waterReminderStart + 1).coerceAtMost(it.waterReminderEnd - 1)) } },
                            )
                            Stepper(
                                "termina (hora)", s.waterReminderEnd, Modifier.weight(1f),
                                onMinus = { vm.updateSettings { it.copy(waterReminderEnd = (it.waterReminderEnd - 1).coerceAtLeast(it.waterReminderStart + 1)) } },
                                onPlus = { vm.updateSettings { it.copy(waterReminderEnd = (it.waterReminderEnd + 1).coerceAtMost(24)) } },
                            )
                        }
                    }
                }
            }
        }
    }

    if (custom) TextInputDialog(
        title = "Registrar água", initial = "", label = "Quantidade (ml)",
        keyboardType = KeyboardType.Number,
        onConfirm = { t -> t.filter(Char::isDigit).toIntOrNull()?.takeIf { it in 1..5000 }?.let(vm::addWater); custom = false },
        onDismiss = { custom = false },
    )
    if (editCups) TextInputDialog(
        title = "Copos rápidos", initial = s.waterCups.joinToString(", "), label = "Até 3 valores em ml, separados por vírgula",
        onConfirm = { t ->
            val cups = t.split(',', ';', ' ').mapNotNull { it.trim().toIntOrNull() }.filter { it in 10..3000 }.distinct().take(3)
            if (cups.isNotEmpty()) vm.updateSettings { it.copy(waterCups = cups) }
            editCups = false
        },
        onDismiss = { editCups = false },
    )
}

@Composable
private fun CupButton(ml: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(WaterBlue.copy(alpha = 0.14f))
            .border(1.dp, WaterBlue.copy(alpha = 0.35f), MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(if (ml >= 500) Icons.Outlined.WaterDrop else Icons.Outlined.LocalDrink, null, tint = WaterBlue)
        Spacer(Modifier.height(4.dp))
        FitText("+${fmtWater(ml)}", Modifier.padding(horizontal = 4.dp), fontWeight = FontWeight.Bold, color = WaterBlue.legible(), textAlign = TextAlign.Center)
    }
}

/** Copo com nível animado e superfície ondulando. */
@Composable
fun WaterGlass(progress: Float, modifier: Modifier = Modifier, corner: Dp = 28.dp) {
    val level by animateFloatAsState(progress.coerceIn(0f, 1f), spring(dampingRatio = 0.6f, stiffness = 60f), label = "level")
    val phase by rememberInfiniteTransition(label = "wave").animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "phase",
    )
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val outline = WaterBlue.copy(alpha = 0.5f)
    Box(
        modifier
            .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = corner, bottomEnd = corner))
            .background(track.copy(alpha = 0.6f))
            .border(1.5.dp, outline, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = corner, bottomEnd = corner)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (level <= 0f) return@Canvas
            val top = size.height * (1f - level)
            val amp = if (level >= 1f) 0f else 7.dp.toPx() * (0.5f + 0.5f * (1f - level))
            fun wave(shift: Float, a: Float) = Path().apply {
                moveTo(0f, size.height)
                lineTo(0f, top)
                var x = 0f
                val step = 6f
                while (x <= size.width) {
                    lineTo(x, top + a * sin((x / size.width) * 2f * PI.toFloat() + phase + shift))
                    x += step
                }
                lineTo(size.width, size.height)
                close()
            }
            drawPath(wave(PI.toFloat(), amp * 0.8f), WaterBlue.copy(alpha = 0.35f))
            drawPath(
                wave(0f, amp),
                Brush.verticalGradient(listOf(WaterBlue, WaterDeep), startY = top, endY = size.height),
            )
            // Bolhas discretas subindo
            val bubbles = listOf(0.22f to 0.0f, 0.55f to 0.33f, 0.78f to 0.66f)
            bubbles.forEach { (fx, off) ->
                val t = ((phase / (2 * PI).toFloat()) + off) % 1f
                val y = size.height - (size.height - top) * t
                if (y > top + 6.dp.toPx()) drawCircle(Color.White.copy(alpha = 0.25f * (1f - t)), 3.dp.toPx(), Offset(size.width * fx, y))
            }
        }
    }
}
