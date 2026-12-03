package app.toryu.plumanote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.toryu.plumanote.data.Item
import app.toryu.plumanote.data.PASTA_SOLTO
import app.toryu.plumanote.data.Tipo
import app.toryu.plumanote.logic.RegrasDaRevisao
import app.toryu.plumanote.logic.RegrasDeTexto
import kotlinx.coroutines.launch

/** Barra de cima comum: seta de voltar e título. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarraSimples(act: MainActivity, titulo: String, acoes: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(titulo, style = MaterialTheme.typography.titleLarge) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        navigationIcon = { IconButton(onClick = { act.voltar() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar") } },
        actions = { acoes() },
    )
}

/** Uma linha genérica (texto ou mídia) usada na busca e na lixeira. */
@Composable
fun LinhaDeItem(item: Item, detalhe: String? = null, aoTocar: () -> Unit, extra: @Composable () -> Unit = {}) {
    Card(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable { aoTocar() },
        colors = CardDefaults.cardColors(containerColor = corDoCartao()),
        shape = RoundedCornerShape(22.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.ehMidia) {
                Miniatura(item, Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)), 156)
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                val tipo = when (item.type) { Tipo.TEXT -> "texto"; Tipo.VIDEO -> "vídeo"; else -> "imagem" }
                Text("$tipo · ${quando(item.createdAt)}" + (detalhe?.let { " · $it" } ?: ""), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(item.title ?: RegrasDeTexto.resumo(item.body, 90).ifBlank { "(sem texto)" }, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            extra()
        }
    }
}

/** Busca (seção 7.3): título, corpo, OCR e etiquetas; resultados enquanto digita. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaBusca(act: MainActivity) {
    var q by remember { mutableStateOf("") }
    var aba by remember { mutableStateOf(0) } // 0 tudo, 1 texto, 2 mídia
    val etiquetas by repo.dao.observarEtiquetas().collectAsState(initial = emptyList())
    val tipos = when (aba) { 1 -> listOf(Tipo.TEXT); 2 -> listOf(Tipo.IMAGE, Tipo.VIDEO); else -> listOf(Tipo.TEXT, Tipo.IMAGE, Tipo.VIDEO) }
    val padrao = "%" + q.trim().replace("%", "").replace("_", "") + "%"
    val resultados by remember(padrao, aba) { repo.dao.buscar(padrao, tipos) }.collectAsState(initial = emptyList())
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }

    Scaffold(containerColor = Color.Transparent, topBar = { BarraSimples(act, "Buscar") }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
            OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text("Buscar em textos, OCR e etiquetas") }, modifier = Modifier.fillMaxWidth().focusRequester(foco), shape = RoundedCornerShape(50))
            Row(Modifier.padding(top = 8.dp)) {
                listOf("Tudo", "Texto", "Mídia").forEachIndexed { i, r -> Pilula(r, aba == i) { aba = i } }
            }
            if (etiquetas.isNotEmpty()) FlowRow { etiquetas.forEach { e -> Pilula("#${e.name}", q == e.name) { q = if (q == e.name) "" else e.name } } }
            if (q.isBlank()) Dica("Digite para buscar. Tocar numa etiqueta filtra por ela.")
            else LazyColumn(contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(resultados, key = { it.id }) { i -> LinhaDeItem(i, aoTocar = { act.abrir(if (i.ehMidia) Tela.Midia(i.id) else Tela.Texto(i.id)) }) }
            }
        }
    }
}

/** Pastas e etiquetas (seção 7.8): lista com contagem, criar e apagar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaPastas(act: MainActivity) {
    val escopo = rememberCoroutineScope()
    val pastas by repo.dao.observarPastas().collectAsState(initial = emptyList())
    val etiquetas by repo.dao.observarEtiquetas().collectAsState(initial = emptyList())
    var nova by remember { mutableStateOf("") }
    var apagar by remember { mutableStateOf<Pair<String, String>?>(null) }

    Scaffold(containerColor = Color.Transparent, topBar = { BarraSimples(act, "Pastas e etiquetas") }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(pastas, key = { it.id }) { p ->
                Card(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable { FiltrosDoInicio.pasta.value = p.id; FiltrosDoInicio.aba.value = "texto"; act.irParaInicio() },
                    colors = CardDefaults.cardColors(containerColor = corDoCartao()), shape = RoundedCornerShape(22.dp),
                ) {
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        PontoDeCor(p.color); Spacer(Modifier.width(10.dp))
                        Text(p.name, Modifier.weight(1f)); Text("${p.total}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (p.id != PASTA_SOLTO) TextButton(onClick = { apagar = p.id to p.name }) { Text("apagar") }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(nova, { nova = it }, singleLine = true, placeholder = { Text("nova pasta") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp))
                    TextButton(enabled = nova.isNotBlank(), onClick = { val n = nova; nova = ""; escopo.launch { repo.criarPasta(n) } }) { Text("Criar") }
                }
                Titulo("Etiquetas")
                if (etiquetas.isEmpty()) Dica("Nenhuma etiqueta ainda. Adicione na ficha de um item.")
                FlowRow { etiquetas.forEach { e -> Pilula("#${e.name}", false) { act.abrir(Tela.Busca) } } }
                Folga()
            }
        }
    }
    apagar?.let { (id, nome) ->
        AlertDialog(
            onDismissRequest = { apagar = null },
            title = { Text("Apagar a pasta $nome?") },
            text = { Text("Os itens dela não são apagados: voltam para Solto.") },
            confirmButton = { TextButton(onClick = { apagar = null; escopo.launch { repo.apagarPasta(id) } }) { Text("Apagar pasta") } },
            dismissButton = { TextButton(onClick = { apagar = null }) { Text("Cancelar") } },
        )
    }
}

/** Lixeira: 30 dias para desfazer; depois os arquivos somem de vez. */
@Composable
fun TelaLixeira(act: MainActivity) {
    val escopo = rememberCoroutineScope()
    val itens by repo.dao.observarLixeira().collectAsState(initial = emptyList())
    var esvaziar by remember { mutableStateOf(false) }
    Scaffold(containerColor = Color.Transparent, topBar = {
        BarraSimples(act, "Lixeira") { if (itens.isNotEmpty()) TextButton(onClick = { esvaziar = true }) { Text("Esvaziar") } }
    }) { pad ->
        if (itens.isEmpty()) Column(Modifier.padding(pad).padding(24.dp)) { Text("A lixeira está vazia.") }
        else LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(itens, key = { it.id }) { i ->
                val dias = RegrasDaRevisao.DIAS_NA_LIXEIRA - (System.currentTimeMillis() - (i.deletedAt ?: 0)) / 86_400_000
                LinhaDeItem(i, "some em ${dias.coerceAtLeast(0)} d", aoTocar = {}) {
                    TextButton(onClick = { escopo.launch { repo.restaurar(listOf(i.id)) } }) { Text("Restaurar") }
                }
            }
            item { Folga() }
        }
    }
    if (esvaziar) AlertDialog(
        onDismissRequest = { esvaziar = false },
        title = { Text("Esvaziar a lixeira?") },
        text = { Text("Os ${itens.size} itens e os arquivos deles serão apagados de vez. Não dá para desfazer.") },
        confirmButton = { TextButton(onClick = { esvaziar = false; escopo.launch { repo.esvaziarLixeira() } }) { Text("Apagar de vez") } },
        dismissButton = { TextButton(onClick = { esvaziar = false }) { Text("Cancelar") } },
    )
}
