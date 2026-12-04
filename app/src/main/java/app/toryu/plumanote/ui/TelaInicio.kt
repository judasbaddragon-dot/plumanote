package app.toryu.plumanote.ui

import app.toryu.plumanote.assistente.EnviarAoAssistente
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.R
import app.toryu.plumanote.custom.Personalizar
import app.toryu.plumanote.data.Aba
import app.toryu.plumanote.data.Item
import app.toryu.plumanote.data.Tipo
import app.toryu.plumanote.logic.RegrasDaRevisao
import app.toryu.plumanote.logic.RegrasDeTexto
import kotlinx.coroutines.launch

/**
 * Tela inicial (seção 7.2, redesenhada na 1.1): só as abas e a lista.
 * Tudo o mais fica no menu ⋮ (nova nota, salvar o copiado, revisão, filtros, pastas, lixeira,
 * ajustes) ou no toque longo de um texto (fixar, copiar, compartilhar, mover, lixeira).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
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
    var menu by remember { mutableStateOf(false) }
    var novaNota by remember { mutableStateOf(false) }
    var filtros by remember { mutableStateOf(false) }
    var acoesDe by remember { mutableStateOf<Item?>(null) }

    val abas by repo.dao.observarAbas().collectAsState(initial = emptyList())
    // Se a aba escolhida foi apagada, volta para Texto.
    if (aba != "texto" && aba != "midia" && abas.isNotEmpty() && abas.none { it.id == aba }) aba = "texto"
    val desde = if (soHoje) RegrasDaRevisao.inicioDoDia(System.currentTimeMillis()) else 0L
    val itens by remember(aba, soHoje, pasta, soFixados) {
        when (aba) {
            "texto" -> repo.dao.observarAba(listOf(Tipo.TEXT), pasta, desde, soFixados)
            "midia" -> repo.dao.observarAba(listOf(Tipo.IMAGE, Tipo.VIDEO), pasta, desde, soFixados)
            else -> repo.dao.observarAbaDoUsuario(aba)
        }
    }.collectAsState(initial = null)
    val pastas by repo.dao.observarPastas().collectAsState(initial = emptyList())
    val nome = remember(Personalizar.versao) { Personalizar.nomeExibido(ctx) }

    // Recados vindos da Activity (área de transferência, capturas importadas).
    val recado by act.recado
    LaunchedEffect(recado) { recado?.let { snack.showSnackbar(it); act.recado.value = null } }
    // O aviso honesto sobre a área de transferência vira um recado único, sem ocupar a tela.
    LaunchedEffect(Unit) {
        if (!ajustes.avisoClipboardVisto && ajustes.lerAreaDeTransferencia) {
            ajustes.avisoClipboardVisto = true
            snack.showSnackbar("O copiado só é lido com o app aberto. Fora dele, use Compartilhar, a bolha ou o recorte.")
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snack, Modifier.navigationBarsPadding()) },
        topBar = {
            TopAppBar(
                title = { Text(nome, style = MaterialTheme.typography.titleLarge) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                actions = {
                    IconButton(onClick = { act.abrir(Tela.Busca) }) { Icon(Icons.Outlined.Search, "Buscar") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "Mais opções") }
                        DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(20.dp)) {
                            if (aba != "midia") DropdownMenuItem({ Text("Nova nota") }, { menu = false; novaNota = true })
                            DropdownMenuItem({ Text("Salvar o copiado") }, { menu = false; act.colarAgora() })
                            DropdownMenuItem({ Text("Revisão do dia") }, { menu = false; act.abrir(Tela.Revisao) })
                            if (aba == "texto" || aba == "midia") DropdownMenuItem({ Text("Filtrar…") }, { menu = false; filtros = true })
                            HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            DropdownMenuItem({ Text("Pastas e etiquetas") }, { menu = false; act.abrir(Tela.Pastas) })
                            DropdownMenuItem({ Text("Lixeira") }, { menu = false; act.abrir(Tela.Lixeira) })
                            DropdownMenuItem({ Text("Ajustes") }, { menu = false; act.abrir(Tela.Ajustes) })
                        }
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            AbasEmPilula(aba, abas) { aba = it }
            // Filtros ativos aparecem só quando existem (um toque tira o filtro).
            val ativos = buildList {
                if (soHoje) add("Hoje" to { soHoje = false })
                pastas.firstOrNull { it.id == pasta }?.let { p -> add(p.name to { pasta = null }) }
                if (soFixados) add("Fixados" to { soFixados = false })
            }
            AnimatedVisibility(ativos.isNotEmpty() && (aba == "texto" || aba == "midia")) {
                Row(Modifier.padding(start = 20.dp, top = 4.dp)) { ativos.forEach { (r, tirar) -> Pilula("$r  ✕", true) { tirar() } } }
            }
            Crossfade(aba, label = "aba") { a ->
                val lista = itens
                when {
                    lista == null -> Box(Modifier.fillMaxSize())
                    lista.isEmpty() -> Vazio(a)
                    a == "midia" -> LazyVerticalGrid(
                        GridCells.Adaptive(112.dp), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(lista, key = { it.id }) { QuadradoDeMidia(it, Modifier.animateItem()) { act.abrir(Tela.Midia(it.id)) } }
                    }
                    else -> LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 48.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(lista, key = { it.id }) { i ->
                            if (i.ehMidia) LinhaDeMidia(i, Modifier.animateItem(), { acoesDe = i }) { act.abrir(Tela.Midia(i.id)) }
                            else LinhaDeTexto(i, Modifier.animateItem(), { acoesDe = i }) { act.abrir(Tela.Texto(i.id)) }
                        }
                    }
                }
            }
        }
    }

    if (novaNota) {
        var t by remember { mutableStateOf("") }
        val destino = aba.takeIf { it != "texto" && it != "midia" }
        AlertDialog(
            onDismissRequest = { novaNota = false },
            title = { Text("Nova nota") },
            text = { OutlinedTextField(t, { t = it }, minLines = 4, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) },
            confirmButton = { TextButton(enabled = t.isNotBlank(), onClick = { novaNota = false; escopo.launch { repo.salvarTexto(t, app.toryu.plumanote.data.Origem.MANUAL, aba = destino) } }) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { novaNota = false }) { Text("Cancelar") } },
        )
    }

    if (filtros) ModalBottomSheet({ filtros = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text("Filtrar", style = MaterialTheme.typography.titleMedium)
            Titulo("Quando")
            Row { Pilula("Tudo", !soHoje) { soHoje = false }; Pilula("Hoje", soHoje) { soHoje = true } }
            Titulo("Pasta")
            androidx.compose.foundation.layout.FlowRow {
                Pilula("Todas", pasta == null) { pasta = null }
                pastas.forEach { p -> Pilula("${p.name} · ${p.total}", pasta == p.id) { pasta = p.id } }
            }
            Titulo("Outros")
            Pilula("Só fixados", soFixados) { soFixados = !soFixados }
        }
    }

    acoesDe?.let { item -> FolhaDeAcoes(item, abas) { acoesDe = null } }
}

/** Abas em pílulas: Texto, Mídia e as abas criadas pelo usuário (criadas no painel da bolha ou aqui). */
@Composable
private fun AbasEmPilula(atual: String, abas: List<Aba>, aoEscolher: (String) -> Unit) {
    var criando by remember { mutableStateOf(false) }
    val escopo = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)) {
        Pilula("Texto", atual == "texto") { aoEscolher("texto") }
        Pilula("Mídia", atual == "midia") { aoEscolher("midia") }
        abas.forEach { a -> Pilula(a.name, atual == a.id) { aoEscolher(a.id) } }
        Pilula("+", false) { criando = true }
    }
    if (criando) {
        var nome by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { criando = false },
            title = { Text("Nova aba") },
            text = { OutlinedTextField(nome, { nome = it }, singleLine = true, placeholder = { Text("ex.: Japonês") }, shape = RoundedCornerShape(16.dp)) },
            confirmButton = { TextButton(enabled = nome.isNotBlank(), onClick = { criando = false; escopo.launch { repo.criarAba(nome)?.let { aoEscolher(it.id) } } }) { Text("Criar") } },
            dismissButton = { TextButton(onClick = { criando = false }) { Text("Cancelar") } },
        )
    }
}

