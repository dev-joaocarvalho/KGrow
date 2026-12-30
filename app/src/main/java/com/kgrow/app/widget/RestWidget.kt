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
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.kgrow.app.R
import com.kgrow.app.rest.RestController

private val SecondsKey = ActionParameters.Key<Int>("segundos")

/** Começa um descanso direto da tela inicial, sem abrir o app. */
class StartRestAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = onMain(context) { RestController.start("", parameters[SecondsKey] ?: 90) }
}

class AddRestAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = onMain(context) { RestController.adjust(parameters[SecondsKey] ?: 15) }
}

class SkipRestAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = onMain(context) { RestController.skip() }
}

private suspend fun onMain(context: Context, block: () -> Unit) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
    RestController.init(context)
    block()
}

/** Cronômetro de descanso: tempos prontos em um toque e a contagem ali mesmo. */
class RestWidget : DataWidget() {
    @Composable override fun Content(data: AppData, s: Settings) {
        val context = glanceContext()
        val size = widgetSize()
        val pal = palette(context, s)
        val timer by RestController.state.collectAsState()
        val r = timer?.takeIf { it.endsAt > System.currentTimeMillis() }
        val wide = size.width >= 220.dp
        val soft = pal.soft
        val tiny = size.width < 140.dp || size.height < 100.dp
        WidgetShell(pal, openApp(context, if (data.active != null) "workout" else "home")) {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                if (r == null) {
                    WText("DESCANSO", pal.sub, 11.sp, bold = true)
                    if (wide && size.height >= 120.dp) WText("Toque no tempo para começar", pal.text, 15.sp, bold = true)
                    Spacer(GlanceModifier.height(10.dp))
                    // O descanso escolhido nos ajustes entra no lugar do tempo mais próximo
                    val base = listOf(60, 90, 120, 180)
                    val near = base.minBy { kotlin.math.abs(it - s.defaultRest) }
                    val times = base.map { if (it == near) s.defaultRest else it }
                    val rows = when { tiny -> listOf(listOf(s.defaultRest)); wide -> listOf(times); else -> times.chunked(2) }
                    rows.take(if (size.height >= 140.dp) 2 else 1).forEachIndexed { line, row ->
                        if (line > 0) Spacer(GlanceModifier.height(6.dp))
                        Row(GlanceModifier.fillMaxWidth()) {
                            row.forEachIndexed { i, sec ->
                                if (i > 0) Spacer(GlanceModifier.width(6.dp))
                                val usual = sec == s.defaultRest
                                PillButton(
                                    fmtSeconds(sec), if (usual) pal.accentColor else soft, if (usual) pal.onAccent else pal.text,
                                    actionRunCallback<StartRestAction>(actionParametersOf(SecondsKey to sec)), GlanceModifier.defaultWeight(), height = 40.dp,
                                )
                            }
                        }
                    }
                } else {
                    if (!tiny) WText(if (r.next.isBlank()) "DESCANSO" else r.next.removePrefix("Próxima: "), pal.sub, 11.sp, bold = true)
                    val clock = RemoteViews(context.packageName, R.layout.widget_clock).apply {
                        setChronometer(R.id.widget_clock, SystemClock.elapsedRealtime() + r.endsAt - System.currentTimeMillis(), null, true)
                        setChronometerCountDown(R.id.widget_clock, true)
                        setTextColor(R.id.widget_clock, pal.text.toArgb())
                        if (tiny) setTextViewTextSize(R.id.widget_clock, android.util.TypedValue.COMPLEX_UNIT_DIP, 30f)
                    }
                    AndroidRemoteViews(clock, GlanceModifier.fillMaxWidth().height(if (tiny) 36.dp else 50.dp))
                    Spacer(GlanceModifier.height(6.dp))
                    Row(GlanceModifier.fillMaxWidth()) {
                        if (!tiny) {
                            PillButton("+15 s", soft, pal.text, actionRunCallback<AddRestAction>(actionParametersOf(SecondsKey to 15)), GlanceModifier.defaultWeight())
                            Spacer(GlanceModifier.width(6.dp))
                        }
                        PillButton("Pular", pal.accentColor, pal.onAccent, actionRunCallback<SkipRestAction>(), GlanceModifier.defaultWeight())
                    }
                }
            }
        }
    }
}

class RestWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = RestWidget() }
