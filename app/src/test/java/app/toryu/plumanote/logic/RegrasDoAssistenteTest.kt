package app.toryu.plumanote.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegrasDoAssistenteTest {
    @Test fun tipos() {
        assertEquals("text/plain", RegrasDoAssistente.tipo(false, null))
        assertEquals("text/plain", RegrasDoAssistente.tipo(false, "image/png"))
        assertEquals("image/png", RegrasDoAssistente.tipo(true, "image/png"))
        assertEquals("image/*", RegrasDoAssistente.tipo(true, null))
        assertEquals("image/*", RegrasDoAssistente.tipo(true, "lixo"))
    }

    @Test fun grokAceita() {
        assertTrue(RegrasDoAssistente.grokAceita("text/plain"))
        assertTrue(RegrasDoAssistente.grokAceita("image/png"))
        assertTrue(RegrasDoAssistente.grokAceita("video/mp4"))
        assertFalse(RegrasDoAssistente.grokAceita("video/webm"))
    }

    @Test fun prefereAtividadePrincipal() {
        assertEquals(RegrasDoAssistente.ATIVIDADE_GROK, RegrasDoAssistente.escolherAtividade(listOf("ai.x.grok.main.GrokBotShareActivity", RegrasDoAssistente.ATIVIDADE_GROK)))
        assertEquals("x", RegrasDoAssistente.escolherAtividade(listOf("x")))
        assertNull(RegrasDoAssistente.escolherAtividade(emptyList()))
    }
}
