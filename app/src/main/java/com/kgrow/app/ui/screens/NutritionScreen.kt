package com.kgrow.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing
import java.time.LocalDate

val ProteinColor = Color(0xFFFF6B8A)
val CarbColor = Color(0xFFFFC53D)
val FatColor = Color(0xFF38BDF8)

/** Perfil e metas diárias de calorias e macros, ajustadas pelo objetivo e pela evolução do peso. */
@Composable
fun NutritionScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    var dialog by remember { mutableStateOf<String?>(null) }
    val t = remember(s, data.body) { Nutrition.targets(s, data.body) }
    val weight = Nutrition.currentWeight(s, data.body)
    fun set(block: (Settings) -> Settings) = vm.updateSettings(block)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Nutrição", onBack = { nav.popBackStack() }) },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            item {
                if (t != null) MacroHero(t, s.goal)
                else AppCard {
                    Text("Complete seu perfil", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Falta: ${Nutrition.missing(s, data.body).joinToString(", ")}. Com isso o coach calcula calorias, proteína, carboidrato e gordura para o seu objetivo.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item { SectionTitle("Objetivo") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BodyGoal.entries.forEach { g ->
                        ChoiceRow(g.label, g.detail, s.goal == g) { set { it.copy(goal = g) } }
                    }
                }
            }

            item { SectionTitle("Seus dados") }
            item {
                AppCard(padding = 0.dp) {
                    ProfileRow(Icons.Outlined.Wc, "Sexo", s.sex?.label ?: "Definir") { dialog = "sex" }
                    ProfileRow(Icons.Outlined.Cake, "Idade", s.birthYear?.let { "${LocalDate.now().year - it} anos" } ?: "Definir") { dialog = "age" }
                    ProfileRow(Icons.Outlined.Height, "Altura", s.heightCm?.let { "$it cm" } ?: "Definir") { dialog = "height" }
                    ProfileRow(
                        Icons.Outlined.MonitorWeight, "Peso",
                        weight?.let { s.fmtWeight(it) + if (data.body.any { b -> b.weightKg != null }) " · último registro" else "" } ?: "Definir",
                    ) { dialog = "weight" }
                }
            }

            item { SectionTitle("Atividade fora da academia") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActivityLevel.entries.forEach { a ->
                        ChoiceRow(a.label, a.detail, s.activity == a) { set { it.copy(activity = a) } }
                    }
                    Text(
                        "O gasto dos treinos entra à parte, pela sua meta de ${s.weeklyGoal} treinos por semana.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (t != null) {
                item { SectionTitle("Como o coach chegou nisso") }
                item {
                    AppCard {
                        InfoLine("Gasto estimado para manter o peso", "${t.maintenance} kcal")
                        InfoLine("Meta de ritmo", if (t.targetKgPerWeek == 0.0) "manter o peso" else (if (t.targetKgPerWeek > 0) "+" else "−") + Nutrition.fmtKg(kotlin.math.abs(t.targetKgPerWeek)) + "/semana")
                        t.trendKgPerWeek?.let { InfoLine("Seu ritmo real (3 semanas)", (if (it >= 0) "+" else "−") + Nutrition.fmtKg(kotlin.math.abs(it)) + "/semana") }
                        if (t.adjustment != 0) InfoLine("Ajuste do coach", (if (t.adjustment > 0) "+" else "") + "${t.adjustment} kcal/dia")
                        Spacer(Modifier.height(8.dp))
                        t.notes.forEach { n ->
                            Row(Modifier.padding(top = 6.dp)) {
                                Box(Modifier.padding(top = 7.dp).size(6.dp).clip(CircleShape).background(VShapeColor))
                                Spacer(Modifier.width(8.dp))
                                Text(n, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (s.waterGoalMl != t.waterMl) {
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = { set { it.copy(waterGoalMl = t.waterMl) } }, contentPadding = PaddingValues(0.dp)) {
                                Text("Usar ${fmtNum(t.waterMl / 1000.0, 2)} L como meta de água")
                            }
                        }
                    }
                }
                item {
                    Text(
                        "Estimativas para pessoas saudáveis. Com alguma condição de saúde, confirme com um nutricionista.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    when (dialog) {
        "sex" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Sexo") },
            text = {
                Column {
                    Sex.entries.forEach { x ->
                        Row(Modifier.fillMaxWidth().clickable { set { it.copy(sex = x) }; dialog = null }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(s.sex == x, { set { it.copy(sex = x) }; dialog = null })
                            Text(x.label)
                        }
                    }
                    Text("Usado só na fórmula do gasto calórico.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Fechar") } },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
        "age" -> TextInputDialog("Idade", s.birthYear?.let { "${LocalDate.now().year - it}" } ?: "", "Anos",
            onConfirm = { v -> v.trim().toIntOrNull()?.takeIf { it in 14..90 }?.let { a -> set { it.copy(birthYear = LocalDate.now().year - a) } } },
            onDismiss = { dialog = null }, keyboardType = KeyboardType.Number)
        "height" -> TextInputDialog("Altura", s.heightCm?.toString() ?: "", "Centímetros",
            onConfirm = { v -> parseNum(v)?.let { h -> (if (h < 3) h * 100 else h).toInt().takeIf { it in 120..230 }?.let { c -> set { it.copy(heightCm = c) } } } },
            onDismiss = { dialog = null }, keyboardType = KeyboardType.Decimal)
        "weight" -> TextInputDialog("Peso", weight?.let { fmtNum(s.toDisplay(it), 1) } ?: "", s.unit.label,
            onConfirm = { v ->
                parseNum(v)?.let { n ->
                    val kg = s.fromDisplay(n)
                    if (kg in 30.0..300.0) {
                        set { it.copy(profileWeightKg = kg) }
                        vm.saveBody(BodyEntry(weightKg = kg))
                    }
                }
            },
            onDismiss = { dialog = null }, keyboardType = KeyboardType.Decimal)
    }
}

@Composable
private fun MacroHero(t: MacroTargets, goal: BodyGoal) {
    val primary = MaterialTheme.colorScheme.primary
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("META DIÁRIA · ${goal.label.uppercase()}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = primary)
                Row(verticalAlignment = Alignment.Bottom) {
                    AnimatedText("${t.kcal}", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black))
                    Spacer(Modifier.width(6.dp))
                    Text("kcal", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                }
            }
            MacroDonut(t, Modifier.size(84.dp))
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MacroTile("Proteína", t.proteinG, ProteinColor, "${fmtNum(t.proteinG / t.weightKg, 1)} g/kg", Modifier.weight(1f))
            MacroTile("Carboidrato", t.carbsG, CarbColor, "${(t.carbsG * 400 / t.kcal.coerceAtLeast(1))}% kcal", Modifier.weight(1f))
            MacroTile("Gordura", t.fatG, FatColor, "${(t.fatG * 900 / t.kcal.coerceAtLeast(1))}% kcal", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Fibras ${t.fiberG} g", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Água ${fmtNum(t.waterMl / 1000.0, 2)} L", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MacroTile(label: String, grams: Int, color: Color, sub: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
        AnimatedText("$grams g", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MacroDonut(t: MacroTargets, modifier: Modifier) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    androidx.compose.foundation.Canvas(modifier) {
        val stroke = 10.dp.toPx()
        val total = (t.proteinG * 4 + t.carbsG * 4 + t.fatG * 9).toFloat().coerceAtLeast(1f)
        val parts = listOf(t.proteinG * 4 / total to ProteinColor, t.carbsG * 4 / total to CarbColor, t.fatG * 9 / total to FatColor)
        val tl = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2)
        val sz = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
        drawArc(track, 0f, 360f, false, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
        var start = -90f
        parts.forEach { (f, c) ->
            val sweep = 360f * f
            drawArc(c, start + 2f, (sweep - 4f).coerceAtLeast(1f), false, tl, sz,
                style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            start += sweep
        }
    }
}

/** Resumo das metas de nutrição na tela inicial. */
@Composable
fun NutritionCard(t: MacroTargets?, goal: BodyGoal, missing: List<String>, onOpen: () -> Unit) {
    AppCard(onClick = onOpen) {
        if (t == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Outlined.Restaurant, tint = ProteinColor)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Metas de nutrição", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Informe ${missing.joinToString(", ")} e seu objetivo para ver calorias e macros do dia.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@AppCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            MacroDonut(t, Modifier.size(56.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Nutrição · ${goal.label}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${t.kcal} kcal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                if (t.adjustment != 0) Text(
                    "Coach: ${if (t.adjustment > 0) "+" else ""}${t.adjustment} kcal pela sua evolução",
                    style = MaterialTheme.typography.labelSmall, color = VShapeColor,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MacroPill("P", t.proteinG, ProteinColor, Modifier.weight(1f))
            MacroPill("C", t.carbsG, CarbColor, Modifier.weight(1f))
            MacroPill("G", t.fatG, FatColor, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MacroPill(letter: String, g: Int, c: Color, modifier: Modifier) {
    Row(
        modifier.clip(CircleShape).background(c.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Text(letter, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black, color = c)
        Spacer(Modifier.width(6.dp))
        Text("$g g", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ChoiceRow(title: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (selected) primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainer)
            .then(if (selected) Modifier.border(1.dp, primary.copy(alpha = 0.6f), RoundedCornerShape(16.dp)) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (selected) primary else MaterialTheme.colorScheme.onSurface)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RadioButton(selected, onClick)
    }
}

@Composable
private fun ProfileRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(14.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
    }
}
