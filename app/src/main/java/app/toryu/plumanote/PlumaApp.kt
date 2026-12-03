package app.toryu.plumanote

import android.app.Application
import app.toryu.plumanote.data.Ajustes
import app.toryu.plumanote.data.PlumaDb
import app.toryu.plumanote.data.Repositorio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Ponto de partida do processo. Guarda as peças compartilhadas (banco, repositório, ajustes)
 * num lugar só, sem framework de injeção: fica mais fácil de ler e estudar.
 */
class PlumaApp : Application() {
    lateinit var repo: Repositorio
        private set
    lateinit var ajustes: Ajustes
        private set

    /** Escopo que vive enquanto o processo vive: cópias longas (vídeos) não morrem com a tela. */
    val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        instancia = this
        repo = Repositorio(this, PlumaDb.criar(this))
        ajustes = Ajustes(this)
    }

    companion object {
        lateinit var instancia: PlumaApp
            private set
    }
}
