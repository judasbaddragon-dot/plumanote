package app.toryu.plumanote.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Todas as consultas ao banco. Os Flow atualizam a tela sozinhos quando algo muda. */
@Dao
interface ItemDao {

    // ---------- Itens ----------

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserir(item: Item): Long

    @Upsert
    suspend fun gravar(item: Item)

    @Update
    suspend fun atualizar(item: Item)

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun item(id: String): Item?

    @Query("SELECT * FROM items WHERE id = :id")
    fun observarItem(id: String): Flow<Item?>

    /** Itens ativos de uma aba fixa (Texto ou Mídia). Os fixados ficam no topo. */
    @Query(
        """SELECT * FROM items WHERE deletedAt IS NULL AND type IN (:tipos) AND tabId IS NULL
           AND (:pasta IS NULL OR folderId = :pasta)
           AND createdAt >= :desde AND (:soFixados = 0 OR pinned = 1)
           ORDER BY pinned DESC, createdAt DESC"""
    )
    fun observarAba(tipos: List<String>, pasta: String?, desde: Long, soFixados: Boolean): Flow<List<Item>>

    /** Itens de uma aba criada pelo usuário (texto e mídia juntos). */
    @Query("SELECT * FROM items WHERE deletedAt IS NULL AND tabId = :tabId ORDER BY pinned DESC, createdAt DESC")
    fun observarAbaDoUsuario(tabId: String): Flow<List<Item>>

    @Query("UPDATE items SET tabId = :tabId, updatedAt = :agora WHERE id = :id")
    suspend fun moverParaAba(id: String, tabId: String?, agora: Long)

    /** Imagens antigas (1.0) sem miniatura própria: a miniatura apontava para o original. */
    @Query("SELECT * FROM items WHERE type = 'IMAGE' AND (thumbPath IS NULL OR thumbPath = filePath)")
    suspend fun imagensSemMiniatura(): List<Item>

    // ---------- Abas do usuário (1.1) ----------

    @Query("SELECT * FROM abas ORDER BY position, name")
    fun observarAbas(): Flow<List<Aba>>

    @Query("SELECT * FROM abas ORDER BY position, name")
    suspend fun todasAsAbas(): List<Aba>

    @Upsert
    suspend fun gravarAba(a: Aba)

    /** Apagar uma aba devolve os itens dela para Texto/Mídia (nunca apaga itens). */
    @Query("UPDATE items SET tabId = NULL WHERE tabId = :id")
    suspend fun soltarItensDaAba(id: String)

    @Query("DELETE FROM abas WHERE id = :id")
    suspend fun apagarAba(id: String)

    @Query("DELETE FROM abas")
    suspend fun limparAbas()

    /** Busca em título, corpo (inclui o OCR das mídias) e etiquetas. */
    @Query(
        """SELECT DISTINCT i.* FROM items i
           LEFT JOIN item_tags it ON it.itemId = i.id
           LEFT JOIN tags t ON t.id = it.tagId
           WHERE i.deletedAt IS NULL AND i.type IN (:tipos)
           AND (i.body LIKE :padrao OR i.title LIKE :padrao OR t.name LIKE :padrao)
           ORDER BY i.pinned DESC, i.createdAt DESC LIMIT 300"""
    )
    fun buscar(padrao: String, tipos: List<String>): Flow<List<Item>>

    @Query(
        """SELECT i.* FROM items i JOIN item_tags it ON it.itemId = i.id
           WHERE i.deletedAt IS NULL AND it.tagId = :tagId ORDER BY i.createdAt DESC"""
    )
    fun porEtiqueta(tagId: String): Flow<List<Item>>

    /** Revisão do dia: só o que foi criado hoje, sem os fixados. */
    @Query("SELECT * FROM items WHERE deletedAt IS NULL AND pinned = 0 AND createdAt >= :inicioDoDia ORDER BY createdAt DESC")
    fun observarDeHoje(inicioDoDia: Long): Flow<List<Item>>

    @Query("SELECT COUNT(*) FROM items WHERE deletedAt IS NULL AND pinned = 1 AND createdAt >= :inicioDoDia")
    fun fixadosDeHoje(inicioDoDia: Long): Flow<Int>

