package app.toryu.plumanote.a11y

import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.view.Display
import android.view.WindowManager
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import kotlinx.coroutines.delay
import android.widget.Toast
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.capture.OverlayDeRecorte
import app.toryu.plumanote.data.Ajustes
import app.toryu.plumanote.logic.RegrasDeColar

/**
 * Serviço de acessibilidade do PlumaNote. Ele só age quando o usuário pede (segurar a bolha, bloco do
 * painel rápido, item da bolha ou chip de seleção):
 *  1. tira um print da tela (takeScreenshot, Android 11+), sem o aviso de "gravar a tela" a cada vez;
 *  2. lê os textos que estão na tela naquele instante, para pegar até texto que não dá para selecionar;
 *  3. (1.1) cola o item escolhido no painel da bolha no campo em que o usuário estava digitando;
 *  4. (1.2) mostra o balão "Salvar" quando um texto é selecionado (ver [BalaoDeSelecao]).
 * Ele NÃO grava digitação, NÃO salva nada sem um toque do usuário e NÃO envia nada para fora.
 *
 * O overlay de recorte usa uma janela TYPE_ACCESSIBILITY_OVERLAY, que o próprio serviço pode desenhar.
 * 1.4: a barra lateral (puxador) foi removida; o recorte abre segurando a bolha ou pelo bloco do painel
 * rápido. O nome da classe continua PuxadorService para o Android não desligar a acessibilidade já
 * concedida (o interruptor é guardado pelo nome do componente).
 */
class PuxadorService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var wm: WindowManager
    private lateinit var ajustes: Ajustes
    private val maos = android.os.Handler(android.os.Looper.getMainLooper())
    private var overlay: OverlayDeRecorte? = null
    private var capturando = false
    private var balao: BalaoDeSelecao? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        ativo = this
        wm = getSystemService(WindowManager::class.java)
        ajustes = (application as PlumaApp).ajustes
        ajustes.prefs.registerOnSharedPreferenceChangeListener(this)
        balao = BalaoDeSelecao(this, wm)
        BlocoDeRecorte.atualizar(this)
    }

    /**
     * 1.2: só três eventos chegam aqui (ver res/xml/puxador_service.xml): seleção de texto mudou,
     * rolagem e troca de janela. Eles servem só para mostrar e esconder o balão "Salvar".
     * Digitação não é lida (não assinamos TYPE_VIEW_TEXT_CHANGED).
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        if (e.packageName?.toString() == packageName) return
        if (!ajustes.balaoSelecao) return
        balao?.aoEvento(e)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        ativo = null
        ajustes.prefs.unregisterOnSharedPreferenceChangeListener(this)
        overlay?.fechar(); overlay = null
        BlocoDeRecorte.atualizar(this)
        balao?.esconder(); balao = null
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(p: SharedPreferences?, chave: String?) {
        if (chave == Ajustes.BALAO_SELECAO && !ajustes.balaoSelecao) balao?.esconder()
    }

    // ------------------------------------------------------------------ Captura

    private var aoTerminar: (() -> Unit)? = null

    /**
     * Fotografa a tela e os textos e abre o recorte congelado.
     * [antes] esconde quem pediu (a bolha) para ela não sair no print; [depois] mostra de novo.
     * [fecharPainelRapido]: vindo do bloco do painel rápido, recolhe a cortina antes do print.
     */
    fun capturar(antes: () -> Unit = {}, depois: () -> Unit = {}, fecharPainelRapido: Boolean = false) {
        if (capturando || overlay != null) return
        capturando = true
        aoTerminar = depois
        antes()
        var espera = 150L
        if (fecharPainelRapido) {
            espera = 550L
            if (android.os.Build.VERSION.SDK_INT >= 31) performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        }
        // Um instante para a bolha (ou a cortina) sumir antes do print.
        maos.postDelayed({
            val nos = runCatching { ArvoreDeNos.capturar(this, packageName) }.getOrDefault(emptyList())
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(resultado: ScreenshotResult) {
                    val bmp = runCatching {
                        val hw = Bitmap.wrapHardwareBuffer(resultado.hardwareBuffer, resultado.colorSpace)
                        val copia = hw?.copy(Bitmap.Config.ARGB_8888, false)
                        resultado.hardwareBuffer.close()
                        copia
                    }.getOrNull()
                    capturando = false
                    if (bmp == null) { falhou("Não consegui ler o print da tela."); return }
                    overlay = OverlayDeRecorte(this@PuxadorService, wm, bmp, nos) {
                        overlay = null
                        terminar()
                    }.also { it.abrir() }
                }

                override fun onFailure(codigo: Int) {
                    capturando = false
                    // 5 = ERROR_TAKE_SCREENSHOT_SECURE_WINDOW (Android 14+): banco, streaming etc.
                    val msg = if (codigo == 5) "Esta tela não permite recorte."
                    // O Android limita a 1 print por segundo.
                    else if (codigo == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) "Espere um segundo e tente de novo."
                    else "Não foi possível recortar esta tela (código $codigo)."
                    falhou(msg)
                }
            })
        }, espera)
    }

    private fun terminar() { aoTerminar?.invoke(); aoTerminar = null }

    private fun falhou(msg: String) {
        terminar()
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    // ------------------------------------------------------------------ Colar (bolha, 1.1)

    /**
     * O campo de texto em que o usuário estava digitando (foco de entrada), em qualquer janela
     * de app. Só é procurado quando ele toca num item da bolha.
     */
    private fun campoFocado(): AccessibilityNodeInfo? {
        rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }?.let { return it }
        for (w in windows) {
            if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            w.root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }?.let { return it }
        }
        return null
    }

    private fun textoDoCampo(n: AccessibilityNodeInfo): String = if (n.isShowingHintText) "" else n.text?.toString() ?: ""

    /**
     * Cola [texto] no campo focado. Primeiro tenta o Colar normal (ACTION_PASTE, com o texto já na
     * área de transferência). Se o app ignorar, escreve direto (ACTION_SET_TEXT), inserindo na posição
     * do cursor. Devolve false se não houver campo focado.
     */
    suspend fun colarTexto(texto: String): Boolean {
        val no = campoFocado() ?: return false
        val antes = textoDoCampo(no)
        val ini0 = no.textSelectionStart; val fim0 = no.textSelectionEnd
        if (no.performAction(AccessibilityNodeInfo.ACTION_PASTE)) {
            delay(180)
            no.refresh()
            if (textoDoCampo(no) != antes) return true
        }
        val (novo, pos) = RegrasDeColar.inserir(antes, ini0, fim0, texto)
        val ok = no.performAction(
            AccessibilityNodeInfo.ACTION_SET_TEXT,
            Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, novo) },
        )
        if (ok) {
            no.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, Bundle().apply {
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, pos)
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, pos)
            })
        }
        return ok
    }

    /** Colar o que já está na área de transferência (usado para imagens com Uri). */
    fun colarDaAreaDeTransferencia(): Boolean = campoFocado()?.performAction(AccessibilityNodeInfo.ACTION_PASTE) ?: false

    companion object {
        /** O serviço em execução (ou null se a acessibilidade estiver desligada). */
        @Volatile var ativo: PuxadorService? = null
            private set
    }
}
