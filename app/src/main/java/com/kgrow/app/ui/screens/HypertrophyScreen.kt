package com.kgrow.app.ui.screens

import com.kgrow.app.ui.open
import com.kgrow.app.ui.back
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.Routes
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing

private val rankMuscles = listOf(
    MuscleGroup.BACK, MuscleGroup.SHOULDERS, MuscleGroup.CHEST, MuscleGroup.BICEPS, MuscleGroup.TRICEPS,
    MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.CALVES, MuscleGroup.ABS,
    MuscleGroup.TRAPS, MuscleGroup.FOREARMS,
)

@Composable
fun HypertrophyScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    var muscle by rememberSaveable { mutableStateOf(MuscleGroup.BACK) }
    var showAll by remember(muscle) { mutableStateOf(false) }
    val all = remember(data.customExercises) { vm.allExercises(data) }
    val ranking = remember(all, muscle) { Hypertrophy.ranking(muscle, all) }
    val usage = remember(data.workouts) {
        data.workouts.flatMap { w -> w.exercises.map { it.exerciseId } }.toSet()
    }
    val shown = if (showAll) ranking else ranking.take(10)
    val settings by vm.settings.collectAsStateWithLifecycle()
    val adaptation = remember(data.workouts, data.body, all, settings) { Adaptive.analyze(data.workouts, all.associateBy { it.id }, data.body, settings = settings) }
    val cycle = remember(data.workouts, settings) { Periodization.current(data.workouts, settings) }
    val report = remember(data, settings, adaptation) { WeeklyReporter.build(data, { vm.exercise(it, data) }, settings, adaptation) }
    val rules = remember(settings, data.body) { Blueprint.rules(settings, data.body) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Hipertrofia natural", onBack = { nav.back() }) },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            // Quem ainda não treinou não tem semana para avaliar
            if (data.workouts.isNotEmpty()) item(key = "report") { WeeklyReportCard(report) }
            item(key = "cycle") { CycleCard(cycle) }
            item(key = "plan") { PlanRulesCard(rules, "SEU PLANO", "Regras para crescer com ${settings.weeklyGoal} treinos de ${settings.sessionMinutes} min em ${settings.goal.label.lowercase()}.") }
            item(key = "hero") { HeroCard(settings) }
            item(key = "trends") { TrendsCard(adaptation) }
            item(key = "volume") { WeeklyVolumeCard(data.workouts, settings, { vm.exercise(it, data) }) }
            item(key = "rank_title") { SectionTitle("Melhores exercícios por músculo") }
            item(key = "chips") {
                val chips = rememberLazyListState()
                LazyRow(Modifier.fadingSides(chips), chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(rankMuscles) { m ->
                        AppChip(
                            muscle == m, { muscle = m },
                            label = { Text(m.label) },
                            leadingIcon = if (m in Hypertrophy.vPriority) ({ Box(Modifier.size(8.dp).clip(CircleShape).background(VShapeColor)) }) else null,
                        )
                    }
                }
            }
            item(key = "rank_hint_$muscle") {
                Text(
                    muscleHint(muscle) + (Hypertrophy.weeklyTargets(settings)[muscle]?.let { " Sua meta: ${it.first} a ${it.last} séries por semana." } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.cascadeIn(),
                )
            }
            itemsIndexed(shown, key = { _, it -> "${muscle}_${it.first.id}" }) { i, (ex, r) ->
                RankRow(i + 1, ex, r, used = ex.id in usage, settings) { nav.open(Routes.exercise(ex.id)) }
            }
            if (ranking.size > 10) item(key = "more_$muscle") {
                TextButton(onClick = { showAll = !showAll }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (showAll) "Mostrar só o top 10" else "Ver todos os ${ranking.size}")
                }
            }
            item(key = "pr_title") { SectionTitle("O que a ciência diz") }
            item(key = "reps") { RepRangeCard() }
            items(Hypertrophy.principles, key = { "p_" + it.first }) { (title, body) -> PrincipleCard(title, body) }
            item(key = "studies") { StudiesCard() }
            item(key = "foot") {
                Text(
                    "Os números são médias de grupos: use como ponto de partida e deixe o app ajustar pelos seus resultados.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun HeroCard(settings: Settings) {
    val primary = MaterialTheme.colorScheme.primary
    val focus = when (settings.focus) {
        TrainingFocus.V_SHAPE -> "Para o V, o volume extra vai para dorsal (largura) e deltoide lateral e posterior (ombros largos), com cintura firme."
        TrainingFocus.GLUTES -> "No seu foco, o volume extra vai para glúteos e posterior de coxa, com o resto do corpo na faixa que faz crescer."
        TrainingFocus.BALANCED -> "No seu foco, o volume é dividido por igual, com todos os músculos na faixa que faz crescer."
    }
    AppCard(padding = 0.dp) {
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(primary.copy(alpha = 0.22f), VShapeColor.copy(alpha = 0.12f), Color.Transparent)))
                .padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = primary)
                Spacer(Modifier.width(8.dp))
                Text("Configurado para natural", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Sem anabolizantes, o crescimento depende de volume bem distribuído, séries perto da falha e progressão de carga constante. $focus",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(if (settings.experience == Experience.BEGINNER) "7–15 séries/semana" else "10–20 séries/semana")
                Pill("0–3 RIR")
                Pill("até 11 por treino")
            }
        }
    }
}