    @Query("SELECT * FROM items WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observarLixeira(): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE deletedAt IS NOT NULL AND deletedAt <= :limite")
    suspend fun vencidosNaLixeira(limite: Long): List<Item>

    @Query("SELECT * FROM items WHERE deletedAt IS NOT NULL")
    suspend fun todosNaLixeira(): List<Item>

    @Query("SELECT * FROM items WHERE type = :tipo AND contentHash = :hash AND deletedAt IS NULL ORDER BY createdAt DESC LIMIT 1")
    suspend fun ativoComHash(tipo: String, hash: String): Item?

    @Query("UPDATE items SET deletedAt = :quando WHERE id IN (:ids)")
    suspend fun marcarApagados(ids: List<String>, quando: Long?)

    @Query("UPDATE items SET pinned = :fixado, updatedAt = :agora WHERE id = :id")
    suspend fun fixar(id: String, fixado: Boolean, agora: Long)

    @Query("DELETE FROM items WHERE id IN (:ids)")
    suspend fun apagarDeVez(ids: List<String>)

    @Query("SELECT * FROM items")
    suspend fun todosOsItens(): List<Item>

    // ---------- Pastas ----------

    @Query(
        """SELECT f.id, f.name, f.color, (SELECT COUNT(*) FROM items i WHERE i.folderId = f.id AND i.deletedAt IS NULL) AS total
           FROM folders f ORDER BY f.createdAt, f.name"""
    )
    fun observarPastas(): Flow<List<PastaComContagem>>

    @Query("SELECT * FROM folders ORDER BY createdAt, name")
    suspend fun todasAsPastas(): List<Pasta>

    @Upsert
    suspend fun gravarPasta(p: Pasta)

    @Query("UPDATE items SET folderId = '$PASTA_SOLTO' WHERE folderId = :id")
    suspend fun moverParaSolto(id: String)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun apagarPasta(id: String)

    // ---------- Etiquetas ----------

    @Query("SELECT * FROM tags ORDER BY name")
    fun observarEtiquetas(): Flow<List<Etiqueta>>

    @Query("SELECT * FROM tags")
    suspend fun todasAsEtiquetas(): List<Etiqueta>

    @Query("SELECT * FROM tags WHERE name = :nome LIMIT 1")
    suspend fun etiquetaPorNome(nome: String): Etiqueta?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserirEtiqueta(e: Etiqueta)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun ligarEtiqueta(ie: ItemEtiqueta)

    @Query("DELETE FROM item_tags WHERE itemId = :itemId AND tagId = :tagId")
    suspend fun desligarEtiqueta(itemId: String, tagId: String)

    @Query("SELECT t.* FROM tags t JOIN item_tags it ON it.tagId = t.id WHERE it.itemId = :itemId ORDER BY t.name")
    fun etiquetasDoItem(itemId: String): Flow<List<Etiqueta>>

    @Query("SELECT * FROM item_tags")
    suspend fun todasAsLigacoes(): List<ItemEtiqueta>

    @Query("DELETE FROM item_tags WHERE itemId IN (:ids)")
    suspend fun apagarLigacoesDe(ids: List<String>)

    // ---------- Notas escondidas ----------

    @Query("SELECT * FROM annotations WHERE itemId = :itemId")
    fun observarAnotacao(itemId: String): Flow<Anotacao?>

    @Query("SELECT * FROM annotations WHERE itemId = :itemId")
    suspend fun anotacao(itemId: String): Anotacao?

    @Upsert
    suspend fun gravarAnotacao(a: Anotacao)

    @Query("DELETE FROM annotations WHERE itemId IN (:ids)")
    suspend fun apagarAnotacoes(ids: List<String>)

    @Query("SELECT * FROM annotations")
    suspend fun todasAsAnotacoes(): List<Anotacao>

    @Query("DELETE FROM items")
    suspend fun limparItens()

    @Query("DELETE FROM item_tags")
    suspend fun limparLigacoes()

    @Query("DELETE FROM annotations")
    suspend fun limparAnotacoes()

    @Query("DELETE FROM tags")
    suspend fun limparEtiquetas()

    @Query("DELETE FROM folders")
    suspend fun limparPastas()
}
