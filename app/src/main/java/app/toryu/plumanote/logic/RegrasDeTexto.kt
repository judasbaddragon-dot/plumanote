package app.toryu.plumanote.logic

import java.security.MessageDigest

/** Regras puras sobre texto: japonês, links, duplicados, CSV de cartões. */
object RegrasDeTexto {

    /** Janela em que o mesmo texto compartilhado de novo é considerado duplicado (2 minutos). */
    const val JANELA_DUPLICADO_MS = 2 * 60 * 1000L

    /** Etiqueta automática para texto com japonês. */
    const val ETIQUETA_JAPONES = "日本語"

    /** true se houver hiragana, katakana ou kanji no texto. */
    fun temJapones(s: String): Boolean = s.any { c ->
        val b = Character.UnicodeBlock.of(c)
        b == Character.UnicodeBlock.HIRAGANA ||
            b == Character.UnicodeBlock.KATAKANA ||
            b == Character.UnicodeBlock.KATAKANA_PHONETIC_EXTENSIONS ||
            b == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
            b == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A ||
            b == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS
    }

    private val regexLink = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

    /** Todos os links http(s) encontrados no texto, sem pontuação final solta. */
    fun links(s: String): List<String> =
        regexLink.findAll(s).map { it.value.trimEnd('.', ',', ')', ';', '!', '?', '」', '。') }.distinct().toList()

    /** Hash SHA-256 (hex) do texto já sem espaços nas pontas. Serve para achar duplicados. */
    fun hash(s: String): String = sha256Hex(s.trim().toByteArray(Charsets.UTF_8))

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** SHA-256 de um arquivo, lido aos pedaços (vídeos grandes não cabem na memória). */
    fun sha256Hex(arquivo: java.io.File): String {
        val md = MessageDigest.getInstance("SHA-256")
        arquivo.inputStream().use { inp ->
            val buf = ByteArray(256 * 1024)
            while (true) { val n = inp.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** O mesmo texto (mesmo hash) já foi salvo há menos de 2 minutos? */
    fun ehDuplicado(agora: Long, criadoEmDoAnterior: Long?): Boolean =
        criadoEmDoAnterior != null && agora - criadoEmDoAnterior in 0..JANELA_DUPLICADO_MS

    /** Escapa um campo para CSV (aspas duplas, vírgulas e quebras de linha). */
    fun campoCsv(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    /**
     * CSV de cartões (frente,verso) para o fluxo de flashcards.
     * No MVP o verso pode ficar vazio; ele completa depois.
     */
    fun csvDeCartoes(cartoes: List<Pair<String, String>>): String = buildString {
        append("frente,verso\n")
        cartoes.forEach { (f, v) -> append(campoCsv(f)).append(',').append(campoCsv(v)).append('\n') }
    }

    /** Um título curto para a lista: a primeira linha não vazia, cortada. */
    fun resumo(s: String, max: Int = 80): String {
        val linha = s.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: ""
        return if (linha.length > max) linha.take(max - 1) + "…" else linha
    }
}
