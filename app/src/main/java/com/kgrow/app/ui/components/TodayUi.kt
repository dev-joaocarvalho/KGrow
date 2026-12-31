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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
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

private fun one(v: Double) = String.format(java.util.Locale("pt", "BR"), "%.1f", v)

private fun DailyPlan.stimulus() = exercises.mapNotNull { Hypertrophy.rating(it.exercise)?.score }.average().takeIf { !it.isNaN() } ?: 0.0

private fun DailyPlan.readiness(recovery: Map<MuscleGroup, MuscleRecovery>) = template.focus.map { recovery[it]?.percent ?: 1f }.average().toFloat()

/** Fundo do cartão do dia: um brilho suave na cor de destaque. */
@Composable
private fun GlowCard(accent: Color, padding: PaddingValues, content: @Composable ColumnScope.() -> Unit) = AppCard(padding = 0.dp) {
    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier.matchParentSize().background(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.28f), VShapeColor.copy(alpha = 0.06f), Color.Transparent),
                    center = Offset(Float.POSITIVE_INFINITY, 0f), radius = 900f,
                ),
            ),
        )
        Column(Modifier.fillMaxWidth().padding(padding), content = content)
    }
}

/** Quanto o cartão do dia se aperta para o início caber na tela. */
enum class HomeFit { ROOMY, COMPACT, TINY }

/** O botão principal do início, o maior da tela. */
@Composable
fun StartButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, quiet: Boolean = false, height: androidx.compose.ui.unit.Dp = 56.dp, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fg = if (quiet) colors.onSurface else colors.onPrimary
    Box(
        modifier.fillMaxWidth().heightIn(min = height).pressScale().clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    if (quiet) listOf(colors.surfaceContainerHighest, colors.surfaceContainerHighest) else listOf(colors.primary, lerp(colors.primary, VShapeColor, 0.35f)),
                ),
            )
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = fg)
            Spacer(Modifier.width(8.dp))
            FitText(text, fontWeight = FontWeight.ExtraBold, color = fg, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Selo, título, motivo e anel de prontidão: o topo do cartão do dia e da tela com o treino completo. */
@Composable
private fun PlanHeader(
    plan: DailyPlan, best: Boolean, readiness: Float, restReason: String?, reasonLines: Int, ring: androidx.compose.ui.unit.Dp,
    home: Boolean = false, badge: (@Composable () -> Unit)? = null,
) {
    val rest = best && (plan.restRecommended || restReason != null)
    val accent = if (rest) AlmostYellow else MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            if (badge != null) badge() else Row(
                Modifier.clip(CircleShape).background(accent.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PulseDot(accent)
                Spacer(Modifier.width(6.dp))
                FitText(
                    if (rest) "DESCANSO RECOMENDADO" else if (best) "TREINO PERFEITO DE HOJE" else "FOCO ALTERNATIVO",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp), fontWeight = FontWeight.Bold, color = accent.legible(),
                )
            }
            Spacer(Modifier.height(8.dp))
            AnimatedContent(
                plan.template,
                transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) },
                label = "plan",
            ) { t ->
                val now = plan.template == t
                Column {
                    // No detalhe, quem manda é o nome do treino sugerido, mesmo em dia de descanso
                    val title = if (home && rest && restReason != null) "Dia de descanso" else if (now) plan.title else t.title
                    val style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black, lineHeight = 32.sp)
                    if (home) FitText(title, style = style) else Text(title, style = style)
                    if (reasonLines > 0) Text(
                        if (rest && restReason != null) restReason else if (now) plan.reason else t.subtitle,
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = reasonLines, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        ReadinessRing(readiness, ring)
    }
}

