package app.toryu.plumanote.japones

import app.toryu.plumanote.logic.RegrasDeTexto
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await

/**
 * 1.4: tradução japonês → português no aparelho (Google ML Kit Translation).
 * O ML Kit traduz passando pelo inglês (que já vem embutido), então precisa de dois modelos:
 * japonês e português (os dois sentidos com o inglês, ~110 MB no aparelho), baixados uma vez quando o usuário pede.
 * Depois disso a tradução funciona sem internet. O ML Kit só traz "pt" (sem separar pt-BR).
 */
object TradutorJapones {
    /** Espaço ocupado pelos modelos ja↔en e pt↔en depois de baixados (medido no emulador: 107 MB). */
    const val TAMANHO_MB = 110
    private val opcoes = TranslatorOptions.Builder()
        .setSourceLanguage(TranslateLanguage.JAPANESE)
        .setTargetLanguage(TranslateLanguage.PORTUGUESE)
        .build()
    private val tradutor by lazy { Translation.getClient(opcoes) }

    /** Os dois modelos (ja e pt) já estão no aparelho? */
    suspend fun pronto(): Boolean {
        val baixados = RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel::class.java).await()
        val codigos = baixados.map { it.language }.toSet()
        return TranslateLanguage.JAPANESE in codigos && TranslateLanguage.PORTUGUESE in codigos
    }

    suspend fun baixar() {
        tradutor.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
    }

    /** Traduz só as linhas com japonês, uma a uma (o resto do texto não é mexido). */
    suspend fun traduzir(texto: String): String {
        val linhas = texto.lines().filter { RegrasDeTexto.temJapones(it) }
        return linhas.map { tradutor.translate(it).await() }.joinToString("\n")
    }
}
