package com.kgrow.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kgrow.app.data.Exercise
import com.kgrow.app.data.ExerciseGuide
import com.kgrow.app.ui.art.ExerciseArts
import com.kgrow.app.ui.art.ExerciseFigure
import kotlinx.coroutines.delay

/** A pessoa prefere fotos reais no lugar dos desenhos. */
val LocalExercisePhotos = staticCompositionLocalOf { false }

/** Cor do desenho: a do músculo pintado, mesmo em exercícios de corpo inteiro. */
private fun artTint(ex: Exercise): Color = muscleColor(ExerciseArts.muscles(ex, ExerciseArts.of(ex)).first.firstOrNull() ?: ex.muscle)

/** Miniatura do exercício nas listas: o desenho do movimento ou, se a pessoa preferir, a foto. */
@Composable
fun ExerciseThumb(ex: Exercise, size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size / 3.4f)
    if (LocalExercisePhotos.current && ExerciseGuide.hasImages(ex.id)) {
        PhotoThumb(ex.id, size, modifier.size(size).clip(shape))
        return
    }
    val paper = MaterialTheme.colorScheme.surfaceContainerHighest
    ExerciseFigure(
        ex, paper, artTint(ex),
        modifier.size(size).clip(shape).background(paper),
    )
}

/** Execução do exercício: desenho em movimento, com a foto real a um toque. */
@Composable
fun ExerciseAnimation(ex: Exercise, modifier: Modifier = Modifier) {
    val hasPhoto = ExerciseGuide.hasImages(ex.id)
    val prefersPhoto = LocalExercisePhotos.current
    var photo by remember(ex.id, prefersPhoto) { mutableStateOf(prefersPhoto && hasPhoto) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Crossfade(photo, animationSpec = tween(320), label = "media") { p -> if (p) PhotoAnimation(ex.id) else FigureAnimation(ex) }
        if (hasPhoto) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainer).padding(3.dp)) {
                MediaOption("Desenho", !photo) { photo = false }
                MediaOption("Foto", photo) { photo = true }
            }
        }
    }
}

@Composable
private fun MediaOption(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent, label = "opção")
    Text(
        text, style = MaterialTheme.typography.labelLarge,
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clip(CircleShape).background(bg).selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
    )
}

/** O desenho repetindo o movimento, com uma pausa em cada ponta. Um toque pausa. */
@Composable
private fun FigureAnimation(ex: Exercise) {
    val art = remember(ex.id) { ExerciseArts.of(ex) }
    var playing by remember(ex.id) { mutableStateOf(true) }
    val t = remember(ex.id) { Animatable(0f) }
    LaunchedEffect(ex.id, playing) {
        if (!playing || !art.moves) return@LaunchedEffect
        val steps = art.poses.size - 1
        while (art.cycle) {
            t.animateTo(1f, tween((1500 * (1f - t.value)).toInt().coerceAtLeast(1), easing = LinearEasing))
            t.snapTo(0f)
            // Com as animações do sistema desligadas a volta termina na hora; a pausa evita girar sem parar
            delay(1)
        }
        while (true) {
            for (i in 1..steps) if (t.value < i / steps.toFloat()) t.animateTo(i / steps.toFloat(), tween(1000, easing = FastOutSlowInEasing))
            delay(550)
            for (i in steps - 1 downTo 0) t.animateTo(i / steps.toFloat(), tween(1200, easing = FastOutSlowInEasing))
            delay(550)
        }
    }
    val paper = MaterialTheme.colorScheme.surfaceContainer
    val toggle = if (art.moves) Modifier.clickable(onClickLabel = if (playing) "Pausar" else "Continuar") { playing = !playing } else Modifier
    Box(
        Modifier.fillMaxWidth().aspectRatio(1.28f).clip(MaterialTheme.shapes.large).background(paper).then(toggle)
            .semantics { contentDescription = "Desenho da execução: ${ex.name}" },
    ) {
        ExerciseFigure(ex, paper, artTint(ex), Modifier.fillMaxSize().padding(vertical = 14.dp), t = { t.value })
        AnimatedVisibility(!playing, Modifier.align(Alignment.TopEnd).padding(14.dp), enter = fadeIn(), exit = fadeOut()) {
            Icon(Icons.Default.PlayArrow, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
