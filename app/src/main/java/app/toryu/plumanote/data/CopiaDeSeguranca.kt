package app.toryu.plumanote.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Cópia de segurança local (seção 8.7): um .zip com
 *  - manifest.json  (versão do formato)
 *  - data.json      (itens, pastas, etiquetas, ligações e notas)
 *  - media/, thumbs/, annotations/  (os arquivos)
 * O app nunca envia isso para nuvem nenhuma; o 橙竜さま escolhe onde guardar.
 */
class CopiaDeSeguranca(private val ctx: Context, private val repo: Repositorio) {

    private val dao get() = repo.dao
    private val pastas = listOf("media", "thumbs", "annotations")

    suspend fun exportar(saida: OutputStream) = withContext(Dispatchers.IO) {
        val dados = JSONObject().apply {
            put("items", JSONArray().apply { dao.todosOsItens().forEach { put(itemParaJson(it)) } })
            put("folders", JSONArray().apply { dao.todasAsPastas().forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("color", it.color).put("createdAt", it.createdAt)) } })
            put("tags", JSONArray().apply { dao.todasAsEtiquetas().forEach { put(JSONObject().put("id", it.id).put("name", it.name)) } })
            put("itemTags", JSONArray().apply { dao.todasAsLigacoes().forEach { put(JSONObject().put("itemId", it.itemId).put("tagId", it.tagId)) } })
            put("abas", JSONArray().apply { dao.todasAsAbas().forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("position", it.position)) } })
            put("annotations", JSONArray().apply {
                dao.todasAsAnotacoes().forEach { put(JSONObject().put("itemId", it.itemId).put("body", it.body).put("strokesPath", it.strokesPath ?: JSONObject.NULL).put("updatedAt", it.updatedAt)) }
            })
        }
        ZipOutputStream(saida.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(JSONObject().put("app", "PlumaNote").put("schema", ESQUEMA).put("exportedAt", System.currentTimeMillis()).toString(2).toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("data.json")); zip.write(dados.toString().toByteArray()); zip.closeEntry()
            pastas.forEach { p ->
                File(ctx.filesDir, p).listFiles()?.filter { it.isFile }?.forEach { f ->
                    zip.putNextEntry(ZipEntry("$p/${f.name}")); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
                }
            }
        }
    }

    /**
     * Restaura um .zip. Com [substituir] = true, apaga tudo antes; senão, mescla
     * (itens que já existem com o mesmo id ficam como estão).
     * Devolve quantos itens foram trazidos.
     */
    suspend fun restaurar(entrada: InputStream, substituir: Boolean): Int = withContext(Dispatchers.IO) {
        var dados: JSONObject? = null
        var temManifesto = false
        val base = ctx.filesDir.canonicalPath
        val temp = File(ctx.cacheDir, "restauracao").apply { deleteRecursively(); mkdirs() }
        ZipInputStream(entrada.buffered()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                val nome = e.name
                when {
                    nome == "manifest.json" -> temManifesto = JSONObject(zip.readBytes().toString(Charsets.UTF_8)).optString("app") == "PlumaNote"
                    nome == "data.json" -> dados = JSONObject(zip.readBytes().toString(Charsets.UTF_8))
                    !e.isDirectory && pastas.any { nome.startsWith("$it/") } -> {
                        // Proteção contra "zip slip": o arquivo precisa cair dentro da pasta do app.
                        val destino = File(temp, nome)
                        if (destino.canonicalPath.startsWith(temp.canonicalPath)) {
                            destino.parentFile?.mkdirs(); destino.outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
            }
        }
        val d = dados
        if (!temManifesto || d == null) { temp.deleteRecursively(); throw IllegalArgumentException("Este arquivo não é uma cópia do PlumaNote.") }

        if (substituir) {
            dao.limparLigacoes(); dao.limparAnotacoes(); dao.limparItens(); dao.limparEtiquetas(); dao.limparPastas(); dao.limparAbas()
            pastas.forEach { File(ctx.filesDir, it).deleteRecursively() }
        }
        // Move os arquivos para files/ (sem sobrescrever no modo mesclar).
        pastas.forEach { p ->
            File(temp, p).listFiles()?.forEach { f ->
                val alvo = File(ctx.filesDir, "$p/${f.name}")
                if (alvo.canonicalPath.startsWith(base) && (substituir || !alvo.exists())) { alvo.parentFile?.mkdirs(); f.copyTo(alvo, overwrite = true) }
            }
        }
        temp.deleteRecursively()

        val pastasJson = d.optJSONArray("folders") ?: JSONArray()
        val existentes = dao.todasAsPastas().map { it.id }.toSet()
        for (i in 0 until pastasJson.length()) {
            val o = pastasJson.getJSONObject(i)
            if (substituir || o.getString("id") !in existentes) dao.gravarPasta(Pasta(o.getString("id"), o.getString("name"), o.optInt("color", COR_PADRAO), o.optLong("createdAt")))
        }
        // Garante a pasta Solto mesmo se a cópia não tiver.
        if (dao.todasAsPastas().none { it.id == PASTA_SOLTO }) dao.gravarPasta(Pasta(PASTA_SOLTO, "Solto", COR_PADRAO, 0))

        val abas = d.optJSONArray("abas") ?: JSONArray()
        val abasExistentes = dao.todasAsAbas().map { it.id }.toSet()
        for (i in 0 until abas.length()) {
            val o = abas.getJSONObject(i)
            if (substituir || o.getString("id") !in abasExistentes) dao.gravarAba(Aba(o.getString("id"), o.getString("name"), o.optInt("position")))
        }

        var trazidos = 0
        val itens = d.optJSONArray("items") ?: JSONArray()
        for (i in 0 until itens.length()) if (dao.inserir(itemDeJson(itens.getJSONObject(i))) != -1L) trazidos++

        val tags = d.optJSONArray("tags") ?: JSONArray()
        val mapaTags = HashMap<String, String>()
        for (i in 0 until tags.length()) {
            val o = tags.getJSONObject(i); val nome = o.getString("name")
            dao.inserirEtiqueta(Etiqueta(o.getString("id"), nome))
            mapaTags[o.getString("id")] = dao.etiquetaPorNome(nome)?.id ?: o.getString("id")
        }
        val ligs = d.optJSONArray("itemTags") ?: JSONArray()
        for (i in 0 until ligs.length()) {
            val o = ligs.getJSONObject(i)
            dao.ligarEtiqueta(ItemEtiqueta(o.getString("itemId"), mapaTags[o.getString("tagId")] ?: o.getString("tagId")))
        }
        val anots = d.optJSONArray("annotations") ?: JSONArray()
        for (i in 0 until anots.length()) {
            val o = anots.getJSONObject(i)
            if (substituir || dao.anotacao(o.getString("itemId")) == null)
                dao.gravarAnotacao(Anotacao(o.getString("itemId"), o.optString("body"), if (o.isNull("strokesPath")) null else o.getString("strokesPath"), o.optLong("updatedAt")))
        }
        trazidos
    }

    private fun itemParaJson(i: Item) = JSONObject().apply {
        put("id", i.id); put("type", i.type); put("body", i.body); put("title", i.title ?: JSONObject.NULL)
        put("filePath", i.filePath ?: JSONObject.NULL); put("thumbPath", i.thumbPath ?: JSONObject.NULL); put("mime", i.mime ?: JSONObject.NULL)
        put("durationMs", i.durationMs ?: JSONObject.NULL); put("width", i.width ?: JSONObject.NULL); put("height", i.height ?: JSONObject.NULL)
        put("byteSize", i.byteSize ?: JSONObject.NULL); put("source", i.source); put("createdAt", i.createdAt); put("updatedAt", i.updatedAt)
        put("folderId", i.folderId); put("color", i.color); put("pinned", i.pinned); put("deletedAt", i.deletedAt ?: JSONObject.NULL)
        put("linkedItemId", i.linkedItemId ?: JSONObject.NULL); put("hasHiddenNote", i.hasHiddenNote); put("contentHash", i.contentHash ?: JSONObject.NULL)
        put("tabId", i.tabId ?: JSONObject.NULL)
    }

    private fun JSONObject.str(k: String) = if (isNull(k)) null else optString(k)
    private fun JSONObject.lng(k: String) = if (isNull(k) || !has(k)) null else optLong(k)
    private fun JSONObject.int(k: String) = if (isNull(k) || !has(k)) null else optInt(k)

    private fun itemDeJson(o: JSONObject) = Item(
        id = o.getString("id"), type = o.getString("type"), body = o.optString("body"), title = o.str("title"),
        filePath = o.str("filePath"), thumbPath = o.str("thumbPath"), mime = o.str("mime"), durationMs = o.lng("durationMs"),
        width = o.int("width"), height = o.int("height"), byteSize = o.lng("byteSize"), source = o.optString("source", Origem.MANUAL),
        createdAt = o.getLong("createdAt"), updatedAt = o.optLong("updatedAt"), folderId = o.optString("folderId", PASTA_SOLTO),
        color = o.optInt("color", COR_PADRAO), pinned = o.optBoolean("pinned"), deletedAt = o.lng("deletedAt"),
        linkedItemId = o.str("linkedItemId"), hasHiddenNote = o.optBoolean("hasHiddenNote"), contentHash = o.str("contentHash"), tabId = o.str("tabId"),
    )

    /** 2 = versão 1.1 (abas do usuário). Cópias da 1.0 (esquema 1) continuam abrindo. */
    companion object { const val ESQUEMA = 2 }
}
