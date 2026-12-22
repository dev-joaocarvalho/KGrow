package com.kgrow.app.ui.screens

import com.kgrow.app.ui.open
import com.kgrow.app.ui.back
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
import com.kgrow.app.ui.Routes
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing
import java.time.LocalDate
import kotlin.math.roundToInt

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
    val mealPhoto = rememberMealPhoto(vm) { dialog = "apikey" }
    val t = remember(s, data.body) { Nutrition.targets(s, data.body) }
    val weight = Nutrition.currentWeight(s, data.body)
    fun set(block: (Settings) -> Settings) = vm.updateSettings(block)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Nutrição", onBack = { nav.back() }) },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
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
            item {
                DietCalcLink { nav.open(Routes.DIET_CALC) }
            }

            item { SectionTitle("Hoje") }
            item {
                val today = remember(data.food) { data.foodOn(LocalDate.now()) }
                FoodTodayCard(today, t, mealPhoto, onAdd = vm::addFood, onRemove = vm::removeFood, onCustom = { dialog = "food" })
            }

            if (t != null) {
                item { SectionTitle("Para quem é natural") }
                item { NaturalCard(s, t, onMeals = { n -> set { it.copy(mealsPerDay = n) } }) }
            }

            item { SectionTitle("Suplementos com evidência") }
            item {
                val today = LocalDate.now().toEpochDay()
                SupplementsCard(
                    takenToday = today in data.creatineDays,
                    streak = creatineStreak(data.creatineDays, today),
                    weightKg = t?.weightKg,
                    onToggle = vm::toggleCreatine,
                )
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

    MealScanHost(vm)
    when (dialog) {
        "food" -> CustomFoodDialog(onAdd = { vm.addFood(it); dialog = null }, onDismiss = { dialog = null })
        "apikey" -> ApiKeyDialogHost(vm) { dialog = null }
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
                    AnimatedText(String.format(java.util.Locale("pt", "BR"), "%,d", t.kcal), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black))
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
internal fun MacroTile(label: String, grams: Int, color: Color, sub: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        FitText(label, style = MaterialTheme.typography.labelSmall, color = color.legible(), fontWeight = FontWeight.Bold)
        AnimatedText("$grams g", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
        FitText(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    style = MaterialTheme.typography.labelSmall, color = VShapeColor.legible(),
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

/** O que já foi comido hoje contra as metas, com registro em um toque. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodTodayCard(
    today: List<FoodEntry>,
    t: MacroTargets?,
    photo: MealPhoto,
    onAdd: (FoodEntry) -> Unit,
    onRemove: (String) -> Unit,
    onCustom: () -> Unit,
) {
    val sum = today.totals()
    var showAll by remember { mutableStateOf(false) }
    AppCard {
        if (t != null) {
            MacroBar("Calorias", sum.kcal.toDouble(), t.kcal.toDouble(), "kcal", MaterialTheme.colorScheme.primary)
            MacroBar("Proteína", sum.protein, t.proteinG.toDouble(), "g", ProteinColor)
            MacroBar("Carboidrato", sum.carbs, t.carbsG.toDouble(), "g", CarbColor)
            MacroBar("Gordura", sum.fat, t.fatG.toDouble(), "g", FatColor)
            FoodCoach.proteinTip(t.proteinG - sum.protein)?.let { tip ->
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp).padding(top = 2.dp), tint = VShapeColor)
                    Spacer(Modifier.width(6.dp))
                    Text(tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (sum.kcal > t.kcal * 1.1) Text(
                "Passou ${sum.kcal - t.kcal} kcal da meta hoje. Sem drama: amanhã o coach olha a média da semana.",
                style = MaterialTheme.typography.bodySmall, color = AlmostYellow.legible(), modifier = Modifier.padding(top = 6.dp),
            )
        } else {
            Text("${sum.kcal} kcal · ${fmtNum(sum.protein, 0)} g de proteína hoje", style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(12.dp))
        MealPhotoButtons(photo)
        Spacer(Modifier.height(14.dp))
        Text("OU REGISTRE RÁPIDO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            QuickFoods.forEach { f ->
                Text(
                    f.name, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { onAdd(f) }.padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
            Text(
                "+ Outro", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .clickable(onClick = onCustom).padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
        if (today.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("REFEIÇÕES DE HOJE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val list = today.sortedByDescending { it.date }
            (if (showAll) list else list.take(5)).forEach { f ->
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(f.name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${fmtTime(f.date)} · ${f.kcal} kcal · P ${fmtNum(f.proteinG, 0)} · C ${fmtNum(f.carbsG, 0)} · G ${fmtNum(f.fatG, 0)}",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onRemove(f.id) }) { Icon(Icons.Outlined.Close, "Remover", Modifier.size(18.dp)) }
                }
            }
            if (list.size > 5) TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Mostrar menos" else "Ver todas (${list.size})") }
        }
    }
}

@Composable
private fun MacroBar(label: String, value: Double, target: Double, unit: String, color: Color) {
    val p by androidx.compose.animation.core.animateFloatAsState(
        (value / target.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f),
        androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 120f), label = "macro",
    )
    Column(Modifier.padding(vertical = 4.dp)) {
        Row {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(
                "${fmtNum(value, 0)} / ${fmtNum(target, 0)} $unit",
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                color = if (value >= target * 0.95) color else MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(color.copy(alpha = 0.15f))) {
            Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(CircleShape).background(color))
        }
    }
}

@Composable
private fun CustomFoodDialog(onAdd: (FoodEntry) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    var f by remember { mutableStateOf("") }
    // Sem calorias informadas, calcula pelos macros (4/4/9 kcal por grama)
    val auto = ((parseNum(p) ?: 0.0) * 4 + (parseNum(c) ?: 0.0) * 4 + (parseNum(f) ?: 0.0) * 9).toInt()
    val total = kcal.toIntOrNull() ?: auto
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar alimento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nome") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniNum("Proteína", p, Modifier.weight(1f)) { p = it }
                    MiniNum("Carbo", c, Modifier.weight(1f)) { c = it }
                    MiniNum("Gordura", f, Modifier.weight(1f)) { f = it }
                }
                OutlinedTextField(
                    kcal, { kcal = it.filter(Char::isDigit).take(5) }, Modifier.fillMaxWidth(),
                    label = { Text("Calorias") }, placeholder = { Text(if (auto > 0) "$auto (pelos macros)" else "") },
                    suffix = { Text("kcal") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(FoodEntry(name = name.ifBlank { "Refeição" }, kcal = total, proteinG = parseNum(p) ?: 0.0, carbsG = parseNum(c) ?: 0.0, fatG = parseNum(f) ?: 0.0)) },
                enabled = total > 0,
            ) { Text("Adicionar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Composable
private fun MiniNum(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, { onChange(it.take(5)) }, modifier, label = { Text(label) }, suffix = { Text("g") }, singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

/** Dias seguidos com creatina, contando hoje (ou ontem, se hoje ainda não tomou). */
private fun creatineStreak(days: Set<Long>, today: Long): Int {
    var d = if (today in days) today else today - 1
    var n = 0
    while (d in days) { n++; d-- }
    return n
}

/** O que esperar sendo natural: ganho realista, ritmo de peso e proteína por refeição. */
@Composable
private fun NaturalCard(s: Settings, t: MacroTargets, onMeals: (Int) -> Unit) {
    val gain = s.realisticMuscleGainKg(t.weightKg)
    val perMeal = proteinPerMeal(t.proteinG, t.weightKg, s.mealsPerDay)
    AppCard {
        Text("Ganho de músculo realista", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "${fmtNum(gain.start, 1)}–${fmtNum(gain.endInclusive, 1)} kg por mês",
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary,
        )
        Text(
            "Para ${s.experience.label.lowercase()} com ${fmtNum(t.weightKg, 1)} kg, sem hormônios. Promessas acima disso costumam ser água, gordura ou marketing.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (t.targetKgPerWeek != 0.0) {
            Spacer(Modifier.height(10.dp))
            InfoLine(
                "Ritmo de peso ideal",
                (if (t.targetKgPerWeek > 0) "+" else "−") + Nutrition.fmtKg(kotlin.math.abs(t.targetKgPerWeek)) + "/semana",
            )
        }
        Spacer(Modifier.height(14.dp))
        Text("Proteína por refeição", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$perMeal g", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = ProteinColor)
            Spacer(Modifier.width(8.dp))
            Text("em ${s.mealsPerDay} refeições", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (3..6).forEach { n ->
                val sel = s.mealsPerDay == n
                Box(
                    Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (sel) ProteinColor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { onMeals(n) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$n", style = MaterialTheme.typography.labelLarge, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) ProteinColor else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Cada refeição com 0,4 g/kg ou mais de proteína estimula a síntese muscular ao máximo. Uma delas perto de dormir (iogurte, leite, ovos ou caseína) ajuda na recuperação da noite.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Creatina com acompanhamento diário e o que vale ou não tomar, pela força da evidência. */
@Composable
private fun SupplementsCard(takenToday: Boolean, streak: Int, weightKg: Double?, onToggle: () -> Unit) {
    val green = ReadyGreen
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Creatina 3–5 g por dia", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    if (streak > 0) "$streak ${if (streak == 1) "dia" else "dias seguidos"}" else "Todo dia, em qualquer horário",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val bg by androidx.compose.animation.animateColorAsState(if (takenToday) green.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primary, label = "creat")
            Row(
                Modifier.clip(CircleShape).background(bg).clickable(onClick = onToggle).padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (takenToday) Icons.Outlined.CheckCircle else Icons.Outlined.AddCircleOutline, null, Modifier.size(18.dp), tint = if (takenToday) green else MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(6.dp))
                Text(
                    if (takenToday) "Tomei hoje" else "Marcar hoje",
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = if (takenToday) green else MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Supplement("Creatina monoidratada", "Evidência forte", ReadyGreen, "O suplemento mais estudado para força e massa muscular. Não precisa de fase de saturação nem de pausa.")
        Supplement(
            "Cafeína antes do treino", "Evidência forte", ReadyGreen,
            "${weightKg?.let { "${(it * 0.3).roundToInt() * 10}–${(it * 0.6).roundToInt() * 10} mg" } ?: "3–6 mg/kg"} cerca de 45 min antes. Melhora o desempenho; evite à noite para não atrapalhar o sono.",
        )
        Supplement("Whey ou proteína em pó", "Conveniência", AlmostYellow, "Só ajuda a bater a meta de proteína. Não faz nada que a comida não faça.")
        Supplement("Vitamina D", "Se tiver deficiência", AlmostYellow, "Vale a pena só com exame mostrando nível baixo. Confirme com seu médico.")
        Supplement("BCAA, glutamina, pró-hormônios e termogênicos", "Dispensáveis", TiredRed, "Com proteína suficiente na dieta não trazem ganho extra. Pró-hormônios têm risco à saúde e deixam de ser natural.")
    }
}

@Composable
private fun Supplement(name: String, grade: String, c: Color, detail: String) {
    Column(Modifier.padding(top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                grade, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c,
                modifier = Modifier.clip(CircleShape).background(c.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
