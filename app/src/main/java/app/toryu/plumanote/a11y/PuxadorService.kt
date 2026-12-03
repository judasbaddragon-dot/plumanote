package app.toryu.plumanote.a11y

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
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
import kotlin.math.abs

/**
 * Serviço de acessibilidade do PlumaNote. Ele só age quando o usuário toca no puxador ou na bolha:
 *  1. tira um print da tela (takeScreenshot, Android 11+), sem o aviso de "gravar a tela" a cada vez;
 *  2. lê os textos que estão na tela naquele instante, para pegar até texto que não dá para selecionar;
 *  3. (1.1) cola o item escolhido no painel da bolha no campo em que o usuário estava digitando;
 *  4. (1.2) mostra o balão "Salvar" quando um texto é selecionado (ver [BalaoDeSelecao]).
 * Ele NÃO grava digitação, NÃO salva nada sem um toque do usuário e NÃO envia nada para fora.
 *
 * O puxador e o overlay de recorte usam janelas do tipo TYPE_ACCESSIBILITY_OVERLAY, que o próprio
 * serviço de acessibilidade pode desenhar. Por isso não é preciso a permissão "Aparecer sobre outros apps".
 */
class PuxadorService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {

    private lateinit var wm: WindowManager
    private lateinit var ajustes: Ajustes
    private var puxador: PuxadorView? = null
    private var params: WindowManager.LayoutParams? = null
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
        atualizarPuxador()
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
        removerPuxador(); overlay?.fechar(); overlay = null
        balao?.esconder(); balao = null
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(p: SharedPreferences?, chave: String?) {
        if (chave in setOf(Ajustes.PUXADOR_ATIVO, Ajustes.PUXADOR_DIREITA, Ajustes.PUXADOR_MEDIO)) atualizarPuxador()
        if (chave == Ajustes.BALAO_SELECAO && !ajustes.balaoSelecao) balao?.esconder()
    }

    // ------------------------------------------------------------------ Puxador

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    /** Mostra, esconde ou redesenha o puxador conforme os ajustes. */
    private fun atualizarPuxador() {
        removerPuxador()
        if (!ajustes.puxadorAtivo) return
        val direita = ajustes.puxadorDireita
        val medio = ajustes.puxadorMedio
        val v = PuxadorView(this, direita, if (medio) dp(10) else dp(6))
        val alturaTela = resources.displayMetrics.heightPixels
        val altura = dp(84)
        val p = WindowManager.LayoutParams(
            if (medio) dp(28) else dp(20), altura,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or (if (direita) Gravity.END else Gravity.START)
            y = (ajustes.puxadorAltura * (alturaTela - altura)).toInt().coerceAtLeast(0)
        }
        v.aoTocar = { capturar() }
        v.aoArrastar = { dy, xNaTela ->
            p.y = (p.y + dy).coerceIn(0, alturaTela - altura)
            runCatching { wm.updateViewLayout(v, p) }
            // Arrastar até o outro lado da tela troca a borda do puxador.
            val largura = resources.displayMetrics.widthPixels
            if (direita && xNaTela < largura * 0.3f) ajustes.puxadorDireita = false
            if (!direita && xNaTela > largura * 0.7f) ajustes.puxadorDireita = true
        }
        v.aoSoltar = { ajustes.puxadorAltura = p.y.toFloat() / (alturaTela - altura).coerceAtLeast(1) }
        runCatching { wm.addView(v, p); puxador = v; params = p }
    }

    private fun removerPuxador() {
        puxador?.let { runCatching { wm.removeView(it) } }
        puxador = null; params = null
    }

    // ------------------------------------------------------------------ Captura

    /** Toque no puxador: esconde o puxador, fotografa a tela e os textos, e abre o recorte congelado. */
    fun capturar() {
        if (capturando || overlay != null) return
        capturando = true
        puxador?.visibility = View.INVISIBLE
        // Um instante para o puxador sumir antes do print (ele não pode se fotografar).
        puxador?.postDelayed({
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
                        puxador?.visibility = View.VISIBLE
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
        }, 150)
    }

    private fun falhou(msg: String) {
        puxador?.visibility = View.VISIBLE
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

/**
 * A abinha laranja na borda da tela. Toque = recortar; arrastar = mudar de altura
 * (e, levando até o outro lado, mudar de borda).
 */
@SuppressLint("ViewConstructor")
class PuxadorView(servico: AccessibilityService, private val direita: Boolean, private val larguraBarra: Int) : View(servico) {
    var aoTocar: () -> Unit = {}
    var aoArrastar: (dy: Int, xNaTela: Float) -> Unit = { _, _ -> }
    var aoSoltar: () -> Unit = {}

    private val tinta = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF08300.toInt(); alpha = 220 }
    private val limiar = ViewConfiguration.get(servico).scaledTouchSlop
    private var xInicial = 0f
    private var yInicial = 0f
    private var yAnterior = 0f
    private var arrastando = false

    init { contentDescription = "Puxador do PlumaNote: toque para recortar a tela" }

    override fun onDraw(c: Canvas) {
        val l = if (direita) width - larguraBarra.toFloat() else 0f
        val r = RectF(l, 0f, l + larguraBarra, height.toFloat())
        c.drawRoundRect(r, larguraBarra / 2f, larguraBarra / 2f, tinta)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { xInicial = e.rawX; yInicial = e.rawY; yAnterior = e.rawY; arrastando = false }
            MotionEvent.ACTION_MOVE -> {
                if (!arrastando && (abs(e.rawY - yInicial) > limiar || abs(e.rawX - xInicial) > limiar)) arrastando = true
                if (arrastando) { aoArrastar((e.rawY - yAnterior).toInt(), e.rawX); yAnterior = e.rawY }
            }
            MotionEvent.ACTION_UP -> if (arrastando) aoSoltar() else performClick()
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); aoTocar(); return true }
}
