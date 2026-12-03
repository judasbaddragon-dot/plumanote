package app.toryu.plumanote

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.toryu.plumanote.data.Origem
import app.toryu.plumanote.data.Salvo
import app.toryu.plumanote.data.Tipo
import app.toryu.plumanote.share.ShareReceiverActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Teste no aparelho/emulador: o receptor do Compartilhar salva o texto sem abrir o app. */
@RunWith(AndroidJUnit4::class)
class CompartilharInstrumentadoTest {

    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as PlumaApp

    @Test fun compartilharTextoSalvaEmTexto() = runBlocking {
        val marca = "teste-compartilhar-${System.nanoTime()} 今日は"
        val i = Intent(app, ShareReceiverActivity::class.java)
            .setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, marca)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(i)
        var achado = false
        repeat(50) {
            if (!achado) {
                achado = app.repo.dao.todosOsItens().any { it.type == Tipo.TEXT && it.body == marca && it.source == Origem.SHARE }
                if (!achado) delay(200)
            }
        }
        assertTrue("o texto compartilhado deveria estar na aba Texto", achado)
    }

    @Test fun mesmoTextoEmDoisMinutosNaoDuplica() = runBlocking {
        val t = "duplicado-${System.nanoTime()}"
        val a = app.repo.salvarTexto(t, Origem.SHARE)
        val b = app.repo.salvarTexto(t, Origem.SHARE)
        assertTrue(a is Salvo.Novo)
        assertTrue(b is Salvo.JaExistia)
        assertEquals((a as Salvo.Novo).item.id, (b as Salvo.JaExistia).item.id)
    }
}
