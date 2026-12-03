package app.toryu.plumanote.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class RegrasDeColarTest {
    @Test fun insereNoCursor() = assertEquals("olá mundo" to 4, RegrasDeColar.inserir("mundo", 0, 0, "olá ").let { it })

    @Test fun substituiASelecao() = assertEquals("eu gosto de chá" to 15, RegrasDeColar.inserir("eu gosto de café", 12, 16, "chá"))

    @Test fun cursorInvalidoVaiParaOFim() = assertEquals("abc123" to 6, RegrasDeColar.inserir("abc", -1, -1, "123"))

    @Test fun campoVazio() = assertEquals("こんにちは" to 5, RegrasDeColar.inserir("", 0, 0, "こんにちは"))

    @Test fun selecaoInvertidaViraCursor() = assertEquals("aXbc" to 2, RegrasDeColar.inserir("abc", 1, 0, "X"))
}
