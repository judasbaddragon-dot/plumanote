package app.toryu.plumanote.logic

/**
 * 1.4: kana → romaji (Hepburn modificado), em Kotlin puro e testável sem Android.
 *
 * O tokenizador (Kuromoji) separa a frase em pedaços e dá a leitura de cada um em katakana; aqui
 * só transformamos essa leitura em letras latinas e juntamos os pedaços em palavras.
 *
 * Escolhas do Hepburn modificado:
 *  - vogal longa com mácron (トーキョー → tōkyō, おかあさん → okāsan), mas エイ continua "ei" (sensei);
 *  - partículas pela pronúncia (は → wa, へ → e, を → o);
 *  - ッ dobra a consoante seguinte (っち → tchi); ン antes de vogal ou "y" vira "n'" (kan'i).
 */
object Romaji {

    /** Um pedaço vindo do tokenizador. [leitura] e [pronuncia] em katakana ("*" ou null quando não há). */
    data class Pedaco(
        val superficie: String,
        val leitura: String? = null,
        val pronuncia: String? = null,
        val classe: String = "",      // classe gramatical (ex.: 名詞, 助詞, 助動詞, 記号)
        val subclasse: String = "",   // subclasse (ex.: 接尾, 非自立, 接続助詞)
    )

    private val duplas = mapOf(
        "キャ" to "kya", "キュ" to "kyu", "キョ" to "kyo", "ギャ" to "gya", "ギュ" to "gyu", "ギョ" to "gyo",
        "シャ" to "sha", "シュ" to "shu", "ショ" to "sho", "ジャ" to "ja", "ジュ" to "ju", "ジョ" to "jo",
        "チャ" to "cha", "チュ" to "chu", "チョ" to "cho", "ヂャ" to "ja", "ヂュ" to "ju", "ヂョ" to "jo",
        "ニャ" to "nya", "ニュ" to "nyu", "ニョ" to "nyo", "ヒャ" to "hya", "ヒュ" to "hyu", "ヒョ" to "hyo",
        "ビャ" to "bya", "ビュ" to "byu", "ビョ" to "byo", "ピャ" to "pya", "ピュ" to "pyu", "ピョ" to "pyo",
        "ミャ" to "mya", "ミュ" to "myu", "ミョ" to "myo", "リャ" to "rya", "リュ" to "ryu", "リョ" to "ryo",
        // Sons de palavras estrangeiras.
        "シェ" to "she", "ジェ" to "je", "チェ" to "che", "ティ" to "ti", "ディ" to "di", "トゥ" to "tu", "ドゥ" to "du",
        "ファ" to "fa", "フィ" to "fi", "フェ" to "fe", "フォ" to "fo", "フュ" to "fyu",
        "ウィ" to "wi", "ウェ" to "we", "ウォ" to "wo", "ヴァ" to "va", "ヴィ" to "vi", "ヴェ" to "ve", "ヴォ" to "vo",
        "ツァ" to "tsa", "ツィ" to "tsi", "ツェ" to "tse", "ツォ" to "tso", "イェ" to "ye", "デュ" to "dyu", "テュ" to "tyu",
    )

    private val simples = mapOf(
        'ア' to "a", 'イ' to "i", 'ウ' to "u", 'エ' to "e", 'オ' to "o",
        'カ' to "ka", 'キ' to "ki", 'ク' to "ku", 'ケ' to "ke", 'コ' to "ko",
        'ガ' to "ga", 'ギ' to "gi", 'グ' to "gu", 'ゲ' to "ge", 'ゴ' to "go",
        'サ' to "sa", 'シ' to "shi", 'ス' to "su", 'セ' to "se", 'ソ' to "so",
        'ザ' to "za", 'ジ' to "ji", 'ズ' to "zu", 'ゼ' to "ze", 'ゾ' to "zo",
        'タ' to "ta", 'チ' to "chi", 'ツ' to "tsu", 'テ' to "te", 'ト' to "to",
        'ダ' to "da", 'ヂ' to "ji", 'ヅ' to "zu", 'デ' to "de", 'ド' to "do",
        'ナ' to "na", 'ニ' to "ni", 'ヌ' to "nu", 'ネ' to "ne", 'ノ' to "no",
        'ハ' to "ha", 'ヒ' to "hi", 'フ' to "fu", 'ヘ' to "he", 'ホ' to "ho",
        'バ' to "ba", 'ビ' to "bi", 'ブ' to "bu", 'ベ' to "be", 'ボ' to "bo",
        'パ' to "pa", 'ピ' to "pi", 'プ' to "pu", 'ペ' to "pe", 'ポ' to "po",
        'マ' to "ma", 'ミ' to "mi", 'ム' to "mu", 'メ' to "me", 'モ' to "mo",
        'ヤ' to "ya", 'ユ' to "yu", 'ヨ' to "yo",
        'ラ' to "ra", 'リ' to "ri", 'ル' to "ru", 'レ' to "re", 'ロ' to "ro",
        'ワ' to "wa", 'ヰ' to "i", 'ヱ' to "e", 'ヲ' to "o", 'ヴ' to "vu",
        'ァ' to "a", 'ィ' to "i", 'ゥ' to "u", 'ェ' to "e", 'ォ' to "o",
        'ャ' to "ya", 'ュ' to "yu", 'ョ' to "yo", 'ヮ' to "wa", 'ヵ' to "ka", 'ヶ' to "ke",
    )

    private val pontuacao = mapOf(
        '。' to ".", '、' to ",", '！' to "!", '？' to "?", '「' to "“", '」' to "”", '『' to "“", '』' to "”",
        '（' to "(", '）' to ")", '：' to ":", '；' to ";", '～' to "~", '〜' to "~", '・' to " ", '…' to "…",
        '，' to ",", '．' to ".", '　' to " ",
    )

