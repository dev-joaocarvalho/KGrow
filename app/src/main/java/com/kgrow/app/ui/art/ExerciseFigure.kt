package com.kgrow.app.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.kgrow.app.data.Exercise

/** Cores do desenho sobre [paper], no tema atual. */
@Composable
internal fun artColors(paper: Color, muscle: Color): ArtColors {
    val ink = MaterialTheme.colorScheme.onSurface
    return remember(paper, ink, muscle) {
        val dark = paper.luminance() < 0.5f
        fun tone(k: Float) = lerp(paper, ink, k)
        ArtColors(
            paper = paper,
            body = tone(if (dark) 0.84f else 0.30f),
            far = tone(if (dark) 0.46f else 0.17f),
            gear = tone(if (dark) 0.34f else 0.46f),
            soft = tone(if (dark) 0.15f else 0.12f),
            weight = tone(if (dark) 0.60f else 0.78f),
            muscle = muscle,
            helper = lerp(tone(if (dark) 0.84f else 0.30f), muscle, 0.42f),
        )
    }
}

/** Desenho do exercício no momento [t] do movimento; sem [t], mostra a posição que melhor o identifica. */
@Composable
internal fun ExerciseFigure(ex: Exercise, paper: Color, muscle: Color, modifier: Modifier = Modifier, t: (() -> Float)? = null, fit: Boolean = t == null) {
    val art = remember(ex.id, ex.muscle, ex.equipment) { ExerciseArts.of(ex) }
    val painted = remember(ex) { ExerciseArts.muscles(ex, art) }
    val colors = artColors(paper, muscle)
    Canvas(modifier.clipToBounds()) { drawExercise(art, t?.invoke() ?: art.still, painted.first, painted.second, colors, fit) }
}
