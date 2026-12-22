package com.kgrow.app.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kgrow.app.AppViewModel
import com.kgrow.app.data.*
import com.kgrow.app.ui.screens.CarbColor
import com.kgrow.app.ui.screens.FatColor
import com.kgrow.app.ui.screens.ProteinColor
import com.kgrow.app.ui.screens.parseNum
import java.io.File
import kotlin.math.roundToInt

/** Abre a câmera ou a galeria e manda a foto para análise. */
class MealPhoto(val camera: () -> Unit, val gallery: () -> Unit)

@Composable
fun rememberMealPhoto(vm: AppViewModel, onNeedKey: () -> Unit): MealPhoto {
    val ctx = LocalContext.current
    val key by vm.visionKey.collectAsStateWithLifecycle()
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pending
        if (ok && uri != null) vm.analyzeMeal(Uri.parse(uri))
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.analyzeMeal(uri)
    }
    return MealPhoto(
        camera = {
            if (key == null) onNeedKey() else {
                runCatching {
                    val uri = newMealPhoto(ctx)
                    pending = uri.toString()
                    take.launch(uri)
                }.onFailure { vm.toast("Não foi possível abrir a câmera. Use a galeria.") }
            }
        },
        gallery = {
            if (key == null) onNeedKey()
            else runCatching { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                .onFailure { vm.toast("Não foi possível abrir a galeria.") }
        },
    )
}

/** Arquivo onde a câmera grava a foto. Só a última fica guardada, no cache do app. */
internal fun newMealPhoto(ctx: android.content.Context): Uri {
    val dir = File(ctx.cacheDir, "meals").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    return FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", File(dir, "meal-${System.currentTimeMillis()}.jpg"))
}

/** Dois botões lado a lado: tirar foto e escolher da galeria. */
@Composable
fun MealPhotoButtons(photo: MealPhoto, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = photo.camera, modifier = Modifier.weight(1.4f).height(48.dp), shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            FitText("Fotografar refeição", fontWeight = FontWeight.Bold)
        }
        FilledTonalButton(
            onClick = photo.gallery, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            FitText("Galeria")
        }
    }
}

/** Mostra a análise em andamento ou pronta, sobre a tela atual. */
@Composable
fun MealScanHost(vm: AppViewModel) {
    val state by vm.mealScan.collectAsStateWithLifecycle()
    if (state is MealScan.Idle) return
    val data by vm.data.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val targets = remember(s, data.body) { Nutrition.targets(s, data.body) }
    val eaten = remember(data.food) { data.foodOn(java.time.LocalDate.now()).totals() }
    MealScanSheet(
        state = state, targets = targets, eaten = eaten,
        onAdd = vm::addMeal, onRetry = vm::reanalyzeMeal, onDismiss = vm::closeMealScan,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealScanSheet(
    state: MealScan,
    targets: MacroTargets?,
    eaten: FoodTotals,
    onAdd: (String, List<FoodItem>) -> Unit,
    onRetry: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        MealScanContent(state, targets, eaten, onAdd, onRetry, onDismiss)
    }
}

/** O conteúdo da folha: carregando, erro ou resultado. */
@Composable
fun MealScanContent(
    state: MealScan,
    targets: MacroTargets?,
    eaten: FoodTotals,
    onAdd: (String, List<FoodItem>) -> Unit,
    onRetry: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().fadingScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
    ) {
        when (state) {
            is MealScan.Loading -> MealLoading(state.photo)
            is MealScan.Failed -> MealFailed(state, onRetry = { onRetry(null) }, onClose = onDismiss)
            is MealScan.Done -> MealResult(state, targets, eaten, onAdd, onRetry)
            MealScan.Idle -> {}
        }
    }
}

@Composable
private fun rememberPhoto(bytes: ByteArray?): ImageBitmap? = remember(bytes) {
    bytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
}

