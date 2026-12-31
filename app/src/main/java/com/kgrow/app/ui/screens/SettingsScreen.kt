package com.kgrow.app.ui.screens

import com.kgrow.app.ui.open
import com.kgrow.app.ui.openTab
import com.kgrow.app.ui.back
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.ui.Routes
import com.kgrow.app.data.*
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.AccentPresets
import com.kgrow.app.ui.theme.LocalSpacing
import java.time.LocalDate
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel, nav: NavHostController) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    var dialog by remember { mutableStateOf<String?>(null) }
    var customColor by remember { mutableStateOf(false) }
    var restSound by remember { mutableStateOf(false) }
    var keyDialog by remember { mutableStateOf(false) }
    val visionKey by vm.visionKey.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }
    var showPlates by remember { mutableStateOf(false) }
    fun set(block: (Settings) -> Settings) = vm.updateSettings(block)
    val scope = rememberCoroutineScope()

    val healthLauncher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        if (granted.containsAll(HealthSync.permissions)) {
            set { it.copy(healthConnectSync = true) }
            vm.toast("Health Connect conectado")
        } else vm.toast("Permissão do Health Connect negada")
    }
    fun toggleHealth(on: Boolean) {
        if (!on) { set { it.copy(healthConnectSync = false) }; return }
        when (HealthSync.status(ctx)) {
            HealthSync.Status.AVAILABLE -> scope.launch {
                if (HealthSync.hasPermissions(ctx)) set { it.copy(healthConnectSync = true) }
                else runCatching { healthLauncher.launch(HealthSync.permissions) }
                    .onFailure { vm.toast("Não foi possível abrir o Health Connect") }
            }
            HealthSync.Status.NEEDS_INSTALL -> {
                vm.toast("Instale ou atualize o Health Connect e tente de novo")
                runCatching { ctx.startActivity(HealthSync.installIntent()) }
            }
            HealthSync.Status.UNAVAILABLE -> vm.toast("Health Connect não está disponível neste aparelho")
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(vm.exportJson().toByteArray()) }
            vm.toast("Backup exportado")
        }.onFailure { vm.toast("Falha ao exportar") }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() }.getOrNull()
            vm.toast(if (text != null && vm.importJson(text)) "Backup restaurado" else "Arquivo inválido")
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Configurações", onBack = { nav.back() }) },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(horizontal = sp.screen, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            item { SectionTitle("Perfil") }
            item {
                AppCard(padding = 0.dp) {
                    SettingRow(Icons.Outlined.Person, "Seu nome", s.userName.ifBlank { "Toque para definir" }) { dialog = "name" }
                    SettingRow(Icons.Outlined.Flag, "Meta semanal", "${s.weeklyGoal} treinos por semana" + recHint(s.weeklyGoal, Blueprint.days(s).value, "")) { dialog = "goal" }
                    SettingRow(Icons.Outlined.Restaurant, "Dieta e objetivo", s.goal.label) { nav.openTab(Routes.NUTRITION) }
                    SettingRow(Icons.Outlined.PhotoCamera, "Análise de refeição por foto", if (visionKey != null) "Grátis com Gemini · chave ${com.kgrow.app.data.ApiKeys.mask(visionKey!!)}" else "Grátis: configurar a chave do Google") { keyDialog = true }
                    SettingRow(Icons.Outlined.School, "Nível", s.experience.label) { dialog = "experience" }
                    SettingRow(Icons.Outlined.CenterFocusStrong, "Foco do treino", s.focus.label) { dialog = "focus" }
                    SettingRow(Icons.Outlined.HourglassTop, "Tempo por treino", "${s.sessionMinutes} min" + recHint(s.sessionMinutes, Blueprint.minutes(s).value, " min")) { dialog = "minutes" }
                    SettingRow(Icons.Outlined.Layers, "Séries por exercício", Blueprint.setsLabel(s, s.setStyle) + if (s.setStyle == SetStyle.IDEAL) " · recomendado" else " · ideal: ${Blueprint.setsLabel(s, SetStyle.IDEAL)}") { dialog = "sets" }
                    SettingRow(Icons.Outlined.Repeat, "Repetições por série", s.repStyle.label + if (s.repStyle == RepStyle.VARIED) " · recomendado" else "") { dialog = "reps" }
                    SettingRow(Icons.Outlined.Replay, "Refazer configuração inicial", "") { set { it.copy(onboarded = false) } }
                }
            }

            item { SectionTitle("Aparência") }
            item {
                AppCard {
                    Text("Tema", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { i, m ->
                            SegmentedButton(
                                selected = s.themeMode == m, onClick = { set { it.copy(themeMode = m) } },
                                shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size), icon = {},
                                colors = SegmentedButtonDefaults.colors(activeContainerColor = MaterialTheme.colorScheme.primary, activeContentColor = MaterialTheme.colorScheme.onPrimary),
                            ) { FitText(m.label.substringBefore(" ")) }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Cor de destaque", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccentPresets.forEach { c -> ColorDot(Color(c), s.accent == c && !s.dynamicColor) { set { it.copy(accent = c, dynamicColor = false) } } }
                        OutlinedIconButton(onClick = { customColor = true }, modifier = Modifier.size(36.dp)) { Icon(Icons.Outlined.Palette, "Cor personalizada") }
                    }
                    if (Build.VERSION.SDK_INT >= 31) {
                        Spacer(Modifier.height(8.dp))
                        SwitchLine("Cores do sistema (Material You)", s.dynamicColor) { v -> set { it.copy(dynamicColor = v) } }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Arredondamento: ${s.cornerRadius} dp", style = MaterialTheme.typography.titleSmall)
                    Slider(s.cornerRadius.toFloat(), { v -> set { it.copy(cornerRadius = v.toInt()) } }, valueRange = 4f..32f, steps = 13)
                    Text("Densidade", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        Density.entries.forEachIndexed { i, d ->
                            SegmentedButton(
                                selected = s.density == d, onClick = { set { it.copy(density = d) } },
                                shape = SegmentedButtonDefaults.itemShape(i, Density.entries.size), icon = {},
                                colors = SegmentedButtonDefaults.colors(activeContainerColor = MaterialTheme.colorScheme.primary, activeContentColor = MaterialTheme.colorScheme.onPrimary),
                            ) { FitText(d.label) }
                        }
                    }
                }
            }

            item { SectionTitle("Tela inicial") }
            item {
                AppCard(padding = 0.dp) {
                    SettingRow(Icons.Outlined.Widgets, "Widgets", "${com.kgrow.app.widget.WidgetKind.entries.size} opções para a tela inicial do celular") { nav.open(Routes.WIDGETS) }
                    SwitchRow("Imagens nos exercícios", s.showExerciseImages) { v -> set { it.copy(showExerciseImages = v) } }
                    if (s.showExerciseImages) SwitchRow("Usar fotos no lugar dos desenhos", s.exercisePhotos) { v -> set { it.copy(exercisePhotos = v) } }
                    SwitchRow("Recuperação muscular no início", s.homeShowRecovery) { v -> set { it.copy(homeShowRecovery = v) } }
                }
            }

            item { SectionTitle("Hipertrofia natural") }
            item {
                AppCard(padding = 0.dp) {
                    SwitchRow("Peso automático em cada série", s.hypertrophyCoach) { v -> set { it.copy(hypertrophyCoach = v) } }
                    SwitchRow("Perguntar o esforço no fim da série", s.askEffort) { v -> set { it.copy(askEffort = v) } }
                    SwitchRow("Descanso inteligente por exercício", s.smartRest) { v -> set { it.copy(smartRest = v) } }
                    SettingRow(Icons.Outlined.AutoAwesome, "Ranking e princípios", "Abrir") { nav.open(Routes.HYPERTROPHY) }
                }
            }

            item { SectionTitle("Treino") }
            item {
                AppCard(padding = 0.dp) {
                    SettingRow(Icons.Outlined.Store, "Minha academia", "${s.gymEquipment.size} equipamentos") { nav.open(Routes.GYM) }
                    SettingRow(Icons.Outlined.Scale, "Unidade de peso", s.unit.label) { set { it.copy(unit = if (it.unit == WeightUnit.KG) WeightUnit.LB else WeightUnit.KG) } }
                    SettingRow(Icons.Outlined.Timer, "Descanso padrão", fmtSeconds(s.defaultRest)) { dialog = "rest" }
                    SwitchRow("Iniciar descanso ao concluir série", s.autoStartRest) { v -> set { it.copy(autoStartRest = v) } }
                    SettingRow(Icons.AutoMirrored.Outlined.VolumeUp, "Som do descanso", s.restSound.label + if (s.restCountdown && s.restSound != RestSound.NONE) " · contagem nos 3 s finais" else "") { restSound = true }
                    SwitchRow("Notificação do descanso", s.restNotification) { v -> set { it.copy(restNotification = v) } }
                    SwitchRow("Lembrete do treino do dia", s.coachReminders) { v -> set { it.copy(coachReminders = v) } }
                    if (s.coachReminders) SettingRow(Icons.Outlined.Alarm, "Horário do lembrete", s.reminderHour?.let { "${it}h" } ?: "Automático") { dialog = "reminder" }
                    SwitchRow("Vibrar", s.vibrate) { v -> set { it.copy(vibrate = v) } }
                    SwitchRow("Manter tela ligada durante o treino", s.keepScreenOn) { v -> set { it.copy(keepScreenOn = v) } }
                    SwitchRow("Mostrar coluna \"anterior\"", s.showPrevious) { v -> set { it.copy(showPrevious = v) } }
                    SwitchRow("Já deixar peso e repetições preenchidos", s.prefillFromPrevious) { v -> set { it.copy(prefillFromPrevious = v) } }
                    SwitchRow("Registrar RPE", s.showRpe) { v -> set { it.copy(showRpe = v) } }
                    SwitchRow("Avisar quando bater recorde", s.showPrNotifications) { v -> set { it.copy(showPrNotifications = v) } }
                    SwitchRow("Confirmar ao concluir treino", s.confirmFinish) { v -> set { it.copy(confirmFinish = v) } }
                }
            }

            item { SectionTitle("Hidratação") }
            item {
                AppCard(padding = 0.dp) {
                    SettingRow(
                        Icons.Outlined.WaterDrop, "Água",
                        "Meta de ${fmtWater(s.waterGoalMl)}" + if (s.waterReminders) " · lembretes a cada ${s.waterReminderEveryMin / 60}h${(s.waterReminderEveryMin % 60).takeIf { it > 0 } ?: ""}" else " · lembretes desligados",
                    ) { nav.open(Routes.WATER) }
                }
            }

            item { SectionTitle("Integrações") }
            item {
                AppCard(padding = 0.dp) {
                    SwitchRow("Enviar treinos ao Health Connect", s.healthConnectSync, ::toggleHealth)
                    Text(
                        "Ao concluir um treino ele vai para o Health Connect, de onde GymRats, Google Fit, Samsung Health e Strava leem sozinhos. " +
                            "No GymRats, ative o Health Connect em Minhas conexões.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    )
                    if (s.healthConnectSync) SettingRow(Icons.Outlined.Sync, "Enviar último treino agora", "Útil para testar a conexão") {
                        vm.sendLastWorkoutToHealth()
                    }
                }
            }

            item { SectionTitle("Estatísticas") }
            item {
                AppCard(padding = 0.dp) {
                    SettingRow(Icons.Outlined.Functions, "Fórmula de 1RM", s.oneRmFormula.label) {
                        set { it.copy(oneRmFormula = OneRmFormula.entries[(it.oneRmFormula.ordinal + 1) % OneRmFormula.entries.size]) }
                    }
                    SwitchRow("Contar aquecimento no volume", s.countWarmupInVolume) { v -> set { it.copy(countWarmupInVolume = v) } }
                    SwitchRow("Semana começa na segunda", s.weekStartsMonday) { v -> set { it.copy(weekStartsMonday = v) } }
                }
            }

            item { SectionTitle("Anilhas") }
            item {
                AppCard(padding = 0.dp) {
                    SettingRow(Icons.Outlined.FitnessCenter, "Peso da barra", s.fmtWeight(s.barWeight)) { dialog = "bar" }
                    SettingRow(Icons.Outlined.Album, "Anilhas disponíveis", s.plates.joinToString(", ") { fmtNum(it) } + " kg") { dialog = "plates" }
                    SettingRow(Icons.Outlined.Calculate, "Abrir calculadora", "Quanto colocar de cada lado") { showPlates = true }
                }
            }

            item { SectionTitle("Dados") }
            item {
                AppCard(padding = 0.dp) {
                    SettingRow(Icons.Outlined.Upload, "Exportar backup", "Salva tudo em um arquivo JSON") {
                        runCatching { exportLauncher.launch("kgrow-backup-${LocalDate.now()}.json") }.onFailure { vm.toast("Nenhum gerenciador de arquivos encontrado") }
                    }
                    SettingRow(Icons.Outlined.Download, "Importar backup", "Substitui os dados atuais") {
                        runCatching { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }.onFailure { vm.toast("Nenhum gerenciador de arquivos encontrado") }
                    }
                    SettingRow(Icons.Outlined.DeleteForever, "Apagar tudo", "Remove treinos, rotinas e medidas", destructive = true) { confirmReset = true }
                }
            }
            item {
                Text(
                    "KGrow · dados salvos só no seu aparelho",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }

    when (dialog) {
        "experience" -> ChoiceDialog("Nível", Experience.entries.map { it.label to it.detail }, s.experience.ordinal, { i -> set { it.copy(experience = Experience.entries[i]) } }) { dialog = null }
        "focus" -> ChoiceDialog("Foco do treino", TrainingFocus.entries.map { it.label to it.detail }, s.focus.ordinal, { i -> set { it.copy(focus = TrainingFocus.entries[i]) } }) { dialog = null }
        "minutes" -> ChoiceDialog("Tempo por treino", listOf(45, 60, 75, 90).map { "$it min" to if (it == Blueprint.minutes(s).value) "Recomendado para o seu nível" else "" }, listOf(45, 60, 75, 90).indexOf(s.sessionMinutes), { i -> set { it.copy(sessionMinutes = listOf(45, 60, 75, 90)[i]) } }) { dialog = null }
        "sets" -> ChoiceDialog("Séries por exercício", SetStyle.entries.map { x -> Blueprint.setsLabel(s, x) to (Blueprint.setsNote(s.copy(setStyle = x)) ?: "Recomendado: fecha o volume da semana que mais faz crescer") }, s.setStyle.ordinal, { i -> set { it.copy(setStyle = SetStyle.entries[i]) } }) { dialog = null }
        "reps" -> ChoiceDialog("Repetições por série", RepStyle.entries.map { it.label to it.detail }, s.repStyle.ordinal, { i -> set { it.copy(repStyle = RepStyle.entries[i]) } }) { dialog = null }
        "reminder" -> ChoiceDialog(
            "Horário do lembrete",
            listOf("Automático" to "1 hora antes do horário em que você costuma treinar") + (6..21).map { "${it}h" to "" },
            s.reminderHour?.let { it - 5 } ?: 0,
            { i -> set { it.copy(reminderHour = if (i == 0) null else i + 5) } },
        ) { dialog = null }
        "name" -> TextInputDialog("Seu nome", s.userName, "Nome", onConfirm = { v -> set { it.copy(userName = v) } }, onDismiss = { dialog = null })
        "goal" -> TextInputDialog("Meta semanal", s.weeklyGoal.toString(), "Treinos por semana",
            onConfirm = { v -> v.toIntOrNull()?.let { n -> set { it.copy(weeklyGoal = n.coerceIn(1, 14)) } } }, onDismiss = { dialog = null }, keyboardType = KeyboardType.Number)
        "rest" -> RestPickerDialog(s.defaultRest, onPick = { v -> set { it.copy(defaultRest = v ?: 90) } }, onDismiss = { dialog = null })
        "bar" -> TextInputDialog("Peso da barra (${s.unit.label})", fmtNum(s.toDisplay(s.barWeight)), "Peso",
            onConfirm = { v -> parseNum(v)?.let { n -> set { it.copy(barWeight = it.fromDisplay(n)) } } }, onDismiss = { dialog = null }, keyboardType = KeyboardType.Decimal)
        "plates" -> TextInputDialog("Anilhas (kg, separadas por espaço)", s.plates.joinToString(" ") { fmtNum(it) }, "Ex.: 25 20 15 10 5 2.5 1.25",
            onConfirm = { v ->
                val list = v.split(" ", ";").mapNotNull { parseNum(it.trim()) }.filter { it > 0 }.distinct().sortedDescending()
                if (list.isNotEmpty()) set { it.copy(plates = list) }
            }, onDismiss = { dialog = null })
    }
    if (restSound) RestSoundSheet(s, ::set) { restSound = false }
    if (keyDialog) ApiKeyDialogHost(vm) { keyDialog = false }
    if (customColor) HueColorDialog(Color(s.accent), onPick = { c -> set { it.copy(accent = c, dynamicColor = false) } }, onDismiss = { customColor = false })
    if (confirmReset) ConfirmDialog("Apagar tudo?", "Todos os treinos, rotinas, exercícios personalizados e medidas serão apagados. Isso não pode ser desfeito.", "Apagar",
        onConfirm = vm::resetAll, onDismiss = { confirmReset = false }, destructive = true)
    if (showPlates) PlateCalculatorDialog(s, 100.0) { showPlates = false }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String, destructive: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
private fun SwitchLine(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
fun HueColorDialog(initial: Color, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.argb(255, (initial.red * 255).toInt(), (initial.green * 255).toInt(), (initial.blue * 255).toInt()), hsv,
    )
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2].coerceAtLeast(0.5f)) }
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
    val color = Color(argb)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cor personalizada") },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().height(64.dp).padding(bottom = 12.dp)) {
                    Surface(color = color, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxSize()) {}
                }
                Text("Matiz", style = MaterialTheme.typography.labelLarge)
                Slider(hue, { hue = it }, valueRange = 0f..360f, colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color))
                Text("Saturação", style = MaterialTheme.typography.labelLarge)
                Slider(sat, { sat = it }, colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color))
                Text("Brilho", style = MaterialTheme.typography.labelLarge)
                Slider(value, { value = it }, valueRange = 0.4f..1f, colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color))
            }
        },
        confirmButton = { TextButton(onClick = { onPick(argb.toLong() and 0xFFFFFFFFL); onDismiss() }) { Text("Aplicar", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}


/** Lista de opções com descrição; fecha ao escolher. */
@Composable
private fun ChoiceDialog(title: String, options: List<Pair<String, String>>, selected: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.fadingScroll(androidx.compose.foundation.rememberScrollState())) {
                options.forEachIndexed { i, (label, detail) ->
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onPick(i); onDismiss() }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(i == selected, { onPick(i); onDismiss() })
                        Column(Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

/** Mostra se o valor é o recomendado pela ciência para o perfil, ou qual seria. */
private fun recHint(value: Int, rec: Int, unit: String) = if (value == rec) " · recomendado" else " · ideal: $rec$unit"
