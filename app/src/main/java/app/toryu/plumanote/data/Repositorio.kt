package app.toryu.plumanote.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Size
import android.webkit.MimeTypeMap
import app.toryu.plumanote.logic.Destino
import app.toryu.plumanote.logic.RegrasDaRevisao
import app.toryu.plumanote.logic.RegrasDeTexto
import app.toryu.plumanote.logic.destinoDoMime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** Resultado de uma tentativa de salvar. */
sealed class Salvo {
    data class Novo(val item: Item) : Salvo()
    data class JaExistia(val item: Item) : Salvo()
    data class Erro(val motivo: String) : Salvo()
}

/**
 * O "repositório" é o único lugar que mexe no banco e nos arquivos.
 * Telas, Compartilhar, puxador e importação de capturas passam todos por aqui.
 *
 * Arquivos (seção 11.1): files/media (originais), files/thumbs (miniaturas),
 * files/annotations (traços). No banco ficam caminhos RELATIVOS a files/, para a cópia
 * de segurança funcionar mesmo depois de reinstalar.
 */
class Repositorio(private val ctx: Context, private val criarDb: () -> PlumaDb) {
    /** O banco só é aberto no primeiro uso (abertura do app mais rápida). */
    val db: PlumaDb by lazy(criarDb)
    val dao by lazy { db.dao() }

    companion object { const val LADO_MINIATURA = 384 }

    private val pastaMidia get() = File(ctx.filesDir, "media").apply { mkdirs() }
    private val pastaMiniaturas get() = File(ctx.filesDir, "thumbs").apply { mkdirs() }
    private val pastaTracos get() = File(ctx.filesDir, "annotations").apply { mkdirs() }

    /** Caminho relativo (do banco) → arquivo de verdade. */
    fun arquivo(relativo: String?): File? = relativo?.let { File(ctx.filesDir, it) }

    private fun novoId() = UUID.randomUUID().toString()

    // ------------------------------------------------------------------ Texto

    /**
     * Salva um texto. Se o mesmo texto foi salvo há menos de 2 minutos, não duplica.
     * Texto com japonês ganha a etiqueta 日本語 automaticamente.
     */
    suspend fun salvarTexto(texto: String, origem: String, titulo: String? = null, ligadoA: String? = null, aba: String? = null): Salvo = withContext(Dispatchers.IO) {
        val corpo = texto.trim()
        if (corpo.isEmpty()) return@withContext Salvo.Erro("vazio")
        val hash = RegrasDeTexto.hash(corpo)
        val agora = System.currentTimeMillis()
        dao.ativoComHash(Tipo.TEXT, hash)?.let { anterior ->
            if (RegrasDeTexto.ehDuplicado(agora, anterior.createdAt)) return@withContext Salvo.JaExistia(anterior)
        }
        val item = Item(
            id = novoId(), type = Tipo.TEXT, body = corpo, title = titulo?.trim()?.takeIf { it.isNotEmpty() },
            source = origem, createdAt = agora, updatedAt = agora, contentHash = hash, linkedItemId = ligadoA, tabId = aba,
        )
        dao.inserir(item)
        if (RegrasDeTexto.temJapones(corpo)) adicionarEtiqueta(item.id, RegrasDeTexto.ETIQUETA_JAPONES)
        Salvo.Novo(item)
    }

    /** Cria uma nota de texto vazia a partir do botão "+" da tela inicial. */
    suspend fun novaNota(texto: String): Salvo = salvarTexto(texto, Origem.MANUAL)

    // ------------------------------------------------------------------ Mídia

