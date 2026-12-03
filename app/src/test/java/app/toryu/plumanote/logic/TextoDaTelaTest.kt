package app.toryu.plumanote.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Testes da interseção dos nós de acessibilidade com o recorte (seção 8.2). */
class TextoDaTelaTest {

    private fun no(t: String, l: Int, top: Int, r: Int, b: Int) = NoDeTexto(t, Retangulo(l, top, r, b))

    @Test fun intersecao() {
        val a = Retangulo(0, 0, 100, 100)
        assertEquals(Retangulo(50, 50, 100, 100), a.intersecao(Retangulo(50, 50, 200, 200)))
        assertNull(a.intersecao(Retangulo(100, 0, 200, 100))) // só encostam
        assertEquals(Retangulo(10, 20, 30, 40), Retangulo.deCantos(30, 40, 10, 20))
    }

    @Test fun pegaSoOQueCaiDentroNaOrdemDeLeitura() {
        val nos = listOf(
            no("segunda linha", 0, 100, 300, 140),
            no("direita", 200, 0, 300, 40),
            no("esquerda", 0, 5, 150, 40),
            no("fora", 0, 900, 300, 940),
        )
        val t = TextoDaTela.textoNaSelecao(nos, Retangulo(0, 0, 400, 200))
        assertEquals("esquerda\ndireita\nsegunda linha", t)
    }

    @Test fun noPoucoDentroNaoConta() {
        // Só 10% do nó dentro da seleção.
        val nos = listOf(no("quase fora", 0, 0, 100, 100))
        assertEquals("", TextoDaTela.textoNaSelecao(nos, Retangulo(90, 0, 200, 100)))
    }

    @Test fun paiEFilhoComMesmoTextoNaoDuplicam() {
        val nos = listOf(no("今日は新しい言葉", 0, 0, 300, 50), no("今日は新しい言葉", 10, 5, 290, 45))
        assertEquals("今日は新しい言葉", TextoDaTela.textoNaSelecao(nos, Retangulo(0, 0, 300, 50)))
    }

    @Test fun textoPobrePedeOcr() {
        val sel = Retangulo(0, 0, 1000, 1000) // 1.000.000 px² → precisa de ~250 caracteres
        assertTrue(TextoDaTela.textoPobre("", sel))
        assertTrue(TextoDaTela.textoPobre("oi", sel))
        assertFalse(TextoDaTela.textoPobre("x".repeat(300), sel))
    }

    @Test fun uniaoDoOcrPrefereJapones() {
        assertEquals("今日は", TextoDaTela.unirOcr("今日は", "4 H 1 t"))
        assertEquals("Hello world", TextoDaTela.unirOcr("Hel1o", "Hello world"))
    }
}