/** Ações de um item, numa folha arredondada que sobe de baixo (toque longo na lista). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolhaDeAcoes(item: Item, abas: List<Aba>, aoFechar: () -> Unit) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    var mover by remember { mutableStateOf(false) }
    ModalBottomSheet(aoFechar) {
        Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 28.dp)) {
            Text(
                item.title ?: RegrasDeTexto.resumo(item.body.ifBlank { if (item.ehMidia) "Mídia" else "" }, 60),
                style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(12.dp),
            )
            if (!mover) {
                // 1.4: primeira ação do toque longo: manda o item para o app Grok (ou para a escolha de app).
                Acao("Enviar ao assistente") { EnviarAoAssistente.enviar(ctx, item, repo.arquivo(item.filePath)); aoFechar() }
                Acao(if (item.pinned) "Desafixar" else "Fixar no topo") { escopo.launch { repo.fixar(item.id, !item.pinned) }; aoFechar() }
                Acao("Copiar") {
                    if (item.ehMidia) repo.arquivo(item.filePath)?.let { copiarMidia(ctx, it) } else copiar(ctx, item.body)
                    toast(ctx, "Copiado"); aoFechar()
                }
                Acao("Compartilhar") {
                    if (item.ehMidia) repo.arquivo(item.filePath)?.let { compartilharArquivo(ctx, it, item.mime ?: "image/*") } else compartilharTexto(ctx, item.body)
                    aoFechar()
                }
                Acao("Mover para aba…") { mover = true }
                Acao("Mandar para a lixeira") { escopo.launch { repo.paraLixeira(listOf(item.id)) }; toast(ctx, "Foi para a lixeira (30 dias para desfazer)"); aoFechar() }
            } else {
                Acao((if (item.tabId == null) "✓ " else "") + if (item.ehMidia) "Mídia" else "Texto") { escopo.launch { repo.moverParaAba(item.id, null) }; aoFechar() }
                abas.forEach { a -> Acao((if (item.tabId == a.id) "✓ " else "") + a.name) { escopo.launch { repo.moverParaAba(item.id, a.id) }; aoFechar() } }
                if (abas.isEmpty()) Dica("Crie abas no + ao lado de Mídia, ou no painel da bolha.")
            }
        }
    }
}

@Composable
private fun Acao(rotulo: String, aoTocar: () -> Unit) {
    Text(
        rotulo, style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = aoTocar).padding(horizontal = 16.dp, vertical = 14.dp),
    )
}

@Composable
private fun Vazio(aba: String) {
    Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            androidx.compose.ui.res.painterResource(R.drawable.ic_pena), null,
            Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            when (aba) { "texto" -> "Nada em Texto ainda"; "midia" -> "Nada em Mídia ainda"; else -> "Aba vazia" },
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (aba == "texto" || aba == "midia") "Compartilhe algo de qualquer app, selecione um texto e toque em “Salvar” (ou “Pluma” no menu), ou use a bolha."
            else "Segure um item e escolha “Mover para aba…”.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

/** Um cartão de texto: resumo, hora discreta e, só se houver, a cor e o fixado. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinhaDeTexto(item: Item, modifier: Modifier = Modifier, aoSegurar: (() -> Unit)? = null, aoTocar: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(corDoCartao())
            .combinedClickable(onLongClick = aoSegurar, onClick = aoTocar).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            val titulo = item.title ?: RegrasDeTexto.resumo(item.body, 60)
            Text(titulo, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            if (item.body.length > titulo.length || item.title != null)
                Text(item.body, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(quando(item.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (item.pinned) Icon(Icons.Outlined.Star, "Fixado", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                if (temCor(item.color)) { Spacer(Modifier.width(6.dp)); PontoDeCor(item.color) }
            }
        }
    }
}

/** Mídia dentro de uma aba do usuário: miniatura + legenda, no mesmo cartão dos textos. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinhaDeMidia(item: Item, modifier: Modifier = Modifier, aoSegurar: (() -> Unit)? = null, aoTocar: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(corDoCartao())
            .combinedClickable(onLongClick = aoSegurar, onClick = aoTocar).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Miniatura(item, Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)), 168)
        Spacer(Modifier.width(14.dp))
        Text(
            item.body.ifBlank { if (item.type == Tipo.VIDEO) "Vídeo · ${duracao(item.durationMs)}" else "Imagem" },
            Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
        )
        Text(quando(item.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
    }
}

/** Um quadrado da grade de Mídia. Segurar mostra as notas escondidas; tocar abre a ficha. */
@Composable
fun QuadradoDeMidia(item: Item, modifier: Modifier = Modifier, aoTocar: () -> Unit) {
    var vendoNotas by remember { mutableStateOf(false) }
    Box(
        modifier.aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .segurarParaVer({ vendoNotas = it && item.hasHiddenNote }, aoTocar),
    ) {
        Miniatura(item, Modifier.fillMaxSize())
        if (item.type == Tipo.VIDEO) Row(
            Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.PlayArrow, "Vídeo", Modifier.size(12.dp), tint = Color.White)
            Text(duracao(item.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
        if (item.pinned) Icon(Icons.Outlined.Star, "Fixado", Modifier.align(Alignment.TopStart).padding(6.dp).size(16.dp), tint = Color.White)
        // Pontinho discreto: tem nota escondida (a nota em si só aparece segurando).
        if (item.hasHiddenNote) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(8.dp).clip(CircleShape).background(Cores.laranja))
        if (vendoNotas) {
            // Só carrega a nota quando o dedo segura (a grade não abre um fluxo por quadrado).
            val anotacao by remember(item.id) { repo.dao.observarAnotacao(item.id) }.collectAsState(initial = null)
            NotasPorCima(anotacao?.body?.ifBlank { null } ?: if (anotacao?.strokesPath != null) "✎ desenho: abra para ver" else "", emptyList(), compacto = true)
        }
    }
}
