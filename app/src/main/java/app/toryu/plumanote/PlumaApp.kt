package app.toryu.plumanote

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import app.toryu.plumanote.data.Ajustes
import app.toryu.plumanote.data.PlumaDb
import app.toryu.plumanote.data.Repositorio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Ponto de partida do processo. Guarda as peças compartilhadas (banco, repositório, ajustes)
 * num lugar só, sem framework de injeção: fica mais fácil de ler e estudar.
 */
class PlumaApp : Application(), ImageLoaderFactory {
    lateinit var repo: Repositorio
        private set
    lateinit var ajustes: Ajustes
        private set

    /** Escopo que vive enquanto o processo vive: cópias longas (vídeos) não morrem com a tela. */
    val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        instancia = this
        repo = Repositorio(this) { PlumaDb.criar(this) }
        ajustes = Ajustes(this)
        // Trabalho que não precisa atrasar a abertura: miniaturas que faltam (itens da 1.0).
        escopo.launch { kotlinx.coroutines.delay(4000); runCatching { repo.completarMiniaturas() } }
    }

    /**
     * Carregador de imagens (Coil) com cache em memória e em disco. As miniaturas já vêm
     * reduzidas do disco; o cache em memória evita decodificar de novo ao rolar a lista.
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.20).build() }
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("imagens")).maxSizeBytes(64L * 1024 * 1024).build() }
        .crossfade(true)
        .respectCacheHeaders(false)
        .build()

    companion object {
        lateinit var instancia: PlumaApp
            private set
    }
}
