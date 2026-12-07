package com.kgrow.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kgrow.app.data.Settings
import com.kgrow.app.ui.theme.KGrowTheme

/** Tela exigida pelo Health Connect para explicar o uso dos dados. */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KGrowTheme(Settings()) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text("KGrow e Health Connect", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Item("O que é enviado", "Só as sessões de treino concluídas: nome do treino, horário de início e fim e a lista de exercícios com o número de séries.")
                        Item("O que é lido", "Nada. O KGrow não lê nenhum dado do Health Connect.")
                        Item("Para que serve", "Permite que outros apps que você autorizou, como GymRats, Google Fit, Samsung Health ou Strava, registrem seus treinos automaticamente.")
                        Item("Onde ficam seus dados", "Tudo continua no seu aparelho. O KGrow não tem servidor e não envia nada para a internet.")
                        Item("Como desligar", "Desative \"Enviar treinos ao Health Connect\" nas configurações do KGrow ou remova a permissão no próprio Health Connect.")
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("Entendi") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Item(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
