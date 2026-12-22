package com.kgrow.app.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kgrow.app.data.Density
import com.kgrow.app.data.Settings
import com.kgrow.app.data.ThemeMode

val AccentPresets = listOf(
    0xFFE5E5E5, // branco (padrão)
    0xFFB6FF3B, // lima
    0xFF3BFFB0, // menta
    0xFF38BDF8, // azul
    0xFF818CF8, // indigo
    0xFFC084FC, // roxo
    0xFFF472B6, // rosa
    0xFFFF5C5C, // vermelho
    0xFFFF8A3D, // laranja
    0xFFFFD43B, // amarelo
)

/** Cores usadas para identificar rotinas e grupos. */
val TagColors = listOf(
    Color(0xFFB6FF3B), Color(0xFF38BDF8), Color(0xFFF472B6), Color(0xFFFF8A3D),
    Color(0xFFC084FC), Color(0xFF3BFFB0), Color(0xFFFFD43B), Color(0xFFFF5C5C),
)

data class Spacing(val card: Dp, val gap: Dp, val row: Dp, val screen: Dp)

val LocalSpacing = staticCompositionLocalOf { Spacing(16.dp, 12.dp, 44.dp, 16.dp) }
val LocalAmoled = staticCompositionLocalOf { true }

private fun contrast(a: Color, b: Color): Float {
    val x = a.luminance() + 0.05f
    val y = b.luminance() + 0.05f
    return if (x > y) x / y else y / x
}

private fun onColor(c: Color) = if (contrast(c, Color.Black) >= contrast(c, Color.White)) Color.Black else Color.White

private fun neutral(c: Color) = maxOf(c.red, c.green, c.blue) - minOf(c.red, c.green, c.blue) < 0.06f

/** A cor, escurecida se o fundo é claro, até dar contraste de leitura. */
fun readableOn(c: Color, bg: Color, min: Float = 3.6f): Color {
    if (bg.luminance() < 0.5f) return c
    var t = 0f
    while (t < 0.8f && contrast(lerp(c, Color.Black, t), bg) < min) t += 0.05f
    return lerp(c, Color.Black, t)
}

/** Destaque do tema claro: o branco vira quase preto e as outras cores escurecem até dar contraste. */
private fun lightAccent(accent: Color, bg: Color) = if (neutral(accent)) Color(0xFF1C1C20) else readableOn(accent, bg, 4.2f)

