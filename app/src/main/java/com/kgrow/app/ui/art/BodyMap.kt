package com.kgrow.app.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import com.kgrow.app.data.MuscleGroup
import com.kgrow.app.data.MuscleGroup.*
import kotlin.math.min

/*
 * Mapa do corpo: a mesma silhueta de frente e de costas, com cada músculo numa forma própria.
 * Cada lado cabe num quadro de 100 x 196. As formas são da metade direita e a outra é espelhada.
 */

private fun cap(x1: Float, y1: Float, r1: Float, x2: Float, y2: Float, r2: Float) = capsule(P(x1, y1), r1, P(x2, y2), r2)

/** Forma fechada e lisa passando perto dos pontos. */
private fun blob(vararg xy: Float): Path {
    val p = xy.toList().chunked(2).map { P(it[0], it[1]) }
    return Path().apply {
        val start = mix(p.last(), p.first(), 0.5f)
        moveTo(start.x, start.y)
        p.forEachIndexed { i, c -> val m = mix(c, p[(i + 1) % p.size], 0.5f); quadraticTo(c.x, c.y, m.x, m.y) }
        close()
    }
}

private fun Path.mirrored(): Path {
    val m = androidx.compose.ui.graphics.Matrix().apply { translate(100f, 0f); scale(-1f, 1f) }
    return Path().also { it.addPath(this); it.transform(m) }
}

private fun union(parts: List<Path>): Path = Path().also { out -> parts.forEach { out.op(out, it, PathOperation.Union) } }

private object BodyShapes {
    val silhouette: Path = run {
        val half = listOf(
            // Tronco: ombro largo, cintura fina e quadril
            Path().apply {
                moveTo(48f, 27f); lineTo(54f, 27f); quadraticTo(56.5f, 31f, 66f, 32.4f)
                quadraticTo(71f, 40f, 67.4f, 52f); quadraticTo(63.4f, 64f, 62.6f, 74f)
                quadraticTo(63f, 82f, 66.6f, 92f); lineTo(64f, 102f); lineTo(48f, 102f); close()
            },
            cap(68f, 38.4f, 6.6f, 74.6f, 65f, 4.6f), cap(74.6f, 65f, 4.6f, 80f, 90f, 3f), cap(80.4f, 92f, 3.2f, 82f, 99f, 2.7f),
            cap(58.2f, 98f, 9.2f, 60f, 135f, 6f), cap(60f, 135f, 6f, 60.6f, 149f, 6.2f), cap(60.6f, 149f, 6.2f, 60.4f, 178f, 3.3f),
            cap(60.4f, 180f, 3.3f, 62.8f, 187f, 3f),
        )
        val center = listOf(cap(50f, 24f, 4.8f, 50f, 32f, 5.4f))
        union(half + half.map { it.mirrored() } + center)
    }
    val head: Path = cap(50f, 11.5f, 7.4f, 50f, 15.5f, 6.4f)

    private fun both(vararg p: Path) = p.toList() + p.map { it.mirrored() }

    private val shoulder = blob(62.6f, 32.6f, 71f, 31.4f, 76.4f, 38f, 74.4f, 50f, 70.6f, 46f, 65f, 40f)
    private val forearm = blob(71f, 67f, 75f, 63.6f, 79.4f, 67f, 81f, 78f, 81.4f, 88f, 78.2f, 88f, 74f, 78f)

    val front: Map<MuscleGroup, List<Path>> = mapOf(
        TRAPS to both(blob(52.4f, 29f, 55f, 28f, 62f, 32f, 58f, 33.4f, 52.4f, 32.6f)),
        SHOULDERS to both(shoulder),
        CHEST to both(blob(50.8f, 35f, 60f, 33.6f, 66f, 40f, 67.4f, 47f, 61f, 53.4f, 50.8f, 52f)),
        BICEPS to both(blob(69.4f, 47.4f, 73.4f, 50f, 77f, 55f, 76.6f, 62.6f, 72.4f, 63f, 69.6f, 56f)),
        FOREARMS to both(forearm),
        ABS to both(
            blob(50.7f, 55f, 57f, 55f, 57.8f, 61f, 50.7f, 61.4f), blob(50.7f, 62.6f, 57.8f, 62.4f, 57.6f, 69f, 50.7f, 69.4f),
            blob(50.7f, 70.6f, 57.4f, 70.4f, 57f, 78f, 50.7f, 78.6f), blob(50.7f, 80f, 57f, 79.4f, 55.4f, 90f, 50.7f, 97f),
            blob(59.4f, 56.4f, 65.2f, 53.4f, 63f, 64f, 61.6f, 75f, 63.4f, 84f, 59.4f, 80f, 59.2f, 68f),
        ),
        QUADS to both(
            blob(61.4f, 94f, 66.4f, 96f, 67.6f, 108f, 66f, 124f, 63f, 132f, 60.6f, 122f, 59.8f, 106f),
            blob(56.8f, 101f, 59.4f, 110f, 59.8f, 124f, 58.6f, 134f, 54.6f, 130f, 54.4f, 116f),
        ),
        ADDUCTORS to both(blob(51f, 99f, 55f, 100f, 54f, 110f, 53.4f, 120f, 51.6f, 112f)),
        CALVES to both(blob(63.4f, 141f, 67f, 148f, 65.4f, 160f, 62.8f, 168f, 62f, 154f), blob(56.8f, 141f, 58.4f, 152f, 58.4f, 166f, 55.4f, 158f, 54.2f, 148f)),
    )

