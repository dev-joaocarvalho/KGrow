package com.kgrow.app.ui.components

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** Altura das barras que flutuam por cima do conteúdo das abas. */
val LocalBottomInset = compositionLocalOf { 0.dp }

/** O desfoque real depende do RenderEffect, disponível a partir do Android 12. */
val supportsBlur: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Conteúdo gravado para ser redesenhado, desfocado, atrás das superfícies de vidro. */
@Stable
class Backdrop(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
    internal val frame = mutableIntStateOf(0)
    internal var frames = 0
}

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

fun Modifier.backdropSource(backdrop: Backdrop): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .drawWithContent {
        if (!supportsBlur) return@drawWithContent drawContent()
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
        backdrop.frame.intValue = ++backdrop.frames
    }

/** Desenha, desfocado, o trecho do conteúdo que está atrás deste elemento. */
@Composable
fun Modifier.backdropBlur(backdrop: Backdrop, shape: Shape, radius: Dp = 20.dp): Modifier {
    if (!supportsBlur) return this
    var position by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { position = it.positionInRoot() }
        .graphicsLayer {
            renderEffect = BlurEffect(radius.toPx(), radius.toPx(), TileMode.Clamp)
            this.shape = shape
            clip = true
        }
        .drawBehind {
            backdrop.frame.intValue
            translate(backdrop.origin.x - position.x, backdrop.origin.y - position.y) { drawLayer(backdrop.layer) }
        }
}

private val noiseTexture: ImageBitmap by lazy {
    val size = 96
    val rnd = Random(7)
    val pixels = IntArray(size * size) {
        val v = rnd.nextInt(256)
        (rnd.nextInt(40) shl 24) or (v shl 16) or (v shl 8) or v
    }
    android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Granulado fino que dá o aspecto fosco ao vidro. */
fun Modifier.frostGrain(alpha: Float = 0.6f): Modifier = drawBehind {
    drawRect(ShaderBrush(ImageShader(noiseTexture, TileMode.Repeated, TileMode.Repeated)), alpha = alpha)
}

fun glassSheen(strength: Float = 0.07f) = Brush.verticalGradient(
    0f to androidx.compose.ui.graphics.Color.White.copy(alpha = strength),
    0.55f to androidx.compose.ui.graphics.Color.Transparent,
)
