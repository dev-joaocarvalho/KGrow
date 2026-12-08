package com.kgrow.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
import androidx.glance.layout.width
import com.kgrow.app.data.AppData
import com.kgrow.app.data.ExerciseLibrary
import com.kgrow.app.data.Hypertrophy
import com.kgrow.app.data.MuscleGroup
import com.kgrow.app.data.Repository
import com.kgrow.app.data.Settings
import com.kgrow.app.data.fmtNum
import com.kgrow.app.data.muscleSets
import com.kgrow.app.ui.components.muscleColor

class VolumeWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = Repository.get(context)
        provideContent {
            val data by repo.data.collectAsState()
            val settings by repo.settings.collectAsState()
            VolumeContent(data, settings)
        }
    }
}

class VolumeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VolumeWidget()
}

private val Ideal = Color(0xFF4ADE80)
private val Over = Color(0xFFFFB347)

/** Ordem de prioridade para o shape em V. */
private val order = listOf(
    MuscleGroup.BACK, MuscleGroup.SHOULDERS, MuscleGroup.CHEST, MuscleGroup.BICEPS, MuscleGroup.TRICEPS,
    MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES, MuscleGroup.GLUTES, MuscleGroup.ABS, MuscleGroup.TRAPS,
)

@Composable
private fun VolumeContent(data: AppData, s: Settings) {
    val context = glanceContext()
    val size = widgetSize()
    val pal = palette(context, s)
    val since = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
    val done = muscleSets(data.workouts.filter { it.startedAt >= since }) { id ->
        data.customExercises.firstOrNull { it.id == id } ?: ExerciseLibrary.get(id)
    }
    val targets = Hypertrophy.weeklyTargets
    val ideal = targets.count { (m, r) -> Hypertrophy.weeklyStatus(done[m] ?: 0.0, r) == "ideal" }
    val bg = WidgetArt.background(context.px(size.width), context.px(size.height), context.px(24.dp).toFloat(), pal.accent, pal.dark, glow = 0xFF38BDF8.toInt())
    val rowH = 22.dp
    val rows = ((size.height.value - 28 - 40) / rowH.value).toInt().coerceIn(2, order.size)
    val labelW = if (size.width >= 220.dp) 74.dp else 58.dp
    val valueW = if (size.width >= 220.dp) 64.dp else 34.dp
    val barW = size.width - 28.dp - labelW - valueW - 12.dp

    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground()
            .background(ImageProvider(bg), ContentScale.FillBounds)
            .clickable(openApp(context, "hypertrophy"))
            .padding(14.dp),
    ) {
        Column(GlanceModifier.fillMaxSize()) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    WText("SHAPE EM V · 7 DIAS", pal.sub, 11.sp, bold = true)
                    WText("$ideal de ${targets.size} músculos na faixa", pal.text, 14.sp, bold = true)
                }
            }
            Spacer(GlanceModifier.height(8.dp))
            order.take(rows).forEach { m ->
                val target = targets[m] ?: return@forEach
                val v = done[m] ?: 0.0
                val max = (target.last * 1.35).coerceAtLeast(v + 1)
                val status = Hypertrophy.weeklyStatus(v, target)
                val color = when (status) { "ideal" -> Ideal; "acima" -> Over; else -> muscleColor(m) }
                val art = WidgetArt.volumeBar(
                    context.px(barW), context.px(8.dp), (v / max).toFloat(),
                    (target.first / max).toFloat(), (target.last / max).toFloat(),
                    color.toArgb(), pal.track, WidgetArt.withAlpha(Ideal.toArgb(), 0.22f),
                )
                Row(GlanceModifier.fillMaxWidth().height(rowH), verticalAlignment = Alignment.CenterVertically) {
                    WText(m.label, if (m in Hypertrophy.vPriority) pal.text else pal.sub, 12.sp, bold = m in Hypertrophy.vPriority, modifier = GlanceModifier.width(labelW))
                    Image(ImageProvider(art), m.label, GlanceModifier.width(barW).height(8.dp), contentScale = ContentScale.FillBounds)
                    Spacer(GlanceModifier.width(12.dp))
                    WText(
                        if (size.width >= 220.dp) "${fmtNum(Hypertrophy.roundSets(v), 1)}/${target.first}–${target.last}" else fmtNum(Hypertrophy.roundSets(v), 1),
                        if (status == "ideal") Ideal else pal.sub, 11.sp, bold = status == "ideal", modifier = GlanceModifier.width(valueW),
                    )
                }
            }
        }
    }
}
