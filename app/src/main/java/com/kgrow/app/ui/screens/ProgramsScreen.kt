package com.kgrow.app.ui.screens

import com.kgrow.app.ui.back
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.Routes
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.navigateTab
import com.kgrow.app.ui.theme.LocalSpacing

@Composable
fun ProgramsScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    val filters = listOf("Todos", "3 dias", "4 dias", "5 dias", "Shape em V")
    var filter by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<Program?>(null) }
    val list = Programs.all.filter { filter == 0 || filters[filter] in it.tags }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Programas prontos", onBack = { nav.back() }) },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(horizontal = sp.screen, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            item {
                Text(
                    "Escolha conforme os dias que você tem livres. As rotinas entram numa pasta nova em Treinos e podem ser editadas à vontade.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                val chips = rememberLazyListState()
                LazyRow(Modifier.fadingSides(chips), chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filters.size) { i -> AppChip(filter == i, { filter = i }, label = { Text(filters[i]) }) }
                }
            }
            items(list, key = { it.id }) { p ->
                val open = expanded == p.id
                val isV = "Shape em V" in p.tags
                AppCard(
                    onClick = { expanded = if (open) null else p.id },
                    modifier = Modifier.animateContentSize(),
                    color = if (isV) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(if (isV) Icons.Outlined.AutoAwesome else Icons.Outlined.FitnessCenter)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium)
                            Text(p.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill("${p.daysPerWeek}x por semana", color = MaterialTheme.colorScheme.primary, textColor = MaterialTheme.colorScheme.onPrimary)
                        Pill(p.level)
                    }
                    AnimatedVisibility(open) {
                        Column {
                            Spacer(Modifier.height(12.dp))
                            Text(p.description, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(p.schedule, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            p.days.forEach { day ->
                                Spacer(Modifier.height(14.dp))
                                Text(day.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(day.focus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                day.exercises.forEach { re ->
                                    val ex = vm.exercise(re.exerciseId, data)
                                    val work = re.sets.count { it.type != SetType.WARMUP }
                                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        ExerciseAvatar(ex, 30.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(ex?.name ?: re.exerciseId, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                                        Text("$work × ${re.repRange}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text("Como progredir", style = MaterialTheme.typography.titleSmall)
                            p.tips.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { confirm = p }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                                Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Adicionar aos meus treinos")
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "Os programas seguem recomendações gerais de treino para hipertrofia. Ajuste cargas e exercícios ao seu nível e, se tiver lesões ou dores, procure um profissional.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        }
    }

    confirm?.let { p ->
        ConfirmDialog(
            "Adicionar ${p.name}?",
            "Serão criadas ${p.days.size} rotinas na pasta \"${p.name}\".",
            "Adicionar",
            onConfirm = { vm.importProgram(p); nav.navigateTab(Routes.ROUTINES) },
            onDismiss = { confirm = null },
        )
    }
}
