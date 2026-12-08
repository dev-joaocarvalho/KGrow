package com.kgrow.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.text.Text
import androidx.glance.unit.ColorProvider
import com.kgrow.app.data.AppData
import com.kgrow.app.data.Repository
import com.kgrow.app.data.Settings
import com.kgrow.app.data.startOfWeek
import com.kgrow.app.data.toLocalDate
import com.kgrow.app.data.weekStreak
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class WeekWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = Repository.get(context)
        provideContent {
            val data by repo.data.collectAsState()
            val settings by repo.settings.collectAsState()
            WeekContent(data, settings)
        }
    }
}

class WeekWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeekWidget()
}

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

private fun relativeDay(day: LocalDate): String {
    val diff = ChronoUnit.DAYS.between(day, LocalDate.now())
    return when {
        diff <= 0L -> "hoje"
        diff == 1L -> "ontem"
        else -> "há $diff dias"
    }
}

@Composable
private fun WeekContent(data: AppData, s: Settings) {
    val context = glanceContext()
    val size = widgetSize()
    val pal = palette(context, s)
    val today = LocalDate.now()
    val start = s.startOfWeek(today)
    val trained = data.workouts.map { it.startedAt.toLocalDate() }.filter { !it.isBefore(start) }.toSet()
    val count = data.workouts.count { !it.startedAt.toLocalDate().isBefore(start) }
    val goal = s.weeklyGoal.coerceAtLeast(1)
    val streak = weekStreak(data.workouts, s)
    val last = data.workouts.maxByOrNull { it.startedAt }
    val active = data.active
    val all = com.kgrow.app.data.ExerciseLibrary.all + data.customExercises
    val today0 = com.kgrow.app.data.DailyPlanner.plans(data.workouts, all, s).firstOrNull()
    val wide = size.width >= 220.dp
    val bg = WidgetArt.background(context.px(size.width), context.px(size.height), context.px(24.dp).toFloat(), pal.accent, pal.dark)
    val days = (0..6).map { i ->
        val d = start.plusDays(i.toLong())
        when {
            d in trained -> WidgetArt.Day.DONE
            d == today -> WidgetArt.Day.TODAY
            d.isBefore(today) -> WidgetArt.Day.PAST
            else -> WidgetArt.Day.FUTURE
        }
    }
    val letters = (0..6).map { i ->
        when (start.plusDays(i.toLong()).dayOfWeek.value) { 1 -> "S"; 2 -> "T"; 3 -> "Q"; 4 -> "Q"; 5 -> "S"; 6 -> "S"; else -> "D" }
    }
    val open = openApp(context, if (active != null) "workout" else "home")

    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground()
            .background(ImageProvider(bg), ContentScale.FillBounds)
            .clickable(open)
            .padding(14.dp),
    ) {
        if (wide) {
            val ring = (size.height - 28.dp).coerceAtMost(110.dp).coerceAtLeast(64.dp)
            Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Ring(ring, count, goal, pal)
                Spacer(GlanceModifier.width(14.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WText("SEMANA", pal.sub, 11.sp, bold = true, modifier = GlanceModifier.defaultWeight())
                        if (streak > 0) WText("$streak ${if (streak == 1) "semana" else "semanas"} seguidas", pal.accentColor, 11.sp, bold = true)
                    }
                    Spacer(GlanceModifier.height(6.dp))
                    WeekRow(size.width - ring - 42.dp, days, letters, pal)
                    Spacer(GlanceModifier.height(8.dp))
                    when {
                        active != null -> WText(
                            "Em andamento: ${active.name} · desde ${java.time.Instant.ofEpochMilli(active.startedAt).atZone(java.time.ZoneId.systemDefault()).format(timeFmt)}",
                            pal.text, 12.sp, bold = true, maxLines = 2,
                        )
                        today0 != null && !today0.restRecommended && size.height < 150.dp -> WText("Hoje: ${today0.title}", pal.text, 12.sp, bold = true, maxLines = 1)
                        last != null -> WText("Último: ${last.name} · ${relativeDay(last.startedAt.toLocalDate())}", pal.sub, 12.sp, maxLines = 1)
                        else -> WText("Nenhum treino ainda. Bora começar?", pal.sub, 12.sp)
                    }
                    if (size.height >= 150.dp) {
                        Spacer(GlanceModifier.height(8.dp))
                        PillButton(
                            when {
                                active != null -> "Continuar treino"
                                today0 != null && !today0.restRecommended -> "Hoje: ${today0.title}"
                                today0 != null -> "Hoje: descanso"
                                else -> "Iniciar treino"
                            },
                            pal.accentColor, pal.onAccent, open, GlanceModifier.fillMaxWidth(),
                        )
                    }
                }
            }
        } else {
            val ring = (minOf(size.width, size.height) - 28.dp - 22.dp).coerceAtLeast(56.dp)
            Column(GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                Ring(ring, count, goal, pal)
                Spacer(GlanceModifier.height(6.dp))
                WText(
                    if (active != null) "Treino em andamento" else if (streak > 0) "$streak sem. seguidas" else "treinos na semana",
                    if (active != null || streak > 0) pal.accentColor else pal.sub, 11.sp, bold = active != null || streak > 0,
                )
            }
        }
    }
}

@Composable
private fun Ring(size: Dp, count: Int, goal: Int, pal: WidgetPalette) {
    val context = glanceContext()
    val art = WidgetArt.ring(context.px(size), count / goal.toFloat(), pal.accent, pal.track)
    Box(GlanceModifier.size(size), contentAlignment = Alignment.Center) {
        Image(ImageProvider(art), "Treinos na semana", GlanceModifier.size(size))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            WText("$count", pal.text, (size.value / 3.6f).coerceIn(16f, 30f).sp, bold = true)
            WText("de $goal", pal.sub, (size.value / 9f).coerceIn(10f, 13f).sp)
        }
    }
}

@Composable
private fun WeekRow(width: Dp, days: List<WidgetArt.Day>, letters: List<String>, pal: WidgetPalette) {
    val context = glanceContext()
    val h = 22.dp
    val art = WidgetArt.week(context.px(width), context.px(h), days, pal.accent, pal.track)
    Column(GlanceModifier.width(width)) {
        Image(ImageProvider(art), "Dias treinados", GlanceModifier.width(width).height(h), contentScale = ContentScale.FillBounds)
        Spacer(GlanceModifier.height(3.dp))
        Row(GlanceModifier.fillMaxWidth()) {
            letters.forEachIndexed { i, l ->
                Text(
                    l, GlanceModifier.defaultWeight(),
                    style = TextStyle(
                        color = ColorProvider(if (days[i] == WidgetArt.Day.TODAY || days[i] == WidgetArt.Day.DONE) pal.text else pal.sub),
                        fontSize = 10.sp, textAlign = TextAlign.Center,
                    ),
                )
            }
        }
    }
}
