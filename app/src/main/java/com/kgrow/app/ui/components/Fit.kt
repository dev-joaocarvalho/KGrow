package com.kgrow.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kgrow.app.ui.theme.readableOn

/** Texto de uma linha que diminui a letra para caber inteiro, em vez de ser cortado ou quebrar no meio da palavra. */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
) {
    val c = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    var merged = style.copy(color = c)
    if (fontWeight != null) merged = merged.copy(fontWeight = fontWeight)
    if (textAlign != null) merged = merged.copy(textAlign = textAlign)
    BasicText(
        text, modifier, style = merged, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
    )
}

/** Filtro em cápsula: o escolhido fica cheio na cor de destaque, para dar para ver de longe. */
@Composable
fun AppChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected, onClick, label, modifier, leadingIcon = leadingIcon,
        shape = androidx.compose.foundation.shape.CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            selectedContainerColor = colors.primary, selectedLabelColor = colors.onPrimary, selectedLeadingIconColor = colors.onPrimary,
        ),
        border = if (selected) null else BorderStroke(1.dp, colors.outline),
    )
}

/** "1 treino", "3 treinos". */
fun plural(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"

/** A mesma cor, escurecida só no tema claro até dar para ler como texto. */
@Composable
fun Color.legible(): Color {
    val paper = MaterialTheme.colorScheme.background
    return remember(this, paper) { readableOn(this, paper) }
}
