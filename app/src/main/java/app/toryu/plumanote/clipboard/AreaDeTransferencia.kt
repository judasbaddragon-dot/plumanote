package app.toryu.plumanote.clipboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.data.Origem
import app.toryu.plumanote.data.Salvo
import app.toryu.plumanote.logic.RegrasDeTexto
import java.io.File

/**
 * Tudo sobre a área de transferência num lugar só: ler o que está copiado (a tela principal e
 * o painel da bolha usam isto) e pôr itens do PlumaNote de volta nela para colar em outro app.
 *
 * Regra do Android 10+: só dá para LER com uma janela nossa em foco (o app aberto ou o painel da
 * bolha). ESCREVER pode a qualquer momento.
 */
object AreaDeTransferencia {

    /** Rótulo dos clips que o próprio PlumaNote coloca. Eles não são salvos de novo. */
    const val ROTULO = "PlumaNote"

    /** O que estava copiado, já lido (a leitura precisa acontecer enquanto temos foco). */
    data class Conteudo(val chave: String, val texto: String?, val uri: Uri?, val mime: String?)

    fun ler(ctx: Context): Conteudo? {
        val clip = runCatching { ctx.getSystemService(ClipboardManager::class.java).primaryClip }.getOrNull() ?: return null
        if (clip.itemCount == 0) return null
        if (clip.description?.label?.toString() == ROTULO) return null
        val c = clip.getItemAt(0)
        val uri = c.uri
        val mime = if (uri != null) runCatching { ctx.contentResolver.getType(uri) }.getOrNull() else null
        val texto = c.text?.toString() ?: if (uri == null) runCatching { c.coerceToText(ctx)?.toString() }.getOrNull() else null
        val chave = when {
            uri != null && mime != null && (mime.startsWith("image/") || mime.startsWith("video/")) -> "uri:$uri"
            !texto.isNullOrBlank() -> "txt:" + RegrasDeTexto.hash(texto)
            else -> return null
        }
        return Conteudo(chave, texto, uri, mime)
    }

    /** Salva o conteúdo lido. Mídia vai para Mídia; texto para Texto (ou para a aba [aba]). */
    suspend fun salvar(ctx: Context, c: Conteudo, aba: String? = null): Salvo {
        val app = ctx.applicationContext as PlumaApp
        app.ajustes.ultimoClipboard = c.chave
        return if (c.chave.startsWith("uri:")) app.repo.salvarMidia(c.uri!!, c.mime, Origem.CLIPBOARD)
            .also { s -> if (aba != null && s is Salvo.Novo) app.repo.moverParaAba(s.item.id, aba) }
        else app.repo.salvarTexto(c.texto!!, Origem.CLIPBOARD, aba = aba)
    }

    fun mensagem(s: Salvo): String = when (s) {
        is Salvo.Novo -> if (s.item.ehMidia) "Copiado salvo em Mídia" else "Copiado salvo"
        is Salvo.JaExistia -> "Já estava na Pluma"
        is Salvo.Erro -> "Não foi possível salvar"
    }

    fun copiarTexto(ctx: Context, texto: String) {
        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(ROTULO, texto))
    }

    /** Põe uma mídia guardada na área de transferência (via FileProvider). Devolve o Uri usado. */
    fun copiarMidia(ctx: Context, arquivo: File): Uri {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.arquivos", arquivo)
        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newUri(ctx.contentResolver, ROTULO, uri))
        return uri
    }
}
