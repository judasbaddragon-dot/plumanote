package app.toryu.plumanote.baixar

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/**
 * Junta vídeo e áudio baixados separados (ou troca o "envelope" de um arquivo) com o MediaMuxer
 * do próprio Android: sem ffmpeg e sem recodificar, então é rápido e não perde qualidade.
 * H.264/H.265/AV1 + AAC viram MP4; VP8/VP9 + Opus/Vorbis viram WebM.
 */
object Juntador {

    data class Faixa(val arquivo: File, val video: Boolean)

    /** Escolhe o envelope a partir dos codecs. null = o MediaMuxer não sabe guardar essa combinação. */
    fun envelope(mimes: List<String>): Int? {
        val mp4 = setOf("video/avc", "video/hevc", "video/mp4v-es", "video/av01", "video/3gpp", "audio/mp4a-latm")
        val webm = setOf("video/x-vnd.on2.vp8", "video/x-vnd.on2.vp9", "audio/opus", "audio/vorbis")
        return when {
            mimes.all { it in mp4 } -> MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            mimes.all { it in webm } -> MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
            else -> null
        }
    }

    /**
     * Copia para [saida] a faixa de vídeo e/ou de áudio de cada arquivo de [faixas].
     * Ex.: juntar(video.mp4 [só vídeo], audio.m4a [só áudio]) ou extrair só o áudio de um MP4.
     * Devolve o MIME do resultado.
     */
    fun juntar(faixas: List<Faixa>, saida: File, querVideo: Boolean = true): String {
        val fontes = mutableListOf<Pair<MediaExtractor, Int>>()
        val formatos = mutableListOf<MediaFormat>()
        try {
            var temVideo = false; var temAudio = false
            for (f in faixas) {
                val ex = MediaExtractor().apply { setDataSource(f.arquivo.path) }
                for (i in 0 until ex.trackCount) {
                    val fmt = ex.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    val ehVideo = mime.startsWith("video/")
                    val ehAudio = mime.startsWith("audio/")
                    if (ehVideo && querVideo && f.video && !temVideo) { ex.selectTrack(i); fontes += ex to i; formatos += fmt; temVideo = true }
                    else if (ehAudio && !temAudio) { ex.selectTrack(i); fontes += ex to i; formatos += fmt; temAudio = true }
                }
                if (fontes.none { it.first === ex }) ex.release()
            }
            require(fontes.isNotEmpty()) { "nenhuma faixa para juntar" }
            val mimes = formatos.map { it.getString(MediaFormat.KEY_MIME).orEmpty() }
            val env = envelope(mimes) ?: error("combinação não suportada: $mimes")
            val muxer = MediaMuxer(saida.path, env)
            try {
                formatos.firstOrNull { it.getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }?.let { v ->
                    if (v.containsKey(MediaFormat.KEY_ROTATION)) muxer.setOrientationHint(v.getInteger(MediaFormat.KEY_ROTATION))
                }
                val destinos = formatos.map { muxer.addTrack(it) }
                muxer.start()
                val tam = formatos.maxOf { if (it.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) it.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0 }
                val buf = ByteBuffer.allocateDirect(maxOf(tam, 4 * 1024 * 1024))
                val info = MediaCodec.BufferInfo()
                // Cada extrator de arquivo separado avança sozinho; intercalamos pelo horário de cada amostra.
                val porExtrator = fontes.mapIndexed { idx, (ex, faixa) -> Triple(ex, faixa, destinos[idx]) }
                val ativos = porExtrator.map { it.first }.distinct().toMutableList()
                while (ativos.isNotEmpty()) {
                    val ex = ativos.minBy { it.sampleTime.let { t -> if (t < 0) Long.MAX_VALUE else t } }
                    val n = ex.readSampleData(buf, 0)
                    if (n < 0) { ativos.remove(ex); continue }
                    val faixa = ex.sampleTrackIndex
                    val destino = porExtrator.firstOrNull { it.first === ex && it.second == faixa }?.third
                    if (destino != null) {
                        info.set(0, n, ex.sampleTime, if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                        muxer.writeSampleData(destino, buf, info)
                    }
                    ex.advance()
                }
                muxer.stop()
            } finally {
                runCatching { muxer.release() }
            }
            val audioSo = formatos.none { it.getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }
            return when (env) {
                MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM -> if (audioSo) "audio/webm" else "video/webm"
                else -> if (audioSo) "audio/mp4" else "video/mp4"
            }
        } finally {
            fontes.map { it.first }.distinct().forEach { runCatching { it.release() } }
        }
    }

    /** O arquivo é MPEG-TS (vem de listas HLS, como no Kick)? Esse precisa ir para MP4. */
    fun ehTs(f: File): Boolean = runCatching {
        f.inputStream().use { val b = ByteArray(189); it.read(b) == 189 && b[0] == 0x47.toByte() && b[188] == 0x47.toByte() }
    }.getOrDefault(false)
}
