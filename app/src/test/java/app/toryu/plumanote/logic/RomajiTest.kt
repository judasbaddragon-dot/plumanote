package app.toryu.plumanote.logic

import com.atilika.kuromoji.ipadic.Tokenizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RomajiTest {
    @Test fun kanaSimples() {
        assertEquals("sakura", Romaji.deKana("さくら"))
        assertEquals("shinbun", Romaji.deKana("しんぶん"))
        assertEquals("tsuchi", Romaji.deKana("つち"))
        assertEquals("fuji", Romaji.deKana("ふじ"))
    }

    @Test fun duplasEPequenos() {
        assertEquals("kyōto", Romaji.deKana("キョート"))
        assertEquals("jaketto", Romaji.deKana("ジャケット"))
        assertEquals("fōku", Romaji.deKana("フォーク"))
        assertEquals("pātī", Romaji.deKana("パーティー"))
    }

    @Test fun sokuon() {
        assertEquals("kitte", Romaji.deKana("きって"))
        assertEquals("matcha", Romaji.deKana("まっちゃ"))
        assertEquals("zasshi", Romaji.deKana("ざっし"))
    }

    @Test fun nAntesDeVogal() {
        assertEquals("kan'i", Romaji.deKana("かんい"))
        assertEquals("kin'yōbi", Romaji.deKana("キンヨービ"))
        assertEquals("sanpo", Romaji.deKana("さんぽ"))
    }

    @Test fun pedacoUsaPronunciaMasMantemEi() {
        // 先生: leitura センセイ, pronúncia センセー → sensei (Hepburn modificado)
        assertEquals("sensei", Romaji.doPedaco(Romaji.Pedaco("先生", "センセイ", "センセー", "名詞")))
        // 東京: トウキョウ / トーキョー → tōkyō
        assertEquals("tōkyō", Romaji.doPedaco(Romaji.Pedaco("東京", "トウキョウ", "トーキョー", "名詞")))
        // partícula は → wa
        assertEquals("wa", Romaji.doPedaco(Romaji.Pedaco("は", "ハ", "ワ", "助詞")))
        // sem leitura: kana passa direto, latino fica igual
        assertEquals("abc", Romaji.doPedaco(Romaji.Pedaco("abc", "*", "*", "名詞")))
    }

    @Test fun fraseJuntaAuxiliares() {
        val p = listOf(
            Romaji.Pedaco("ご飯", "ゴハン", "ゴハン", "名詞", "一般"),
            Romaji.Pedaco("を", "ヲ", "ヲ", "助詞", "格助詞"),
            Romaji.Pedaco("食べ", "タベ", "タベ", "動詞", "自立"),
            Romaji.Pedaco("まし", "マシ", "マシ", "助動詞", "*"),
            Romaji.Pedaco("た", "タ", "タ", "助動詞", "*"),
            Romaji.Pedaco("。", "。", "。", "記号", "句点"),
        )
        assertEquals("Gohan o tabemashita.", Romaji.frase(p))
    }

    @Test fun comKuromojiDeVerdade() {
        // No teste de unidade o dicionário vem do próprio jar (no APK ele é baixado sob demanda).
        val t = Tokenizer()
        fun r(s: String) = Romaji.frase(t.tokenize(s).map { Romaji.Pedaco(it.surface, it.reading, it.pronunciation, it.partOfSpeechLevel1, it.partOfSpeechLevel2) })
        assertEquals("Watashi wa gakusei desu.", r("私は学生です。"))
        assertEquals("Tōkyō e ikimasu", r("東京へ行きます"))
        val k = r("今日はいい天気ですね")
        assertTrue(k, k.startsWith("Kyō wa ii tenki desu"))
        assertEquals("Kyō wa ii tenki desu ne. Tōkyō e ikimasu.", r("今日はいい天気ですね。東京へ行きます。"))
    }

    @Test fun naoEhKana() {
        assertFalse(Romaji.ehKana('a'))
        assertTrue(Romaji.ehKana('ー'))
    }
}
