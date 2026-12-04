package app.toryu.plumanote.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.toryu.plumanote.assistente.EnviarAoAssistente
import app.toryu.plumanote.data.Item
import app.toryu.plumanote.data.Origem
import app.toryu.plumanote.logic.RegrasDeTexto
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Barra de cima das fichas (texto e mídia): voltar, estrela de fixar e o menu ⋮ com o resto.
 * Assim a ficha mostra só o conteúdo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarraDeFicha(act: MainActivity, item: Item, acoes: List<Pair<String, () -> Unit>>) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var organizar by remember { mutableStateOf(false) }
    TopAppBar(
        title = {},
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        navigationIcon = { IconButton(onClick = { act.voltar() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar") } },
        actions = {
            IconButton(onClick = { escopo.launch { repo.fixar(item.id, !item.pinned) } }) {
                if (item.pinned) Icon(Icons.Filled.Star, "Desafixar", tint = MaterialTheme.colorScheme.primary) else Icon(Icons.Outlined.Star, "Fixar")
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "Mais opções") }
                DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(20.dp)) {
                    acoes.forEach { (r, f) -> DropdownMenuItem({ Text(r) }, { menu = false; f() }) }
                    DropdownMenuItem({ Text("Organizar (aba, pasta, cor, etiquetas)") }, { menu = false; organizar = true })
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    DropdownMenuItem({ Text("Mandar para a lixeira") }, {
                        menu = false
                        escopo.launch { repo.paraLixeira(listOf(item.id)) }
                        toast(ctx, "Foi para a lixeira (30 dias para desfazer)")
                        act.voltar()
                    })
                }
            }
        },
    )
    if (organizar) ModalBottomSheet({ organizar = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp).verticalScroll(rememberScrollState())) {
            Text("Organizar", style = MaterialTheme.typography.titleMedium)
            Organizacao(item)
        }
    }
}

/** Ficha de um texto (seção 7.4): o texto editável e mais nada à vista. O resto fica no ⋮. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaTexto(act: MainActivity, id: String) {
    val ctx = LocalContext.current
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
            BarraDeFicha(
                act, atual,
                listOf(
                    "Copiar" to { copiar(ctx, texto); toast(ctx, "Copiado") },
                    "Compartilhar" to { compartilharTexto(ctx, texto) },
                    "Enviar ao assistente" to { EnviarAoAssistente.enviar(ctx, atual.copy(body = texto), null); Unit },
                    "Exportar para cartões (CSV)" to { exportarCartoes(act, listOf(texto)) },
                ),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            TextField(
                texto, { texto = it }, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)), minLines = 6,
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = corDoCartao(), unfocusedContainerColor = corDoCartao(),
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            Dica("${Origem.rotulo(atual.source)} · ${quando(atual.createdAt)}" + (atual.title?.let { t -> " · $t" } ?: ""))
            // 1.4: japonês → romaji e tradução (usa o texto salvo, não o que está sendo digitado).
            SecaoJapones(atual.id, atual.body)

            // Links ficam tocáveis (abrem no navegador; o PlumaNote em si não usa internet).
            val links = remember(texto) { RegrasDeTexto.links(texto) }
            if (links.isNotEmpty() || atual.linkedItemId != null) {
                Titulo("Ligados")
                FlowRow {
                    atual.linkedItemId?.let { l -> Pilula(if (atual.source == Origem.CAPTURE) "Recorte" else "Mídia", false) { act.abrir(Tela.Midia(l)) } }
                    links.forEach { l -> Pilula(l.removePrefix("https://").removePrefix("http://").take(40), false, Modifier.background(Color.Transparent)) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(l))) } } }
                }
            }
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