@Composable
private fun MealPhotoHeader(bytes: ByteArray?, height: Int = 180) {
    val img = rememberPhoto(bytes) ?: return
    Image(
        img, null, contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(18.dp)),
    )
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun MealLoading(photo: ByteArray?) {
    MealPhotoHeader(photo)
    Text("Analisando sua refeição", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
    Spacer(Modifier.height(4.dp))
    Text(
        "Identificando os alimentos, estimando as porções e calculando calorias e macros. Leva uns 10 a 20 segundos.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(16.dp))
    LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
}

@Composable
private fun MealFailed(state: MealScan.Failed, onRetry: () -> Unit, onClose: () -> Unit) {
    MealPhotoHeader(state.photo, height = 140)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.ErrorOutline, null, tint = AlmostYellow)
        Spacer(Modifier.width(8.dp))
        Text("Não deu certo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
    }
    Spacer(Modifier.height(6.dp))
    Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.canRetry) Button(onClick = onRetry, modifier = Modifier.weight(1f)) { Text("Tentar de novo") }
        OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f)) { Text("Fechar") }
    }
}

@Composable
private fun MealResult(
    state: MealScan.Done,
    targets: MacroTargets?,
    eaten: FoodTotals,
    onAdd: (String, List<FoodItem>) -> Unit,
    onRetry: (String?) -> Unit,
) {
    var name by remember(state) { mutableStateOf(state.result.meal) }
    var items by remember(state) { mutableStateOf(state.result.items) }
    var editing by remember(state) { mutableStateOf<Int?>(null) }
    var note by remember(state) { mutableStateOf("") }
    val total = items.toEntry(name)

    MealPhotoHeader(state.photo)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("SUA REFEIÇÃO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        ConfidenceChip(state.result.confidence)
    }
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        name, { name = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true,
        textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
    )

    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.Bottom) {
        AnimatedText("${total.kcal}", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black))
        Spacer(Modifier.width(6.dp))
        Text("kcal", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MacroAmount("Proteína", total.proteinG, ProteinColor, Modifier.weight(1f))
        MacroAmount("Carbo", total.carbsG, CarbColor, Modifier.weight(1f))
        MacroAmount("Gordura", total.fatG, FatColor, Modifier.weight(1f))
    }

    Spacer(Modifier.height(18.dp))
    Text("ALIMENTOS · toque na porção para corrigir", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
    items.forEachIndexed { i, f ->
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(f.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    "${f.kcal.roundToInt()} kcal · P ${fmtNum(f.proteinG, 0)} · C ${fmtNum(f.carbsG, 0)} · G ${fmtNum(f.fatG, 0)}",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "${f.grams.roundToInt()} g", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .clickable { editing = i }.padding(horizontal = 12.dp, vertical = 7.dp),
            )
            IconButton(onClick = { items = items.filterIndexed { j, _ -> j != i } }) {
                Icon(Icons.Outlined.Close, "Tirar ${f.name}", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (state.result.assumptions.isNotBlank()) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.Info, null, Modifier.size(16.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Text(state.result.assumptions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (targets != null && items.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        AfterMeal(targets, eaten, total)
    }

    Spacer(Modifier.height(16.dp))
    OutlinedTextField(
        note, { note = it.take(200) }, Modifier.fillMaxWidth(),
        label = { Text("Algo errado? Conte e analise de novo") },
        placeholder = { Text("Ex.: arroz integral, frango frito, 2 ovos") },
        trailingIcon = {
            IconButton(onClick = { onRetry(note) }, enabled = note.isNotBlank()) { Icon(Icons.Outlined.Refresh, "Analisar de novo") }
        },
    )

    Spacer(Modifier.height(16.dp))
    Button(
        onClick = { onAdd(name, items) }, enabled = items.isNotEmpty(),
        modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
    ) {
        Icon(Icons.Outlined.AddCircleOutline, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text("Adicionar ao dia · ${total.kcal} kcal", fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(8.dp))
    Text(
        "Estimativa pela foto. Porções podem variar uns 20%: corrija o que souber.",
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    editing?.let { i ->
        val f = items.getOrNull(i) ?: return@let
        TextInputDialog(
            title = "Porção de ${f.name.lowercase()}", initial = f.grams.roundToInt().toString(), label = "Gramas",
            onConfirm = { v -> parseNum(v)?.takeIf { it in 1.0..3000.0 }?.let { g -> items = items.mapIndexed { j, x -> if (j == i) x.withGrams(g) else x } } },
            onDismiss = { editing = null }, keyboardType = KeyboardType.Number,
        )
    }
}

@Composable
private fun ConfidenceChip(confidence: String) {
    val (label, color) = when (confidence) {
        "alta" -> "Confiança alta" to ReadyGreen
        "baixa" -> "Confiança baixa" to TiredRed
        else -> "Confiança média" to AlmostYellow
    }
    Text(
        label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color.legible(),
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 4.dp),
    )
}

@Composable
private fun MacroAmount(label: String, grams: Double, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
        Text("${fmtNum(grams, 0)} g", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
    }
}

/** Como fica o dia depois desta refeição, contra as metas. */
@Composable
private fun AfterMeal(t: MacroTargets, eaten: FoodTotals, meal: FoodEntry) {
    val kcalLeft = t.kcal - eaten.kcal - meal.kcal
    val proteinLeft = t.proteinG - eaten.protein - meal.proteinG
    val text = buildString {
        if (kcalLeft >= 0) append("Depois desta refeição faltam ${fmtThousands(kcalLeft)} kcal")
        else append("Com esta refeição você passa ${fmtThousands(-kcalLeft)} kcal da meta")
        if (proteinLeft > 1) append(" e ${fmtNum(proteinLeft, 0)} g de proteína")
        else append(", e a proteína do dia está batida")
        append(" hoje.")
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Flag, null, Modifier.size(18.dp), tint = if (kcalLeft >= 0) ReadyGreen else AlmostYellow)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

private fun fmtThousands(v: Int) = String.format(java.util.Locale("pt", "BR"), "%,d", v)

/** Explica para que serve a chave e guarda ela no aparelho. */
@Composable
fun ApiKeyDialog(current: String?, onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.PhotoCamera, null) },
        title = { Text("Análise por foto, grátis") },
        text = {
            Column(Modifier.fadingScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "O app usa o Gemini, do Google, para reconhecer a comida e estimar porções, calorias e macros. É grátis: só precisa de uma chave sua, que sai em um minuto e não pede cartão.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "1. Abra o Google AI Studio e entre com sua conta Google.\n2. Toque em Criar chave de API e copie.\n3. Cole aqui e salve.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Abrir o Google AI Studio", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clip(CircleShape).clickable { runCatching { uri.openUri(FoodVision.KEY_URL) } }
                        .padding(vertical = 4.dp),
                )
                OutlinedTextField(
                    text, { text = it.trim() }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(if (current != null) "Nova chave (atual ${ApiKeys.mask(current)})" else "Chave da API") },
                    placeholder = { Text("Cole a chave aqui") },
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (visible) "Esconder" else "Mostrar")
                        }
                    },
                )
                Text(
                    "Sem custo: o plano grátis tem uma cota por dia que dá para várias refeições. No plano grátis o Google pode usar as fotos para melhorar os produtos dele. A chave fica só neste aparelho e não vai no backup.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text); onDismiss() }, enabled = text.length >= 20) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = { onSave(null); onDismiss() }) { Text("Remover", color = TiredRed.legible()) }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

/** Diálogo da chave ligado ao app: salva, remove e avisa. */
@Composable
fun ApiKeyDialogHost(vm: AppViewModel, onDismiss: () -> Unit) {
    val key by vm.visionKey.collectAsStateWithLifecycle()
    ApiKeyDialog(
        current = key,
        onSave = { k ->
            vm.setVisionKey(k)
            vm.toast(if (k != null) "Chave salva. Agora é só fotografar a refeição." else "Chave removida.")
        },
        onDismiss = onDismiss,
    )
}
