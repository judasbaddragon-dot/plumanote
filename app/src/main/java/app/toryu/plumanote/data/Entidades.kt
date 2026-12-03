package app.toryu.plumanote.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Tipos de item. TEXT vai para a aba Texto; IMAGE e VIDEO vão para a aba Mídia. */
object Tipo {
    const val TEXT = "TEXT"
    const val IMAGE = "IMAGE"
    const val VIDEO = "VIDEO"
}

/** De onde o item veio. */
object Origem {
    const val SHARE = "share"
    const val CAPTURE = "capture"
    const val CLIPBOARD = "clipboard"
    const val SCREENSHOT = "screenshot"
    const val SELECTION = "selection"
    const val MANUAL = "manual"
    /** 1.3: baixado de um link (YouTube, Kick, Instagram, X, Facebook). */
    const val DOWNLOAD = "download"

    fun rotulo(o: String) = when (o) {
        SHARE -> "compartilhar"
        CAPTURE -> "recorte"
        CLIPBOARD -> "área de transferência"
        SCREENSHOT -> "captura de tela"
        SELECTION -> "seleção de texto"
        DOWNLOAD -> "download"
        else -> "escrito no app"
    }
}

/** Pasta padrão de todo item novo. */
const val PASTA_SOLTO = "solto"

/** Cor favorita (だいだいいろ). */
const val COR_PADRAO = 0xFFF08300.toInt()

/**
 * Um item salvo (texto, imagem ou vídeo). É a tabela principal (seção 11.2 da especificação).
 * Os arquivos de mídia ficam no armazenamento privado do app; aqui só fica o caminho.
 */
@Entity(
    tableName = "items",
    indices = [Index("createdAt"), Index("type"), Index("deletedAt"), Index("pinned"), Index("contentHash"), Index("tabId")],
)
data class Item(
    @PrimaryKey val id: String,
    val type: String,
    /** Texto do item. Em mídia, é o texto lido (OCR) ou a legenda. */
    val body: String = "",
    /** Título opcional (ex.: o "assunto" que alguns apps mandam junto no Compartilhar). */
    val title: String? = null,
    val filePath: String? = null,
    val thumbPath: String? = null,
    val mime: String? = null,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val byteSize: Long? = null,
    val source: String = Origem.MANUAL,
    val createdAt: Long,
    val updatedAt: Long,
    val folderId: String = PASTA_SOLTO,
    val color: Int = COR_PADRAO,
    val pinned: Boolean = false,
    /** Momento em que foi para a lixeira; null quando o item está ativo. */
    val deletedAt: Long? = null,
    /** O par da mesma captura (recorte ↔ texto, imagem ↔ legenda). */
    val linkedItemId: String? = null,
    /** Cache para o ponto laranja: a mídia tem nota escondida. */
    val hasHiddenNote: Boolean = false,
    /** SHA-256 do conteúdo, para não salvar duas vezes a mesma coisa. */
    val contentHash: String? = null,
    /**
     * Aba criada pelo usuário (1.1). Null = o item fica na aba padrão do tipo (Texto ou Mídia).
     * Um item mora numa aba só.
     */
    val tabId: String? = null,
) {
    val ehMidia get() = type == Tipo.IMAGE || type == Tipo.VIDEO
}

/** Aba criada e renomeada pelo usuário (1.1), além das fixas Texto e Mídia. */
@Entity(tableName = "abas")
data class Aba(@PrimaryKey val id: String, val name: String, val position: Int = 0)

@Entity(tableName = "folders")
data class Pasta(@PrimaryKey val id: String, val name: String, val color: Int = COR_PADRAO, val createdAt: Long = 0)

@Entity(tableName = "tags", indices = [Index(value = ["name"], unique = true)])
data class Etiqueta(@PrimaryKey val id: String, val name: String)

@Entity(tableName = "item_tags", primaryKeys = ["itemId", "tagId"], indices = [Index("tagId")])
data class ItemEtiqueta(val itemId: String, val tagId: String)

/**
 * Nota escondida de uma mídia: o texto e, se houver, o arquivo com os traços desenhados à mão.
 * Os traços NUNCA são gravados por cima do arquivo original.
 */
@Entity(tableName = "annotations")
data class Anotacao(
    @PrimaryKey val itemId: String,
    val body: String = "",
    val strokesPath: String? = null,
    val updatedAt: Long,
)

/** Contagem de itens por pasta, para a tela de pastas. */
data class PastaComContagem(val id: String, val name: String, val color: Int, val total: Int)