    private val macron = mapOf('a' to 'ā', 'i' to 'ī', 'u' to 'ū', 'e' to 'ē', 'o' to 'ō')

    fun ehKana(c: Char) = c in '\u3041'..'\u3096' || c in '\u30A1'..'\u30FA' || c == 'ー' || c == 'ゝ' || c == 'ゞ' || c == 'ヽ' || c == 'ヾ'

    /** Hiragana → katakana (mesma tabela). */
    fun paraKatakana(s: String): String = buildString(s.length) {
        for (c in s) append(if (c in '\u3041'..'\u3096') (c + 0x60) else c)
    }

    /** Converte uma sequência de kana (hiragana ou katakana) em romaji. O que não é kana passa igual. */
    fun deKana(entrada: String): String {
        val s = paraKatakana(entrada)
        val out = StringBuilder()
        var dobrar = false
        var i = 0
        while (i < s.length) {
            val c = s[i]
            val dupla = if (i + 1 < s.length) duplas[s.substring(i, i + 2)] else null
            val silaba: String? = dupla ?: simples[c]
            when {
                c == 'ッ' -> { dobrar = true; i++; continue }
                c == 'ン' -> {
                    // ン antes de vogal ou "y" ganha apóstrofo para não confundir (kan'i ≠ kani).
                    val prox = if (i + 1 < s.length) (duplas[s.substring(i + 1, minOf(i + 3, s.length))] ?: simples[s[i + 1]]) else null
                    out.append(if (prox != null && (prox[0] in "aeiouy")) "n'" else "n")
                }
                c == 'ー' -> {
                    val ult = out.lastOrNull()
                    if (ult != null && ult in macron) out.setCharAt(out.length - 1, macron.getValue(ult)) else if (ult == null) out.append('-')
                }
                c == 'ヽ' || c == 'ヾ' -> {} // marcas de repetição: raras; ignoradas
                silaba != null -> {
                    if (dobrar) out.append(if (silaba.startsWith("ch")) "t" else silaba[0].toString())
                    out.append(silaba)
                    if (dupla != null) i++
                }
                else -> out.append(pontuacao[c] ?: c.toString())
            }
            dobrar = false
            i++
        }
        return out.toString()
    }

    /**
     * Romaji de um pedaço. Usa a pronúncia (ela já traz は→ワ e as vogais longas como ー), mas onde a
     * leitura tem イ e a pronúncia tem ー (エイ → エー), mantém "ei", como no Hepburn modificado.
     */
    fun doPedaco(p: Pedaco): String {
        val leitura = p.leitura?.takeIf { it.isNotBlank() && it != "*" }
        val pron = p.pronuncia?.takeIf { it.isNotBlank() && it != "*" }
        val kana = when {
            leitura == null && pron == null -> return if (p.superficie.all { ehKana(it) }) deKana(p.superficie) else pontuar(p.superficie)
            pron == null -> leitura!!
            leitura == null || leitura.length != pron.length -> pron
            else -> buildString { for (k in pron.indices) append(if (pron[k] == 'ー' && leitura[k] == 'イ') 'イ' else pron[k]) }
        }
        return deKana(kana)
    }

    private fun pontuar(s: String) = buildString { for (c in s) append(pontuacao[c] ?: c.toString()) }

    /** Este pedaço gruda na palavra anterior (sem espaço)? Ex.: 食べ+まし+た → tabemashita. */
    private fun gruda(p: Pedaco, anterior: Pedaco?): Boolean = when (p.classe) {
        // Auxiliar gruda no verbo/adjetivo (tabe+mashita), mas a cópula depois de nome fica separada (gakusei desu).
        "助動詞" -> anterior?.classe in setOf("動詞", "形容詞", "助動詞")
        "動詞" -> p.subclasse == "接尾" || p.subclasse == "非自立"
        "名詞" -> p.subclasse == "接尾"
        "助詞" -> p.subclasse == "接続助詞" && (p.superficie == "て" || p.superficie == "で")
        "記号" -> p.superficie.any { pontuacao[it] in setOf(".", ",", "!", "?", ")", "”", ":", ";") }
        else -> false
    }

    private fun abre(p: Pedaco): Boolean = p.classe == "記号" && p.superficie.any { pontuacao[it] in setOf("(", "“") }

    /** Junta os pedaços de uma linha numa frase em romaji, com espaços entre as palavras. */
    fun frase(pedacos: List<Pedaco>): String {
        val out = StringBuilder()
        var grudarProximo = true
        var anterior: Pedaco? = null
        for (p in pedacos) {
            if (p.superficie.isBlank()) { grudarProximo = out.isEmpty(); if (out.isNotEmpty() && out.last() != ' ') out.append(' '); continue }
            val r = doPedaco(p)
            if (r.isEmpty()) continue
            if (!grudarProximo && !gruda(p, anterior) && out.isNotEmpty() && out.last() != ' ') out.append(' ')
            out.append(r)
            grudarProximo = abre(p)
            anterior = p
        }
        return maiusculas(out.toString().trim().replace(Regex(" {2,}"), " "))
    }

    /** Primeira letra da frase em maiúscula (e depois de . ! ?), como se escreve romaji em frases. */
    fun maiusculas(s: String): String {
        val b = StringBuilder(s)
        var inicio = true
        for (k in b.indices) {
            val c = b[k]
            if (inicio && c.isLetter()) { b.setCharAt(k, c.uppercaseChar()); inicio = false }
            else if (c == '.' || c == '!' || c == '?') inicio = true
            else if (c.isLetterOrDigit()) inicio = false
        }
        return b.toString()
    }
}
