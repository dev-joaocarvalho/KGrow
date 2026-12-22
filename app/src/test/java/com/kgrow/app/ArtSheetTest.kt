package com.kgrow.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import com.kgrow.app.data.Settings
import com.kgrow.app.data.ExerciseLibrary
import com.kgrow.app.ui.art.ExerciseArts
import com.kgrow.app.ui.art.ExerciseFigure
import com.kgrow.app.ui.components.muscleColor
import com.kgrow.app.ui.theme.KGrowTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Folhas com todos os desenhos de exercício, para conferir um por um. Saem em app/build/art. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1000dp-h1130dp-mdpi")
class ArtSheetTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun sheets() {
        val out = File(System.getProperty("user.dir"), "build/art").apply { deleteRecursively(); mkdirs() }
        val all = ExerciseLibrary.all
        val missing = all.filter { !ExerciseArts.has(it.id) }.map { it.id }
        assert(missing.isEmpty()) { "Sem desenho: $missing" }
        var page by mutableIntStateOf(0)
        val pages = all.chunked(16)
        rule.setContent {
            KGrowTheme(Settings()) {
                Column(Modifier.fillMaxSize().background(Color(0xFF0B0B0B)).padding(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pages[page].chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { ex ->
                                val art = ExerciseArts.of(ex)
                                Column(Modifier.width(242.dp).background(Color(0xFF161616)).padding(4.dp)) {
                                    Text("${ex.id}", fontSize = 13.sp, color = Color.White, maxLines = 1)
                                    Row {
                                        for (t in listOf(0f, 1f).let { if (art.cycle) listOf(0f, 0.3f) else if (art.poses.size > 2) listOf(0.5f, 1f) else it })
                                            ExerciseFigure(ex, Color(0xFF161616), muscleColor(ex.muscle), Modifier.size(117.dp), t = { t })
                                    }
                                    ExerciseFigure(ex, Color(0xFF161616), muscleColor(ex.muscle), Modifier.size(117.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        pages.indices.forEach { i ->
            page = i
            rule.waitForIdle()
            rule.onRoot().captureRoboImage(File(out, "sheet-%02d.png".format(i)).path)
        }
    }
}
