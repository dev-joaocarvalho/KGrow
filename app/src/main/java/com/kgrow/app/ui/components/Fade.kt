package com.kgrow.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val TOP_FADE = 44.dp
private val BOTTOM_FADE = 64.dp
private val SIDE_FADE = 36.dp

/** Curva suave: o conteúdo some sem deixar uma linha de corte. */
private fun fadeStops(strength: Float, reversed: Boolean): Array<Pair<Float, Color>> {
    val n = 8
    return Array(n + 1) { i ->
        val x = i / n.toFloat()
        val s = x * x * (3 - 2 * x)
        val visible = 1f - strength * (1f - if (reversed) 1f - s else s)
        x to Color.Black.copy(alpha = visible.coerceIn(0f, 1f))
    }
}

/**
 * Faz o conteúdo desaparecer aos poucos nas bordas em vez de ser cortado numa linha.
 * [top] e [bottom] vão de 0 (nada escondido naquele lado) a 1; [dock] é a altura do menu
 * flutuante, embaixo do qual nada aparece.
 */
fun Modifier.fadingEdges(top: () -> Float, bottom: () -> Float, dock: Dp = 0.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val t = top().coerceIn(0f, 1f)
        if (t > 0f) {
            val h = TOP_FADE.toPx().coerceAtMost(size.height / 3)
            drawRect(Brush.verticalGradient(*fadeStops(t, false), startY = 0f, endY = h), size = Size(size.width, h), blendMode = BlendMode.DstIn)
        }
        val b = bottom().coerceIn(0f, 1f)
        val dockPx = dock.toPx()
        if (dockPx > 0f) {
            // Atrás do menu o conteúdo ainda aparece de leve no vidro, e embaixo dele já sumiu
            val start = size.height - dockPx - BOTTOM_FADE.toPx() * b
            val end = size.height - dockPx * 0.62f
            if (end > start) {
                drawRect(Brush.verticalGradient(*fadeStops(1f, true), startY = start, endY = end), Offset(0f, start), Size(size.width, end - start), blendMode = BlendMode.DstIn)
                drawRect(Color.Transparent, Offset(0f, end), Size(size.width, size.height - end), blendMode = BlendMode.Clear)
            }
        } else if (b > 0f) {
            val h = BOTTOM_FADE.toPx().coerceAtMost(size.height / 3)
            drawRect(Brush.verticalGradient(*fadeStops(b, true), startY = size.height - h, endY = size.height), Offset(0f, size.height - h), Size(size.width, h), blendMode = BlendMode.DstIn)
        }
    }

/** O mesmo para uma fileira que rola para o lado: o último item desaparece em vez de ser cortado. */
@Composable
fun Modifier.fadingSides(state: ScrollableState): Modifier {
    val left = animateFloatAsState(if (state.canScrollBackward) 1f else 0f, label = "left")
    val right = animateFloatAsState(if (state.canScrollForward) 1f else 0f, label = "right")
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val w = SIDE_FADE.toPx().coerceAtMost(size.width / 3)
        if (left.value > 0f) drawRect(Brush.horizontalGradient(*fadeStops(left.value, false), startX = 0f, endX = w), size = Size(w, size.height), blendMode = BlendMode.DstIn)
        if (right.value > 0f) drawRect(
            Brush.horizontalGradient(*fadeStops(right.value, true), startX = size.width - w, endX = size.width),
            Offset(size.width - w, 0f), Size(w, size.height), blendMode = BlendMode.DstIn,
        )
    }
}

/** Fileira que rola para o lado, sumindo aos poucos nas pontas. */
@Composable
fun Modifier.sideScroll(): Modifier {
    val state = rememberScrollState()
    return fadingSides(state).horizontalScroll(state)
}

/** Quanto da lista está escondido acima, de 0 a 1. */
private fun LazyListState.hiddenAbove(range: Float): Float =
    if (firstVisibleItemIndex > 0) 1f else firstVisibleItemScrollOffset / range

/** Quanto da lista ainda falta abaixo, de 0 a 1. */
private fun LazyListState.hiddenBelow(range: Float): Float {
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull() ?: return 0f
    if (last.index < info.totalItemsCount - 1) return 1f
    return (last.offset + last.size - (info.viewportEndOffset - info.afterContentPadding)) / range
}

/**
 * Lista padrão das telas: o conteúdo desaparece embaixo do cabeçalho e antes do fim da tela.
 * [pad] é o espaço do Scaffold: o topo vira margem e a base entra na rolagem, para a lista
 * passar por trás da barra de navegação do sistema.
 */
@Composable
fun FadingList(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    pad: PaddingValues = PaddingValues(0.dp),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyListScope.() -> Unit,
) {
    val dir = LocalLayoutDirection.current
    LazyColumn(
        Modifier.padding(top = pad.calculateTopPadding()).then(modifier)
            .fadingEdges(top = { state.hiddenAbove(70f) }, bottom = { state.hiddenBelow(90f) }, dock = LocalBottomInset.current),
        state = state,
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(dir), end = contentPadding.calculateEndPadding(dir),
            top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding() + pad.calculateBottomPadding(),
        ),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

/** Rolagem vertical com as mesmas bordas suaves, para janelas e formulários. */
fun Modifier.fadingScroll(state: ScrollState): Modifier = this
    .fadingEdges(top = { state.value / 70f }, bottom = { (state.maxValue - state.value) / 90f })
    .verticalScroll(state)
