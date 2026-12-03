package app.toryu.plumanote.ui

import android.content.ClipboardManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.data.Origem
import app.toryu.plumanote.data.Salvo
import app.toryu.plumanote.logic.RegrasDeTexto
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
    val aba = mutableStateOf(0) // 0 = Texto, 1 = Mídia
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
        when (val t = pilha.lastOrNull() ?: Tela.Inicio) {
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

    /** Botão "Colar" da tela inicial: salva agora o que estiver copiado (mesmo com a leitura automática desligada). */
    fun colarAgora() {
        if (!lerAreaDeTransferencia(forcar = true)) recado.value = "Nada novo para colar"
    }

    /** Salva o que estiver copiado, uma vez só por conteúdo. Só funciona com o app aberto. */
    private fun lerAreaDeTransferencia(forcar: Boolean = false): Boolean {
        if (!forcar && (!app.ajustes.lerAreaDeTransferencia || !app.ajustes.onboardingVisto)) return false
        val clip = runCatching { getSystemService(ClipboardManager::class.java).primaryClip }.getOrNull() ?: return false
        if (clip.itemCount == 0) return false
        val c = clip.getItemAt(0)
        // Ignora o que o próprio PlumaNote copiou (botão "Copiar").
        if (clip.description?.label?.toString() == "PlumaNote") return false
        val uri = c.uri
        val mime = if (uri != null) contentResolver.getType(uri) else null
        val texto = c.text?.toString()
        val chave = when {
            uri != null && mime != null && (mime.startsWith("image/") || mime.startsWith("video/")) -> "uri:$uri"
            !texto.isNullOrBlank() -> "txt:" + RegrasDeTexto.hash(texto)
            else -> return false
        }
        if (!forcar && chave == app.ajustes.ultimoClipboard) return false
        app.ajustes.ultimoClipboard = chave
        lifecycleScope.launch {
            val s = if (chave.startsWith("uri:")) app.repo.salvarMidia(uri!!, mime, Origem.CLIPBOARD) else app.repo.salvarTexto(texto!!, Origem.CLIPBOARD)
            recado.value = when (s) {
                is Salvo.Novo -> if (s.item.ehMidia) "Copiado salvo em Mídia" else "Copiado salvo em Texto"
                is Salvo.JaExistia -> if (forcar) "Já estava no PlumaNote" else null
                is Salvo.Erro -> if (forcar) "Não foi possível salvar" else null
            }
        }
        return true
    }
}
