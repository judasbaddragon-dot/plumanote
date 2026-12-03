package app.toryu.plumanote.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.custom.Personalizar
import app.toryu.plumanote.data.Item
import app.toryu.plumanote.data.Tipo
import app.toryu.plumanote.logic.RegrasDaRevisao
import app.toryu.plumanote.logic.RegrasDeTexto
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

/** Tela inicial (seção 7.2): abas Texto e Mídia, filtros e o botão da Revisão do dia. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaInicio(act: MainActivity) {
    val ctx = LocalContext.current
    val ajustes = (ctx.applicationContext as PlumaApp).ajustes
    var aba by FiltrosDoInicio.aba
    var soHoje by FiltrosDoInicio.soHoje
    var pasta by FiltrosDoInicio.pasta
    var soFixados by FiltrosDoInicio.soFixados
    val escopo = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var novaNota by remember { mutableStateOf(false) }
    var avisoClip by remember { mutableStateOf(!ajustes.avisoClipboardVisto && ajustes.lerAreaDeTransferencia) }

    val tipos = if (aba == 0) listOf(Tipo.TEXT) else listOf(Tipo.IMAGE, Tipo.VIDEO)
    val desde = if (soHoje) RegrasDaRevisao.inicioDoDia(System.currentTimeMillis()) else 0L
    val itens by remember(aba, soHoje, pasta, soFixados) { repo.dao.observarAba(tipos, pasta, desde, soFixados) }.collectAsState(initial = null)
    val pastas by repo.dao.observarPastas().collectAsState(initial = emptyList())
    val nome = remember(Personalizar.versao) { Personalizar.nomeExibido(ctx) }

    // Recados vindos da Activity (área de transferência, capturas importadas).
    val recado by act.recado
    LaunchedEffect(recado) { recado?.let { snack.showSnackbar(it); act.recado.value = null } }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Text(nome) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                actions = {
                    IconButton(onClick = { act.abrir(Tela.Busca) }) { Icon(Icons.Filled.Search, "Buscar") }
                    IconButton(onClick = { act.abrir(Tela.Pastas) }) { Icon(Icons.AutoMirrored.Filled.List, "Pastas e etiquetas") }
                    IconButton(onClick = { act.abrir(Tela.Lixeira) }) { Icon(Icons.Filled.Delete, "Lixeira") }
                    IconButton(onClick = { act.abrir(Tela.Ajustes) }) { Icon(Icons.Filled.Settings, "Ajustes") }
                },
            )
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                // "Colar": salva o que está na área de transferência agora (ideia do antigo Guarda).
                FloatingActionButton(onClick = { act.colarAgora() }, containerColor = MaterialTheme.colorScheme.surfaceVariant) { Text("Colar", fontSize = 12.sp) }
                Spacer(Modifier.height(12.dp))
                if (aba == 0) {
                    FloatingActionButton(onClick = { novaNota = true }, containerColor = MaterialTheme.colorScheme.surfaceVariant) { Icon(Icons.Filled.Add, "Nova nota") }
                    Spacer(Modifier.height(12.dp))
                }
                ExtendedFloatingActionButton(onClick = { act.abrir(Tela.Revisao) }) { Text("✂  Revisão do dia") }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            TabRow(selectedTabIndex = aba, containerColor = Color.Transparent) {
                Tab(aba == 0, { aba = 0 }, text = { Text("Texto") })
                Tab(aba == 1, { aba = 1 }, text = { Text("Mídia") })
            }
            // Filtros: Hoje/Tudo, pasta, só fixados.
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 12.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Pilula(if (soHoje) "Hoje" else "Tudo", soHoje) { soHoje = !soHoje }
                Box {
                    var aberto by remember { mutableStateOf(false) }
                    Pilula((pastas.firstOrNull { it.id == pasta }?.name ?: "Todas as pastas") + " ▾", pasta != null) { aberto = true }
                    DropdownMenu(aberto, { aberto = false }) {
                        DropdownMenuItem({ Text("Todas as pastas") }, { pasta = null; aberto = false })
                        pastas.forEach { p -> DropdownMenuItem({ Text("${p.name}  (${p.total})") }, { pasta = p.id; aberto = false }) }
                    }
                }
                Pilula("📌 fixados", soFixados) { soFixados = !soFixados }
            }
            if (avisoClip) Card(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("A área de transferência só é lida enquanto o app está aberto. Para o resto, use Compartilhar ou o puxador.", fontSize = 13.sp)
                    TextButton(onClick = { ajustes.avisoClipboardVisto = true; avisoClip = false }, modifier = Modifier.align(Alignment.End)) { Text("Entendi") }
                }
            }
            val lista = itens
            when {
                lista == null -> {}
                lista.isEmpty() -> Vazio(aba)
                aba == 0 -> LazyColumn(contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 160.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(lista, key = { it.id }) { LinhaDeTexto(it) { act.abrir(Tela.Texto(it.id)) } }
                }
                else -> LazyVerticalGrid(
                    GridCells.Fixed(3), contentPadding = PaddingValues(8.dp, 8.dp, 8.dp, 160.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(lista, key = { it.id }) { QuadradoDeMidia(it) { act.abrir(Tela.Midia(it.id)) } }
                }
            }
        }
    }

    if (novaNota) {
        var t by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { novaNota = false },
            title = { Text("Nova nota") },
            text = { OutlinedTextField(t, { t = it }, minLines = 4, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(enabled = t.isNotBlank(), onClick = { novaNota = false; escopo.launch { repo.novaNota(t) } }) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { novaNota = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Vazio(aba: Int) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (aba == 0) "Nada em Texto ainda." else "Nada em Mídia ainda.", fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        Dica("Em qualquer app: segure, Compartilhar, PlumaNote. Ou toque no puxador laranja na borda da tela.")
    }
}

/** Uma linha da aba Texto: ponto de cor, fixado, resumo e hora. */
@Composable
fun LinhaDeTexto(item: Item, aoTocar: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable { aoTocar() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)),
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.padding(top = 6.dp)) { PontoDeCor(item.color) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                val titulo = item.title ?: RegrasDeTexto.resumo(item.body, 60)
                Text((if (item.pinned) "📌 " else "") + titulo, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
                if (item.body.length > titulo.length || item.title != null)
                    Text(item.body, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Text(quando(item.createdAt), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Um quadrado da grade de Mídia. Segurar mostra as notas escondidas; tocar abre a ficha. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuadradoDeMidia(item: Item, aoTocar: () -> Unit) {
    var vendoNotas by remember { mutableStateOf(false) }
    val anotacao by remember(item.id) { repo.dao.observarAnotacao(item.id) }.collectAsState(initial = null)
    Box(
        Modifier.aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .segurarParaVer({ vendoNotas = it && item.hasHiddenNote }, aoTocar),
    ) {
        AsyncImage(repo.arquivo(item.thumbPath ?: item.filePath), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (item.type == Tipo.VIDEO) Row(
            Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.PlayArrow, "Vídeo", Modifier.size(14.dp), tint = Color.White)
            Text(duracao(item.durationMs), fontSize = 11.sp, color = Color.White)
        }
        if (item.pinned) Text("📌", Modifier.align(Alignment.TopStart).padding(3.dp), fontSize = 12.sp)
        // Ponto laranja discreto: tem nota escondida (a nota em si só aparece segurando).
        if (item.hasHiddenNote) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(8.dp).clip(CircleShape).background(Cores.laranja))
        // Na grade o quadrado corta a imagem, então só o texto da nota aparece (o desenho fica na ficha).
        if (vendoNotas) NotasPorCima(anotacao?.body?.ifBlank { null } ?: if (anotacao?.strokesPath != null) "✎ desenho: abra para ver" else "", emptyList(), compacto = true)
    }
}
