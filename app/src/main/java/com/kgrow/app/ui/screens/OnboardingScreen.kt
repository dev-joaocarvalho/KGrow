package com.kgrow.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kgrow.app.AppViewModel
import com.kgrow.app.R
import com.kgrow.app.data.*
import kotlin.math.roundToInt
import com.kgrow.app.ui.components.*
import java.time.LocalDate

private const val STEPS = 8

/**
 * Primeiro acesso em etapas curtas: o app aprende quem é a pessoa, marca o que a ciência
 * indica para ela em cada escolha e termina com o plano pronto para seguir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingDialog(vm: AppViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var forward by remember { mutableStateOf(true) }
    var name by rememberSaveable { mutableStateOf(s.userName) }
    var age by rememberSaveable { mutableStateOf(s.age?.toString() ?: "") }
    var height by rememberSaveable { mutableStateOf(s.heightCm?.toString() ?: "") }
    var weight by rememberSaveable { mutableStateOf(Nutrition.currentWeight(s, data.body)?.let { fmtNum(it, 1) } ?: "") }
    // Enquanto a pessoa não mexer, as escolhas seguem o recomendado
    var goalTouched by rememberSaveable { mutableStateOf(false) }
    var routineTouched by rememberSaveable { mutableStateOf(false) }
    fun set(block: (Settings) -> Settings) = vm.updateSettings(block)

    val validAge = age.trim().toIntOrNull()?.takeIf { it in 14..90 }
    // Aceita 178 ou 1,78
    val validHeight = parseNum(height)?.let { if (it < 3) it * 100 else it }?.roundToInt()?.takeIf { it in 120..230 }
    val validWeight = parseNum(weight)?.takeIf { it in 30.0..300.0 }

    fun saveBody() {
        val w = validWeight ?: return
        set { it.copy(userName = name.trim(), birthYear = LocalDate.now().year - (validAge ?: return@set it), heightCm = validHeight ?: it.heightCm, profileWeightKg = w) }
        // O peso informado agora vale mais que um registro antigo; no mesmo dia só corrige o de hoje
        val last = vm.data.value.body.filter { it.weightKg != null }.maxByOrNull { it.date }
        when {
            last == null || kotlin.math.abs(last.weightKg!! - w) > 0.05 && last.date.toLocalDate() != LocalDate.now() -> vm.saveBody(BodyEntry(weightKg = w))
            last.date.toLocalDate() == LocalDate.now() -> vm.saveBody(last.copy(weightKg = w))
        }
    }
    fun next() {
        if (step == 1) saveBody()
        // Ao chegar no objetivo e na rotina, já deixa marcado o que a ciência indica
        if (step == 2 && !goalTouched) set { it.copy(goal = Blueprint.goal(it, vm.data.value.body).value) }
        if (step == 4 && !routineTouched) set { it.copy(weeklyGoal = Blueprint.days(it).value, sessionMinutes = Blueprint.minutes(it).value) }
        forward = true
        if (step < STEPS - 1) step++ else set { it.copy(onboarded = true, gymConfigured = true, hypertrophyCoach = true, smartRest = true) }
    }
    fun back() { forward = false; if (step > 0) step-- }
    val canNext = when (step) {
        1 -> s.sex != null && validAge != null && validHeight != null && validWeight != null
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
                    Column(Modifier.fillMaxSize().fadingScroll(rememberScrollState()).padding(top = 12.dp, bottom = 16.dp)) {
                        when (st) {
                            0 -> Welcome()
                            1 -> {
                                // Só reclama de um campo quando a pessoa já terminou de digitar ou passou para o próximo
                                val badAge = validAge == null && (age.length >= 2 || age.isNotEmpty() && height.isNotEmpty())
                                val badHeight = validHeight == null && (height.length >= 3 || height.isNotEmpty() && weight.isNotEmpty())
                                val badWeight = validWeight == null && weight.length >= 2
                                StepTitle("Sobre você", "Com isso o coach calcula sua recuperação, suas calorias e o que funciona melhor para o seu corpo.")
                                OutlinedTextField(
                                    name, { name = it }, label = { Text("Como podemos te chamar?") }, singleLine = true,
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp), shape = RoundedCornerShape(16.dp),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Sex.entries.forEach { x ->
                                        val sel = s.sex == x
                                        Box(
                                            Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(18.dp))
                                                .background(if (sel) primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer)
                                                .border(1.5.dp, if (sel) primary else Color.Transparent, RoundedCornerShape(18.dp))
                                                .clickable { set { it.copy(sex = x) } },
                                            contentAlignment = Alignment.Center,
                                        ) { Text(x.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (sel) primary else MaterialTheme.colorScheme.onSurface) }
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    NumberField("Idade", age, "anos", Modifier.weight(1f), badAge) { age = it.filter(Char::isDigit).take(2) }
                                    NumberField("Altura", height, "cm", Modifier.weight(1f), badHeight) { height = it.take(5) }
                                    NumberField("Peso", weight, "kg", Modifier.weight(1f), badWeight) { weight = it.take(5) }
                                }
                                // Diz o que corrigir, em vez de só deixar o botão apagado
                                Note(
                                    when {
                                        badAge -> "Confira a idade: o app atende de 14 a 90 anos."
                                        badHeight -> "Confira a altura em centímetros, por exemplo 175."
                                        badWeight -> "Confira o peso em quilos, por exemplo 72,5."
                                        else -> null
                                    },
                                )
                                Spacer(Modifier.height(8.dp))
                                Label("Fora da academia, seu dia é")
                                ActivityGrid(s.activity) { a -> set { it.copy(activity = a) } }
                            }
                            2 -> {
                                StepTitle("Há quanto tempo você treina?", "Define o volume, o esforço e o tamanho dos seus ciclos de treino.")
                                Experience.entries.forEachIndexed { i, e -> OptionCard(e.label, e.detail, s.experience == e, i) { set { it.copy(experience = e) } } }
                            }
                            3 -> {
                                val rec = remember(s, data.body) { Blueprint.goal(s, data.body) }
                                StepTitle("Qual é o seu objetivo?", "Já marcamos o que a ciência indica para o seu corpo agora. Pode mudar se quiser.")
                                RecommendCard(rec.title, listOf(rec.why))
                                BodyGoal.entries.forEachIndexed { i, g ->
                                    OptionCard(g.label, g.detail, s.goal == g, i, badge = if (g == rec.value) "Recomendado" else null) {
                                        goalTouched = true
                                        set { it.copy(goal = g) }
                                    }
                                }
                            }
                            4 -> {
                                StepTitle("Qual o foco do seu shape?", "Todos os músculos continuam sendo treinados; o foco ganha mais volume na semana.")
                                TrainingFocus.entries.forEachIndexed { i, f -> OptionCard(f.label, f.detail, s.focus == f, i) { set { it.copy(focus = f) } } }
                            }
                            5 -> {
                                val days = remember(s) { Blueprint.days(s) }
                                val mins = remember(s) { Blueprint.minutes(s) }
                                StepTitle("Sua rotina de treino", "Já marcamos o ideal para o seu nível e objetivo. Ajuste só se a sua agenda pedir.")
                                RecommendCard("${days.value} treinos por semana · ${mins.value} min", listOf(days.why, mins.why))
                                Label("Dias por semana")
                                ChipRow((2..6).toList(), s.weeklyGoal, days.value, { "$it" }) { n -> routineTouched = true; set { it.copy(weeklyGoal = n) } }
                                Note(Blueprint.daysNote(s, s.weeklyGoal))
                                Spacer(Modifier.height(16.dp))
                                Label("Tempo por treino")
                                ChipRow(listOf(45, 60, 75, 90), s.sessionMinutes, mins.value, { "$it min" }) { n -> routineTouched = true; set { it.copy(sessionMinutes = n) } }
                                Note(Blueprint.minutesNote(s, s.sessionMinutes))
                                Spacer(Modifier.height(16.dp))
                                Label("Séries por exercício")
                                ChipRow(SetStyle.entries.map { it.ordinal }, s.setStyle.ordinal, SetStyle.IDEAL.ordinal, { Blueprint.setsLabel(s, SetStyle.entries[it]) }) { n -> set { it.copy(setStyle = SetStyle.entries[n]) } }
                                Note(Blueprint.setsNote(s))
                                Spacer(Modifier.height(16.dp))
                                Label("Repetições por série")
                                ChipRow(RepStyle.entries.map { it.ordinal }, s.repStyle.ordinal, RepStyle.VARIED.ordinal, { RepStyle.entries[it].label }) { n -> set { it.copy(repStyle = RepStyle.entries[n]) } }
                                Note(s.repStyle.detail, calm = s.repStyle == RepStyle.VARIED)
                            }
                            6 -> {
                                StepTitle("O que tem na sua academia?", "O coach só monta treinos com o que existe lá. Dá para ajustar depois, aparelho por aparelho.")
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Equipment.entries.filter { it != Equipment.BODYWEIGHT && it != Equipment.OTHER }.forEach { eq ->
                                        val on = eq in s.gymEquipment
                                        AppChip(
                                            on, { vm.setEquipment(eq, !on) },
                                            label = { Text(eq.label, modifier = Modifier.padding(vertical = 8.dp)) },
                                            leadingIcon = if (on) { { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) } } else null,
                                        )
                                    }
                                }
                            }
                            else -> PlanStep(vm, s)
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
            "Responda 6 perguntas e o KGrow monta o melhor plano para o seu corpo, pela ciência da hipertrofia natural. Depois é só seguir.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            modifier = Modifier.popIn(220),
        )
        Spacer(Modifier.height(28.dp))
        listOf("Treino do dia pronto, com o peso de cada série", "Objetivo, dias e tempo ideais para você", "Calorias e proteína pelo seu objetivo").forEachIndexed { i, t ->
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

/** Última etapa: o plano completo, com o treino de cada dia e as regras para seguir. */
@Composable
private fun PlanStep(vm: AppViewModel, s: Settings) {
    val data by vm.data.collectAsStateWithLifecycle()
    val week = remember(s, data.workouts) { WeekPlanner.plan(data.workouts, vm.allExercises(data), s, data.body) }
    val rules = remember(s, data.body) { Blueprint.rules(s, data.body) }
    val gain = remember(s, data.body) { Blueprint.expectedGain(s, data.body) }
    val acc = Periodization.accumulationWeeks(s.experience)
    val primary = MaterialTheme.colorScheme.primary
    StepTitle("Seu plano está pronto", "Montado pela ciência para o seu corpo. É só seguir: a cada treino registrado o app ajusta cargas, volume e descanso.")

    AppCard {
        Text("${s.goal.label.uppercase()} · ${s.focus.label.uppercase()}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = primary)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CycleStat("Treinos", "${s.weeklyGoal}× semana", Modifier.weight(1f))
            CycleStat("Duração", "${s.sessionMinutes} min", Modifier.weight(1f))
            CycleStat("Ciclo", "$acc + 1 sem", Modifier.weight(1f))
        }
        if (gain != null) {
            Spacer(Modifier.height(10.dp))
            Text("Resultado realista: $gain, seguindo o plano.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    Spacer(Modifier.height(8.dp))
    SectionTitle("Seu treino da semana")
    var open by remember(week) { mutableIntStateOf(week.indexOfFirst { !it.rest }) }
    AppCard(padding = 6.dp) {
        week.forEachIndexed { i, d ->
            PlanDayRow(d, i == open, Modifier.popIn(i * 40)) { open = if (open == i) -1 else i }
        }
    }

    Spacer(Modifier.height(8.dp))
    PlanRulesCard(rules)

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
private fun PlanDayRow(d: PlannedDay, expanded: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val plan = d.plan
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (expanded) primary.copy(alpha = 0.07f) else Color.Transparent)
            .then(if (plan != null) Modifier.clickable(onClick = onClick) else Modifier)
            .animateContentSize()
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(d.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(60.dp))
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (plan == null) AlmostYellow else primary))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(plan?.title ?: "Descanso", style = MaterialTheme.typography.bodyMedium, fontWeight = if (plan == null) FontWeight.Normal else FontWeight.SemiBold)
                if (plan != null) Text(
                    "${plan.exercises.size} exercícios · ${plan.workingSets} séries · ${DailyPlanner.minutesLabel(plan.minutes)}",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (plan != null) {
                val rot by animateFloatAsState(if (expanded) 180f else 0f, label = "seta")
                Icon(Icons.Default.KeyboardArrowDown, null, Modifier.rotate(rot), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        AnimatedVisibility(plan != null && expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(start = 70.dp, top = 6.dp)) {
                plan?.exercises?.forEachIndexed { k, pe ->
                    val p = pe.prescription
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                        Text("${k + 1}", style = MaterialTheme.typography.labelMedium, color = primary, fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp))
                        Column {
                            Text(pe.exercise.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${pe.sets} × ${p.repsLabel} · reserva ${p.rir} · descanso ${fmtRest(p.restSec)}",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Text(d.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

private fun fmtRest(sec: Int): String = when {
    sec % 60 == 0 -> "${sec / 60} min"
    sec < 60 -> "$sec s"
    else -> "${sec / 60}min${(sec % 60).toString().padStart(2, '0')}"
}

/** Cartão com o que a ciência indica para a pessoa, no topo da etapa. */
@Composable
private fun RecommendCard(title: String, lines: List<String>) {
    val primary = MaterialTheme.colorScheme.primary
    Column(
        Modifier.popIn().fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(primary.copy(alpha = 0.10f))
            .border(1.dp, primary.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .animateContentSize()
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp), tint = primary)
            Spacer(Modifier.width(6.dp))
            Text("RECOMENDADO PARA VOCÊ", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = primary, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        lines.forEach {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Spacer(Modifier.height(18.dp))
}

/** Aviso quando a escolha foge do recomendado; [calm] é só uma explicação. */
@Composable
private fun Note(text: String?, calm: Boolean = false) {
    AnimatedVisibility(text != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.Info, null, Modifier.size(16.dp).padding(top = 1.dp), tint = if (calm) MaterialTheme.colorScheme.onSurfaceVariant else AlmostYellow)
            Spacer(Modifier.width(8.dp))
            Text(text ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val ActivityLevel.short: String
    get() = when (this) {
        ActivityLevel.SEDENTARY -> "Sentado, < 5 mil passos"
        ActivityLevel.LIGHT -> "5 a 8 mil passos"
        ActivityLevel.MODERATE -> "8 a 12 mil passos"
        ActivityLevel.HIGH -> "Trabalho físico"
    }

@Composable
private fun ActivityGrid(selected: ActivityLevel, onPick: (ActivityLevel) -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ActivityLevel.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { a ->
                    val sel = a == selected
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .background(if (sel) primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.5.dp, if (sel) primary else Color.Transparent, RoundedCornerShape(16.dp))
                            .clickable { onPick(a) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(a.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (sel) primary else MaterialTheme.colorScheme.onSurface)
                        Text(a.short, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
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
private fun OptionCard(title: String, detail: String, selected: Boolean, index: Int, badge: String? = null, onClick: () -> Unit) {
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (selected) primary else MaterialTheme.colorScheme.onSurface)
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        badge, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.clip(CircleShape).background(primary).padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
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
private fun NumberField(label: String, value: String, suffix: String, modifier: Modifier = Modifier, error: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, modifier, isError = error,
        label = { Text(label) }, suffix = { Text(suffix) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(16.dp),
    )
}

@Composable
private fun ChipRow(values: List<Int>, selected: Int, recommended: Int?, label: (Int) -> String, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { v ->
            val sel = v == selected
            val rec = v == recommended
            val primary = MaterialTheme.colorScheme.primary
            Column(
                Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (sel) primary else MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, if (rec && !sel) primary.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(14.dp))
                    .clickable { onPick(v) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(label(v), fontWeight = FontWeight.Bold, color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, maxLines = 1)
                if (rec) Text(
                    "ideal", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                    color = if (sel) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f) else primary,
                )
            }
        }
    }
}
