package app.toryu.plumanote.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Primeiro uso (seção 7.1): como capturar e as permissões, uma a uma, com o porquê. */
@Composable
fun TelaBoasVindas(aoComecar: () -> Unit) {
    val ctx = LocalContext.current
    var passo by remember { mutableStateOf(0) }
    var acess by remember { mutableStateOf(acessibilidadeLigada(ctx)) }
    LifecycleResumeEffect(Unit) { acess = acessibilidadeLigada(ctx); onPauseOrDispose { } }

    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text("PlumaNote", fontSize = 30.sp, color = MaterialTheme.colorScheme.primary)
        Text("Sua pena. Tudo o que você captura fica aqui, só no aparelho.", fontSize = 16.sp)
        Spacer(Modifier.height(20.dp))
        if (passo == 0) {
            Bloco("1. Compartilhar", "Em qualquer app: segurar, Compartilhar, PlumaNote. Salva sem abrir o app, só com um aviso rápido.")
            Bloco("2. Recorte da tela", "Segure a bolha (ou use o bloco “Recortar” do painel rápido) e recorte um retângulo. A imagem vai para Mídia e o texto vai para Texto, até de caixas que não deixam selecionar.")
            Bloco("3. Notas escondidas", "Escreva ou desenhe por cima de uma mídia. As notas só aparecem quando você segura a imagem.")
            Bloco("4. Revisão do dia", "Quando quiser, apague de uma vez o que não presta. Tudo passa pela lixeira antes.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = { passo = 1 }, modifier = Modifier.fillMaxWidth()) { Text("Continuar") }
        } else {
            Text("Permissões (todas opcionais)", fontSize = 18.sp)
            Dica("O Compartilhar já funciona agora, sem nenhuma permissão.")
            Spacer(Modifier.height(12.dp))
            Bloco(
                "Serviço de acessibilidade (para o recorte)" + if (acess) "  ✓" else "",
                "Ele tira o print e lê o texto da tela só quando você pede um recorte. Não lê o que você digita e não roda sozinho.\n\n" +
                    "Como o app foi instalado por fora da loja, o Android esconde esse interruptor em “Configurações restritas”. Faça nesta ordem:\n" +
                    "a) Informações do app > ⋮ (canto de cima) > Permitir configurações restritas.\n" +
                    "b) Acessibilidade > Apps instalados > PlumaNote > ligar.",
            )
            Row {
                OutlinedButton(onClick = { abrirInfoDoApp(ctx) }) { Text("a) Informações do app") }
                Spacer(Modifier.padding(4.dp))
                OutlinedButton(onClick = { abrirAcessibilidade(ctx) }) { Text("b) Acessibilidade") }
            }
            Spacer(Modifier.height(16.dp))
            Bloco("Dica Samsung", DICA_SAMSUNG)
            Bloco("Capturas de tela", "Se quiser que as capturas novas entrem sozinhas em Mídia, ligue em Ajustes > Capturas de tela.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = aoComecar, modifier = Modifier.fillMaxWidth()) { Text("Começar") }
        }
    }
}

@Composable
private fun Bloco(titulo: String, texto: String) {
    Column(Modifier.padding(bottom = 14.dp)) {
        Text(titulo, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
        Text(texto, fontSize = 14.sp)
    }
}
