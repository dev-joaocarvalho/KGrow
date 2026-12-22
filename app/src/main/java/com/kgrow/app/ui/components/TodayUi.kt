package com.kgrow.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.kgrow.app.ui.art.BodyMap
import com.kgrow.app.ui.art.MuscleImage
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kgrow.app.data.*

val ReadyGreen = Color(0xFF4ADE80)
val AlmostYellow = Color(0xFFFFC53D)
val TiredRed = Color(0xFFFF6B6B)

fun recoveryColor(p: Float) = when {
    p >= 0.95f -> ReadyGreen
    p >= 0.6f -> AlmostYellow
    else -> TiredRed
}

/** Cartão principal do início: o treino ideal de hoje, pronto para começar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayPlanCard(
    plans: List<DailyPlan>,
    recovery: Map<MuscleGroup, MuscleRecovery>,
    settings: Settings,
    onStart: (DailyPlan) -> Unit,
    onFree: () -> Unit,
    onOpenExercise: (String) -> Unit,
    personal: List<String> = emptyList(),
    checkIn: CheckIn? = null,
    onCheckIn: (() -> Unit)? = null,
    restReason: String? = null,
) {
    if (plans.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable(plans.first().template) { mutableStateOf(plans.first().template.name) }
    val plan = plans.firstOrNull { it.template.name == selected } ?: plans.first()
    val rest = (plan.restRecommended || restReason != null) && plan == plans.first()
    val primary = MaterialTheme.colorScheme.primary
    val accent = if (rest) AlmostYellow else primary
    val accentText = accent.legible()
    val readiness = plan.template.focus.map { recovery[it]?.percent ?: 1f }.average().toFloat()
    val stimulus = plan.exercises.mapNotNull { Hypertrophy.rating(it.exercise)?.score }.average().takeIf { !it.isNaN() } ?: 0.0

    AppCard(padding = 0.dp) {
        Box(Modifier.fillMaxWidth()) {
            // Brilho de fundo na cor de destaque
            Box(
                Modifier.matchParentSize().background(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.28f), VShapeColor.copy(alpha = 0.06f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(Float.POSITIVE_INFINITY, 0f), radius = 900f,
                    ),
                ),
            )
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                // Cabeçalho: selo + anel de prontidão
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Row(
                            Modifier.clip(CircleShape).background(accent.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PulseDot(accent)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (rest) "DESCANSO RECOMENDADO" else if (plan == plans.first()) "TREINO PERFEITO DE HOJE" else "FOCO ALTERNATIVO",
                                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accentText, letterSpacing = 0.8.sp,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        AnimatedContent(
                            plan.template,
                            transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) },
                            label = "plan",
                        ) { t ->
                            Column {
                                Text(if (rest && restReason != null) "Dia de descanso" else if (plan.template == t) plan.title else t.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, lineHeight = 32.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    if (rest && restReason != null) restReason else if (plan.template == t) plan.reason else t.subtitle,
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = if (expanded || rest) 6 else 2, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    ReadinessRing(readiness)
                }
                if (onCheckIn != null || plan.cycle != null) {
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        plan.cycle?.let { CycleChip(it) }
                        if (onCheckIn != null) CheckInChip(checkIn, onCheckIn)
                    }
                }

                // Números do treino; no dia de descanso o cartão fica só com o recado
                if (!rest) {
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroStat(Icons.Outlined.Schedule, DailyPlanner.minutesLabel(plan.minutes), "duração", Modifier.weight(1f))
                    HeroStat(Icons.Outlined.Layers, "${plan.workingSets}", "séries", Modifier.weight(1f))
                    HeroStat(
                        Icons.Outlined.LocalFireDepartment, String.format(java.util.Locale("pt", "BR"), "%.1f", stimulus),
                        "estímulo /5", Modifier.weight(1f), highlight = true,
                    )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier.fillMaxWidth().height(58.dp).pressScale().clip(RoundedCornerShape(18.dp))
                        .background(
                            if (rest) Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.surfaceContainerHighest))
                            else Brush.horizontalGradient(listOf(primary, lerp(primary, VShapeColor, 0.35f))),
                        )
                        .clickable { onStart(plan) },
                    contentAlignment = Alignment.Center,
                ) {
                    val fg = if (rest) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (rest) Icons.Outlined.Bedtime else Icons.Default.PlayArrow, null, tint = fg)
                        Spacer(Modifier.width(8.dp))
                        Text(if (rest) "Treinar mesmo assim" else "Começar treino", fontWeight = FontWeight.ExtraBold, color = fg, style = MaterialTheme.typography.titleMedium)
                    }
                }

                // Detalhes recolhidos: a tela inicial mostra só o essencial
                Spacer(Modifier.height(6.dp))
                val rot by androidx.compose.animation.core.animateFloatAsState(if (expanded) 180f else 0f, label = "seta")
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { expanded = !expanded }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                ) {
                    FitText(
                        if (expanded) "Esconder detalhes" else if (rest) "Ver o treino sugerido: ${plan.template.title}" else "Ver os ${plan.exercises.size} exercícios e ajustes", Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.KeyboardArrowDown, null, Modifier.size(18.dp).graphicsLayer { rotationZ = rot }, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                androidx.compose.animation.AnimatedVisibility(
                    expanded,
                    enter = androidx.compose.animation.expandVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) + fadeIn(tween(220, 60)),
                    exit = androidx.compose.animation.shrinkVertically(spring(dampingRatio = 1f, stiffness = 500f)) + fadeOut(tween(120)),
                ) {
                Column {
                Spacer(Modifier.height(12.dp))
                // Músculos do dia com a recuperação de cada um
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    plan.template.focus.forEach { m ->
                        val r = recovery[m]?.percent ?: 1f
                        Column(
                            Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f))
                                .padding(horizontal = 10.dp, vertical = 6.dp).width(IntrinsicSize.Max),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(m.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(8.dp))
                                Text("${(r * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = recoveryColor(r).legible(), fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))) {
                                Box(Modifier.fillMaxWidth(r.coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape).background(recoveryColor(r)))
                            }
                        }
                    }
                }

                if (plan.adaptation.insights.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    CoachInsights(plan.adaptation.insights)
                }

                Spacer(Modifier.height(16.dp))
                Text("O QUE FAZER", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                AnimatedContent(
                    plan, label = "lista",
                    contentKey = { it.template },
                    transitionSpec = { (fadeIn(tween(260, 80)) + slideInVertically { it / 8 }) togetherWith fadeOut(tween(120)) using SizeTransform(clip = false) },
                ) { p ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        p.exercises.forEachIndexed { i, pe -> Box(Modifier.popIn(delayMs = i * 45)) { PlanRow(i + 1, pe, settings) { onOpenExercise(pe.exercise.id) } } }
                    }
                }
                if (personal.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text("AJUSTADO PARA VOCÊ", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
                    personal.forEach { line ->
                        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(VShapeColor))
                            Spacer(Modifier.width(8.dp))
                            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                if (plans.size > 1) {
                    Spacer(Modifier.height(14.dp))
                    Text("Prefere outro foco hoje?", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        plans.forEachIndexed { i, p ->
                            val sel = p.template.name == plan.template.name
                            Row(
                                Modifier.clip(CircleShape)
                                    .background(if (sel) primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f))
                                    .clickable { selected = p.template.name }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (i == 0) { Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(14.dp), tint = if (sel) primary else VShapeColor); Spacer(Modifier.width(4.dp)) }
                                Text(
                                    p.template.title, style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (sel) primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                TextButton(onClick = onFree, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text("Prefiro um treino livre", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                }
                }
            }
        }
    }
}

@Composable
private fun PulseDot(color: Color) {
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
    Box(Modifier.size(7.dp).graphicsLayer { alpha = a }.clip(CircleShape).background(color))
}

/** Anel com a prontidão média dos músculos do dia. */
@Composable
private fun ReadinessRing(value: Float) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(value) { anim.animateTo(value.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing)) }
    val c = recoveryColor(value)
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    Box(Modifier.size(74.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2
            val sz = androidx.compose.ui.geometry.Size(size.width - stroke.width, size.height - stroke.width)
            val tl = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, 135f, 270f, false, tl, sz, style = stroke)
            drawArc(c, 135f, 270f * anim.value, false, tl, sz, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
            Text("pronto", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HeroStat(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String, modifier: Modifier, highlight: Boolean = false) {
    val c = if (highlight) VShapeColor else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = c)
        Spacer(Modifier.height(4.dp))
        FitText(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        FitText(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


/** O que o coach adaptativo mudou no plano e por quê. */
@Composable
private fun CoachInsights(insights: List<Insight>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shown = if (expanded) insights else insights.take(2)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp), tint = VShapeColor)
            Spacer(Modifier.width(6.dp))
            Text("Coach adaptativo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = VShapeColor.legible())
        }
        shown.forEach { ins ->
            val c = when (ins.kind) {
                InsightKind.VOLUME_UP, InsightKind.GOOD -> ReadyGreen
                InsightKind.VOLUME_DOWN, InsightKind.DELOAD, InsightKind.NUTRITION -> AlmostYellow
                InsightKind.SWAP, InsightKind.PRIORITY -> VShapeColor
            }
            Row(Modifier.padding(top = 8.dp)) {
                Box(Modifier.padding(top = 6.dp).size(7.dp).clip(CircleShape).background(c))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(ins.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(ins.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (insights.size > 2) {
            Text(
                if (expanded) "Mostrar menos" else "Ver mais ${insights.size - 2} ajustes",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp).clip(CircleShape).clickable { expanded = !expanded }.padding(vertical = 4.dp, horizontal = 2.dp),
            )
        }
    }
}

@Composable
private fun PlanRow(n: Int, pe: PlannedExercise, settings: Settings, onClick: () -> Unit) {
    val p = pe.prescription
    val rating = Hypertrophy.rating(pe.exercise)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f))
            .clickable(onClick = onClick).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            ExerciseThumb(pe.exercise, 52.dp)
            Box(
                Modifier.align(Alignment.TopStart).offset((-4).dp, (-4).dp).size(20.dp).clip(CircleShape)
                    .background(muscleColor(pe.exercise.muscle)),
                contentAlignment = Alignment.Center,
            ) { Text("$n", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, color = Color(0xFF0B0B0C)) }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(pe.exercise.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                buildString {
                    append("${pe.sets} × ${p.repsLabel}")
                    append(" · ${Hypertrophy.fmtRest(p.restSec)}")
                    if (pe.warmups > 0) append(" · +${pe.warmups} aquec.")
                },
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
            )
            Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                if (rating != null) {
                    repeat(5) { i ->
                        Box(
                            Modifier.padding(end = 2.dp).size(width = 8.dp, height = 4.dp).clip(CircleShape)
                                .background(if (i < rating.score) VShapeColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
                pe.tag?.let { tag ->
                    val c = (when {
                        tag.startsWith("+") || tag == "mais estímulo" -> ReadyGreen
                        tag.startsWith("−") || tag == "deload" -> AlmostYellow
                        else -> VShapeColor
                    }).legible()
                    Text(
                        tag, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c, maxLines = 1,
                        modifier = Modifier.clip(CircleShape).background(c.copy(alpha = 0.14f)).padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        val w = pe.suggestion?.weightKg
        Column(horizontalAlignment = Alignment.End) {
            if (w != null) {
                Text(settings.fmtWeight(w), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                pe.suggestion?.targetReps?.let { Text("$it reps", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else if (pe.suggestion?.firstTime == true) Text("novo", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VShapeColor.legible())
        }
    }
}

/** Recuperação de cada músculo: o mapa do corpo mostra onde ainda falta e os anéis dão a porcentagem. */
@Composable
fun RecoveryCard(recovery: Map<MuscleGroup, MuscleRecovery>, onClick: (() -> Unit)? = null) {
    val list = Recovery.tracked.map { m -> recovery[m] ?: MuscleRecovery(m, 1f, null, null) }
    val waiting = list.filter { !it.ready }.sortedBy { it.percent }
    val avg = list.map { it.percent }.average().toFloat()
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Recuperação muscular", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (waiting.isEmpty()) "Corpo inteiro pronto para treinar"
                    else "${list.size - waiting.size} de ${list.size} prontos · média ${(avg * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onClick != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
        val appear = remember { Animatable(0f) }
        LaunchedEffect(Unit) { appear.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        BodyMap(
            Modifier.fillMaxWidth().height(224.dp).semantics {
                contentDescription = if (waiting.isEmpty()) "Mapa do corpo: todos os músculos prontos"
                else "Mapa do corpo: recuperando " + waiting.joinToString { "${it.muscle.label} ${(it.percent * 100).toInt()}%" }
            },
        ) { m ->
            // Quem já está pronto fica suave, para o olho ir direto no que ainda recupera
            recovery[m]?.let { r -> recoveryColor(r.percent).copy(alpha = (if (r.ready) 0.62f else 1f) * appear.value) }
        }
        Spacer(Modifier.height(18.dp))
        list.chunked(5).forEachIndexed { row, chunk ->
            if (row > 0) Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                chunk.forEachIndexed { col, r -> RecoveryDial(r, Modifier.weight(1f), delay = (row * 5 + col) * 40) }
                repeat(5 - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Imagem do músculo dentro do anel de recuperação, com a porcentagem e quando fica pronto. */
@Composable
private fun RecoveryDial(r: MuscleRecovery, modifier: Modifier, delay: Int) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(r.percent) {
        kotlinx.coroutines.delay(delay.toLong())
        anim.animateTo(r.percent.coerceIn(0f, 1f), tween(800, easing = FastOutSlowInEasing))
    }
    val c = recoveryColor(r.percent)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val st = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                val inset = st.width / 2
                val sz = Size(size.width - st.width, size.height - st.width)
                val tl = Offset(inset, inset)
                drawArc(track, -90f, 360f, false, tl, sz, style = st)
                drawArc(c, -90f, 360f * anim.value.coerceAtLeast(0.01f), false, tl, sz, style = st)
            }
            MuscleImage(r.muscle, c, Modifier.size(44.dp).clip(CircleShape))
        }
        Spacer(Modifier.height(6.dp))
        Text("${(anim.value * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = c.legible())
        Text(r.muscle.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!r.ready) Text(Recovery.fmtReady(r.readyAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
