package app.toryu.plumanote.baixar

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.R
import app.toryu.plumanote.data.Origem
import app.toryu.plumanote.data.Salvo
import app.toryu.plumanote.logic.RegrasDoBaixador
import app.toryu.plumanote.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Baixador da Pluma (1.3): serviço em primeiro plano que baixa, um por vez, os links de mídia
 * compartilhados com a Pluma. O progresso aparece numa notificação discreta (com "Cancelar").
 *
 * Se não der para baixar, o link é salvo como nota em Texto (nada se perde) e a notificação explica o motivo.
 */
class BaixadorService : Service() {

    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fila = Channel<String>(Channel.UNLIMITED)
    private val pendentes = AtomicInteger(0)
    private val cancelar = AtomicBoolean(false)
    private lateinit var nm: NotificationManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CANAL) == null) {
            nm.createNotificationChannel(NotificationChannel(CANAL, "Downloads da Pluma", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Progresso e resultado dos vídeos e fotos baixados de links."
                setShowBadge(false)
            })
        }
        escopo.launch { for (url in fila) { processar(url); if (pendentes.decrementAndGet() == 0) terminar() } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ultimoInicio = startId
        ServiceCompat.startForeground(this, ID_PROGRESSO, atual ?: notificacao("Preparando…", null, -1), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        when (intent?.action) {
            ACAO_CANCELAR -> cancelar.set(true)
            else -> intent?.getStringExtra(EXTRA_URL)?.let { pendentes.incrementAndGet(); fila.trySend(it) }
        }
        if (pendentes.get() == 0) terminar()
        return START_NOT_STICKY
    }

    @Volatile private var ultimoInicio = 0
    @Volatile private var atual: android.app.Notification? = null

    /** Fila vazia: sai do primeiro plano. Se outro link chegou nesse meio-tempo, o serviço continua. */
    private fun terminar() {
        atual = null
        if (stopSelfResult(ultimoInicio)) ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() { escopo.cancel(); super.onDestroy() }

    // ------------------------------------------------------------------ Um download

    private suspend fun processar(url: String) {
        cancelar.set(false)
        val app = application as PlumaApp
        val ajustes = app.ajustes
        val link = RegrasDoBaixador.detectar(url)
        val nome = link?.plataforma?.rotulo ?: "link"
        val trabalho = File(cacheDir, "baixar/${UUID.randomUUID()}").apply { mkdirs() }
        try {
            if (MotorYtDlp.wheel(this) == null) mostrar("Preparando o baixador (só na primeira vez)…", nome, -1)
            else mostrar("Baixando do $nome…", null, -1)
            var ultimo = 0L
            val ouvinte = object : MotorYtDlp.Ouvinte {
                override fun progresso(baixado: Long, total: Long) {
                    val agora = System.currentTimeMillis()
                    if (agora - ultimo < 700) return
                    ultimo = agora
                    mostrar("Baixando do $nome…", RegrasDoBaixador.textoDoProgresso(baixado, total), RegrasDoBaixador.porcentagem(baixado, total))
                }
                override fun cancelado() = cancelar.get()
            }
            val formato = RegrasDoBaixador.formato(ajustes.qualidadeDownload, ajustes.soAudio)
            val r = CofreDeCookies(this).comArquivoTemporario { cookies ->
                MotorYtDlp.baixar(this, url, trabalho, formato, cookies, ouvinte)
            }
            if (!r.getBoolean("ok")) {
                val erro = r.optString("erro")
                if (!r.optBoolean("cancelado") && RegrasDoBaixador.talvezSejaFoto(erro) && tentarFoto(url, trabalho, nome)) return
                falhou(url, if (r.optBoolean("cancelado")) "download cancelado" else RegrasDoBaixador.motivo(erro))
                return
            }
            mostrar("Guardando em Mídia…", null, -1)
            val (arquivo, mime) = montar(r, trabalho, ajustes.soAudio)
            val corpo = listOf(r.optString("titulo"), url).filter { it.isNotBlank() }.joinToString("\n")
            val capa = r.optString("capa").takeIf { it.isNotBlank() }?.let { File(it) }
            when (val s = app.repo.salvarArquivoBaixado(arquivo, mime, corpo, capa)) {
                is Salvo.Novo -> avisar("Salvo em Mídia ✓", r.optString("titulo").ifBlank { nome })
                is Salvo.JaExistia -> avisar("Já estava em Mídia", r.optString("titulo").ifBlank { nome })
                is Salvo.Erro -> falhou(url, "não consegui guardar o arquivo (${s.motivo})")
            }
        } catch (e: Throwable) {
            android.util.Log.w("PlumaNote", "download falhou", e)
            falhou(url, RegrasDoBaixador.motivo(e.message))
        } finally {
            trabalho.deleteRecursively()
        }
    }

    /**
     * Junta as partes baixadas num arquivo só, quando preciso:
     * vídeo + áudio separados (YouTube) → MP4/WebM; HLS (.ts) → MP4; só áudio de um vídeo → M4A.
     */
    private fun montar(r: JSONObject, pasta: File, soAudio: Boolean): Pair<File, String> {
        val partes = r.getJSONArray("partes")
        val lista = (0 until partes.length()).map { partes.getJSONObject(it) }
        val arquivos = lista.map { File(it.getString("arquivo")) }.filter { it.exists() }
        require(arquivos.isNotEmpty()) { "nada foi baixado" }
        val saida = File(pasta, "pronto")
        fun temVideo(o: JSONObject) = o.optString("vcodec").let { it.isNotBlank() && it != "none" }
        return when {
            arquivos.size > 1 -> {
                val faixas = lista.zip(arquivos).map { (o, f) -> Juntador.Faixa(f, temVideo(o)) }
                val mime = Juntador.juntar(faixas, saida, querVideo = !soAudio)
                saida to mime
            }
            soAudio && lista.first().let(::temVideo) -> {
                // O site só tinha vídeo com som (ex.: X): fica só a faixa de áudio.
                val mime = Juntador.juntar(listOf(Juntador.Faixa(arquivos[0], false)), saida, querVideo = false)
                saida to mime
            }
            Juntador.ehTs(arquivos[0]) || RegrasDoBaixador.precisaReempacotar(lista.first().optString("protocolo")) -> {
                val mime = Juntador.juntar(listOf(Juntador.Faixa(arquivos[0], true)), saida)
                saida to mime
            }
            else -> {
                val o = lista.first()
                val ext = o.optString("ext").lowercase()
                val mime = when {
                    !temVideo(o) && ext in setOf("m4a", "mp4", "aac") -> "audio/mp4"
                    !temVideo(o) && ext in setOf("webm", "opus") -> "audio/webm"
                    !temVideo(o) && ext == "mp3" -> "audio/mpeg"
                    ext == "webm" -> "video/webm"
                    ext in setOf("jpg", "jpeg") -> "image/jpeg"
                    ext == "png" -> "image/png"
                    ext == "webp" -> "image/webp"
                    else -> "video/mp4"
                }
                arquivos[0] to mime
            }
        }
    }

    /** Post só de foto: baixa a imagem da prévia pública da página. */
    private suspend fun tentarFoto(url: String, pasta: File, nome: String): Boolean {
        val r = runCatching { MotorYtDlp.fotoDaPagina(this, url, pasta) }.getOrNull() ?: return false
        if (!r.optBoolean("ok")) return false
        val f = File(r.getString("arquivo"))
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        // Foto de perfil ou ícone pequeno não conta como "a foto do post".
        if (o.outWidth < 320 || o.outHeight < 320 || o.outMimeType == null) return false
        val corpo = listOf(r.optString("titulo"), url).filter { it.isNotBlank() }.joinToString("\n")
        return when ((application as PlumaApp).repo.salvarArquivoBaixado(f, o.outMimeType, corpo, null)) {
            is Salvo.Novo -> { avisar("Foto salva em Mídia ✓", nome); true }
            is Salvo.JaExistia -> { avisar("Já estava em Mídia", nome); true }
            else -> false
        }
    }

    private suspend fun falhou(url: String, motivo: String) {
        (application as PlumaApp).repo.salvarTexto(url, Origem.SHARE)
        avisar("Não deu para baixar — salvei o link em Texto", motivo.replaceFirstChar { it.uppercase() })
    }

    // ------------------------------------------------------------------ Notificações

    private fun abrirApp() = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    private fun notificacao(titulo: String, texto: String?, pct: Int) = NotificationCompat.Builder(this, CANAL)
        .setSmallIcon(R.drawable.ic_pena)
        .setContentTitle(titulo)
        .setContentText(texto)
        .setOnlyAlertOnce(true)
        .setOngoing(true)
        .setSilent(true)
        .setContentIntent(abrirApp())
        .setProgress(100, pct.coerceAtLeast(0), pct < 0)
        .addAction(0, "Cancelar", PendingIntent.getService(this, 2, Intent(this, BaixadorService::class.java).setAction(ACAO_CANCELAR), PendingIntent.FLAG_IMMUTABLE))
        .build()

    private fun mostrar(titulo: String, texto: String?, pct: Int) {
        val n = notificacao(titulo, texto, pct)
        atual = n
        runCatching { nm.notify(ID_PROGRESSO, n) }
    }

    /** Resultado: notificação curta, que some sozinha. */
    private fun avisar(titulo: String, texto: String) {
        val n = NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_pena)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setAutoCancel(true)
            .setSilent(true)
            .setTimeoutAfter(15_000)
            .setContentIntent(abrirApp())
            .build()
        runCatching { nm.notify(ID_RESULTADO.getAndIncrement(), n) }
    }

    companion object {
        private const val CANAL = "downloads"
        private const val ID_PROGRESSO = 31
        private val ID_RESULTADO = AtomicInteger(4000)
        private const val EXTRA_URL = "url"
        private const val ACAO_CANCELAR = "cancelar"

        fun enfileirar(ctx: Context, url: String) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, BaixadorService::class.java).putExtra(EXTRA_URL, url))
        }
    }
}