    val back: Map<MuscleGroup, List<Path>> = mapOf(
        TRAPS to both(blob(50.5f, 24f, 54.6f, 27f, 63f, 32.4f, 57.4f, 40f, 50.5f, 58f)),
        SHOULDERS to both(shoulder),
        BACK to both(blob(56.6f, 44f, 64f, 35.6f, 69.6f, 45f, 66.4f, 60f, 62f, 74f, 50.6f, 78f, 51.4f, 60f), blob(50.8f, 74f, 55f, 75f, 57f, 82f, 54.6f, 89f, 50.8f, 90f)),
        TRICEPS to both(blob(69.4f, 46f, 74f, 48f, 78f, 55f, 77f, 63f, 73f, 63f, 69.6f, 55f)),
        FOREARMS to both(forearm),
        GLUTES to both(blob(50.8f, 90f, 58f, 85.6f, 66.4f, 90f, 67.4f, 101f, 59f, 106.4f, 50.8f, 103f)),
        HAMSTRINGS to both(
            blob(61f, 107.6f, 67f, 105f, 67.2f, 118f, 65f, 132f, 61.8f, 136f, 60.6f, 122f), blob(53f, 107f, 59.6f, 108f, 59.4f, 122f, 58.4f, 135f, 55f, 132f, 53.2f, 120f),
        ),
        ADDUCTORS to both(blob(50.8f, 104f, 52.4f, 106f, 52.6f, 118f, 51.4f, 112f)),
        CALVES to both(blob(61f, 140f, 66f, 140f, 67f, 150f, 64f, 161f, 61f, 158f), blob(54.4f, 140f, 59.6f, 140f, 59.6f, 160f, 56.6f, 163f, 53.4f, 150f)),
    )
}

private fun DrawScope.drawBody(shapes: Map<MuscleGroup, List<Path>>, body: Color, idle: Color, tint: (MuscleGroup) -> Color?) {
    drawPath(BodyShapes.silhouette, body)
    drawPath(BodyShapes.head, body)
    shapes.forEach { (m, paths) -> val c = tint(m) ?: idle; paths.forEach { drawPath(it, c) } }
}

/** Corpo de frente e de costas lado a lado. [tint] dá a cor de cada músculo; sem cor, ele fica neutro. */
@Composable
internal fun BodyMap(modifier: Modifier = Modifier, tint: (MuscleGroup) -> Color?) {
    val body = MaterialTheme.colorScheme.surfaceContainerHighest
    val idle = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    Canvas(modifier) {
        val k = min(size.width / 200f, size.height / 196f)
        val gap = ((size.width - 200f * k) / 3).coerceAtMost(28f * k)
        val left = (size.width - 200f * k - gap) / 2
        for ((i, shapes) in listOf(BodyShapes.front, BodyShapes.back).withIndex()) withTransform({
            translate(left + i * (100f * k + gap), (size.height - 196f * k) / 2)
            scale(k, k, Offset.Zero)
        }) { drawBody(shapes, body, idle, tint) }
    }
}

/** O mesmo desenho em bitmap, para os widgets da tela inicial. */
internal fun bodyMapBitmap(w: Int, h: Int, body: Color, idle: Color, tint: (MuscleGroup) -> Color?): android.graphics.Bitmap {
    val image = androidx.compose.ui.graphics.ImageBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1))
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
        androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
        androidx.compose.ui.graphics.Canvas(image), androidx.compose.ui.geometry.Size(w.toFloat(), h.toFloat()),
    ) {
        val k = min(size.width / 184f, size.height / 196f)
        val gap = ((size.width - 184f * k) / 3).coerceIn(-8f * k, 10f * k)
        val left = (size.width - 200f * k - gap) / 2
        for ((i, shapes) in listOf(BodyShapes.front, BodyShapes.back).withIndex()) withTransform({
            translate(left + i * (100f * k + gap), (size.height - 196f * k) / 2)
            scale(k, k, Offset.Zero)
        }) { drawBody(shapes, body, idle, tint) }
    }
    return image.asAndroidBitmap()
}

/** Parte do corpo que aparece na imagem de cada músculo: de costas ou não, e o recorte. */
private fun focus(m: MuscleGroup): Pair<Boolean, Rect> = when (m) {
    CHEST -> false to Rect(24f, 20f, 76f, 72f)
    SHOULDERS -> false to Rect(20f, 10f, 80f, 70f)
    BICEPS -> false to Rect(52f, 34f, 92f, 74f)
    TRICEPS -> true to Rect(52f, 34f, 92f, 74f)
    FOREARMS -> false to Rect(56f, 56f, 98f, 98f)
    ABS -> false to Rect(26f, 48f, 74f, 96f)
    TRAPS -> true to Rect(22f, 12f, 78f, 68f)
    BACK -> true to Rect(20f, 26f, 80f, 86f)
    GLUTES -> true to Rect(22f, 68f, 78f, 124f)
    HAMSTRINGS -> true to Rect(20f, 90f, 80f, 150f)
    CALVES -> true to Rect(24f, 130f, 76f, 182f)
    QUADS, ADDUCTORS -> false to Rect(20f, 84f, 80f, 144f)
    else -> false to Rect(0f, 0f, 100f, 196f)
}

/** Imagem de um músculo só, de perto, pintado de [color]. */
@Composable
internal fun MuscleImage(muscle: MuscleGroup, color: Color, modifier: Modifier = Modifier) {
    val body = MaterialTheme.colorScheme.surfaceContainerHighest
    val idle = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val (behind, area) = remember(muscle) { focus(muscle) }
    Canvas(modifier.clipToBounds()) {
        val k = min(size.width / area.width, size.height / area.height)
        withTransform({
            translate((size.width - area.width * k) / 2, (size.height - area.height * k) / 2)
            scale(k, k, Offset.Zero)
            translate(-area.left, -area.top)
        }) { drawBody(if (behind) BodyShapes.back else BodyShapes.front, body, idle) { if (it == muscle) color else null } }
    }
}
