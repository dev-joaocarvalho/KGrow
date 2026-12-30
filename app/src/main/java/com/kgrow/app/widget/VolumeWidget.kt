package com.kgrow.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.appWidgetBackground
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
import com.kgrow.app.data.Settings
import com.kgrow.app.data.fmtNum
import com.kgrow.app.data.muscleSets


class VolumeWidget : DataWidget() {
    @Composable override fun Content(data: AppData, s: Settings) = VolumeContent(data, s)
}

class VolumeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VolumeWidget()
}

private val Ideal = Color(0xFF4ADE80)
private val Over = Color(0xFFFFB347)

@Composable
private fun VolumeContent(data: AppData, s: Settings) {
    val context = glanceContext()
    val size = widgetSize()
    val pal = palette(context, s)
    val since = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
    val done = muscleSets(data.workouts.filter { it.startedAt >= since }) { id ->
        data.customExercises.firstOrNull { it.id == id } ?: ExerciseLibrary.get(id)
    }
    val targets = Hypertrophy.weeklyTargets(s)
    val ideal = targets.count { (m, r) -> Hypertrophy.weeklyStatus(done[m] ?: 0.0, r) == "ideal" }
    val rowH = 22.dp
    val rows = ((size.height.value - 28 - 40) / rowH.value).toInt().coerceIn(2, targets.size)
    val labelW = if (size.width >= 220.dp) 74.dp else 58.dp
    val valueW = if (size.width >= 220.dp) 64.dp else 34.dp
    val barW = size.width - 28.dp - labelW - valueW - 12.dp

    WidgetShell(pal, openApp(context, "hypertrophy")) {
        Column(GlanceModifier.fillMaxSize()) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    WText("VOLUME · 7 DIAS", pal.sub, 11.sp, bold = true)
                    WText(if (size.width >= 220.dp) "$ideal de ${targets.size} músculos na faixa" else "$ideal de ${targets.size} na faixa", pal.text, 14.sp, bold = true)
                }
            }
            Spacer(GlanceModifier.height(8.dp))
            targets.keys.take(rows).forEach { m ->
                val target = targets[m] ?: return@forEach
                val v = done[m] ?: 0.0
                val max = (target.last * 1.35).coerceAtLeast(v + 1)
                val status = Hypertrophy.weeklyStatus(v, target)
                val color = when (status) { "ideal" -> Ideal; "acima" -> Over; else -> pal.text.copy(alpha = 0.75f) }
                val art = WidgetArt.volumeBar(
                    context.px(barW), context.px(8.dp), (v / max).toFloat(),
                    (target.first / max).toFloat(), (target.last / max).toFloat(),
                    color.toArgb(), pal.track, WidgetArt.withAlpha(Ideal.toArgb(), 0.22f),
                )
                Row(GlanceModifier.fillMaxWidth().height(rowH), verticalAlignment = Alignment.CenterVertically) {
                    WText(m.label, if (m in s.focus.priority) pal.text else pal.sub, 12.sp, bold = m in s.focus.priority, modifier = GlanceModifier.width(labelW))
                    Image(ImageProvider(art), m.label, GlanceModifier.width(barW).height(8.dp), contentScale = ContentScale.FillBounds)
                    Spacer(GlanceModifier.width(12.dp))
                    WText(
                        if (size.width >= 220.dp) "${fmtNum(Hypertrophy.roundSets(v), 1)}/${target.first}–${target.last}" else fmtNum(Hypertrophy.roundSets(v), 1),
                        when (status) { "ideal" -> pal.legible(Ideal); "acima" -> pal.legible(Over); else -> pal.sub }, 11.sp, bold = status == "ideal", modifier = GlanceModifier.width(valueW),
                    )
                }
            }
        }
    }
}
