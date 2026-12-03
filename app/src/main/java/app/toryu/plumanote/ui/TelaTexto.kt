package app.toryu.plumanote.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.toryu.plumanote.data.Origem
import app.toryu.plumanote.logic.RegrasDeTexto
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/** Ficha de um texto (seção 7.4): editável, links tocáveis, organização e exportação para cartões. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaTexto(act: MainActivity, id: String) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val item by remember(id) { repo.dao.observarItem(id) }.collectAsState(initial = null)
    val atual = item ?: return
    var texto by remember(id) { mutableStateOf(atual.body) }

    // Salva sozinho 0,6 s depois de parar de digitar.
    LaunchedEffect(texto) {
        if (texto != atual.body && texto.isNotBlank()) { delay(600); repo.editarTexto(id, texto) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Texto") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = { IconButton(onClick = { act.voltar() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = {
                    TextButton(onClick = { escopo.launch { repo.fixar(id, !atual.pinned) } }) { Text(if (atual.pinned) "📌 fixado" else "📌 fixar") }
                    IconButton(onClick = {
                        escopo.launch { repo.paraLixeira(listOf(id)) }
                        toast(ctx, "Foi para a lixeira (dá para desfazer lá por 30 dias)")
                        act.voltar()
                    }) { Icon(Icons.Filled.Delete, "Mandar para a lixeira") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            OutlinedTextField(texto, { texto = it }, modifier = Modifier.fillMaxWidth(), minLines = 4)
            Dica("origem: ${Origem.rotulo(atual.source)}  ·  ${quando(atual.createdAt)}" + (atual.title?.let { t -> "  ·  assunto: $t" } ?: ""))
            atual.linkedItemId?.let { ligado -> TextButton(onClick = { act.abrir(Tela.Midia(ligado)) }) { Text(if (atual.source == Origem.CAPTURE) "ver recorte ligado" else "ver mídia ligada") } }

            // Links ficam tocáveis (abrem no navegador; o PlumaNote em si não usa internet).
            val links = remember(texto) { RegrasDeTexto.links(texto) }
            if (links.isNotEmpty()) {
                Titulo("Links")
                links.forEach { l ->
                    TextButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(l))) } }) {
                        Text(l, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                    }
                }
            }

            Organizacao(atual)

            Titulo("Ações")
            Row {
                Button(onClick = { copiar(ctx, texto); toast(ctx, "Copiado") }) { Text("Copiar") }
                TextButton(onClick = { compartilharTexto(ctx, texto) }) { Text("Compartilhar") }
            }
            OutlinedButton(onClick = { exportarCartoes(act, listOf(texto)) }) { Text("Exportar para cartões (CSV)") }
            Dica("Gera um CSV frente,verso. O verso fica em branco para você completar no app de flashcards.")
            Folga()
        }
    }
}

/** Escreve o CSV de cartões num arquivo temporário e abre o Compartilhar. */
fun exportarCartoes(act: MainActivity, frentes: List<String>) {
    val pasta = File(act.cacheDir, "export").apply { mkdirs() }
    val f = File(pasta, "cartoes-plumanote.csv")
    f.writeText(RegrasDeTexto.csvDeCartoes(frentes.map { it.trim() to "" }))
    compartilharArquivo(act, f, "text/csv")
}
