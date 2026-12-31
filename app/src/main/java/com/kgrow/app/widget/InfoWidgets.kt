package com.kgrow.app.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import android.content.Context
import com.kgrow.app.data.*
import kotlin.math.roundToInt

/** O treino de hoje, com os exercícios quando há espaço, e o botão que já começa. */
class TodayWidget : DataWidget() {
    @Composable override fun Content(data: AppData, s: Settings) {
        val context = glanceContext()
        val size = widgetSize()
        val pal = palette(context, s)
        val active = data.active
        val plan = if (active == null) todayPlan(data, s) else null
        val rest = active == null && plan?.restRecommended != false
        val compact = size.width < 220.dp
        val label = if (active != null) "EM ANDAMENTO" else "HOJE"
        val title = active?.name ?: if (rest) "Descanso" else plan!!.title
        val done = active?.exercises?.sumOf { e -> e.sets.count { it.done } } ?: 0
        val total = active?.exercises?.sumOf { it.sets.size } ?: 0
        val detail = when {
            active != null -> "$done de $total séries"
            rest -> "Seu corpo cresce descansando"
            else -> "${plan!!.exercises.size} exercícios · ${plan.minutes} min"
        }
        WidgetShell(pal, openApp(context, if (active != null) "workout" else "home")) {
            Column(GlanceModifier.fillMaxSize()) {
                val tiny = size.height < 130.dp
                if (!tiny) WText(label, pal.sub, 11.sp, bold = true)
                WText(title, pal.text, if (compact) 16.sp else 20.sp, bold = true, maxLines = if (compact) 2 else 1)
                if (!tiny || !compact) WText(detail, pal.sub, 12.sp)
                // Lista de exercícios na altura que sobrar, sem encostar no botão
                val fit = if (compact) 0 else ((size.height.value - 28 - 62 * context.textScale() - 8 - 46) / 22).toInt()
                if (plan != null && !rest && fit > 0) {
                    Spacer(GlanceModifier.height(8.dp))
                    WidgetLines(plan.exercises.take(fit.coerceAtMost(8))) { e ->
                        Row(GlanceModifier.fillMaxWidth().height(22.dp), verticalAlignment = Alignment.CenterVertically) {
                            WText(e.exercise.name, pal.text, 13.sp, modifier = GlanceModifier.defaultWeight())
                            WText("${e.sets} × ${e.prescription.repsLow}–${e.prescription.repsHigh}", pal.sub, 12.sp)
                        }
                    }
                }
                Spacer(GlanceModifier.defaultWeight())
                if (active != null && !compact && size.height >= 130.dp) {
                    val w = size.width - 28.dp
                    Image(ImageProvider(WidgetArt.bar(context.px(w), context.px(5.dp), if (total == 0) 0f else done / total.toFloat(), pal.accent, pal.track)), "Séries feitas", GlanceModifier.fillMaxWidth().height(5.dp), contentScale = ContentScale.FillBounds)
                    Spacer(GlanceModifier.height(8.dp))
                }
                if (!rest) PillButton(if (active != null) "Continuar" else "Começar", pal.accentColor, pal.onAccent, openApp(context, "start"), GlanceModifier.fillMaxWidth(), height = 36.dp)
            }
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TodayWidget() }

/** Corpo pintado pela recuperação e os músculos que ainda precisam de tempo. */
class RecoveryWidget : DataWidget() {
    @Composable override fun Content(data: AppData, s: Settings) {
        val context = glanceContext()
        val size = widgetSize()
        val pal = palette(context, s)
        val byId = (ExerciseLibrary.all + data.customExercises).associateBy { it.id }
        val rec = Recovery.compute(data.workouts, { byId[it] }, factor = s.recoveryFactor())
        val tracked = Recovery.tracked.mapNotNull { rec[it] }
        val ready = tracked.count { it.ready }
        val overall = if (tracked.isEmpty()) 1f else tracked.map { it.percent }.average().toFloat()
        val wide = size.width >= 220.dp
        val mapH = size.height - 28.dp - if (wide) 0.dp else 22.dp
        val mapW = if (wide) (size.width * 0.42f).coerceAtMost(mapH * 1.15f) else size.width - 28.dp
        val art = com.kgrow.app.ui.art.bodyMapBitmap(
            context.px(mapW), context.px(mapH),
            if (pal.dark) Color(0xFF2B2F37) else Color(0xFFDFE3E9), pal.text.copy(alpha = 0.14f),
        ) { m -> rec[m]?.let { com.kgrow.app.ui.components.recoveryColor(it.percent).copy(alpha = if (it.ready) 0.7f else 1f) } }
        val tiny = size.width < 140.dp
        WidgetShell(pal, openApp(context, "home")) {
            if (wide) Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Image(ImageProvider(art), "Recuperação dos músculos", GlanceModifier.width(mapW).height(mapH))
                Spacer(GlanceModifier.width(14.dp))
                Column(GlanceModifier.defaultWeight()) {
                    WText("RECUPERAÇÃO", pal.sub, 11.sp, bold = true)
                    WText("${(overall * 100).roundToInt()}%", pal.text, 22.sp, bold = true)
                    val tired = tracked.filter { !it.ready }.sortedBy { it.percent }
                    val fit = ((size.height.value - 28 - 46 * context.textScale()) / 20).toInt().coerceIn(1, 7)
                    if (tired.isEmpty()) WText("Tudo pronto para treinar", pal.sub, 12.sp, maxLines = 2)
                    else WidgetLines(tired.take(fit)) { r ->
                        Row(GlanceModifier.fillMaxWidth().height(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            WText(r.muscle.label, pal.text, 12.sp, modifier = GlanceModifier.defaultWeight())
                            WText("${(r.percent * 100).roundToInt()}%", pal.legible(com.kgrow.app.ui.components.recoveryColor(r.percent)), 12.sp, bold = true)
                        }
                    }
                }
            } else Column(GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(ImageProvider(art), "Recuperação dos músculos", GlanceModifier.fillMaxWidth().height(mapH))
                Spacer(GlanceModifier.height(4.dp))
                WText(if (tiny) "$ready/${tracked.size} prontos" else "$ready de ${tracked.size} prontos", pal.text, 12.sp, bold = true)
            }
        }
    }
}

class RecoveryWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = RecoveryWidget() }

/** Calorias do dia num anel e as barras de proteína, carboidrato e gordura. */
class DietWidget : DataWidget() {
    @Composable override fun Content(data: AppData, s: Settings) {
        val context = glanceContext()
        val size = widgetSize()
        val pal = palette(context, s)
        val eaten = data.foodOn(java.time.LocalDate.now()).totals()
        val goal = Nutrition.targets(s, data.body)
        val wide = size.width >= 220.dp
        WidgetShell(pal, openApp(context, "nutrition")) {
            if (goal == null) {
                Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    WText("DIETA", pal.sub, 11.sp, bold = true)
                    WText("Complete sexo, idade, altura e peso para ver suas metas", pal.text, 13.sp, maxLines = 3)
                }
                return@WidgetShell
            }
            val left = goal.kcal - eaten.kcal
            if (wide) {
                val ring = (size.height - 28.dp).coerceAtMost(120.dp).coerceAtLeast(64.dp)
                Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    KcalRing(ring, eaten.kcal, goal.kcal, pal)
                    Spacer(GlanceModifier.width(16.dp))
                    Column(GlanceModifier.defaultWeight()) {
                        WText(if (left >= 0) "FALTAM $left KCAL" else "${-left} KCAL ACIMA", pal.sub, 11.sp, bold = true)
                        Spacer(GlanceModifier.height(4.dp))
                        val w = size.width - ring - 44.dp
                        Macro("Proteína", eaten.proteinG(), goal.proteinG, com.kgrow.app.ui.screens.ProteinColor, w, pal)
                        Macro("Carboidrato", eaten.carbs.roundToInt(), goal.carbsG, com.kgrow.app.ui.screens.CarbColor, w, pal)
                        Macro("Gordura", eaten.fat.roundToInt(), goal.fatG, com.kgrow.app.ui.screens.FatColor, w, pal)
                    }
                }
            } else {
                val tiny = size.width < 140.dp
                val ring = (minOf(size.width, size.height) - 28.dp - if (tiny) 0.dp else 22.dp).coerceAtLeast(56.dp)
                Column(GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                    KcalRing(ring, eaten.kcal, goal.kcal, pal)
                    if (!tiny) {
                        Spacer(GlanceModifier.height(6.dp))
                        WText("Proteína ${eaten.proteinG()}/${goal.proteinG} g", pal.sub, 11.sp)
                    }
                }
            }
        }
    }

    private fun FoodTotals.proteinG() = protein.roundToInt()

    @Composable
    private fun KcalRing(size: Dp, eaten: Int, goal: Int, pal: WidgetPalette) {
        val art = WidgetArt.thinRing(glanceContext().px(size), eaten / goal.coerceAtLeast(1).toFloat(), pal.accent, pal.track)
        Box(GlanceModifier.size(size), contentAlignment = Alignment.Center) {
            Image(ImageProvider(art), "Calorias de hoje", GlanceModifier.size(size))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WText("$eaten", pal.text, (size.value / 4.6f).coerceIn(15f, 26f).sp, bold = true)
                WText("de $goal", pal.sub, (size.value / 9f).coerceIn(9f, 12f).sp)
            }
        }
    }

    @Composable
    private fun Macro(name: String, value: Int, goal: Int, color: Color, width: Dp, pal: WidgetPalette) {
        val context = glanceContext()
        Column(GlanceModifier.fillMaxWidth().height(27.dp)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                WText(name, pal.text, 12.sp, modifier = GlanceModifier.defaultWeight())
                WText("$value/$goal g", pal.sub, 11.sp)
            }
            Spacer(GlanceModifier.height(3.dp))
            val art = WidgetArt.bar(context.px(width), context.px(5.dp), value / goal.coerceAtLeast(1).toFloat(), color.toArgb(), pal.track)
            Image(ImageProvider(art), name, GlanceModifier.fillMaxWidth().height(5.dp), contentScale = ContentScale.FillBounds)
        }
    }
}

class DietWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = DietWidget() }

/** Mapa de calor das últimas semanas e a sequência atual. */
class StreakWidget : DataWidget() {
    @Composable override fun Content(data: AppData, s: Settings) {
        val context = glanceContext()
        val size = widgetSize()
        val pal = palette(context, s)
        val w = size.width - 28.dp
        val h = (size.height - 28.dp - 42.dp).coerceAtLeast(40.dp)
        val cell = h / 7
        val weeks = (w / cell).toInt().coerceIn(4, 26)
        val today = java.time.LocalDate.now()
        val start = s.startOfWeek(today).minusWeeks(weeks - 1L)
        val sets = data.workouts.groupBy { it.startedAt.toLocalDate() }.mapValues { (_, l) -> l.sumOf { x -> x.exercises.sumOf { e -> e.sets.count { it.done } } } }
        val top = sets.values.maxOrNull()?.coerceAtLeast(1) ?: 1
        val levels = (0 until weeks * 7).map { i ->
            val day = start.plusDays(i.toLong())
            when {
                day.isAfter(today) -> null
                else -> sets[day]?.let { 0.45f + 0.55f * it / top } ?: 0f
            }
        }
        val trained = sets.keys.count { !it.isBefore(start) }
        val streak = weekStreak(data.workouts, s)
        WidgetShell(pal, openApp(context, "progress")) {
            Column(GlanceModifier.fillMaxSize()) {
                WText("CONSTÂNCIA", pal.sub, 11.sp, bold = true)
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val weeksText = if (streak == 1) "semana" else "semanas"
                    WText(if (streak == 0) "Comece hoje" else if (size.width < 220.dp) "$streak $weeksText" else "$streak $weeksText ${if (streak == 1) "seguida" else "seguidas"}", pal.text, 15.sp, bold = true, modifier = GlanceModifier.defaultWeight())
                    if (size.width >= 220.dp) WText("$trained dias em $weeks semanas", pal.sub, 11.sp)
                }
                Spacer(GlanceModifier.defaultWeight())
                Image(ImageProvider(WidgetArt.heat(context.px(w), context.px(h), weeks, levels, pal.accent, pal.track)), "Dias treinados", GlanceModifier.width(w).height(h), contentScale = ContentScale.FillBounds)
            }
        }
    }
}

class StreakWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = StreakWidget() }
