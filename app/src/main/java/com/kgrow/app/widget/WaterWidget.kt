package com.kgrow.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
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
import com.kgrow.app.data.AppData
import com.kgrow.app.data.Repository
import com.kgrow.app.data.Settings
import com.kgrow.app.data.WaterEntry
import com.kgrow.app.data.fmtWater
import com.kgrow.app.data.waterOn
import com.kgrow.app.data.waterStreak
import com.kgrow.app.water.WaterReminder
import java.time.LocalDate
import kotlin.math.min
import kotlin.math.roundToInt

class WaterWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = Repository.get(context)
        provideContent {
            val data by repo.data.collectAsState()
            val settings by repo.settings.collectAsState()
            WaterContent(data, settings)
        }
    }
}

class WaterWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WaterWidget()
}

private val MlKey = ActionParameters.Key<Int>("ml")

class AddWaterAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val ml = parameters[MlKey] ?: return
        val repo = Repository.get(context)
        repo.updateData { it.copy(water = it.water + WaterEntry(ml = ml)) }
        repo.flushNow()
        KGrowWidgets.refresh(context)
    }
}

private val WaterBlue = Color(0xFF3BA7FF)

@Composable
private fun WaterContent(data: AppData, s: Settings) {
    val context = glanceContext()
    val size = widgetSize()
    val pal = palette(context, s)
    val total = data.waterOn(LocalDate.now())
    val goal = s.waterGoalMl.coerceAtLeast(1)
    val progress = total / goal.toFloat()
    val streak = data.waterStreak(goal)
    val wide = size.width >= 220.dp
    val bg = WidgetArt.background(context.px(size.width), context.px(size.height), context.px(24.dp).toFloat(), pal.accent, pal.dark, glow = WidgetArt.WATER)
    val cups = s.waterCups.ifEmpty { listOf(250) }

    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground()
            .background(ImageProvider(bg), ContentScale.FillBounds)
            .clickable(openApp(context, WaterReminder.OPEN_WATER))
            .padding(14.dp),
    ) {
        if (wide) {
            val bubble = (size.height - 28.dp).coerceAtMost(size.width * 0.42f).coerceAtLeast(64.dp)
            Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Bubble(bubble, progress, total, goal, pal.dark, pal.text, pal.sub)
                Spacer(GlanceModifier.width(14.dp))
                Column(GlanceModifier.defaultWeight()) {
                    WText("ÁGUA HOJE", pal.sub, 11.sp, bold = true)
                    WText("${fmtWater(total)} de ${fmtWater(goal)}", pal.text, 18.sp, bold = true)
                    WText(
                        if (total >= goal) "Meta batida" + (if (streak > 1) " · $streak dias seguidos" else "")
                        else "Faltam ${fmtWater(goal - total)}" + (if (streak > 0) " · $streak ${if (streak == 1) "dia" else "dias"} na meta" else ""),
                        if (total >= goal) WaterBlue else pal.sub, 12.sp,
                    )
                    Spacer(GlanceModifier.height(10.dp))
                    val fit = ((size.width - bubble - 42.dp).value / 72).toInt().coerceIn(1, 3)
                    Row(GlanceModifier.fillMaxWidth()) {
                        cups.take(fit).forEachIndexed { i, ml ->
                            if (i > 0) Spacer(GlanceModifier.width(6.dp))
                            PillButton(
                                "+${fmtWater(ml)}", WaterBlue.copy(alpha = if (pal.dark) 0.22f else 0.16f), if (pal.dark) Color(0xFFBDE3FF) else Color(0xFF0B5CC2),
                                actionRunCallback<AddWaterAction>(actionParametersOf(MlKey to ml)), GlanceModifier.defaultWeight(),
                            )
                        }
                    }
                }
            }
        } else {
            val bubble = min(size.width.value - 28, size.height.value - 28 - 40).coerceAtLeast(56f).dp
            Column(GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                Bubble(bubble, progress, total, goal, pal.dark, pal.text, pal.sub)
                Spacer(GlanceModifier.height(8.dp))
                PillButton(
                    "+${fmtWater(cups.first())}", WaterBlue, Color.White,
                    actionRunCallback<AddWaterAction>(actionParametersOf(MlKey to cups.first())), GlanceModifier.fillMaxWidth(), height = 32.dp,
                )
            }
        }
    }
}

@Composable
private fun Bubble(size: androidx.compose.ui.unit.Dp, progress: Float, total: Int, goal: Int, dark: Boolean, text: Color, sub: Color) {
    val context = glanceContext()
    val art = WidgetArt.waterBubble(context.px(size), progress, dark)
    val over = progress >= 0.55f
    Box(GlanceModifier.size(size), contentAlignment = Alignment.Center) {
        Image(ImageProvider(art), "Água", GlanceModifier.size(size))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            WText(fmtWater(total), if (over) Color.White else text, (size.value / 5.2f).coerceIn(13f, 22f).sp, bold = true)
            WText("${(progress * 100).roundToInt()}%", if (over) Color.White.copy(alpha = 0.85f) else sub, (size.value / 9f).coerceIn(10f, 13f).sp)
        }
    }
}
