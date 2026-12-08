package com.kgrow.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.kgrow.app.AppIcon
import com.kgrow.app.MainActivity
import com.kgrow.app.data.Settings
import com.kgrow.app.data.ThemeMode
import com.kgrow.app.water.WaterReminder

internal data class WidgetPalette(
    val dark: Boolean,
    val accent: Int,
    val onAccent: Color,
    val text: Color,
    val sub: Color,
    val track: Int,
) {
    val accentColor get() = Color(accent)
}

internal fun palette(context: Context, s: Settings): WidgetPalette {
    val dark = s.themeMode != ThemeMode.LIGHT
    val accent = AppIcon.accentOf(context, s).toInt()
    val lum = android.graphics.Color.luminance(accent)
    return WidgetPalette(
        dark = dark,
        accent = accent,
        onAccent = if (lum > 0.45f) Color(0xFF0B0B0B) else Color.White,
        text = if (dark) Color(0xFFF5F6F8) else Color(0xFF111317),
        sub = if (dark) Color(0xFF9CA3AF) else Color(0xFF5B6270),
        track = if (dark) 0x26FFFFFF else 0x1A000000,
    )
}

/** Escala usada nos bitmaps: nítido sem estourar o limite de memória do RemoteViews. */
internal fun Context.artScale(): Float = resources.displayMetrics.density.coerceAtMost(2.5f)

internal fun Context.px(dp: Dp): Int = (dp.value * artScale()).toInt().coerceAtLeast(1)

internal fun openApp(context: Context, target: String): Action = actionStartActivity(
    Intent(context, MainActivity::class.java)
        .setAction("com.kgrow.app.WIDGET_$target")
        .putExtra(WaterReminder.EXTRA_OPEN, target)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
)

@Composable
internal fun WText(text: String, color: Color, size: TextUnit = 13.sp, bold: Boolean = false, modifier: GlanceModifier = GlanceModifier, maxLines: Int = 1) {
    Text(
        text, modifier,
        style = TextStyle(color = ColorProvider(color), fontSize = size, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
        maxLines = maxLines,
    )
}

@Composable
internal fun PillButton(text: String, bg: Color, fg: Color, action: Action, modifier: GlanceModifier = GlanceModifier, height: Dp = 34.dp) {
    Box(
        modifier.height(height).cornerRadius(height / 2).background(bg).clickable(action).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        WText(text, fg, 13.sp, bold = true)
    }
}

@Composable
internal fun widgetSize() = LocalSize.current

@Composable
internal fun glanceContext() = LocalContext.current

object KGrowWidgets {
    suspend fun refresh(context: Context) {
        runCatching { WaterWidget().updateAll(context) }
        runCatching { WeekWidget().updateAll(context) }
        runCatching { VolumeWidget().updateAll(context) }
    }
}
