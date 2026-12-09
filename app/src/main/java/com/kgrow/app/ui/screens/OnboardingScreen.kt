package com.kgrow.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kgrow.app.AppViewModel
import com.kgrow.app.R
import com.kgrow.app.data.*
import com.kgrow.app.ui.components.*
import java.time.LocalDate

private const val STEPS = 7

/** Primeiro acesso em etapas curtas: o app aprende quem é a pessoa e monta o plano dela. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingDialog(vm: AppViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var forward by remember { mutableStateOf(true) }
    var name by rememberSaveable { mutableStateOf(s.userName) }
    var age by rememberSaveable { mutableStateOf(s.age?.toString() ?: "") }
    var height by rememberSaveable { mutableStateOf(s.heightCm?.toString() ?: "") }
    var weight by rememberSaveable { mutableStateOf(s.profileWeightKg?.let { fmtNum(it, 1) } ?: "") }
    fun set(block: (Settings) -> Settings) = vm.updateSettings(block)

    fun saveBody() {
        val a = age.trim().toIntOrNull()?.takeIf { it in 14..90 }
        val h = parseNum(height)?.let { if (it < 3) it * 100 else it }?.toInt()?.takeIf { it in 120..230 }
        val w = parseNum(weight)?.takeIf { it in 30.0..300.0 }
        set { it.copy(birthYear = a?.let { LocalDate.now().year - it } ?: it.birthYear, heightCm = h ?: it.heightCm, profileWeightKg = w ?: it.profileWeightKg) }
        if (w != null && vm.data.value.body.none { it.weightKg != null }) vm.saveBody(BodyEntry(weightKg = w))
    }
    fun next() {
        if (step == 1) set { it.copy(userName = name.trim()) }
        if (step == 3) saveBody()
        forward = true
        if (step < STEPS - 1) step++ else set { it.copy(onboarded = true, gymConfigured = true, hypertrophyCoach = true, smartRest = true) }
    }
    fun back() { forward = false; if (step > 0) step-- }
    val canNext = when (step) {
        3 -> s.sex != null && age.toIntOrNull() != null && parseNum(height) != null && parseNum(weight) != null
        else -> true
    }

    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnBackPress = false)) {
        TransparentDialogBars()
        val primary = MaterialTheme.colorScheme.primary
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            Modifier.fillMaxSize()
                .background(Brush.radialGradient(listOf(primary.copy(alpha = 0.16f), Color.Transparent), radius = 1100f, center = androidx.compose.ui.geometry.Offset(900f, 0f))),
        ) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal = 22.dp)) {
                // Topo: voltar + progresso em segmentos
                Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (step > 0) IconButton(onClick = ::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } else Spacer(Modifier.size(48.dp))
                    Row(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(STEPS - 1) { i ->
                            val fill by animateFloatAsState(if (i < step) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 200f), label = "seg")
                            Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                                Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(CircleShape).background(primary))
                            }
                        }
                    }
                    Spacer(Modifier.size(48.dp))
                }

                AnimatedContent(
                    step, Modifier.weight(1f), label = "etapa",
                    transitionSpec = {
                        val dir = if (forward) 1 else -1
                        (slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 340f)) { it / 3 * dir } + fadeIn(tween(240, 60))) togetherWith
                            (slideOutHorizontally(tween(220)) { -it / 4 * dir } + fadeOut(tween(160)))
                    },
                ) { st ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 16.dp)) {
                        when (st) {
                            0 -> Welcome()
                            1 -> {
                                StepTitle("Qual é o seu objetivo?", "O coach ajusta treino, descanso e nutrição para chegar lá.")
                                OutlinedTextField(name, { name = it }, label = { Text("Como podemos te chamar?") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(14.dp))
                                BodyGoal.entries.forEachIndexed { i, g -> OptionCard(g.label, g.detail, s.goal == g, i) { set { it.copy(goal = g) } } }
                            }
                            2 -> {
                                StepTitle("Qual o foco do seu shape?", "Define quais músculos ganham prioridade e mais volume na semana.")
                                TrainingFocus.entries.forEachIndexed { i, f -> OptionCard(f.label, f.detail, s.focus == f, i) { set { it.copy(focus = f) } } }
                            }
                            3 -> {
                                StepTitle("Sobre você", "Idade e sexo mudam a recuperação; peso e altura calibram exercícios e calorias.")
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Sex.entries.forEach { x ->
                                        val sel = s.sex == x
                                        Box(
                                            Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(18.dp))
                                                .background(if (sel) primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer)
                                                .border(1.5.dp, if (sel) primary else Color.Transparent, RoundedCornerShape(18.dp))
                                                .clickable { set { it.copy(sex = x) } },
                                            contentAlignment = Alignment.Center,
                                        ) { Text(x.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (sel) primary else MaterialTheme.colorScheme.onSurface) }
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                                NumberField("Idade", age, "anos") { age = it.filter(Char::isDigit).take(2) }
                                NumberField("Altura", height, "cm") { height = it.take(5) }
                                NumberField("Peso", weight, "kg") { weight = it.take(5) }
                            }
                            4 -> {
                                StepTitle("Sua rotina de treino", "Para o coach dosar volume e caber no seu tempo.")
                                Experience.entries.forEachIndexed { i, e -> OptionCard(e.label, e.detail, s.experience == e, i) { set { it.copy(experience = e) } } }
                                Spacer(Modifier.height(10.dp))
                                Label("Dias por semana")
                                ChipRow((2..6).toList(), s.weeklyGoal, { "$it" }) { n -> set { it.copy(weeklyGoal = n) } }
                                Spacer(Modifier.height(16.dp))
                                Label("Tempo por treino")
                                ChipRow(listOf(45, 60, 75, 90), s.sessionMinutes, { "$it min" }) { n -> set { it.copy(sessionMinutes = n) } }
                            }
                            5 -> {
                                StepTitle("O que tem na sua academia?", "O coach só monta treinos com o que existe lá. Dá para ajustar depois, aparelho por aparelho.")
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Equipment.entries.filter { it != Equipment.BODYWEIGHT && it != Equipment.OTHER }.forEach { eq ->
                                        val on = eq in s.gymEquipment
                                        FilterChip(
                                            on, { vm.setEquipment(eq, !on) },
                                            label = { Text(eq.label, modifier = Modifier.padding(vertical = 8.dp)) },
                                            leadingIcon = if (on) { { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) } } else null,
                                        )
                                    }
                                }
                            }
                            else -> Summary(vm, s)
                        }
                    }
                }

                Button(
                    onClick = ::next, enabled = canNext,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).height(58.dp).pressScale(),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Text(
                        when (step) { 0 -> "Montar meu plano"; STEPS - 1 -> "Começar a treinar"; else -> "Continuar" },
                        fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                }
            }
        }
        }
    }
}

@Composable
private fun Welcome() {
    Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(112.dp).popIn().clip(RoundedCornerShape(34.dp)).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.ic_launcher_fg), null, Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(28.dp))
        Text("Seu personal trainer\nno bolso", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, lineHeight = 38.sp, modifier = Modifier.popIn(120))
        Spacer(Modifier.height(12.dp))
        Text(
            "Todo dia o KGrow monta o melhor treino para você: com os músculos recuperados, os aparelhos da sua academia e cargas que evoluem com seus dados.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            modifier = Modifier.popIn(220),
        )
        Spacer(Modifier.height(28.dp))
        listOf("Treino do dia adaptado a você", "Descanso e recuperação no ponto certo", "Metas de nutrição pelo seu objetivo").forEachIndexed { i, t ->
            Row(Modifier.fillMaxWidth().popIn(320 + i * 90).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(12.dp))
                Text(t, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun Summary(vm: AppViewModel, s: Settings) {
    val data by vm.data.collectAsStateWithLifecycle()
    val macros = remember(s, data.body) { Nutrition.targets(s, data.body) }
    val week = remember(s, data.workouts) { WeekPlanner.plan(data.workouts, vm.allExercises(data), s, data.body) }
    StepTitle("Seu plano está pronto", "Ele se ajusta sozinho a cada treino que você registrar.")
    AppCard {
        Text("${s.weeklyGoal} treinos por semana · ${s.sessionMinutes} min · ${s.focus.label}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        week.forEachIndexed { i, d ->
            Row(Modifier.popIn(i * 50).padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(d.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(64.dp))
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (d.rest) AlmostYellow else MaterialTheme.colorScheme.primary))
                Spacer(Modifier.width(10.dp))
                Text(d.plan?.title ?: "Descanso", style = MaterialTheme.typography.bodyMedium, fontWeight = if (d.rest) FontWeight.Normal else FontWeight.SemiBold)
            }
        }
    }
    if (macros != null) {
        Spacer(Modifier.height(12.dp))
        AppCard {
            Text("Nutrição · ${s.goal.label}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                MacroDonut(macros, Modifier.size(56.dp))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("${macros.kcal} kcal por dia", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text("Proteína ${macros.proteinG} g · Carbo ${macros.carbsG} g · Gordura ${macros.fatG} g", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    val notes = remember(s, data.body) { s.profileSummary(data.body) }
    Spacer(Modifier.height(12.dp))
    notes.forEach { n ->
        Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(VShapeColor))
            Spacer(Modifier.width(8.dp))
            Text(n, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StepTitle(title: String, subtitle: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
    Spacer(Modifier.height(6.dp))
    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(22.dp))
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun OptionCard(title: String, detail: String, selected: Boolean, index: Int, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val scale by animateFloatAsState(if (selected) 1f else 0.985f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "s")
    Row(
        Modifier.popIn(index * 60).padding(bottom = 10.dp).fillMaxWidth()
            .graphicsLayerScale(scale)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) primary.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surfaceContainer)
            .border(1.5.dp, if (selected) primary else Color.Transparent, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (selected) primary else MaterialTheme.colorScheme.onSurface)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .background(if (selected) primary else Color.Transparent)
                .border(2.dp, if (selected) primary else MaterialTheme.colorScheme.outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary) }
    }
}

private fun Modifier.graphicsLayerScale(s: Float) = this.then(Modifier.graphicsLayer(scaleX = s, scaleY = s))

@Composable
private fun NumberField(label: String, value: String, suffix: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth().padding(bottom = 10.dp),
        label = { Text(label) }, suffix = { Text(suffix) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(16.dp),
    )
}

@Composable
private fun ChipRow(values: List<Int>, selected: Int, label: (Int) -> String, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { v ->
            val sel = v == selected
            val primary = MaterialTheme.colorScheme.primary
            Box(
                Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (sel) primary else MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { onPick(v) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label(v), fontWeight = FontWeight.Bold, color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
