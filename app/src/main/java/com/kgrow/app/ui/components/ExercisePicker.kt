package com.kgrow.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kgrow.app.data.Equipment
import com.kgrow.app.data.Exercise
import com.kgrow.app.data.MuscleGroup
import com.kgrow.app.data.ptBR
import java.text.Normalizer

fun String.normalized(): String =
    Normalizer.normalize(lowercase(ptBR), Normalizer.Form.NFD).replace("\\p{Mn}+".toRegex(), "")

fun muscleColor(m: MuscleGroup): Color = when (m) {
    MuscleGroup.CHEST -> Color(0xFFFF6B6B)
    MuscleGroup.BACK -> Color(0xFF38BDF8)
    MuscleGroup.SHOULDERS -> Color(0xFFFFB347)
    MuscleGroup.BICEPS -> Color(0xFFC084FC)
    MuscleGroup.TRICEPS -> Color(0xFFF472B6)
    MuscleGroup.FOREARMS -> Color(0xFFA78BFA)
    MuscleGroup.TRAPS -> Color(0xFF60A5FA)
    MuscleGroup.ABS -> Color(0xFFFFD43B)
    MuscleGroup.QUADS -> Color(0xFFB6FF3B)
    MuscleGroup.HAMSTRINGS -> Color(0xFF3BFFB0)
    MuscleGroup.GLUTES -> Color(0xFF2DD4BF)
    MuscleGroup.CALVES -> Color(0xFF4ADE80)
    MuscleGroup.ADDUCTORS -> Color(0xFF86EFAC)
    MuscleGroup.FULL_BODY -> Color(0xFFE5E5E5)
    MuscleGroup.MOBILITY -> Color(0xFF7DD3FC)
    MuscleGroup.CARDIO -> Color(0xFFFF5C5C)
    MuscleGroup.OTHER -> Color(0xFF9CA3AF)
}

@Composable
fun ExerciseAvatar(ex: Exercise?, size: androidx.compose.ui.unit.Dp = 42.dp) {
    val m = ex?.muscle ?: MuscleGroup.OTHER
    val initials = ex?.name?.split(" ")?.filter { it.length > 2 || it.firstOrNull()?.isUpperCase() == true }
        ?.take(2)?.joinToString("") { it.first().uppercase() }?.ifEmpty { ex.name.take(1).uppercase() } ?: "?"
    if (ex != null && LocalShowExerciseImages.current && com.kgrow.app.data.ExerciseGuide.hasImages(ex.id)) ExerciseThumb(ex.id, size)
    else LetterBadge(initials, muscleColor(m), size)
}

@Composable
fun ExerciseRow(
    ex: Exercise,
    subtitle: String = "${ex.muscle.label} · ${ex.equipment.label}",
    selected: Boolean = false,
    favorite: Boolean = false,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .pressScale(0.98f)
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onPrimary)
            }
        } else ExerciseAvatar(ex)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ex.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                if (favorite) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.Star, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                }
                if (ex.custom) {
                    Spacer(Modifier.width(6.dp))
                    Pill("Personalizado", textColor = MaterialTheme.colorScheme.primary, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                }
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        trailing?.invoke()
    }
}

/** Filtros de busca compartilhados entre a biblioteca e o seletor. */
@Composable
fun ExerciseFilters(
    query: String,
    onQuery: (String) -> Unit,
    muscle: MuscleGroup?,
    onMuscle: (MuscleGroup?) -> Unit,
    equipment: Equipment?,
    onEquipment: (Equipment?) -> Unit,
    onlyFavorites: Boolean,
    onFavorites: (Boolean) -> Unit,
) {
    Column {
        OutlinedTextField(
            value = query, onValueChange = onQuery,
            placeholder = { Text("Buscar exercício") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) { Icon(Icons.Default.Close, "Limpar") } },
            singleLine = true,
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = onlyFavorites, onClick = { onFavorites(!onlyFavorites) },
                    label = { Text("Favoritos") },
                    leadingIcon = { Icon(if (onlyFavorites) Icons.Default.Star else Icons.Outlined.StarOutline, null, Modifier.size(16.dp)) },
                )
            }
            items(MuscleGroup.entries.toList()) { m ->
                FilterChip(selected = muscle == m, onClick = { onMuscle(if (muscle == m) null else m) }, label = { Text(m.label) })
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Equipment.entries.toList()) { e ->
                FilterChip(selected = equipment == e, onClick = { onEquipment(if (equipment == e) null else e) }, label = { Text(e.label) })
            }
        }
    }
}

