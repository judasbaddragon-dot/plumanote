package app.toryu.plumanote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.toryu.plumanote.japones.CacheJapones
import app.toryu.plumanote.japones.DicionarioJapones
import app.toryu.plumanote.japones.TradutorJapones
import app.toryu.plumanote.logic.RegrasDeTexto
import kotlinx.coroutines.launch

/**
 * 1.4: embaixo de um item com japonês, o romaji e a tradução em português.
 * Tudo no aparelho. Na primeira vez, um aviso explica o que vai ser baixado (dicionário e modelos)
 * e só baixa se o usuário tocar em "Baixar". O resultado fica guardado por item ([CacheJapones]).
 */
@Composable
fun SecaoJapones(itemId: String, texto: String) {
    if (!RegrasDeTexto.temJapones(texto)) return
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    var resultado by remember(itemId, texto) { mutableStateOf(CacheJapones.ler(ctx, itemId, texto)) }
    var faltaBaixar by remember { mutableStateOf<Boolean?>(null) }
    var baixando by remember { mutableStateOf(false) }
    var progresso by remember { mutableStateOf(0f) }
    var calculando by remember { mutableStateOf(false) }
    var erro by remember(itemId, texto) { mutableStateOf<String?>(null) }

    suspend fun calcular() {
        calculando = true
        val romaji = runCatching { DicionarioJapones.romaji(ctx, texto) }.onFailure { erro = "Romaji: ${it.message ?: "falhou"}" }.getOrNull()
        val traducao = runCatching { TradutorJapones.traduzir(texto) }.onFailure { erro = (erro?.let { "$it\n" } ?: "") + "Tradução: ${it.message ?: "falhou"}" }.getOrNull()
        val r = CacheJapones.Resultado(romaji, traducao)
        if (romaji != null || traducao != null) { resultado = r; if (romaji != null && traducao != null) CacheJapones.gravar(ctx, itemId, texto, r) }
        calculando = false
    }

    LaunchedEffect(itemId, texto) {
        if (resultado != null) return@LaunchedEffect
        val ok = DicionarioJapones.pronto(ctx) && runCatching { TradutorJapones.pronto() }.getOrDefault(false)
        faltaBaixar = !ok
        if (ok) calcular()
    }

    Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(corDoCartao()).padding(16.dp)) {
        Text("日本語 · romaji e tradução", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        val r = resultado
        when {
            r != null -> SelectionContainer {
                Column {
                    r.romaji?.let { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp)) }
                    r.traducao?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp)) }
                }
            }
            calculando -> { Text("Lendo o japonês…", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp)); LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp)) }
            baixando -> {
                Text("Baixando… (só desta vez)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                LinearProgressIndicator({ progresso }, Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            faltaBaixar == true -> {
                Text(
                    "Para mostrar o romaji e a tradução sem internet, a Pluma precisa baixar uma vez: " +
                        "o dicionário japonês (~${DicionarioJapones.TAMANHO_MB} MB) e os modelos de tradução do Google ML Kit " +
                        "(japonês e português; ocupam ~${TradutorJapones.TAMANHO_MB} MB no aparelho). Use o Wi-Fi. Depois, tudo funciona offline.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                )
                Row(Modifier.padding(top = 8.dp)) {
                    Button(onClick = {
                        baixando = true; erro = null
                        escopo.launch {
                            val d = runCatching { DicionarioJapones.baixar(ctx) { progresso = it * 0.4f } }
                            d.onFailure { erro = "Dicionário: ${it.message ?: "falhou"}" }
                            progresso = 0.4f
                            val t = runCatching { TradutorJapones.baixar() }
                            t.onFailure { erro = (erro?.let { "$it\n" } ?: "") + "Modelos de tradução: ${it.message ?: "falhou"}" }
                            progresso = 1f; baixando = false
                            faltaBaixar = false
                            calcular()
                        }
                    }) { Text("Baixar") }
                    TextButton(onClick = { faltaBaixar = null }) { Text("Agora não") }
                }
            }
        }
        erro?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
    }
}