/** Cartão principal do início: o treino ideal de hoje, pronto para começar. O resto fica a um toque, na tela do treino. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayCard(
    plan: DailyPlan,
    recovery: Map<MuscleGroup, MuscleRecovery>,
    restReason: String?,
    checkIn: CheckIn?,
    fit: HomeFit,
    onStart: () -> Unit,
    onCheckIn: () -> Unit,
    onOpen: () -> Unit,
) {
    val rest = plan.restRecommended || restReason != null
    val compact = fit != HomeFit.ROOMY
    val tiny = fit == HomeFit.TINY
    GlowCard(if (rest) AlmostYellow else MaterialTheme.colorScheme.primary, cardPadding(compact, bottom = 6.dp)) {
        PlanHeader(
            // No dia de descanso o anel mostra o corpo todo, e não só os músculos do treino sugerido
            plan, best = true, if (restReason != null) tracked(recovery).map { it.percent }.average().toFloat() else plan.readiness(recovery), restReason, reasonLines = if (tiny) 0 else if (compact) 1 else 2, ring = if (compact) 60.dp else 70.dp,
            home = true, badge = if (tiny) ({ CheckInChip(checkIn, onCheckIn) }) else null,
        )
        if (!tiny) {
            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                plan.cycle?.let { CycleChip(it, short = true) }
                CheckInChip(checkIn, onCheckIn)
            }
        }
        Spacer(Modifier.height(if (compact) 10.dp else 14.dp))
        StartButton(
            if (rest) "Treinar mesmo assim" else "Começar treino", if (rest) Icons.Outlined.Bedtime else Icons.Default.PlayArrow,
            quiet = rest, height = if (compact) 48.dp else 56.dp, onClick = onStart,
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 2.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpen).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            FitText(
                if (rest) "Ver o treino sugerido: ${plan.template.title}"
                else "${plural(plan.exercises.size, "exercício", "exercícios")} · ${plural(plan.workingSets, "série", "séries")} · ${DailyPlanner.minutesLabel(plan.minutes)}",
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold,
            )
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Ver o treino completo", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun cardPadding(compact: Boolean, bottom: androidx.compose.ui.unit.Dp? = null): PaddingValues {
    val p = if (compact) 14.dp else 18.dp
    return PaddingValues(start = p, end = p, top = p, bottom = bottom ?: p)
}

/** Com um treino aberto, o cartão do início mostra o andamento e o descanso, no lugar da barra acima do menu. */
@Composable
fun ActiveWorkoutCard(w: Workout, rest: com.kgrow.app.rest.RestTimer?, fit: HomeFit, onOpen: () -> Unit) {
    val compact = fit != HomeFit.ROOMY
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); kotlinx.coroutines.delay(500) } }
    val primary = MaterialTheme.colorScheme.primary
    val done = w.exercises.sumOf { e -> e.sets.count { it.done } }
    val total = w.exercises.sumOf { it.sets.size }
    GlowCard(primary, cardPadding(compact)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PulseDot(primary)
            Spacer(Modifier.width(8.dp))
            Text("Treino em andamento", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (rest != null) Pill("Descanso ${fmtDuration((rest.endsAt - now).coerceAtLeast(0) / 1000 * 1000)}", color = primary, textColor = MaterialTheme.colorScheme.onPrimary)
        }
        Spacer(Modifier.height(8.dp))
        FitText(w.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
        Text(
            fmtDuration(w.durationMillis(now)) + if (total > 0) " · $done de ${plural(total, "série", "séries")}" else "",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        ThinBar(if (total == 0) 0f else done / total.toFloat(), primary)
        Spacer(Modifier.height(if (compact) 12.dp else 16.dp))
        StartButton("Continuar treino", Icons.Default.PlayArrow, height = if (compact) 48.dp else 56.dp, onClick = onOpen)
    }
}

/** Barra fina de progresso, de 0 a 1. */
@Composable
fun ThinBar(progress: Float, color: Color) {
    val p by androidx.compose.animation.core.animateFloatAsState(progress.coerceIn(0f, 1f), spring(dampingRatio = 0.8f, stiffness = 120f), label = "p")
    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(color.copy(alpha = 0.15f))) {
        Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(CircleShape).background(color))
    }
}

