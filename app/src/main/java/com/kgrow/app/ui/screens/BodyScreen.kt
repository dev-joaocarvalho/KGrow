package com.kgrow.app.ui.screens

import com.kgrow.app.ui.back
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing

@Composable
fun BodyScreen(vm: AppViewModel, nav: NavHostController) {
    val data by vm.data.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    var editing by remember { mutableStateOf<BodyEntry?>(null) }
    var metric by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Corpo e medidas", onBack = { nav.back() }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = BodyEntry(weightKg = data.body.lastOrNull()?.weightKg) },
                icon = { Icon(Icons.Default.Add, null) }, text = { Text("Registrar") },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = 8.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            if (data.body.isEmpty()) {
                item { EmptyState(Icons.Outlined.MonitorWeight, "Sem registros", "Acompanhe peso, % de gordura e cintura ao longo do tempo.") }
                return@FadingList
            }
            item {
                val metrics = listOf("Peso", "% gordura", "Cintura")
                val pts = data.body.mapNotNull { e ->
                    val v = when (metric) { 0 -> e.weightKg?.let(settings::toDisplay); 1 -> e.bodyFat; else -> e.waistCm }
                    v?.let { ChartPoint(e.date, it, fmtShort(e.date)) }
                }
                AppCard {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        metrics.forEachIndexed { i, m -> AppChip(metric == i, { metric = i }, label = { Text(m) }) }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (pts.isEmpty()) Text("Sem dados para esta medida.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else LineChart(pts, valueFormatter = { v ->
                        when (metric) { 0 -> "${fmtNum(v, 1)} ${settings.unit.label}"; 1 -> "${fmtNum(v, 1)}%"; else -> "${fmtNum(v, 1)} cm" }
                    })
                }
            }
            item {
                val w = data.body.mapNotNull { it.weightKg }
                if (w.size >= 2) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Atual", settings.fmtWeight(w.last()), Modifier.weight(1f))
                    val diff = w.last() - w.first()
                    StatTile("Variação", (if (diff >= 0) "+" else "") + settings.fmtWeight(diff), Modifier.weight(1f), accent = true)
                }
            }
            items(data.body.reversed(), key = { it.id }) { e ->
                AppCard(onClick = { editing = e }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(fmtDay(e.date), style = MaterialTheme.typography.titleSmall)
                            Text(
                                listOfNotNull(
                                    e.bodyFat?.let { "${fmtNum(it, 1)}% gordura" },
                                    e.waistCm?.let { "cintura ${fmtNum(it, 1)} cm" },
                                    e.note.takeIf { it.isNotBlank() },
                                ).joinToString(" · ").ifBlank { " " },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        e.weightKg?.let { Text(settings.fmtWeight(it), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
                    }
                }
            }
        }
    }

    editing?.let { e ->
        var weight by remember(e.id) { mutableStateOf(e.weightKg?.let { fmtNum(settings.toDisplay(it)) } ?: "") }
        var fat by remember(e.id) { mutableStateOf(e.bodyFat?.let { fmtNum(it) } ?: "") }
        var waist by remember(e.id) { mutableStateOf(e.waistCm?.let { fmtNum(it) } ?: "") }
        var note by remember(e.id) { mutableStateOf(e.note) }
        val exists = data.body.any { it.id == e.id }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (exists) "Editar registro" else "Novo registro") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val kb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    OutlinedTextField(weight, { weight = it }, label = { Text("Peso (${settings.unit.label})") }, singleLine = true, keyboardOptions = kb)
                    OutlinedTextField(fat, { fat = it }, label = { Text("% de gordura") }, singleLine = true, keyboardOptions = kb)
                    OutlinedTextField(waist, { waist = it }, label = { Text("Cintura (cm)") }, singleLine = true, keyboardOptions = kb)
                    OutlinedTextField(note, { note = it }, label = { Text("Nota") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveBody(e.copy(weightKg = parseNum(weight)?.let(settings::fromDisplay), bodyFat = parseNum(fat), waistCm = parseNum(waist), note = note))
                    editing = null
                }) { Text("Salvar") }
            },
            dismissButton = {
                Row {
                    if (exists) TextButton(onClick = { vm.deleteBody(e.id); editing = null }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { editing = null }) { Text("Cancelar") }
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}
