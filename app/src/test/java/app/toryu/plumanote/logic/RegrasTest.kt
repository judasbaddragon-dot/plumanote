package app.toryu.plumanote.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/** Testes das regras de texto, da Revisão do dia e da lixeira. */
class RegrasTest {

    @Test fun detectaJapones() {
        assertTrue(RegrasDeTexto.temJapones("今日は新しい言葉を勉強しましたか？"))
        assertTrue(RegrasDeTexto.temJapones("カタカナ"))
        assertFalse(RegrasDeTexto.temJapones("olá, mundo"))
    }

    @Test fun achaLinks() {
        assertEquals(listOf("https://a.com/x", "http://b.org"), RegrasDeTexto.links("veja https://a.com/x. e (http://b.org)"))
    }

    @Test fun duplicadoSoDentroDeDoisMinutos() {
        val agora = 10_000_000L
        assertTrue(RegrasDeTexto.ehDuplicado(agora, agora - 60_000))
        assertFalse(RegrasDeTexto.ehDuplicado(agora, agora - 3 * 60_000))
        assertFalse(RegrasDeTexto.ehDuplicado(agora, null))
        assertEquals(RegrasDeTexto.hash(" abc "), RegrasDeTexto.hash("abc"))
    }

    @Test fun csvEscapaCampos() {
        val csv = RegrasDeTexto.csvDeCartoes(listOf("a,b" to "", "diz \"oi\"" to "verso", "linha1\nlinha2" to ""))
        assertEquals("frente,verso\n\"a,b\",\n\"diz \"\"oi\"\"\",verso\n\"linha1\nlinha2\",\n", csv)
    }

    @Test fun resumoCortaNaPrimeiraLinha() {
        assertEquals("primeira", RegrasDeTexto.resumo("\n  primeira  \nsegunda"))
        assertEquals("abcd…", RegrasDeTexto.resumo("abcdefgh", 5))
    }

    @Test fun inicioDoDiaNoFusoDeSaoPaulo() {
        val sp = ZoneId.of("America/Sao_Paulo")
        val agora = ZonedDateTime.of(2026, 12, 3, 14, 32, 0, 0, sp).toInstant().toEpochMilli()
        val esperado = ZonedDateTime.of(2026, 12, 3, 0, 0, 0, 0, sp).toInstant().toEpochMilli()
        assertEquals(esperado, RegrasDaRevisao.inicioDoDia(agora, sp))
    }

    @Test fun apagarORestoPreservaSelecionadosEMantidos() {
        val r = RegrasDaRevisao.paraALixeira(listOf("a", "b", "c", "d"), selecionados = setOf("a"), mantidos = setOf("c"))
        assertEquals(listOf("b", "d"), r)
    }

    @Test fun lixeiraVenceEm30Dias() {
        val dia = 86_400_000L
        assertFalse(RegrasDaRevisao.venceuNaLixeira(0, 29 * dia))
        assertTrue(RegrasDaRevisao.venceuNaLixeira(0, 30 * dia))
    }
}
