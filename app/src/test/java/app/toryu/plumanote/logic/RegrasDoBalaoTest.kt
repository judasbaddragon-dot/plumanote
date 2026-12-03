package app.toryu.plumanote.logic

import app.toryu.plumanote.logic.RegrasDoBalao.Ponto
import app.toryu.plumanote.logic.RegrasDoBalao.Retangulo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegrasDoBalaoTest {

    @Test fun recortaASelecao() {
        assertEquals("mundo", RegrasDoBalao.trecho("olá mundo!", 4, 9))
    }

    @Test fun aceitaSelecaoDeTrasParaFrente() {
        assertEquals("mundo", RegrasDoBalao.trecho("olá mundo!", 9, 4))
    }

    @Test fun ignoraSelecaoVaziaOuSoCursor() {
        assertNull(RegrasDoBalao.trecho("olá", 2, 2))
        assertNull(RegrasDoBalao.trecho("", 0, 0))
        assertNull(RegrasDoBalao.trecho(null, 0, 3))
        assertNull(RegrasDoBalao.trecho("a   b", 1, 4))
    }

    @Test fun ignoraIndicesInvalidos() {
        assertNull(RegrasDoBalao.trecho("olá", -1, 2))
        assertNull(RegrasDoBalao.trecho("olá", 1, 10))
    }

    @Test fun tiraEspacosDasPontas() {
        assertEquals("texto", RegrasDoBalao.trecho("  texto  ", 0, 9))
    }

    private fun pos(sel: Retangulo) = RegrasDoBalao.posicao(sel, 200, 80, 1080, 2340, 160, 90, 100, 16)

    @Test fun ficaAcimaECentralizado() {
        assertEquals(Ponto(440, 1000 - 160 - 80), pos(Retangulo(400, 1000, 680, 1050)))
    }

    @Test fun semEspacoEmCimaVaiParaBaixo() {
        assertEquals(Ponto(440, 250 + 90), pos(Retangulo(400, 200, 680, 250)))
    }

    @Test fun naoSaiDasLaterais() {
        assertEquals(16, pos(Retangulo(0, 1000, 40, 1050)).x)
        assertEquals(1080 - 200 - 16, pos(Retangulo(1040, 1000, 1080, 1050)).x)
    }

    @Test fun naoSaiPorBaixo() {
        assertEquals(2340 - 80 - 16, pos(Retangulo(400, 120, 680, 2330)).y)
    }

    @Test fun uneRetangulosDosCaracteres() {
        val r = RegrasDoBalao.unir(listOf(Retangulo(10, 20, 30, 40), null, Retangulo(5, 60, 50, 80), Retangulo(0, 0, 0, 0)))
        assertEquals(Retangulo(5, 20, 50, 80), r)
        assertNull(RegrasDoBalao.unir(listOf(null)))
    }
}
