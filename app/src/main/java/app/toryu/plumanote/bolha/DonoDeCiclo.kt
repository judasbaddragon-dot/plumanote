package app.toryu.plumanote.bolha

import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * O Compose precisa de um "dono de ciclo de vida" (normalmente a Activity). Numa janela flutuante
 * criada por um serviço não há Activity, então esta classe faz esse papel para o painel da bolha.
 */
class DonoDeCiclo : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registro = LifecycleRegistry(this)
    private val controle = SavedStateRegistryController.create(this)
    private val loja = ViewModelStore()

    override val lifecycle: Lifecycle get() = registro
    override val savedStateRegistry: SavedStateRegistry get() = controle.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = loja

    /** Liga o dono à view (antes de ela entrar na janela) e já deixa tudo "em primeiro plano". */
    fun prender(v: View) {
        controle.performAttach()
        controle.performRestore(null)
        registro.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registro.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registro.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        v.setViewTreeLifecycleOwner(this)
        v.setViewTreeSavedStateRegistryOwner(this)
        v.setViewTreeViewModelStoreOwner(this)
    }

    fun encerrar() {
        registro.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        registro.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        registro.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        loja.clear()
    }
}