    /**
     * Copia uma mídia (content://) para o armazenamento privado e cria o item.
     * A cópia é feita na hora porque a permissão de leitura do Uri costuma valer só
     * enquanto quem recebeu o envio está vivo (seção 8.1).
     */
    suspend fun salvarMidia(uri: Uri, mimeInformado: String?, origem: String, legenda: String? = null): Salvo = withContext(Dispatchers.IO) {
        try {
            val mime = (ctx.contentResolver.getType(uri) ?: mimeInformado)?.lowercase()
            val destino = destinoDoMime(mime).let { if (it == Destino.DESCONHECIDO) destinoDoMime(mimeInformado) else it }
            val tipo = when (destino) {
                Destino.IMAGEM -> Tipo.IMAGE
                Destino.VIDEO -> Tipo.VIDEO
                else -> return@withContext Salvo.Erro("tipo não suportado")
            }
            val id = novoId()
            val temp = File(pastaMidia, "$id.tmp")
            val sha = MessageDigest.getInstance("SHA-256")
            val entrada = ctx.contentResolver.openInputStream(uri) ?: return@withContext Salvo.Erro("não abriu")
            val bytes = entrada.use { inp ->
                temp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024); var total = 0L
                    while (true) {
                        val n = inp.read(buf); if (n < 0) break
                        out.write(buf, 0, n); sha.update(buf, 0, n); total += n
                    }
                    total
                }
            }
            val hash = sha.digest().joinToString("") { "%02x".format(it) }
            dao.ativoComHash(tipo, hash)?.let { temp.delete(); return@withContext Salvo.JaExistia(it) }
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: extensaoDoNome(uri) ?: if (tipo == Tipo.IMAGE) "jpg" else "mp4"
            val rel = "media/${id}_${hash.take(12)}.$ext"
            val final = File(ctx.filesDir, rel)
            if (!temp.renameTo(final)) { temp.copyTo(final, overwrite = true); temp.delete() }
            criarItemDeMidia(id, tipo, rel, mime, bytes, hash, origem, legenda)
        } catch (e: Exception) {
            android.util.Log.w("PlumaNote", "não consegui salvar a mídia $uri", e)
            Salvo.Erro(e.message ?: "erro")
        }
    }

    /**
     * 1.3: guarda um arquivo baixado pelo baixador (vídeo, áudio ou foto) em Mídia.
     * O arquivo é MOVIDO para a pasta de mídias. [corpo] leva o título e o link de origem.
     * [capa] (opcional) vira a miniatura quando o arquivo não tem quadro de vídeo (só áudio).
     */
    suspend fun salvarArquivoBaixado(arquivo: File, mime: String, corpo: String, capa: File?): Salvo = withContext(Dispatchers.IO) {
        try {
            val tipo = if (mime.startsWith("image/")) Tipo.IMAGE else Tipo.VIDEO
            val hash = RegrasDeTexto.sha256Hex(arquivo)
            dao.ativoComHash(tipo, hash)?.let { arquivo.delete(); return@withContext Salvo.JaExistia(it) }
            val id = novoId()
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                ?: when (mime) { "audio/mp4" -> "m4a"; "audio/webm", "video/webm" -> "webm"; else -> arquivo.extension.ifBlank { "mp4" } }
            val rel = "media/${id}_${hash.take(12)}.$ext"
            pastaMidia
            val final = File(ctx.filesDir, rel)
            if (!arquivo.renameTo(final)) { arquivo.copyTo(final, overwrite = true); arquivo.delete() }
            val s = criarItemDeMidia(id, tipo, rel, mime, final.length(), hash, Origem.DOWNLOAD, null, corpo)
            if (s is Salvo.Novo && capa != null && capa.exists() && (s.item.thumbPath == null || mime.startsWith("audio/"))) {
                criarMiniatura(id, capa)?.let { thumb -> dao.atualizar(s.item.copy(thumbPath = thumb)); return@withContext Salvo.Novo(dao.item(id) ?: s.item) }
            }
            s
        } catch (e: Exception) {
            android.util.Log.w("PlumaNote", "não consegui guardar o download", e)
            Salvo.Erro(e.message ?: "erro")
        }
    }

    /** Salva um recorte do puxador (bitmap já em memória) como PNG. */
    suspend fun salvarRecorte(bmp: Bitmap, legenda: String?, corpo: String = ""): Salvo = withContext(Dispatchers.IO) {
        try {
            val id = novoId()
            val temp = File(pastaMidia, "$id.tmp")
            temp.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val hash = RegrasDeTexto.sha256Hex(temp.readBytes())
            val rel = "media/${id}_${hash.take(12)}.png"
            temp.renameTo(File(ctx.filesDir, rel))
            criarItemDeMidia(id, Tipo.IMAGE, rel, "image/png", File(ctx.filesDir, rel).length(), hash, Origem.CAPTURE, legenda, corpo)
        } catch (e: Exception) {
            Salvo.Erro(e.message ?: "erro")
        }
    }

    private suspend fun criarItemDeMidia(
        id: String, tipo: String, rel: String, mime: String?, bytes: Long, hash: String, origem: String, legenda: String?,
        corpo: String = "",
    ): Salvo {
        val arq = File(ctx.filesDir, rel)
        var largura: Int? = null; var altura: Int? = null; var duracao: Long? = null; var miniatura: String? = rel
        if (tipo == Tipo.IMAGE) {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(arq.path, o)
            largura = o.outWidth.takeIf { it > 0 }; altura = o.outHeight.takeIf { it > 0 }
            miniatura = criarMiniatura(id, arq) ?: rel
        } else {
            // Vídeo: duração, tamanho e uma miniatura (o primeiro quadro), tudo local.
            runCatching {
                MediaMetadataRetriever().apply {
                    setDataSource(arq.path)
                    duracao = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    largura = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                    altura = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                    release()
                }
            }
            miniatura = runCatching {
                val thumb = ThumbnailUtils.createVideoThumbnail(arq, Size(512, 512), null)
                val relThumb = "thumbs/$id.jpg"
                pastaMiniaturas
                File(ctx.filesDir, relThumb).outputStream().use { thumb.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                relThumb
            }.getOrNull()
        }
        val agora = System.currentTimeMillis()
        val item = Item(
            id = id, type = tipo, body = corpo.trim(), filePath = rel, thumbPath = miniatura, mime = mime, durationMs = duracao,
            width = largura, height = altura, byteSize = bytes, source = origem, createdAt = agora, updatedAt = agora, contentHash = hash,
        )
        dao.inserir(item)
        if (RegrasDeTexto.temJapones(corpo)) adicionarEtiqueta(id, RegrasDeTexto.ETIQUETA_JAPONES)
        // Legenda que veio junto (ex.: imagem + texto no mesmo envio) vira um item de Texto ligado.
        val leg = legenda?.trim()?.takeIf { it.isNotEmpty() }
        if (leg != null) {
            val t = salvarTexto(leg, origem, ligadoA = id)
            val textoId = when (t) { is Salvo.Novo -> t.item.id; is Salvo.JaExistia -> t.item.id; else -> null }
            if (textoId != null) ligar(id, textoId)
        }
        return Salvo.Novo(dao.item(id) ?: item)
    }

    /**
     * Miniatura em disco (lado maior ≈ 384 px, JPEG). A lista e a grade só leem essas miniaturas,
     * nunca o original: abre rápido e gasta pouca memória.
     */
    private fun criarMiniatura(id: String, original: File): String? = runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(original.path, o)
        var amostra = 1
        while (maxOf(o.outWidth, o.outHeight) / (amostra * 2) >= LADO_MINIATURA) amostra *= 2
        val bmp = BitmapFactory.decodeFile(original.path, BitmapFactory.Options().apply { inSampleSize = amostra }) ?: return null
        val rel = "thumbs/$id.jpg"
        pastaMiniaturas
        File(ctx.filesDir, rel).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        bmp.recycle()
        rel
    }.getOrNull()

    /** Gera, em segundo plano, as miniaturas que faltam (itens salvos pela 1.0). */
    suspend fun completarMiniaturas() = withContext(Dispatchers.IO) {
        for (i in dao.imagensSemMiniatura()) {
            val arq = arquivo(i.filePath) ?: continue
            if (!arq.exists()) continue
            criarMiniatura(i.id, arq)?.let { dao.atualizar(i.copy(thumbPath = it)) }
        }
    }

    // ------------------------------------------------------------------ Abas do usuário

    suspend fun criarAba(nome: String): Aba? {
        val n = nome.trim(); if (n.isEmpty()) return null
        val a = Aba(novoId(), n, (dao.todasAsAbas().maxOfOrNull { it.position } ?: 0) + 1)
        dao.gravarAba(a); return a
    }

    suspend fun renomearAba(a: Aba, nome: String) { if (nome.isNotBlank()) dao.gravarAba(a.copy(name = nome.trim())) }

    suspend fun apagarAba(id: String) { dao.soltarItensDaAba(id); dao.apagarAba(id) }

    /** Move um item para uma aba do usuário (ou de volta para Texto/Mídia com null). */
    suspend fun moverParaAba(itemId: String, tabId: String?) = dao.moverParaAba(itemId, tabId, System.currentTimeMillis())

    private fun extensaoDoNome(uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.substringAfterLast('.', "")?.lowercase()?.takeIf { it.isNotEmpty() && it.length <= 5 } else null
        }
    }.getOrNull()

    /** Lê um arquivo de texto recebido (ex.: .txt) para salvar em Texto. */
    suspend fun lerTexto(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
    }

    // ------------------------------------------------------------------ Edição

    /** Liga dois itens da mesma captura (cada um aponta para o outro). */
    suspend fun ligar(a: String, b: String) {
        dao.item(a)?.let { dao.atualizar(it.copy(linkedItemId = b)) }
        dao.item(b)?.let { dao.atualizar(it.copy(linkedItemId = a)) }
    }

    suspend fun editarTexto(id: String, corpo: String) {
        val it = dao.item(id) ?: return
        dao.atualizar(it.copy(body = corpo, updatedAt = System.currentTimeMillis(), contentHash = if (it.type == Tipo.TEXT) RegrasDeTexto.hash(corpo) else it.contentHash))
        if (RegrasDeTexto.temJapones(corpo)) adicionarEtiqueta(id, RegrasDeTexto.ETIQUETA_JAPONES)
    }

    suspend fun fixar(id: String, fixado: Boolean) = dao.fixar(id, fixado, System.currentTimeMillis())

    suspend fun mudarCor(id: String, cor: Int) { dao.item(id)?.let { dao.atualizar(it.copy(color = cor, updatedAt = System.currentTimeMillis())) } }

    suspend fun mudarPasta(id: String, pasta: String) { dao.item(id)?.let { dao.atualizar(it.copy(folderId = pasta, updatedAt = System.currentTimeMillis())) } }

    suspend fun criarPasta(nome: String) {
        val n = nome.trim(); if (n.isEmpty()) return
        dao.gravarPasta(Pasta(novoId(), n, COR_PADRAO, System.currentTimeMillis()))
    }

    /** Apagar uma pasta manda os itens dela para Solto (nunca apaga itens). */
    suspend fun apagarPasta(id: String) {
        if (id == PASTA_SOLTO) return
        dao.moverParaSolto(id); dao.apagarPasta(id)
    }

    suspend fun adicionarEtiqueta(itemId: String, nome: String) {
        val n = nome.trim().removePrefix("#"); if (n.isEmpty()) return
        val e = dao.etiquetaPorNome(n) ?: Etiqueta(novoId(), n).also { dao.inserirEtiqueta(it) }
        val real = dao.etiquetaPorNome(n) ?: e
        dao.ligarEtiqueta(ItemEtiqueta(itemId, real.id))
    }

    suspend fun removerEtiqueta(itemId: String, tagId: String) = dao.desligarEtiqueta(itemId, tagId)

    /** Grava a nota escondida (texto + traços). Atualiza o ponto laranja da grade. */
    suspend fun gravarAnotacao(itemId: String, texto: String, tracos: List<Traco>) = withContext(Dispatchers.IO) {
        val rel = "annotations/$itemId.json"
        val arq = File(ctx.filesDir, rel)
        if (tracos.isEmpty()) arq.delete() else { pastaTracos; arq.writeText(Tracos.paraJson(tracos)) }
        dao.gravarAnotacao(Anotacao(itemId, texto.trim(), if (tracos.isEmpty()) null else rel, System.currentTimeMillis()))
        val temNota = texto.isNotBlank() || tracos.isNotEmpty()
        dao.item(itemId)?.let { dao.atualizar(it.copy(hasHiddenNote = temNota, updatedAt = System.currentTimeMillis())) }
    }

    fun lerTracos(a: Anotacao?): List<Traco> = Tracos.ler(a?.strokesPath?.let { File(ctx.filesDir, it).path })

    // ------------------------------------------------------------------ Lixeira

    /** Manda para a lixeira (dá para desfazer por 30 dias). */
    suspend fun paraLixeira(ids: List<String>) { if (ids.isNotEmpty()) dao.marcarApagados(ids, System.currentTimeMillis()) }

    /** Desfaz: tira da lixeira. */
    suspend fun restaurar(ids: List<String>) { if (ids.isNotEmpty()) dao.marcarApagados(ids, null) }

    /** Apaga de vez: banco + arquivos. */
    suspend fun apagarDeVez(itens: List<Item>) = withContext(Dispatchers.IO) {
        if (itens.isEmpty()) return@withContext
        itens.forEach { i ->
            arquivo(i.filePath)?.delete()
            if (i.thumbPath != i.filePath) arquivo(i.thumbPath)?.delete()
            File(ctx.filesDir, "annotations/${i.id}.json").delete()
        }
        val ids = itens.map { it.id }
        dao.apagarLigacoesDe(ids); dao.apagarAnotacoes(ids); dao.apagarDeVez(ids)
    }

    suspend fun esvaziarLixeira() = apagarDeVez(dao.todosNaLixeira())

    /** Chamado ao abrir o app: o que está há mais de 30 dias na lixeira some de vez. */
    suspend fun limparLixeiraVencida() =
        apagarDeVez(dao.vencidosNaLixeira(System.currentTimeMillis() - RegrasDaRevisao.MS_NA_LIXEIRA))
}