private fun scheme(settings: Settings, ctx: android.content.Context): ColorScheme {
    val dynamic = settings.dynamicColor && Build.VERSION.SDK_INT >= 31
    val light = settings.themeMode == ThemeMode.LIGHT
    if (dynamic) {
        val base = if (light) dynamicLightColorScheme(ctx) else dynamicDarkColorScheme(ctx)
        return if (settings.themeMode == ThemeMode.AMOLED) base.copy(
            background = Color.Black, surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0B0B0C),
            surfaceContainer = Color(0xFF111113),
            surfaceContainerHigh = Color(0xFF18181B),
            surfaceContainerHighest = Color(0xFF202024),
        ) else base
    }
    val accent = Color(settings.accent)
    val on = onColor(accent)
    return when (settings.themeMode) {
        ThemeMode.LIGHT -> {
            val p = lightAccent(accent, Color(0xFFF6F6F7))
            val soft = if (neutral(accent)) Color(0xFFE2E2E6) else lerp(accent, Color.White, 0.6f)
            lightColorScheme(
                primary = p, onPrimary = onColor(p),
                primaryContainer = soft, onPrimaryContainer = Color.Black,
                secondary = p, onSecondary = onColor(p),
                secondaryContainer = lerp(soft, Color.White, 0.3f), onSecondaryContainer = Color.Black,
                tertiary = Color(0xFF0EA5E9),
                background = Color(0xFFF6F6F7), surface = Color(0xFFF6F6F7),
                surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF1F1F3),
                surfaceContainer = Color(0xFFEDEDEF), surfaceContainerHigh = Color(0xFFE6E6E9),
                surfaceContainerHighest = Color(0xFFDDDDE1),
                surfaceVariant = Color(0xFFE6E6E9), onSurfaceVariant = Color(0xFF5B5B63),
                outline = Color(0xFFBDBDC4), outlineVariant = Color(0xFFDADADF),
                error = Color(0xFFDC2626),
            )
        }
        ThemeMode.DARK, ThemeMode.AMOLED -> {
            val amoled = settings.themeMode == ThemeMode.AMOLED
            val bg = if (amoled) Color.Black else Color(0xFF121214)
            fun tone(amoledC: Long, darkC: Long) = Color(if (amoled) amoledC else darkC)
            darkColorScheme(
                primary = accent, onPrimary = on,
                primaryContainer = lerp(accent, bg, 0.78f), onPrimaryContainer = lerp(accent, Color.White, 0.3f),
                secondary = accent, onSecondary = on,
                secondaryContainer = lerp(accent, bg, 0.82f), onSecondaryContainer = lerp(accent, Color.White, 0.4f),
                tertiary = Color(0xFF38BDF8),
                background = bg, surface = bg,
                surfaceContainerLowest = bg,
                surfaceContainerLow = tone(0xFF0A0A0B, 0xFF18181B),
                surfaceContainer = tone(0xFF101012, 0xFF1D1D21),
                surfaceContainerHigh = tone(0xFF17171A, 0xFF242429),
                surfaceContainerHighest = tone(0xFF1F1F23, 0xFF2C2C32),
                surfaceVariant = tone(0xFF1A1A1D, 0xFF2A2A2F),
                onSurface = Color(0xFFF2F2F3), onBackground = Color(0xFFF2F2F3),
                onSurfaceVariant = Color(0xFF9A9AA3),
                outline = tone(0xFF2E2E34, 0xFF3D3D45), outlineVariant = tone(0xFF1C1C20, 0xFF2C2C32),
                error = Color(0xFFFF5C5C), onError = Color.Black,
                inverseSurface = Color(0xFFF2F2F3), inverseOnSurface = Color.Black,
                scrim = Color.Black,
            )
        }
    }
}

private val baseType = Typography()
private val AppTypography = Typography(
    displaySmall = baseType.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-1).sp),
    headlineLarge = baseType.headlineLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp),
    headlineMedium = baseType.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    headlineSmall = baseType.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
    titleLarge = baseType.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = baseType.titleMedium.copy(fontWeight = FontWeight.Bold),
    titleSmall = baseType.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = baseType.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = baseType.labelMedium.copy(fontWeight = FontWeight.SemiBold),
)

val NumberStyle = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 16.sp)

@Composable
fun KGrowTheme(settings: Settings, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val colors = scheme(settings, ctx)
    val r = settings.cornerRadius
    val shapes = Shapes(
        extraSmall = RoundedCornerShape((r * 0.3f).dp),
        small = RoundedCornerShape((r * 0.5f).dp),
        medium = RoundedCornerShape((r * 0.75f).dp),
        large = RoundedCornerShape(r.dp),
        extraLarge = RoundedCornerShape((r * 1.4f).dp),
    )
    val spacing = when (settings.density) {
        Density.COMPACT -> Spacing(12.dp, 8.dp, 38.dp, 12.dp)
        Density.COMFORTABLE -> Spacing(16.dp, 12.dp, 44.dp, 16.dp)
        Density.SPACIOUS -> Spacing(20.dp, 16.dp, 50.dp, 20.dp)
    }
    CompositionLocalProvider(
        LocalSpacing provides spacing,
        LocalAmoled provides (settings.themeMode == ThemeMode.AMOLED),
        com.kgrow.app.ui.components.LocalShowExerciseImages provides settings.showExerciseImages,
        com.kgrow.app.ui.components.LocalExercisePhotos provides settings.exercisePhotos,
    ) {
        MaterialTheme(colorScheme = colors, typography = AppTypography, shapes = shapes, content = content)
    }
}
