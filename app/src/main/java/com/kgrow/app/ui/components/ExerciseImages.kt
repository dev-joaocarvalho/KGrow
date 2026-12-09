package com.kgrow.app.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kgrow.app.data.ExerciseGuide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

val LocalShowExerciseImages = staticCompositionLocalOf { true }

private object AssetImages {
    val cache = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }
}

/** Resultado do carregamento: ainda carregando, imagem pronta ou sem imagem para esse exercício. */
sealed interface AssetImageState {
    data object Loading : AssetImageState
    data object Missing : AssetImageState
    data class Ready(val image: ImageBitmap) : AssetImageState
}

@Composable
fun rememberAssetImageState(path: String, sampleSize: Int = 1): AssetImageState {
    val ctx = LocalContext.current
    val key = "$path@$sampleSize"
    // O estado é recriado a cada caminho: ao trocar de exercício nunca sobra a imagem do anterior
    val state = remember(key) {
        mutableStateOf<AssetImageState>(AssetImages.cache.get(key)?.let { AssetImageState.Ready(it) } ?: AssetImageState.Loading)
    }
    LaunchedEffect(key) {
        if (state.value is AssetImageState.Ready) return@LaunchedEffect
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                ctx.assets.open(path).use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
                }?.asImageBitmap()
            }.getOrNull()
        }
        state.value = if (bmp != null) { AssetImages.cache.put(key, bmp); AssetImageState.Ready(bmp) } else AssetImageState.Missing
    }
    return state.value
}

@Composable
fun rememberAssetImage(path: String, sampleSize: Int = 1): ImageBitmap? =
    (rememberAssetImageState(path, sampleSize) as? AssetImageState.Ready)?.image

/** Miniatura do exercício (primeiro quadro), usada nas listas. */
@Composable
fun ExerciseThumb(id: String, size: Dp, modifier: Modifier = Modifier) {
    val state = rememberAssetImageState(ExerciseGuide.imagePath(id, 0), sampleSize = if (size < 72.dp) 2 else 1)
    val shape = RoundedCornerShape(size / 3)
    Box(modifier.size(size).clip(shape), contentAlignment = Alignment.Center) {
        Crossfade(state, animationSpec = tween(260), label = "thumb") { s ->
            when (s) {
                is AssetImageState.Ready -> Box(Modifier.fillMaxSize().background(Color.White)) {
                    Image(s.image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                AssetImageState.Loading -> Box(Modifier.fillMaxSize().shimmer())
                AssetImageState.Missing -> ThumbPlaceholder(id, size)
            }
        }
    }
}

/** Exercício sem foto (ex.: criado pela pessoa): ícone sobre a cor do músculo. */
@Composable
private fun ThumbPlaceholder(id: String, size: Dp) {
    val muscle = com.kgrow.app.data.ExerciseLibrary.get(id)?.muscle
    val c = muscle?.let { muscleColor(it) } ?: MaterialTheme.colorScheme.primary
    Box(
        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(c.copy(alpha = 0.35f), c.copy(alpha = 0.12f)))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.FitnessCenter, null, Modifier.size(size * 0.45f), tint = c)
    }
}

/** Brilho que percorre o elemento enquanto ele carrega. */
@Composable
fun Modifier.shimmer(): Modifier {
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "x")
    return drawBehind {
        drawRect(base)
        val w = size.width
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent),
                start = androidx.compose.ui.geometry.Offset(w * x - w * 0.5f, 0f),
                end = androidx.compose.ui.geometry.Offset(w * x + w * 0.5f, size.height),
            ),
        )
    }
}

/** Alterna entre a posicao inicial e final para mostrar o movimento. */
@Composable
fun ExerciseAnimation(id: String, modifier: Modifier = Modifier) {
    val first = rememberAssetImage(ExerciseGuide.imagePath(id, 0))
    val second = rememberAssetImage(ExerciseGuide.imagePath(id, 1))
    var frame by remember(id) { mutableIntStateOf(0) }
    var playing by remember(id) { mutableStateOf(true) }
    val hold = 1300
    val progress = remember { Animatable(0f) }
    LaunchedEffect(playing, frame) {
        if (!playing) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(hold, easing = LinearEasing))
        frame = 1 - frame
    }
    val zoom by animateFloatAsState(if (frame == 0) 1f else 1.035f, tween(hold, easing = FastOutSlowInEasing), label = "zoom")
    val ratio = first?.let { it.width.toFloat() / it.height } ?: 1.4f
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(MaterialTheme.shapes.large)
            .background(Color.White)
            .clickable { playing = !playing },
    ) {
        Crossfade(frame, animationSpec = tween(420), label = "frame") { f ->
            val img = if (f == 0) first else second
            if (img != null) Image(
                img, "Execução do exercício",
                Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom },
                contentScale = ContentScale.Fit,
            )
        }
        // Indicador dos dois quadros, no estilo stories
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(2) { i ->
                Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.15f))) {
                    val fill = when { i < frame -> 1f; i == frame -> if (playing) progress.value else 1f; else -> 0f }
                    Box(Modifier.fillMaxWidth(fill).fillMaxHeight().clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomStart).padding(10.dp)
                .clip(CircleShape).background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, Modifier.size(14.dp), tint = Color.White)
            Spacer(Modifier.width(6.dp))
            Text(
                if (frame == 0) "Posição inicial" else "Posição final",
                color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
