package com.kgrow.app.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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

@Composable
fun rememberAssetImage(path: String, sampleSize: Int = 1): ImageBitmap? {
    val ctx = LocalContext.current
    val key = "$path@$sampleSize"
    val state = produceState(AssetImages.cache.get(key), key) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                ctx.assets.open(path).use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
                }?.asImageBitmap()?.also { bmp -> AssetImages.cache.put(key, bmp) }
            }.getOrNull()
        }
    }
    return state.value
}

/** Miniatura do exercicio (primeiro quadro), usada nas listas. */
@Composable
fun ExerciseThumb(id: String, size: Dp, modifier: Modifier = Modifier) {
    val img = rememberAssetImage(ExerciseGuide.imagePath(id, 0), sampleSize = if (size < 64.dp) 4 else 2)
    Box(
        modifier.size(size).clip(RoundedCornerShape(size / 3)).background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** Alterna entre a posicao inicial e final para mostrar o movimento. */
@Composable
fun ExerciseAnimation(id: String, modifier: Modifier = Modifier) {
    val first = rememberAssetImage(ExerciseGuide.imagePath(id, 0))
    val second = rememberAssetImage(ExerciseGuide.imagePath(id, 1))
    var frame by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    LaunchedEffect(playing) {
        while (playing) {
            delay(1100)
            frame = 1 - frame
        }
    }
    val ratio = first?.let { it.width.toFloat() / it.height } ?: 1.4f
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(MaterialTheme.shapes.large)
            .background(Color.White)
            .clickable { playing = !playing },
    ) {
        Crossfade(frame, animationSpec = tween(350), label = "frame") { f ->
            val img = if (f == 0) first else second
            if (img != null) Image(img, "Execução do exercício", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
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