/** O treino de hoje por inteiro: números, músculos, ajustes do coach, exercícios e as outras opções de foco. */
@Composable
fun PlanDetails(
    plans: List<DailyPlan>,
    plan: DailyPlan,
    recovery: Map<MuscleGroup, MuscleRecovery>,
    settings: Settings,
    restReason: String?,
    personal: List<String>,
    onPick: (DailyPlan) -> Unit,
    onOpenExercise: (String) -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    Column {
        PlanHeader(plan, best = plan == plans.first(), plan.readiness(recovery), restReason, reasonLines = 6, ring = 74.dp)
        plan.cycle?.let { Spacer(Modifier.height(12.dp)); CycleChip(it) }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroStat(Icons.Outlined.Schedule, DailyPlanner.minutesLabel(plan.minutes), "duração", Modifier.weight(1f))
            HeroStat(Icons.Outlined.Layers, "${plan.workingSets}", "séries", Modifier.weight(1f))
            HeroStat(Icons.Outlined.LocalFireDepartment, one(plan.stimulus()), "estímulo /5", Modifier.weight(1f), highlight = true)
        }
        Spacer(Modifier.height(12.dp))
        // Músculos do dia com a recuperação de cada um
        Row(Modifier.sideScroll(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
        if (plans.size > 1) {
            SectionTitle("Foco de hoje", Modifier.padding(top = 8.dp))
            Row(Modifier.sideScroll(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                plans.forEachIndexed { i, p ->
                    val sel = p.template == plan.template
                    Row(
                        Modifier.clip(CircleShape)
                            .background(if (sel) primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f))
                            .clickable { onPick(p) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (i == 0) { Icon(Icons.Outlined.AutoAwesome, "Recomendado", Modifier.size(14.dp), tint = if (sel) primary else VShapeColor); Spacer(Modifier.width(4.dp)) }
                        Text(
                            p.template.title, style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        if (plan.adaptation.insights.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            CoachInsights(plan.adaptation.insights)
        }
        SectionTitle("O que fazer", Modifier.padding(top = 8.dp))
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
            SectionTitle("Ajustado para você", Modifier.padding(top = 8.dp))
            personal.forEach { line ->
                Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(VShapeColor))
                    Spacer(Modifier.width(8.dp))
                    Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun ReadinessRing(value: Float, size: androidx.compose.ui.unit.Dp) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(value) { anim.animateTo(value.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing)) }
    val c = recoveryColor(value)
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2
            val sz = androidx.compose.ui.geometry.Size(this.size.width - stroke.width, this.size.height - stroke.width)
            val tl = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, 135f, 270f, false, tl, sz, style = stroke)
            drawArc(c, 135f, 270f * anim.value, false, tl, sz, style = stroke)
        }
        // O anel tem tamanho fixo, então a letra dentro dele não cresce com a do celular
        val density = androidx.compose.ui.platform.LocalDensity.current
        CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale.coerceAtMost(1f))) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${(value * 100).toInt()}%", style = if (size < 65.dp) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                Text("pronto", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
                // O "≈" avisa que é a estimativa da primeira vez, e não o peso que a pessoa já fez
                Text((if (pe.suggestion.firstTime) "≈ " else "") + settings.fmtWeight(w), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                pe.suggestion?.targetReps?.let { Text("$it reps", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else if (pe.suggestion?.firstTime == true) Text("novo", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = VShapeColor.legible())
        }
    }
}

/** Recuperação de cada músculo: o mapa do corpo mostra onde ainda falta e os anéis dão a porcentagem. */
@Composable
fun RecoveryCard(recovery: Map<MuscleGroup, MuscleRecovery>) {
    val list = tracked(recovery)
    val waiting = list.filter { !it.ready }.sortedBy { it.percent }
    val avg = list.map { it.percent }.average().toFloat()
    AppCard {
        Text("Seu corpo hoje", style = MaterialTheme.typography.titleMedium)
        Text(
            if (waiting.isEmpty()) "Corpo inteiro pronto para treinar"
            else "${list.size - waiting.size} de ${list.size} prontos · média ${(avg * 100).toInt()}%",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        val appear = remember { Animatable(0f) }
        LaunchedEffect(Unit) { appear.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        BodyMap(
            Modifier.fillMaxWidth().height(224.dp).semantics { contentDescription = mapDescription(waiting) },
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

private fun tracked(recovery: Map<MuscleGroup, MuscleRecovery>) = Recovery.tracked.map { m -> recovery[m] ?: MuscleRecovery(m, 1f, null, null) }

private fun mapDescription(waiting: List<MuscleRecovery>) = if (waiting.isEmpty()) "Mapa do corpo: todos os músculos prontos"
else "Mapa do corpo: recuperando " + waiting.joinToString { "${it.muscle.label} ${(it.percent * 100).toInt()}%" }

/**
 * Recuperação no início: ocupa o espaço que sobrar na tela. Com lugar, mostra o corpo e a porcentagem de cada músculo;
 * em celular pequeno ficam só os que mais precisam de descanso. O toque abre a tela completa.
 */
@Composable
fun RecoverySummary(recovery: Map<MuscleGroup, MuscleRecovery>, onClick: () -> Unit) {
    val list = tracked(recovery)
    val waiting = list.filter { !it.ready }.sortedBy { it.percent }
    val line = with(androidx.compose.ui.platform.LocalDensity.current) { 14.5.sp.toDp() }
    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FitText("Recuperação muscular", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.width(8.dp))
            Text(
                if (waiting.isEmpty()) "tudo pronto" else "${list.size - waiting.size} de ${list.size} prontos",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
            )
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    AppCard(onClick = onClick, padding = 14.dp) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.CenterStart) {
            // Sem espaço para mais nada, o título fica no meio do cartão
            if (maxHeight < line * 2.4f + 10.dp) header() else Column(Modifier.fillMaxSize()) {
                header()
                RecoveryBody(recovery, list, waiting, line, Modifier.weight(1f))
            }
        }
    }
}

/** O que couber na altura: o mapa com todos os músculos, ou só os três mais cansados. */
@Composable
private fun RecoveryBody(recovery: Map<MuscleGroup, MuscleRecovery>, list: List<MuscleRecovery>, waiting: List<MuscleRecovery>, line: androidx.compose.ui.unit.Dp, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        // Cabe "Panturrilha 100%" inteiro, para todas as linhas saírem com a mesma letra
        val column = with(density) { 12.sp.toDp() } * 8.7f
        val room = maxHeight - 10.dp
        val wide = maxWidth
        when {
            room >= line * 5 -> Row(Modifier.fillMaxSize().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                val columns = if (room >= line * 10) 1 else 2
                val map = minOf(room * 1.04f, wide - column * columns - 14.dp * columns, wide * 0.6f)
                if (map >= 56.dp) {
                    val appear = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { appear.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
                    BodyMap(Modifier.width(map).fillMaxHeight().semantics { contentDescription = mapDescription(waiting) }) { m ->
                        // Quem já está pronto fica suave, para o olho ir direto no que ainda recupera
                        recovery[m]?.let { r -> recoveryColor(r.percent).copy(alpha = (if (r.ready) 0.62f else 1f) * appear.value) }
                    }
                    Spacer(Modifier.width(14.dp))
                }
                Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    list.chunked(list.size / columns).forEach { part ->
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) { part.forEach { RecoveryLine(it) } }
                    }
                }
            }
            else -> Row(Modifier.fillMaxSize().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                waiting.take(3).forEach { Box(Modifier.weight(1f)) { RecoveryLine(it) } }
                if (waiting.isEmpty()) FitText("Corpo inteiro pronto para treinar", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RecoveryLine(r: MuscleRecovery) {
    val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 14.sp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        FitText(r.muscle.label, Modifier.weight(1f), style = style, color = if (r.ready) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.width(6.dp))
        Text("${(r.percent * 100).toInt()}%", style = style, fontWeight = FontWeight.Bold, color = recoveryColor(r.percent).legible(), maxLines = 1)
    }
}
