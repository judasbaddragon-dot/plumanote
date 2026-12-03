package app.toryu.plumanote.ui

import android.content.ClipboardManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.bolha.BolhaService
import app.toryu.plumanote.data.Salvo
import app.toryu.plumanote.clipboard.AreaDeTransferencia
import app.toryu.plumanote.screenshots.ImportadorDeCapturas
import kotlinx.coroutines.launch

/** As telas do app. A navegação é uma pilha simples: abrir = empilhar; voltar = desempilhar. */
sealed class Tela {
    data object Inicio : Tela()
    data object Busca : Tela()
    data object Revisao : Tela()
    data object Pastas : Tela()
    data object Lixeira : Tela()
    data object Ajustes : Tela()
    data object BoasVindas : Tela()
    data class Texto(val id: String) : Tela()
    data class Midia(val id: String) : Tela()
    data class EditorDeNotas(val id: String) : Tela()
}

/** Filtros da tela inicial, guardados fora da tela para sobreviver à navegação. */
object FiltrosDoInicio {
    /** "texto", "midia" ou o id de uma aba criada pelo usuário. */
    val aba = mutableStateOf("texto")
    val soHoje = mutableStateOf(false)
    val pasta = mutableStateOf<String?>(null)
    val soFixados = mutableStateOf(false)
}

class MainActivity : ComponentActivity() {

    private val app get() = application as PlumaApp
    private val pilha = mutableStateListOf<Tela>()

    /** Recado curto mostrado na tela inicial (ex.: "Copiado salvo em Texto"). */
    val recado = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        pilha.add(if (app.ajustes.onboardingVisto) Tela.Inicio else Tela.BoasVindas)
        setContent { TemaPluma { FundoDoApp { Navegacao() } } }
    }

    fun abrir(t: Tela) { pilha.add(t) }
    fun voltar() { if (pilha.size > 1) pilha.removeAt(pilha.lastIndex) else finish() }
    fun irParaInicio() { pilha.clear(); pilha.add(Tela.Inicio) }

    @Composable
    private fun Navegacao() {
        BackHandler(enabled = pilha.size > 1) { voltar() }
        // Troca de tela suave: a nova entra com um leve deslize e esmaecimento.
        AnimatedContent(
            targetState = pilha.lastOrNull() ?: Tela.Inicio,
            transitionSpec = {
                (fadeIn(tween(220, delayMillis = 40)) + slideInVertically(tween(260)) { it / 24 }) togetherWith fadeOut(tween(120))
            },
            label = "telas",
        ) { t -> TelaAtual(t) }
    }

    @Composable
    private fun TelaAtual(t: Tela) {
        when (t) {
            Tela.Inicio -> TelaInicio(this)
            Tela.Busca -> TelaBusca(this)
            Tela.Revisao -> TelaRevisao(this)
            Tela.Pastas -> TelaPastas(this)
            Tela.Lixeira -> TelaLixeira(this)
            Tela.Ajustes -> TelaAjustes(this)
            Tela.BoasVindas -> TelaBoasVindas { app.ajustes.onboardingVisto = true; irParaInicio() }
            is Tela.Texto -> TelaTexto(this, t.id)
            is Tela.Midia -> TelaMidia(this, t.id)
            is Tela.EditorDeNotas -> TelaEditorDeNotas(this, t.id)
        }
    }

    override fun onResume() {
        super.onResume()
        // Manutenção leve ao abrir: lixeira vencida e capturas de tela novas.
        lifecycleScope.launch {
            app.repo.limparLixeiraVencida()
            if (app.ajustes.importarCapturas) {
                ImportadorDeCapturas.agendar(this@MainActivity)
                val n = runCatching { ImportadorDeCapturas.importarNovas(this@MainActivity) }.getOrDefault(0)
                if (n > 0) recado.value = if (n == 1) "1 captura de tela importada" else "$n capturas de tela importadas"
            }
        }
        getSystemService(ClipboardManager::class.java).addPrimaryClipChangedListener(ouvinteDoClipboard)
        // Religa a bolha se ela estiver ligada nos ajustes (por exemplo depois de atualizar o app).
        BolhaService.garantir(this)
    }

    override fun onPause() {
        getSystemService(ClipboardManager::class.java).removePrimaryClipChangedListener(ouvinteDoClipboard)
        super.onPause()
    }

    private val ouvinteDoClipboard = ClipboardManager.OnPrimaryClipChangedListener { lerAreaDeTransferencia() }

    override fun onWindowFocusChanged(temFoco: Boolean) {
        super.onWindowFocusChanged(temFoco)
        // Desde o Android 10, só dá para ler a área de transferência com o app em foco (seção 8.5).
        if (temFoco) lerAreaDeTransferencia()
    }

    /** "Salvar o copiado" (menu da tela inicial): salva agora o que estiver copiado (mesmo com a leitura automática desligada). */
    fun colarAgora() {
        if (!lerAreaDeTransferencia(forcar = true)) recado.value = "Nada novo para colar"
    }

    /** Salva o que estiver copiado, uma vez só por conteúdo. Só funciona com o app aberto. */
    private fun lerAreaDeTransferencia(forcar: Boolean = false): Boolean {
        if (!forcar && (!app.ajustes.lerAreaDeTransferencia || !app.ajustes.onboardingVisto)) return false
        val c = AreaDeTransferencia.ler(this) ?: return false
        if (!forcar && c.chave == app.ajustes.ultimoClipboard) return false
        lifecycleScope.launch {
            val s = AreaDeTransferencia.salvar(this@MainActivity, c)
            recado.value = if (s is Salvo.Novo || forcar) AreaDeTransferencia.mensagem(s) else null
        }
        return true
    }
}
