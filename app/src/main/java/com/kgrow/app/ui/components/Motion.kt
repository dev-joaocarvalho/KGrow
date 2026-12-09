package com.kgrow.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Encolhe levemente enquanto o dedo está pressionado e volta com mola. Não consome o toque. */
@Composable
fun Modifier.pressScale(target: Float = 0.96f): Modifier {
    var down by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (down) target else 1f,
        spring(dampingRatio = if (down) 1f else 0.45f, stiffness = if (down) Spring.StiffnessHigh else Spring.StiffnessMediumLow),
        label = "press",
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                down = true
                waitForUpOrCancellation()
                down = false
            }
        }
}

/** Aplica o progresso de uma animação de entrada: aparece subindo levemente. */
fun Modifier.appearOffset(progress: Float, distance: Float = 36f): Modifier = graphicsLayer {
    alpha = progress
    translationY = (1f - progress) * distance
}

/**
 * Entrada em cascata: cada elemento aparece com um atraso proporcional à sua posição
 * na tela, de cima para baixo. Só anima na primeira vez que o elemento é exibido.
 */
@Composable
fun Modifier.cascadeIn(): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (shown) 1f else 0f) }
    var y by remember { mutableStateOf<Float?>(null) }
    val screen = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    LaunchedEffect(y) {
        val top = y ?: return@LaunchedEffect
        if (shown) return@LaunchedEffect
        delay(((top / screen).coerceIn(0f, 1f) * 240).toLong())
        progress.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 260f))
        shown = true
    }
    return this
        .onGloballyPositioned { if (y == null) y = it.positionInRoot().y }
        .graphicsLayer {
            val p = progress.value
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * 48f
            val s = 0.97f + 0.03f * p
            scaleX = s; scaleY = s
        }
}

/** Texto que troca rolando para cima quando o valor muda, como num placar. */
@Composable
fun AnimatedText(text: String, style: TextStyle = LocalTextStyle.current, color: Color = Color.Unspecified, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220))) togetherWith
                (slideOutVertically(tween(220)) { -it / 2 } + fadeOut(tween(160)))
        },
        label = "text",
        modifier = modifier,
    ) { t -> Text(t, style = style, color = color, maxLines = 1) }
}

enum class Celebration { SMALL, BIG, WATER }

private class Particle(
    var x: Float, var y: Float, var vx: Float, var vy: Float,
    val color: Color, val w: Float, val h: Float, var rot: Float, val spin: Float,
)

/** Confete por cima de tudo, disparado por treino concluído, recorde ou meta batida. */
@Composable
fun CelebrationOverlay(events: Flow<Celebration>, accent: Color) {
    val haptics = LocalHapticFeedback.current
    var burst by remember { mutableStateOf<Pair<Celebration, Long>?>(null) }
    LaunchedEffect(events) {
        events.collect {
            burst = it to System.nanoTime()
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val current = burst ?: return
    val particles = remember(current) { mutableStateListOf<Particle>() }
    var frame by remember(current) { mutableLongStateOf(0L) }
    var size by remember { mutableStateOf(Size.Zero) }
    LaunchedEffect(current, size) {
        if (size == Size.Zero) return@LaunchedEffect
        val (kind, _) = current
        val palette = when (kind) {
            Celebration.WATER -> listOf(Color(0xFF3BA7FF), Color(0xFF7DD3FC), Color(0xFF1565D8), Color.White)
            else -> listOf(accent, Color(0xFFFFD43B), Color(0xFFFF6B6B), Color(0xFF38BDF8), Color(0xFFC084FC), Color.White)
        }
        val count = when (kind) { Celebration.SMALL -> 70; else -> 150 }
        val rnd = Random(current.second)
        val gravity = size.height * 0.000175f
        particles.clear()
        repeat(count) {
            val fromLeft = it % 2 == 0
            val angle = (if (fromLeft) -60.0 else -120.0) + rnd.nextDouble(-28.0, 28.0)
            val base = kotlin.math.sqrt(2f * gravity * size.height * if (kind == Celebration.SMALL) 0.35f else 0.68f)
            val speed = base * rnd.nextDouble(0.75, 1.15).toFloat()
            particles += Particle(
                x = if (kind == Celebration.SMALL) size.width / 2 else if (fromLeft) 0f else size.width,
                y = if (kind == Celebration.SMALL) size.height * 0.45f else size.height * 0.72f,
                vx = (cos(angle * PI / 180) * speed).toFloat() * if (kind == Celebration.SMALL) 0.7f else 1f,
                vy = (sin(angle * PI / 180) * speed).toFloat(),
                color = palette[rnd.nextInt(palette.size)],
                w = rnd.nextDouble(6.0, 12.0).toFloat(), h = rnd.nextDouble(10.0, 18.0).toFloat(),
                rot = rnd.nextFloat() * 360f, spin = rnd.nextDouble(-9.0, 9.0).toFloat(),
            )
        }
        val start = System.nanoTime()
        var last = start
        while (isActive) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 16_666_667f).coerceIn(0.2f, 3f)
            last = now
            particles.forEach { p ->
                p.vy += gravity * dt
                p.vx *= 0.992f
                p.vy *= 0.992f
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.rot += p.spin * dt
            }
            frame = now
            if (now - start > 2_600_000_000L) break
        }
        burst = null
    }
    Canvas(Modifier.fillMaxSize().onGloballyPositioned { size = Size(it.size.width.toFloat(), it.size.height.toFloat()) }) {
        frame
        val d = density
        particles.forEach { p ->
            if (p.y > this.size.height + 40) return@forEach
            rotate(p.rot, Offset(p.x, p.y)) {
                drawRect(p.color, Offset(p.x - p.w * d / 2, p.y - p.h * d / 2), Size(p.w * d, p.h * d * 0.55f))
            }
        }
    }
}

/** Deixa as barras do sistema transparentes também dentro de diálogos em tela cheia. */
@Composable
fun TransparentDialogBars() {
    val view = androidx.compose.ui.platform.LocalView.current
    SideEffect {
        val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window ?: return@SideEffect
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
    }
}

/**
 * Entrada com mola: o elemento surge crescendo e subindo um pouco, com atraso opcional
 * para criar cascata em listas curtas. Anima só quando entra na composição.
 */
@Composable
fun Modifier.popIn(delayMs: Int = 0, from: Float = 0.92f): Modifier {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMs > 0) delay(delayMs.toLong())
        p.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 420f))
    }
    return graphicsLayer {
        val v = p.value
        alpha = v.coerceIn(0f, 1f)
        val s = from + (1f - from) * v
        scaleX = s; scaleY = s
        translationY = (1f - v) * 18.dp.toPx()
    }
}
