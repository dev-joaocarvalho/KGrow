package com.kgrow.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.kgrow.app.data.Effort

/**
 * No fim da série, quantas repetições ainda dava. Depois da resposta vira uma linha só, com o que
 * mudou para a próxima; um toque nela reabre a pergunta.
 */
@Composable
fun EffortBar(selected: Effort?, result: String?, onPick: (Effort) -> Unit, modifier: Modifier = Modifier) {
    var reopened by remember { mutableStateOf(false) }
    val asking = selected == null || reopened
    val scheme = MaterialTheme.colorScheme
    AnimatedContent(
        asking, modifier, label = "esforço",
        transitionSpec = { (fadeIn(tween(200, 60)) togetherWith fadeOut(tween(120))) using SizeTransform(clip = false) },
    ) { ask ->
        if (ask) Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp)) {
            Text("Quantas repetições ainda dava?", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Effort.entries.forEach { e ->
                    val on = e == selected
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                            .background(if (on) scheme.primary else scheme.surfaceContainerHighest)
                            .clickable(role = Role.Button) { reopened = false; onPick(e) }
                            .semantics(mergeDescendants = true) { contentDescription = e.label }
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        FitText(
                            e.big, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (on) scheme.onPrimary else scheme.onSurface, textAlign = TextAlign.Center,
                        )
                        FitText(
                            e.small, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
                            color = if (on) scheme.onPrimary.copy(alpha = 0.75f) else scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else Text(
            buildAnnotatedString {
                append((selected ?: Effort.UNKNOWN).label)
                if (result != null) {
                    append(" · ")
                    withStyle(SpanStyle(color = scheme.primary, fontWeight = FontWeight.SemiBold)) { append(result) }
                }
            },
            style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Mudar a resposta") { reopened = true }.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}
