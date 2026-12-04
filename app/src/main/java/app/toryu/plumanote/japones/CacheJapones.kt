package app.toryu.plumanote.japones

import android.content.Context
import app.toryu.plumanote.logic.RegrasDeTexto
import org.json.JSONObject
import java.io.File

/**
 * 1.4: guarda o romaji e a tradução de cada item, para não refazer a cada toque.
 * Um arquivo pequeno por item (files/japones/cache/<id>.json), com o hash do texto:
 * se o texto for editado, o hash muda e o resultado é refeito.
 */
object CacheJapones {
    /** Sobe quando a romanização muda (o cache antigo é refeito). */
    private const val VERSAO = 2

    data class Resultado(val romaji: String?, val traducao: String?)

    private fun arquivo(ctx: Context, id: String) = File(File(ctx.filesDir, "japones/cache").apply { mkdirs() }, "${id.filter { it.isLetterOrDigit() || it == '-' }}.json")

    fun ler(ctx: Context, id: String, texto: String): Resultado? = runCatching {
        val f = arquivo(ctx, id)
        if (!f.isFile) return null
        val j = JSONObject(f.readText())
        if (j.optString("hash") != RegrasDeTexto.hash(texto) || j.optInt("v") != VERSAO) return null
        Resultado(j.optString("romaji").ifEmpty { null }, j.optString("traducao").ifEmpty { null })
    }.getOrNull()

    fun gravar(ctx: Context, id: String, texto: String, r: Resultado) {
        runCatching {
            val j = JSONObject().put("v", VERSAO).put("hash", RegrasDeTexto.hash(texto)).put("romaji", r.romaji ?: "").put("traducao", r.traducao ?: "")
            arquivo(ctx, id).writeText(j.toString())
        }
    }
}
