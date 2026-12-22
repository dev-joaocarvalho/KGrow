package com.kgrow.app.ui.screens

import com.kgrow.app.ui.back
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing

/** Equipamentos e aparelhos da academia da pessoa: o coach só monta treinos com o que existe. */
@Composable
fun GymScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    var query by remember { mutableStateOf("") }
    val all = remember(data.customExercises) { vm.allExercises(data) }
    val machineTypes = setOf(Equipment.MACHINE, Equipment.CABLE, Equipment.SMITH)
    val machines = remember(all, query) {
        all.filter { it.equipment in machineTypes && Hypertrophy.prescription(it) != null }
            .filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
            .sortedWith(compareBy<Exercise> { it.muscle.ordinal }.thenBy { it.name })
    }
    val choosable = Equipment.entries.filter { it != Equipment.BODYWEIGHT && it != Equipment.OTHER }

    LaunchedEffect(Unit) { if (!s.gymConfigured) vm.updateSettings { it.copy(gymConfigured = true) } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Minha academia", onBack = { nav.back() }) },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            item {
                Text(
                    "O coach só monta treinos com o que sua academia tem. Quando falta algo, ele troca pelo melhor exercício do mesmo músculo e movimento.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { SectionTitle("Equipamentos") }
            item {
                AppCard(padding = 0.dp) {
                    choosable.forEach { eq ->
                        val on = eq in s.gymEquipment
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.setEquipment(eq, !on) }.padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(eq.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Switch(on, { vm.setEquipment(eq, it) })
                        }
                    }
                }
            }
            item {
                SectionTitle("Aparelhos")
                Text(
                    "Desmarque as máquinas que sua academia não tem. Também dá para marcar na hora do treino, em Trocar › Não tenho.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth(),
                    placeholder = { Text("Buscar aparelho") }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, singleLine = true,
                )
            }
            items(machines, key = { it.id }) { e ->
                val typeOn = e.equipment in s.gymEquipment
                val has = typeOn && e.id !in s.unavailableExercises
                val alpha by androidx.compose.animation.core.animateFloatAsState(if (typeOn) 1f else 0.45f, label = "a")
                Row(
                    Modifier.animateItem().graphicsLayer { this.alpha = alpha }.fillMaxWidth().clickable(enabled = typeOn) { vm.setExerciseAvailable(e.id, !has) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExerciseThumb(e, 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${e.muscle.label} · ${e.equipment.label}" + if (!typeOn) " · sem ${e.equipment.label.lowercase()}" else "",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Checkbox(has, { vm.setExerciseAvailable(e.id, it) }, enabled = typeOn)
                }
            }
        }
    }
}