fun filterExercises(
    list: List<Exercise>, query: String, muscle: MuscleGroup?, equipment: Equipment?,
    onlyFav: Boolean, favorites: Set<String>,
): List<Exercise> {
    val q = query.normalized().trim()
    return list.filter { ex ->
        (q.isEmpty() || q.split(" ").all { ex.name.normalized().contains(it) || ex.muscle.label.normalized().contains(it) }) &&
            (muscle == null || ex.muscle == muscle || muscle in ex.secondary) &&
            (equipment == null || ex.equipment == equipment) &&
            (!onlyFav || ex.id in favorites)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerDialog(
    exercises: List<Exercise>,
    favorites: Set<String>,
    recentIds: List<String>,
    multiSelect: Boolean = true,
    title: String = "Adicionar exercícios",
    onDismiss: () -> Unit,
    onCreateCustom: (() -> Unit)? = null,
    onPicked: (List<String>) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf<MuscleGroup?>(null) }
    var equipment by remember { mutableStateOf<Equipment?>(null) }
    var onlyFav by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }

    val filtered = remember(query, muscle, equipment, onlyFav, exercises) {
        filterExercises(exercises, query, muscle, equipment, onlyFav, favorites)
    }
    val recent = remember(recentIds, exercises) { recentIds.mapNotNull { id -> exercises.firstOrNull { it.id == id } }.take(6) }
    val showRecent = query.isEmpty() && muscle == null && equipment == null && !onlyFav && recent.isNotEmpty()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        TransparentDialogBars()
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = { Text(title, fontWeight = FontWeight.ExtraBold) },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Fechar") } },
                    actions = {
                        if (onCreateCustom != null) TextButton(onClick = onCreateCustom) { Text("Criar") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            },
            floatingActionButton = {
                if (multiSelect && selected.isNotEmpty()) {
                    ExtendedFloatingActionButton(
                        onClick = { onPicked(selected.toList()) },
                        icon = { Icon(Icons.Default.Add, null) },
                        text = { Text("Adicionar ${selected.size}") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            },
        ) { pad ->
            Column(Modifier.padding(pad).fillMaxSize()) {
                ExerciseFilters(query, { query = it }, muscle, { muscle = it }, equipment, { equipment = it }, onlyFav, { onlyFav = it })
                LazyColumn(contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 96.dp)) {
                    if (showRecent) {
                        item { SectionTitle("Recentes", Modifier.padding(horizontal = 12.dp)) }
                        items(recent, key = { "r_" + it.id }) { ex ->
                            ExerciseRow(ex, selected = ex.id in selected, favorite = ex.id in favorites, onClick = {
                                if (multiSelect) { if (ex.id in selected) selected.remove(ex.id) else selected.add(ex.id) } else onPicked(listOf(ex.id))
                            })
                        }
                        item { SectionTitle("Todos", Modifier.padding(horizontal = 12.dp)) }
                    }
                    items(filtered, key = { it.id }) { ex ->
                        ExerciseRow(ex, selected = ex.id in selected, favorite = ex.id in favorites, onClick = {
                            if (multiSelect) { if (ex.id in selected) selected.remove(ex.id) else selected.add(ex.id) } else onPicked(listOf(ex.id))
                        })
                    }
                    if (filtered.isEmpty()) item {
                        EmptyState(Icons.Default.SearchOff, "Nada encontrado", "Tente outro termo ou crie um exercício personalizado.")
                    }
                }
            }
        }
    }
}
