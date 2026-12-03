package app.toryu.plumanote.ui

import androidx.annotation.OptIn as OptInMedia3
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import app.toryu.plumanote.data.Item
import app.toryu.plumanote.data.Origem
import app.toryu.plumanote.data.Tipo
import app.toryu.plumanote.logic.RegrasDeTexto
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Ficha de uma mídia (seção 7.5). A mídia aparece LIMPA; segurar mostra as notas
 * (texto e desenho) por cima, e soltar esconde de novo (seção 8.3).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaMidia(act: MainActivity, id: String) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val item by remember(id) { repo.dao.observarItem(id) }.collectAsState(initial = null)
    val atual = item ?: return
    val anotacao by remember(id) { repo.dao.observarAnotacao(id) }.collectAsState(initial = null)
    val tracos = remember(anotacao) { repo.lerTracos(anotacao) }
    var vendoNotas by remember { mutableStateOf(false) }
    var corpo by remember(id) { mutableStateOf(atual.body) }
    LaunchedEffect(corpo) { if (corpo != atual.body) { delay(600); repo.editarTexto(id, corpo) } }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(if (atual.type == Tipo.VIDEO) "Vídeo" else "Mídia") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = { IconButton(onClick = { act.voltar() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = {
                    TextButton(onClick = { escopo.launch { repo.fixar(id, !atual.pinned) } }) { Text(if (atual.pinned) "📌 fixado" else "📌 fixar") }
                    IconButton(onClick = { repo.arquivo(atual.filePath)?.let { compartilharArquivo(ctx, it, atual.mime ?: "image/*") } }) { Icon(Icons.Filled.Share, "Compartilhar") }
                    IconButton(onClick = {
                        escopo.launch { repo.paraLixeira(listOf(id)) }
                        toast(ctx, "Foi para a lixeira (dá para desfazer lá por 30 dias)")
                        act.voltar()
                    }) { Icon(Icons.Filled.Delete, "Mandar para a lixeira") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            val proporcao = if ((atual.width ?: 0) > 0 && (atual.height ?: 0) > 0) atual.width!!.toFloat() / atual.height!! else 1f
            val player = if (atual.type == Tipo.VIDEO) lembrarPlayer(atual) else null
            Box(Modifier.fillMaxWidth().heightIn(max = 560.dp), contentAlignment = Alignment.Center) {
                // O Box tem a mesma proporção da mídia: assim os traços (0..1) caem no lugar certo.
                Box(Modifier.aspectRatio(proporcao.coerceIn(0.2f, 5f), matchHeightConstraintsFirst = proporcao < 1f)) {
                    if (player != null) SuperficieDoVideo(player) { vendoNotas = it && atual.hasHiddenNote }
                    else ImagemComZoom(atual, { vendoNotas = it && atual.hasHiddenNote })
                    if (vendoNotas) NotasPorCima(anotacao?.body ?: "", tracos)
                }
            }
            if (player != null) ControlesDoVideo(player, atual)
            Dica(if (atual.hasHiddenNote) "Segure a mídia para ver as notas · pinça para zoom" else "Sem notas. Toque em “Notas” para escrever ou desenhar.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { act.abrir(Tela.EditorDeNotas(id)) }) { Text(if (atual.hasHiddenNote) "✎ Editar notas" else "✎ Notas") }
                TextButton(onClick = { repo.arquivo(atual.filePath)?.let { f -> copiarMidia(ctx, f); toast(ctx, "Copiado") } }) { Text("Copiar") }
                atual.linkedItemId?.let { l -> TextButton(onClick = { act.abrir(Tela.Texto(l)) }) { Text("ver texto ligado") } }
            }
            val tamanho = atual.byteSize?.let { b -> if (b > 1_000_000) "%.1f MB".format(b / 1_000_000.0) else "${b / 1000} KB" } ?: ""
            Dica("origem: ${Origem.rotulo(atual.source)}  ·  ${quando(atual.createdAt)}  ·  $tamanho" + if (atual.type == Tipo.VIDEO) "  ·  ${duracao(atual.durationMs)}" else "")

            Titulo("Texto da mídia (OCR ou legenda)")
            OutlinedTextField(corpo, { corpo = it }, modifier = Modifier.fillMaxWidth(), minLines = 2, placeholder = { Text("sem texto") })
            if (RegrasDeTexto.temJapones(corpo)) TextButton(onClick = { exportarCartoes(act, listOf(corpo)) }) { Text("Exportar para cartões (CSV)") }
            Organizacao(atual)
            Folga()
        }
    }
}

/** Imagem com pinça para zoom e arrastar; segurar mostra as notas. */
@Composable
private fun ImagemComZoom(item: Item, aoSegurar: (Boolean) -> Unit) {
    var escala by remember { mutableFloatStateOf(1f) }
    var deslocamento by remember { mutableStateOf(Offset.Zero) }
    val estado = rememberTransformableState { zoom, pan, _ ->
        escala = (escala * zoom).coerceIn(1f, 5f)
        deslocamento = if (escala == 1f) Offset.Zero else deslocamento + pan
    }
    Box(
        Modifier.fillMaxSize()
            .segurarParaVer(aoSegurar, aoTocar = { if (escala > 1f) { escala = 1f; deslocamento = Offset.Zero } else escala = 2.5f })
            .transformable(estado),
    ) {
        AsyncImage(
            repo.arquivo(item.filePath), null, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = escala; scaleY = escala; translationX = deslocamento.x; translationY = deslocamento.y },
        )
    }
}

/** Cria (e libera ao sair) o ExoPlayer de um vídeo local. Nada vai para a internet. */
@OptInMedia3(UnstableApi::class)
@Composable
private fun lembrarPlayer(item: Item): ExoPlayer {
    val ctx = LocalContext.current
    val player = remember(item.id) {
        ExoPlayer.Builder(ctx).build().apply { setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(repo.arquivo(item.filePath)))); prepare() }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    return player
}

/** A imagem do vídeo. Tocar = play/pausa; segurar = pausa e mostra as notas. */
@OptInMedia3(UnstableApi::class)
@Composable
private fun SuperficieDoVideo(player: ExoPlayer, aoSegurar: (Boolean) -> Unit) {
    var tocando by remember { mutableStateOf(false) }
    LaunchedEffect(player) { while (true) { tocando = player.isPlaying; delay(250) } }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView({ PlayerView(it).apply { useController = false; this.player = player } }, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().segurarParaVer(
                { s -> if (s) player.pause(); aoSegurar(s) },
                aoTocar = { if (player.isPlaying) player.pause() else player.play() },
            ),
        )
        if (!tocando) Text("▶", Modifier.align(Alignment.Center), fontSize = 42.sp, color = Color.White.copy(alpha = 0.8f))
    }
}

/** Barra de posição do vídeo, com o tempo atual e o total. */
@Composable
private fun ControlesDoVideo(player: ExoPlayer, item: Item) {
    var posicao by remember { mutableLongStateOf(0L) }
    LaunchedEffect(player) { while (true) { posicao = player.currentPosition; delay(250) } }
    val total = (item.durationMs ?: player.duration).coerceAtLeast(1L)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(duracao(posicao), fontSize = 11.sp)
        Slider((posicao.toFloat() / total).coerceIn(0f, 1f), { f -> player.seekTo((f * total).toLong()); posicao = (f * total).toLong() }, Modifier.weight(1f).padding(horizontal = 8.dp))
        Text(duracao(total), fontSize = 11.sp)
    }
}
