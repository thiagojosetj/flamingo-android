package br.com.thiagojose.flamingo.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.thiagojose.flamingo.ui.Brand
import br.com.thiagojose.flamingo.ui.FlamingoTheme

/** Exported for Health Connect. This screen never reads data or requests permissions. */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FlamingoTheme {
                HealthPrivacy(onClose = { finish() })
            }
        }
    }
}

@Composable
private fun HealthPrivacy(onClose: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Brand()
                Text(
                    "Como usamos suas medidas",
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text("A conexão com o Samsung Health é opcional. Você pode usar o diário só com os registros manuais.")
                PrivacySection(
                    "Permissões de leitura",
                    "Com o app aberto, o Flamingo pode ler peso, gordura corporal, água corporal e massa magra " +
                        "dos últimos 30 dias pelo Health Connect. Só lê os dados que você autoriza e que o " +
                        "Samsung Health compartilha. O diário usa essas medidas para mostrar suas tendências.",
                )
                if (HAS_SAMSUNG_SDK) {
                    PrivacySection(
                        "Leitura direta opcional",
                        "Com sua autorização, esta versão também pode ler a composição corporal no Samsung Health, " +
                            "inclusive músculo esquelético. Os últimos 30 dias são consultados com o app aberto. " +
                            "Se a leitura direta falhar, o Flamingo pode usar o Health Connect se você já o autorizou. " +
                            "Para revogar o acesso direto, abra Samsung Health › Configurações › Apps › Flamingo.",
                    )
                }
                PrivacySection(
                    "Armazenamento",
                    "Seu histórico fica no espaço privado do app, neste celular. O Flamingo não envia medidas " +
                        "a servidores nem altera dados do Samsung Health ou do Health Connect. O app lê apenas o " +
                        "CSV, a imagem ou o texto que você escolher ou compartilhar com ele. A captura é processada neste celular, " +
                        "sem guardar uma cópia. As atualizações opcionais usam a internet sem enviar o diário.",
                )
                PrivacySection(
                    "Controle dos dados",
                    "Para interromper o acesso, abra o Health Connect (Conexão Saúde), vá a Permissões de apps e selecione " +
                        "Flamingo. Revogar o acesso mantém as cópias importadas. Você pode apagar os registros " +
                        "no diário ou limpar os dados do Flamingo nas configurações do Android.",
                )
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Fechar") }
            }
        }
    }
}

@Composable
private fun PrivacySection(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
