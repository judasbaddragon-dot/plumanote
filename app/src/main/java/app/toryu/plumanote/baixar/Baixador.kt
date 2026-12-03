package app.toryu.plumanote.baixar

import android.content.Context
import android.widget.Toast
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.logic.RegrasDoBaixador

/** Porta de entrada do baixador para Compartilhar, menu "Pluma" e balão de seleção (1.3). */
object Baixador {

    /** O texto é um link de mídia e o baixador está ligado? */
    fun ehLinkDeMidia(ctx: Context, texto: String?): RegrasDoBaixador.LinkDeMidia? {
        if (!(ctx.applicationContext as PlumaApp).ajustes.baixarLinks) return null
        return RegrasDoBaixador.detectar(texto)
    }

    /**
     * Se for link de mídia, começa o download (precisa ser chamado com o app em primeiro plano,
     * ex.: numa activity) e devolve true. Senão devolve false e quem chamou salva como texto.
     */
    fun tentar(ctx: Context, texto: String?): Boolean {
        val link = ehLinkDeMidia(ctx, texto) ?: return false
        return runCatching {
            BaixadorService.enfileirar(ctx, link.url)
            Toast.makeText(ctx.applicationContext, "Baixando do ${link.plataforma.rotulo}…", Toast.LENGTH_SHORT).show()
        }.isSuccess
    }
}
