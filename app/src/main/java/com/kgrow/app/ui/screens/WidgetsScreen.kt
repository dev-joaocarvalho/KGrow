package com.kgrow.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.kgrow.app.AppViewModel
import com.kgrow.app.ui.back
import com.kgrow.app.ui.components.*
import com.kgrow.app.ui.theme.LocalSpacing
import com.kgrow.app.widget.KGrowWidgets
import com.kgrow.app.widget.WidgetKind

/** Galeria: cada widget como ele aparece na tela inicial, e o botão que o coloca lá. */
@Composable
fun WidgetsScreen(vm: AppViewModel, nav: NavHostController) {
    val sp = LocalSpacing.current
    val context = LocalContext.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Widgets", onBack = { nav.back() }) },
    ) { pad ->
        FadingList(
            Modifier.fillMaxSize(), pad = pad,
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(sp.gap),
        ) {
            item {
                Text(
                    "Eles seguem o tema e a cor do app. Segure um widget na tela inicial para mudar o tamanho.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(WidgetKind.entries, key = { it.name }) { k ->
                AppCard(padding = 14.dp) {
                    Image(painterResource(k.preview), null, Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large), contentScale = ContentScale.FillWidth)
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(k.label, style = MaterialTheme.typography.titleMedium)
                            Text(k.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(12.dp))
                        Button(
                            onClick = { if (!KGrowWidgets.pin(context, k)) vm.toast("Segure a tela inicial do celular, toque em Widgets e escolha o KGrow") },
                            colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface),
                        ) { Text("Adicionar") }
                    }
                }
            }
        }
    }
}
