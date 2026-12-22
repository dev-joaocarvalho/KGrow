package com.kgrow.app.ui.screens

import com.kgrow.app.ui.back
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Atalho da tela de nutrição para a calculadora. */
@Composable
fun DietCalcLink(onClick: () -> Unit) {
    AppCard(onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Outlined.Calculate, tint = VShapeColor)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Calculadora de dieta", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Veja a conta passo a passo e simule outro peso, objetivo ou rotina.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Calculadora de calorias e macros. Começa com os dados do perfil, recalcula a cada mudança
 * e só salva quando a pessoa pede.
 */
@Composable
fun DietCalculatorScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    val year = LocalDate.now().year
    val profileWeight = remember(s, data.body) { Nutrition.currentWeight(s, data.body) }

    var sex by rememberSaveable { mutableStateOf(s.sex ?: Sex.MALE) }
    var age by rememberSaveable { mutableStateOf(s.birthYear?.let { "${year - it}" } ?: "") }
    var height by rememberSaveable { mutableStateOf(s.heightCm?.toString() ?: "") }
    var weight by rememberSaveable { mutableStateOf(profileWeight?.let { fmtNum(s.toDisplay(it), 1) } ?: "") }
    var activity by rememberSaveable { mutableStateOf(s.activity) }
    var days by rememberSaveable { mutableIntStateOf(s.weeklyGoal) }
    var goal by rememberSaveable { mutableStateOf(s.goal) }
    var meals by rememberSaveable { mutableIntStateOf(s.mealsPerDay) }

    val ageN = age.toIntOrNull()?.takeIf { it in 14..90 }
    val heightN = parseNum(height)?.let { if (it < 3) it * 100 else it }?.roundToInt()?.takeIf { it in 120..230 }
    val kg = parseNum(weight)?.let { s.fromDisplay(it) }?.takeIf { it in 30.0..300.0 }

    val sim = s.copy(
        sex = sex, birthYear = ageN?.let { year - it }, heightCm = heightN, profileWeightKg = kg,
        activity = activity, weeklyGoal = days, goal = goal, mealsPerDay = meals,
    )
    // Sem histórico de peso: a calculadora mostra a conta base, sem o ajuste do coach pela evolução
    val t = remember(sim) { Nutrition.targets(sim, emptyList()) }
    val energy = if (ageN != null && heightN != null && kg != null) Nutrition.energy(sex, kg, heightN, ageN, activity, days) else null
    val coachAdjustment = remember(s, data.body) { Nutrition.targets(s, data.body)?.adjustment ?: 0 }

    val weightChanged = kg != null && (profileWeight == null || abs(kg - profileWeight) >= 0.05)
    val changed = sim.sex != s.sex || sim.birthYear != s.birthYear || sim.heightCm != s.heightCm || activity != s.activity ||
        days != s.weeklyGoal || goal != s.goal || meals != s.mealsPerDay || weightChanged

    fun applyToProfile() {
        if (t == null) return
        vm.updateSettings {
            it.copy(
                sex = sex, birthYear = sim.birthYear, heightCm = heightN, profileWeightKg = kg ?: it.profileWeightKg,
                activity = activity, weeklyGoal = days, goal = goal, mealsPerDay = meals,
            )
        }
        if (weightChanged && kg != null) vm.saveBody(BodyEntry(weightKg = kg))
        vm.toast("Metas atualizadas: ${fmtInt(t.kcal)} kcal por dia")
        nav.popBackStack()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Calculadora de dieta", onBack = { nav.back() }) },
        bottomBar = {
            if (changed && t != null) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Button(
                        onClick = { applyToProfile() },
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = sp.screen, vertical = 12.dp).height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("Usar como minhas metas · ${fmtInt(t.kcal)} kcal", fontWeight = FontWeight.Bold) }
                }
            }
        },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            item {
                Text(
                    "Começa com os seus dados. Mude o que quiser e o resultado se atualiza na hora.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                AppCard {
                    Text("Sexo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Sex.entries.forEach { x -> CalcOption(x.label, null, sex == x, Modifier.weight(1f)) { sex = x } }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalcField("Idade", age, "anos", KeyboardType.Number, Modifier.weight(1f)) { age = it.filter(Char::isDigit).take(2) }
                        CalcField("Altura", height, "cm", KeyboardType.Number, Modifier.weight(1f)) { height = it.take(5) }
                        CalcField("Peso", weight, s.unit.label, KeyboardType.Decimal, Modifier.weight(1f)) { weight = it.take(5) }
                    }
                }
            }

            item { SectionTitle("Atividade fora da academia") }
            item {
                OptionGrid(ActivityLevel.entries, { it == activity }, { a -> a.label }, { a -> "×${fmtNum(a.factor, 2)} no basal" }) { activity = it }
            }

            item { SectionTitle("Treinos por semana") }
            item {
                val options = ((2..6) + s.weeklyGoal).distinct().sorted()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { n -> CalcOption("$n", null, days == n, Modifier.weight(1f)) { days = n } }
                }
            }

            item { SectionTitle("Objetivo") }
            item {
                OptionGrid(BodyGoal.entries, { it == goal }, { g -> g.label }, { g -> goalEffect(s.copy(goal = g)) }) { goal = it }
            }

            if (t == null || energy == null) {
                item {
                    AppCard {
                        Text("Preencha idade, altura e peso", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Idade de 14 a 90 anos, altura em centímetros e peso em ${s.unit.label}.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                return@FadingList
            }

            item { SectionTitle("Resultado") }
            item { CalcHero(t, goal) }

            item { SectionTitle("A conta, passo a passo") }
            item {
                val maintenance = energy.maintenance.roundToInt()
                AppCard {
                    StepLine("Metabolismo basal", "O que o corpo gasta em repouso (fórmula de Mifflin-St Jeor)", fmtInt(energy.bmr.roundToInt()))
                    StepLine("Dia a dia · ${activity.label.lowercase()}", "Trabalho, passos e tarefas: ×${fmtNum(activity.factor, 2)} no basal", "+" + fmtInt(energy.daily.roundToInt()))
                    StepLine("Treinos · $days por semana", "Cerca de 350 kcal por sessão, divididas pelos 7 dias", "+" + fmtInt(energy.training.roundToInt()))
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    StepLine("Para manter o peso", null, fmtInt(maintenance), bold = true)
                    val delta = t.kcal - maintenance
                    StepLine("Objetivo · ${goal.label.lowercase()}", goalEffect(sim), (if (delta >= 0) "+" else "−") + fmtInt(abs(delta)))
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    StepLine("Meta diária", null, "${fmtInt(t.kcal)} kcal", bold = true, color = MaterialTheme.colorScheme.primary)

                    Spacer(Modifier.height(14.dp))
                    Text("MACROS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    StepLine(
                        "Proteína", "${fmtNum(goal.proteinPerKg, 1)} g por kg de peso: protege e constrói músculo",
                        "${t.proteinG} g", dot = ProteinColor,
                    )
                    StepLine(
                        "Gordura", "25% das calorias, no mínimo 0,7 g por kg, para os hormônios",
                        "${t.fatG} g", dot = FatColor,
                    )
                    StepLine(
                        "Carboidrato", "O restante das calorias: energia para treinar pesado",
                        "${t.carbsG} g", dot = CarbColor,
                    )
                    StepLine("Fibras e água", "14 g de fibra a cada 1.000 kcal; 35 ml de água por kg, mais um pouco pelos treinos", "${t.fiberG} g · ${fmtNum(t.waterMl / 1000.0, 1)} L")
                }
            }

            item { SectionTitle("Ritmo esperado") }
            item {
                AppCard {
                    val perWeek = t.targetKgPerWeek
                    if (perWeek == 0.0) {
                        Text("Peso estável", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        Text(
                            if (goal == BodyGoal.RECOMP) "Na recomposição a balança quase não mexe: a mudança aparece no espelho, nas medidas e nas cargas."
                            else "Calorias iguais ao gasto: o peso fica parado e o treino mantém o shape.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val sign = if (perWeek > 0) "+" else "−"
                        Text("$sign${Nutrition.fmtKg(abs(perWeek))} por semana", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(4, 8, 12).forEach { w ->
                                val end = t.weightKg + perWeek * w
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(10.dp),
                                ) {
                                    Text("$w semanas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(s.fmtWeight(end), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (perWeek > 0) "Ganhar mais rápido que isso não faz crescer mais músculo: o excesso vira gordura."
                            else "Perder mais rápido que isso aumenta a perda de músculo. Mantenha a proteína e o treino pesado.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item { SectionTitle("Por refeição") }
            item {
                AppCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (3..6).forEach { n -> CalcOption("$n", "refeições", meals == n, Modifier.weight(1f)) { meals = n } }
                    }
                    Spacer(Modifier.height(12.dp))
                    val perMealProtein = proteinPerMeal(t.proteinG, t.weightKg, meals)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PerMeal("Calorias", "${fmtInt(t.kcal / meals)} kcal", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        PerMeal("Proteína", "$perMealProtein g", ProteinColor, Modifier.weight(1f))
                        PerMeal("Carbo", "${t.carbsG / meals} g", CarbColor, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Cada refeição com 0,4 g de proteína por kg ou mais estimula o crescimento ao máximo.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                if (!changed) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.CheckCircle, null, Modifier.size(18.dp), tint = ReadyGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Estes são os seus dados: a conta é a mesma das suas metas." +
                                if (coachAdjustment != 0) " O coach ainda soma ${if (coachAdjustment > 0) "+" else ""}$coachAdjustment kcal pela sua evolução de peso." else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Text(
                    "Estimativas para pessoas saudáveis. A fórmula erra uns 10% para mais ou para menos: o coach corrige pela sua balança depois de 2 semanas de pesagens.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun fmtInt(v: Int) = String.format(Locale("pt", "BR"), "%,d", v)

/** Efeito do objetivo nas calorias, para mostrar junto da opção. */
private fun goalEffect(s: Settings): String {
    val f = s.goalKcalFactor()
    return when {
        s.goal == BodyGoal.RECOMP -> "−150 kcal da manutenção"
        f > 1 -> "+${((f - 1) * 100).roundToInt()}% sobre a manutenção"
        f < 1 -> "−${((1 - f) * 100).roundToInt()}% da manutenção"
        else -> "Igual à manutenção"
    }
}

@Composable
private fun CalcHero(t: MacroTargets, goal: BodyGoal) {
    val primary = MaterialTheme.colorScheme.primary
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("META DIÁRIA · ${goal.label.uppercase()}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = primary)
                Row(verticalAlignment = Alignment.Bottom) {
                    AnimatedText(fmtInt(t.kcal), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black))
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
    }
}

@Composable
private fun StepLine(title: String, detail: String?, value: String, bold: Boolean = false, color: Color? = null, dot: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        if (dot != null) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title, style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, color = color ?: MaterialTheme.colorScheme.onSurface,
            )
            if (detail != null) Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            value, style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Bold, color = color ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun CalcField(label: String, value: String, suffix: String, type: KeyboardType, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, modifier, label = { Text("$label ($suffix)", maxLines = 1) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type),
    )
}

@Composable
private fun CalcOption(label: String, sub: String?, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier.clip(RoundedCornerShape(14.dp))
            .background(if (selected) primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (selected) Modifier.border(1.dp, primary.copy(alpha = 0.6f), RoundedCornerShape(14.dp)) else Modifier)
            .clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FitText(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (selected) primary else MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun <T> OptionGrid(options: List<T>, isSelected: (T) -> Boolean, title: (T) -> String, detail: (T) -> String, onPick: (T) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { o ->
                    val sel = isSelected(o)
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .background(if (sel) primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer)
                            .then(if (sel) Modifier.border(1.dp, primary.copy(alpha = 0.6f), RoundedCornerShape(16.dp)) else Modifier)
                            .clickable { onPick(o) }.padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        FitText(title(o), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (sel) primary else MaterialTheme.colorScheme.onSurface)
                        Text(detail(o), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PerMeal(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 10.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
    }
}
