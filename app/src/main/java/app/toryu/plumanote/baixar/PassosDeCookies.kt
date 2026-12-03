package app.toryu.plumanote.baixar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.toryu.plumanote.logic.RegrasDoBaixador

/** Passo a passo curto (plano B do login): trazer a sessão por um cookies.txt do computador. */
@Composable
fun PassosDeCookies(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RegrasDoBaixador.PASSOS_COOKIES.forEachIndexed { i, passo ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(passo, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
        Text(
            "O arquivo fica só neste aparelho, criptografado. Apague-o do celular depois de importar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Janelinha com o passo a passo e, se houver, um botão para já escolher o arquivo. */
@Composable
fun DialogoPassosDeCookies(aoFechar: () -> Unit, aoEscolherArquivo: (() -> Unit)? = null) {
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Importar cookies.txt") },
        text = { PassosDeCookies() },
        confirmButton = {
            if (aoEscolherArquivo != null) TextButton(onClick = { aoFechar(); aoEscolherArquivo() }) { Text("Escolher arquivo") }
            else TextButton(onClick = aoFechar) { Text("Entendi") }
        },
        dismissButton = if (aoEscolherArquivo != null) ({ TextButton(onClick = aoFechar) { Text("Fechar") } }) else null,
    )
}
