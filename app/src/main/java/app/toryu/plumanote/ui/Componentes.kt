package app.toryu.plumanote.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.data.Item
import app.toryu.plumanote.data.PASTA_SOLTO
import app.toryu.plumanote.data.Traco
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val ptBR: Locale = Locale.forLanguageTag("pt-BR")
val repo get() = PlumaApp.instancia.repo

/** "14:32" para hoje, "3 dez 14:32" para outros dias. */
fun quando(ms: Long): String {
    val z = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    return if (z.toLocalDate() == LocalDate.now()) z.format(DateTimeFormatter.ofPattern("HH:mm", ptBR))
    else z.format(DateTimeFormatter.ofPattern("d MMM HH:mm", ptBR)).replace(".", "")
}

/** 83500 ms → "1:23". */
fun duracao(ms: Long?): String {
    val s = (ms ?: 0) / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

fun toast(ctx: Context, s: String) = Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()

fun copiar(ctx: Context, texto: String) {
    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("PlumaNote", texto))
}

/**
 * Põe uma mídia guardada de volta na área de transferência (via FileProvider),
 * para colar em outro app. Ideia reaproveitada do antigo app Guarda.
 */
fun copiarMidia(ctx: Context, arquivo: File) {
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.arquivos", arquivo)
    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newUri(ctx.contentResolver, "PlumaNote", uri))
}

/** Abre a folha do Compartilhar com um texto. */
fun compartilharTexto(ctx: Context, texto: String) {
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), null))
}

/** Compartilha um arquivo do app (mídia ou CSV) pelo FileProvider. */
fun compartilharArquivo(ctx: Context, arquivo: File, mime: String) {
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.arquivos", arquivo)
    val i = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(i, null))
}

@Composable
fun PontoDeCor(cor: Int, tamanho: Int = 10) {
    Box(Modifier.size(tamanho.dp).clip(CircleShape).background(Color(cor)))
}

@Composable
fun Titulo(s: String) {
    Text(s.uppercase(ptBR), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
}

@Composable
fun Dica(s: String) {
    Text(s, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
}

/** Um "chip" simples e leve (sem a borda pesada do Material). */
@Composable
fun Pilula(rotulo: String, selecionado: Boolean, aoTocar: () -> Unit) {
    Text(
        rotulo, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        color = if (selecionado) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(end = 8.dp, bottom = 8.dp).clip(RoundedCornerShape(50))
            .background(if (selecionado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable { aoTocar() }.padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

/**
 * Gesto das notas escondidas (seção 8.3): segurar ≈ 400 ms mostra; soltar esconde.
 * Um toque rápido chama [aoTocar].
 */
fun Modifier.segurarParaVer(aoMudar: (Boolean) -> Unit, aoTocar: () -> Unit = {}): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val dedo = awaitFirstDown(requireUnconsumed = false)
        val longo = awaitLongPressOrCancellation(dedo.id)
        if (longo == null) {
            // Soltou antes do toque longo (ou arrastou): é um toque comum, se não moveu.
            if (currentEvent.changes.all { !it.pressed }) aoTocar()
            return@awaitEachGesture
        }
        aoMudar(true)
        do { val ev = awaitPointerEvent() } while (ev.changes.any { it.pressed })
        aoMudar(false)
    }
}

/** Desenha os traços (coordenadas de 0 a 1) ocupando o tamanho do Box em que está. */
@Composable
fun DesenhoDosTracos(tracos: List<Traco>, modifier: Modifier = Modifier.fillMaxSize()) {
    Canvas(modifier) {
        tracos.forEach { t ->
            if (t.pontos.isEmpty()) return@forEach
            val p = Path()
            t.pontos.forEachIndexed { i, (x, y) -> if (i == 0) p.moveTo(x * size.width, y * size.height) else p.lineTo(x * size.width, y * size.height) }
            if (t.pontos.size == 1) drawCircle(Color(t.cor), t.espessura * size.width / 2, Offset(t.pontos[0].first * size.width, t.pontos[0].second * size.height))
            else drawPath(p, Color(t.cor), style = Stroke(width = t.espessura * size.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Camada das notas por cima da mídia: os traços e, embaixo, o texto da nota. */
@Composable
fun NotasPorCima(texto: String, tracos: List<Traco>, compacto: Boolean = false) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f))) {
        DesenhoDosTracos(tracos)
        if (texto.isNotBlank()) Text(
            texto, color = Color.White, fontSize = if (compacto) 11.sp else 15.sp, maxLines = if (compacto) 4 else 12, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(alpha = 0.6f)).padding(if (compacto) 4.dp else 12.dp),
        )
    }
}

/** Pasta, cor e etiquetas de um item (seção 5). Usado nas fichas de texto e de mídia. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Organizacao(item: Item) {
    val escopo = rememberCoroutineScope()
    val pastas by repo.dao.observarPastas().collectAsState(initial = emptyList())
    val etiquetas by repo.dao.etiquetasDoItem(item.id).collectAsState(initial = emptyList())
    var novaEtiqueta by remember { mutableStateOf("") }

    Titulo("Pasta")
    FlowRow {
        pastas.forEach { p -> Pilula(p.name, item.folderId == p.id || (p.id == PASTA_SOLTO && pastas.none { it.id == item.folderId })) { escopo.launch { repo.mudarPasta(item.id, p.id) } } }
    }
    Titulo("Cor")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Cores.paleta.forEach { (nome, c) ->
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                    .border(if (item.color == c) 3.dp else 0.dp, if (item.color == c) Color.White else Color.Transparent, CircleShape)
                    .clickable(onClickLabel = nome) { escopo.launch { repo.mudarCor(item.id, c) } },
            )
        }
    }
    Titulo("Etiquetas")
    FlowRow {
        etiquetas.forEach { e -> Pilula("#${e.name}  ✕", false) { escopo.launch { repo.removerEtiqueta(item.id, e.id) } } }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(novaEtiqueta, { novaEtiqueta = it }, singleLine = true, placeholder = { Text("nova etiqueta") }, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        TextButton(enabled = novaEtiqueta.isNotBlank(), onClick = { val n = novaEtiqueta; novaEtiqueta = ""; escopo.launch { repo.adicionarEtiqueta(item.id, n) } }) { Text("Adicionar") }
    }
}

/** Espaço no fim das telas roláveis. */
@Composable
fun Folga() = Column { Spacer(Modifier.height(48.dp)) }
