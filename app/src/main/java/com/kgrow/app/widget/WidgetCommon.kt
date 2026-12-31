package com.kgrow.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.kgrow.app.AppIcon
import com.kgrow.app.MainActivity
import com.kgrow.app.R
import com.kgrow.app.data.AppData
import com.kgrow.app.data.DailyPlan
import com.kgrow.app.data.DailyPlanner
import com.kgrow.app.data.ExerciseLibrary
import com.kgrow.app.data.Repository
import com.kgrow.app.data.Settings
import com.kgrow.app.data.ThemeMode
import com.kgrow.app.data.checkInToday
import com.kgrow.app.water.WaterReminder

internal data class WidgetPalette(
    val dark: Boolean,
    val accent: Int,
    val onAccent: Color,
    val text: Color,
    val sub: Color,
    val track: Int,
    /** Botão discreto. Opaco, porque nos Androids antigos a tinta transparente sai branca. */
    val soft: Color,
    val water: Color,
) {
    val accentColor get() = Color(accent)

    /** Escurece cores vivas no tema claro, para o texto continuar legível. */
    fun legible(c: Color) = if (dark) c else Color(c.red * 0.62f, c.green * 0.62f, c.blue * 0.62f)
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
        soft = if (dark) Color(0xFF2A2D34) else Color(0xFFE4E7EC),
        water = if (dark) Color(0xFF163349) else Color(0xFFD3E9FC),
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
        modifier.height(height).cornerRadius(height / 2)
            .background(ImageProvider(R.drawable.widget_pill), ContentScale.FillBounds, ColorFilter.tint(ColorProvider(bg)))
            .clickable(action).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        WText(text, fg, 13.sp, bold = true)
    }
}

/** Linhas de uma lista. O Android joga fora o que passa de 10 itens numa coluna, então elas vão em grupos. */
@Composable
internal fun <T> WidgetLines(items: List<T>, line: @Composable (T) -> Unit) {
    items.chunked(8).forEach { group -> Column(GlanceModifier.fillMaxWidth()) { group.forEach { line(it) } } }
}

/** Altura que o texto ocupa a mais quando a letra do celular é grande. */
internal fun Context.textScale() = resources.configuration.fontScale.coerceIn(1f, 1.6f)

@Composable
internal fun widgetSize() = LocalSize.current

@Composable
internal fun glanceContext() = LocalContext.current

/** Widget que mostra os dados do app e se redesenha quando eles mudam. */
abstract class DataWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    @Composable abstract fun Content(data: AppData, s: Settings)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = Repository.get(context)
        provideContent {
            val data by repo.data.collectAsState()
            val settings by repo.settings.collectAsState()
            Content(data, settings)
        }
    }
}

/** Fundo comum a todos: cartão arredondado que abre o app na tela certa. */
@Composable
internal fun WidgetShell(pal: WidgetPalette, open: Action, glow: Int = pal.accent, content: @Composable () -> Unit) {
    val context = glanceContext()
    val size = widgetSize()
    val bg = WidgetArt.background(context.px(size.width), context.px(size.height), context.px(24.dp).toFloat(), pal.accent, pal.dark, glow)
    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground()
            .background(ImageProvider(bg), ContentScale.FillBounds)
            .clickable(open)
            .padding(14.dp),
    ) { content() }
}

/** O mesmo plano que a tela inicial mostra. */
internal fun todayPlan(data: AppData, s: Settings): DailyPlan? =
    DailyPlanner.plans(data.workouts, ExerciseLibrary.all + data.customExercises, s, body = data.body, checkIn = data.checkInToday()).firstOrNull()

/** Todos os widgets do app, na ordem da galeria. */
enum class WidgetKind(val label: String, val detail: String, val receiver: Class<out GlanceAppWidgetReceiver>, val preview: Int, internal val create: () -> DataWidget) {
    TODAY("Treino de hoje", "O treino do dia e o botão que já começa", TodayWidgetReceiver::class.java, R.drawable.widget_today, ::TodayWidget),
    REST("Descanso", "Contagem em um toque, sem abrir o app", RestWidgetReceiver::class.java, R.drawable.widget_rest, ::RestWidget),
    RECOVERY("Recuperação", "O corpo pintado e a porcentagem de cada músculo", RecoveryWidgetReceiver::class.java, R.drawable.widget_recovery, ::RecoveryWidget),
    WEEK("Semana de treino", "Meta da semana e dias treinados", WeekWidgetReceiver::class.java, R.drawable.widget_week, ::WeekWidget),
    DIET("Dieta", "Calorias e macros de hoje", DietWidgetReceiver::class.java, R.drawable.widget_diet, ::DietWidget),
    WATER("Água", "Meta do dia e copos em um toque", WaterWidgetReceiver::class.java, R.drawable.widget_water, ::WaterWidget),
    VOLUME("Volume por músculo", "Séries dos últimos 7 dias e a faixa ideal", VolumeWidgetReceiver::class.java, R.drawable.widget_volume, ::VolumeWidget),
    STREAK("Constância", "Mapa dos dias treinados e a sequência", StreakWidgetReceiver::class.java, R.drawable.widget_streak, ::StreakWidget),
}

object KGrowWidgets {
    private fun inUse(context: Context, k: WidgetKind) = runCatching {
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, k.receiver)).isNotEmpty()
    }.getOrDefault(false)

    suspend fun refresh(context: Context) = WidgetKind.entries.filter { inUse(context, it) }.forEach { runCatching { it.create().updateAll(context) } }

    /** Só o de descanso, que muda a cada série. */
    suspend fun refreshRest(context: Context) { if (inUse(context, WidgetKind.REST)) runCatching { RestWidget().updateAll(context) } }

    /** Pede à tela inicial para fixar o widget; devolve falso quando ela não aceita. */
    fun pin(context: Context, k: WidgetKind): Boolean = runCatching {
        val m = AppWidgetManager.getInstance(context)
        m.isRequestPinAppWidgetSupported && m.requestPinAppWidget(ComponentName(context, k.receiver), null, null)
    }.getOrDefault(false)
}