/** Resposta visual para a dúvida mais comum: 6, 12 ou 20 repetições crescem igual perto da falha. */
@Composable
private fun RepRangeCard() {
    val primary = MaterialTheme.colorScheme.primary
    val rows = listOf(
        Triple("5 a 8", 1f, "igual"),
        Triple("9 a 15", 1f, "igual"),
        Triple("16 a 30", 1f, "igual"),
        Triple("mais de 40", 0.5f, "metade"),
    )
    AppCard {
        Text("6, 12 ou 20 repetições?", style = MaterialTheme.typography.titleMedium)
        Text(
            "Crescem igual, se a série terminar perto da falha.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        rows.forEach { (label, share, result) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(80.dp))
                Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                    Box(Modifier.fillMaxWidth(share).fillMaxHeight().clip(CircleShape).background(if (share == 1f) primary else primary.copy(alpha = 0.4f)))
                }
                Text(
                    result, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End, modifier = Modifier.width(64.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Lopez, 2021 (28 estudos) e Lasevicius, 2018. O app usa 6 a 12 nos pesados e 10 a 20 nos isolados por conforto, não porque cresça mais.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Estudos por trás das regras; tocar abre a página do artigo. */
@Composable
private fun StudiesCard() {
    val uri = LocalUriHandler.current
    var open by rememberSaveable { mutableStateOf(false) }
    val shown = if (open) Hypertrophy.studies else Hypertrophy.studies.take(4)
    AppCard {
        Text("Estudos", style = MaterialTheme.typography.titleMedium)
        Text("Toque para abrir o artigo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        shown.forEach { s ->
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClickLabel = "Abrir estudo") { runCatching { uri.openUri(s.url) } }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(s.topic, style = MaterialTheme.typography.titleSmall)
                    Text(s.finding, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(s.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp))
                }
                Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        TextButton(onClick = { open = !open }, modifier = Modifier.fillMaxWidth()) {
            Text(if (open) "Mostrar menos" else "Ver os ${Hypertrophy.studies.size} estudos")
        }
    }
}

@Composable
private fun RankRow(pos: Int, ex: Exercise, r: HyperRating, used: Boolean, settings: Settings, onClick: () -> Unit) {
    val p = remember(ex.id, settings) { Hypertrophy.prescription(ex, settings) }
    val medal = when (pos) { 1 -> Color(0xFFFFC53D); 2 -> Color(0xFFCBD5E1); 3 -> Color(0xFFD97706); else -> null }
    AppCard(onClick = onClick, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background((medal ?: MaterialTheme.colorScheme.surfaceContainerHighest).copy(alpha = if (medal != null) 0.22f else 1f)),
                contentAlignment = Alignment.Center,
            ) { Text("$pos", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = medal ?: MaterialTheme.colorScheme.onSurfaceVariant) }
            Spacer(Modifier.width(10.dp))
            ExerciseAvatar(ex, 44.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(ex.name, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    ScoreStars(r.score, 13.dp, animate = false)
                    if (r.vShape) { Spacer(Modifier.width(6.dp)); VBadge(text = "V") }
                    if (used) { Spacer(Modifier.width(6.dp)); Pill("Você faz") }
                }
                if (p != null) Text(
                    "${p.sets} × ${p.repsLabel} · RIR ${p.rir} · ${Hypertrophy.fmtRest(p.restSec)}",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp),
                )
                Text(r.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PrincipleCard(title: String, body: String) {
    var open by rememberSaveable(title) { mutableStateOf(title == "Volume") }
    AppCard(onClick = { open = !open }, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

private fun muscleHint(m: MuscleGroup) = when (m) {
    MuscleGroup.BACK -> "Prioridade do V: puxadas verticais para largura e remadas apoiadas para espessura."
    MuscleGroup.SHOULDERS -> "Prioridade do V: elevação lateral em todo treino de ombro e deltoide posterior. O anterior já trabalha nos supinos."
    MuscleGroup.CHEST -> "Inclinados primeiro: peitoral superior cheio deixa o tronco mais largo em cima."
    MuscleGroup.BICEPS -> "A rosca inclinada cresce mais o bíceps e a Scott, o braquial. Use as duas; martelo completa o antebraço."
    MuscleGroup.TRICEPS -> "A cabeça longa é a maior parte do tríceps e cresce mais em exercícios acima da cabeça."
    MuscleGroup.QUADS -> "Agachamentos profundos e hack. Pernas proporcionais completam o físico em V."
    MuscleGroup.HAMSTRINGS -> "Stiff e flexora sentada, que alongam o posterior, rendem mais."
    MuscleGroup.GLUTES -> "Elevação pélvica e agachamento profundo crescem o glúteo por igual; o stiff completa."
    MuscleGroup.CALVES -> "Em pé cresce bem mais do que sentado. Desça até alongar e controle a repetição."
    MuscleGroup.ABS -> "Carga progressiva no reto abdominal; evite carga pesada nos oblíquos para manter a cintura fina."
    MuscleGroup.TRAPS -> "Pouco volume direto: o trapézio já trabalha nas remadas e excesso estreita visualmente os ombros."
    else -> ""
}

/** Tendência de força de cada músculo e o ajuste que o coach aplica no treino em V. */
@Composable
private fun TrendsCard(a: Adaptation) {
    val list = Recovery.tracked.mapNotNull { a.trends[it] }.filter { it.trend != Trend.UNKNOWN || it.setDelta != 0 }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp), tint = VShapeColor)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Coach adaptativo", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (a.deload) "Semana de deload ativa" else "Força das últimas 6 semanas e ajuste de volume",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (list.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Registre pelo menos 3 treinos com carga e repetições para o coach medir sua evolução e ajustar o treino em V.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@AppCard
        }
        Spacer(Modifier.height(6.dp))
        list.forEach { t ->
            val c = when (t.trend) {
                Trend.PROGRESSING -> ReadyGreen
                Trend.STALLED -> AlmostYellow
                Trend.REGRESSING -> TiredRed
                Trend.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(c))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t.muscle.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        if (t.muscle in Hypertrophy.vPriority) { Spacer(Modifier.width(6.dp)); VBadge(text = "V") }
                        if (a.priorityBoost.containsKey(t.muscle)) {
                            Spacer(Modifier.width(6.dp))
                            Text("prioridade", style = MaterialTheme.typography.labelSmall, color = VShapeColor.legible())
                        }
                    }
                    Text(
                        buildString {
                            append(t.trend.label)
                            if (t.trend != Trend.UNKNOWN) append(" · ${fmtPct(t.pctPerWeek)}/sem")
                            append(" · ${fmtSets(t.avgWeeklySets)} séries/sem")
                        },
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val adj = when {
                    a.deload -> "deload"
                    t.setDelta > 0 -> "+${t.setDelta} série"
                    t.setDelta < 0 -> "${t.setDelta} série".replace("-", "−")
                    else -> "mantém"
                }
                Text(adj, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                    color = when { a.deload || t.setDelta < 0 -> AlmostYellow.legible(); t.setDelta > 0 -> ReadyGreen.legible(); else -> MaterialTheme.colorScheme.onSurfaceVariant })
            }
        }
    }
}

private val ptBr = java.util.Locale("pt", "BR")

private fun fmtPct(v: Double): String {
    val r = Math.round(v * 10) / 10.0
    return (if (r > 0) "+" else "") + String.format(ptBr, "%.1f%%", if (r == 0.0) 0.0 else r)
}

private fun fmtSets(v: Double): String {
    val r = Hypertrophy.roundSets(v)
    return if (r % 1.0 == 0.0) r.toInt().toString() else String.format(ptBr, "%.1f", r)
}
