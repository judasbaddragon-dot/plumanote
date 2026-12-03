package app.toryu.plumanote.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Testes da regra de roteamento do Compartilhar (seção 8.1, tabela "Roteamento"). */
class RoteamentoCompartilharTest {

    @Test fun mimeVaiParaAAbaCerta() {
        assertEquals(Destino.TEXTO, destinoDoMime("text/plain"))
        assertEquals(Destino.TEXTO, destinoDoMime("text/html"))
        assertEquals(Destino.TEXTO, destinoDoMime("text/uri-list"))
        assertEquals(Destino.IMAGEM, destinoDoMime("image/png"))
        assertEquals(Destino.IMAGEM, destinoDoMime("IMAGE/JPEG"))
        assertEquals(Destino.VIDEO, destinoDoMime("video/mp4"))
        assertEquals(Destino.DESCONHECIDO, destinoDoMime("application/pdf"))
        assertEquals(Destino.DESCONHECIDO, destinoDoMime(null))
    }

    @Test fun textoSozinho() {
        val p = planejar("  https://exemplo.com  ", emptyList())
        assertEquals("https://exemplo.com", p.texto)
        assertTrue(p.midias.isEmpty())
        assertFalse(p.ligarTextoEMidia)
    }

    @Test fun textoVazioNaoConta() {
        assertNull(planejar("   ", emptyList()).texto)
    }

    @Test fun imagemComLegendaFicaLigada() {
        val p = planejar("legenda", listOf(Anexo(0, "image/jpeg")))
        assertEquals(listOf(0), p.midias)
        assertTrue(p.ligarTextoEMidia)
    }

    @Test fun variosArquivosNaoLigamOTexto() {
        val p = planejar("texto", listOf(Anexo(0, "image/png"), Anexo(1, "video/mp4"), Anexo(2, "text/plain"), Anexo(3, "application/zip")))
        assertEquals(listOf(0, 1), p.midias)
        assertEquals(listOf(2), p.arquivosDeTexto)
        assertFalse(p.ligarTextoEMidia)
    }

    @Test fun mensagensDoToast() {
        assertEquals("Salvo em Texto", mensagemDoToast(ResumoSalvamento(textos = 1)))
        assertEquals("Salvo em Mídia", mensagemDoToast(ResumoSalvamento(midias = 1)))
        assertEquals("Salvo em Texto e Mídia", mensagemDoToast(ResumoSalvamento(textos = 1, midias = 1)))
        assertEquals("Salvos 3 itens no PlumaNote", mensagemDoToast(ResumoSalvamento(midias = 3)))
        assertEquals("Já estava em Texto", mensagemDoToast(ResumoSalvamento(textosDuplicados = 1)))
        assertEquals("Já estava em Mídia", mensagemDoToast(ResumoSalvamento(midiasDuplicadas = 2)))
        assertEquals("Não foi possível salvar", mensagemDoToast(ResumoSalvamento(erros = 1)))
        assertEquals("Não foi possível salvar", mensagemDoToast(ResumoSalvamento()))
    }
}
