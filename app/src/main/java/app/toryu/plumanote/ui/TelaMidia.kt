package app.toryu.plumanote.ui

import app.toryu.plumanote.assistente.EnviarAoAssistente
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
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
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
            BarraDeFicha(
                act, atual,
                buildList {
                    add((if (atual.hasHiddenNote) "Editar notas" else "Escrever ou desenhar nota") to { act.abrir(Tela.EditorDeNotas(id)) })
                    add("Copiar" to { repo.arquivo(atual.filePath)?.let { f -> copiarMidia(ctx, f); toast(ctx, "Copiado") }; Unit })
                    add("Compartilhar" to { repo.arquivo(atual.filePath)?.let { compartilharArquivo(ctx, it, atual.mime ?: "image/*") }; Unit })
                    add("Enviar ao assistente" to { EnviarAoAssistente.enviar(ctx, atual, repo.arquivo(atual.filePath)); Unit })
                    atual.linkedItemId?.let { l -> add("Ver texto ligado" to { act.abrir(Tela.Texto(l)) }) }
                    if (RegrasDeTexto.temJapones(corpo)) add("Exportar para cartões (CSV)" to { exportarCartoes(act, listOf(corpo)) })
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            val proporcao = if ((atual.width ?: 0) > 0 && (atual.height ?: 0) > 0) atual.width!!.toFloat() / atual.height!! else 1f
            val player = if (atual.type == Tipo.VIDEO) lembrarPlayer(atual) else null
            Box(Modifier.fillMaxWidth().heightIn(max = 560.dp), contentAlignment = Alignment.Center) {
                // O Box tem a mesma proporção da mídia: assim os traços (0..1) caem no lugar certo.
                Box(Modifier.aspectRatio(proporcao.coerceIn(0.2f, 5f), matchHeightConstraintsFirst = proporcao < 1f).clip(RoundedCornerShape(24.dp))) {
                    if (player != null) SuperficieDoVideo(player, if (atual.mime?.startsWith("audio/") == true) repo.arquivo(atual.thumbPath) else null) { vendoNotas = it && atual.hasHiddenNote }
                    else ImagemComZoom(atual, { vendoNotas = it && atual.hasHiddenNote })
                    if (vendoNotas) NotasPorCima(anotacao?.body ?: "", tracos)
                }
            }
            if (player != null) ControlesDoVideo(player, atual)
            val tamanho = atual.byteSize?.let { b -> if (b > 1_000_000) "%.1f MB".format(b / 1_000_000.0) else "${b / 1000} KB" } ?: ""
            Dica(
                (if (atual.hasHiddenNote) "Segure para ver as notas · " else "") +
                    "${Origem.rotulo(atual.source)} · ${quando(atual.createdAt)} · $tamanho" + if (atual.type == Tipo.VIDEO) " · ${duracao(atual.durationMs)}" else "",
            )
            Spacer(Modifier.height(12.dp))
            TextField(
                corpo, { corpo = it }, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)), minLines = 2,
                placeholder = { Text("Texto da mídia (OCR ou legenda)") },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = corDoCartao(), unfocusedContainerColor = corDoCartao(),
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            // 1.4: texto da mídia (OCR) com japonês → romaji e tradução.
            SecaoJapones(atual.id, atual.body)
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
private fun SuperficieDoVideo(player: ExoPlayer, capa: java.io.File? = null, aoSegurar: (Boolean) -> Unit) {
    var tocando by remember { mutableStateOf(false) }
    LaunchedEffect(player) { while (true) { tocando = player.isPlaying; delay(250) } }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView({ PlayerView(it).apply { useController = false; this.player = player } }, Modifier.fillMaxSize())
        // 1.3: só áudio (baixado) não tem imagem; mostra a capa do vídeo de origem.
        if (capa != null) AsyncImage(capa, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
        Box(
            Modifier.fillMaxSize().segurarParaVer(
                { s -> if (s) player.pause(); aoSegurar(s) },
                aoTocar = { if (player.isPlaying) player.pause() else player.play() },
            ),
        )
        if (!tocando) Icon(
            Icons.Outlined.PlayArrow, "Tocar",
            Modifier.align(Alignment.Center).size(64.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)).padding(14.dp),
            tint = Color.White,
        )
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
