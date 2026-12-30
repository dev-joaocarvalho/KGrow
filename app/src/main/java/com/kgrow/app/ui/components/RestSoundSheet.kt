package com.kgrow.app.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kgrow.app.data.RestSound
import com.kgrow.app.data.Settings
import com.kgrow.app.rest.RestSounds

/** Escolha do som do fim do descanso: tocar num som já o escolhe e toca a amostra. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestSoundSheet(s: Settings, onChange: ((Settings) -> Settings) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) { RestSoundContent(s, onChange) }
}

@Composable
fun RestSoundContent(s: Settings, onChange: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current.applicationContext
    DisposableEffect(Unit) { onDispose { RestSounds.stop() } }
    Column(Modifier.fillMaxWidth().fadingScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 28.dp)) {
        Text("Som do descanso", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 12.dp))
        Text(
            "Toque para ouvir. Com fone, sai junto da sua música.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 10.dp),
        )
        RestSound.entries.forEach { sound ->
            SoundRow(sound, sound == s.restSound) {
                onChange { it.copy(restSound = sound) }
                RestSounds.preview(context, sound)
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Toggle("Contagem nos 3 segundos finais", s.restCountdown && s.restSound != RestSound.NONE, s.restSound != RestSound.NONE) { v ->
            onChange { it.copy(restCountdown = v) }
            if (v) RestSounds.playCountdown(context) else RestSounds.stop()
        }
        Toggle("Vibrar", s.vibrate) { v -> onChange { it.copy(vibrate = v) } }
    }
}

@Composable
private fun SoundRow(sound: RestSound, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
            .background(if (selected) scheme.surfaceContainerHighest else androidx.compose.ui.graphics.Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(if (selected) scheme.primary else scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(selected, label = "som") { on ->
                Icon(
                    when { on -> Icons.Outlined.Check; sound == RestSound.NONE -> Icons.AutoMirrored.Outlined.VolumeOff; else -> Icons.Outlined.PlayArrow },
                    null, Modifier.size(18.dp), tint = if (on) scheme.onPrimary else scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(sound.label, style = MaterialTheme.typography.titleSmall)
            Text(sound.detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Toggle(title: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f))
        Switch(checked, null, enabled = enabled)
    }
}
