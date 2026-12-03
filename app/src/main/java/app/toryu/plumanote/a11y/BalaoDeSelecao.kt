package app.toryu.plumanote.a11y

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.R
import app.toryu.plumanote.baixar.Baixador
import app.toryu.plumanote.share.SalvarSelecaoActivity
import app.toryu.plumanote.data.Origem
import app.toryu.plumanote.data.Salvo
import app.toryu.plumanote.logic.RegrasDoBalao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Balão de seleção (1.2): quando você seleciona um texto em qualquer app, aparece um chip
 * pequeno "Salvar" da Pluma logo acima da seleção. Um toque salva o texto como nota (igual ao
 * "Salvar na Pluma" do menu) e o chip some.
 *
 * Como funciona: o serviço de acessibilidade recebe o evento "seleção de texto mudou"
 * (TYPE_VIEW_TEXT_SELECTION_CHANGED). Só então lemos o trecho selecionado daquele campo.
 * Campos de senha são ignorados. Nada é guardado se você não tocar no chip.
 *
 * O chip some sozinho depois de [VIDA_MS], ou quando a seleção acaba, a tela rola ou você troca de app.
 */
class BalaoDeSelecao(private val servico: AccessibilityService, private val wm: WindowManager) {

    private val main = Handler(Looper.getMainLooper())
    private var chip: View? = null
    /** true depois do addView (isAttachedToWindow só muda no próximo quadro). */
    private var noAr = false
    private var textoAtual: String? = null
    /** App em que a seleção está (para esconder o chip quando outro app vier para a frente). */
    private var pacoteAtual: String? = null
    private var pendente: Runnable? = null
    private val esconderSozinho = Runnable { esconder() }
    /** Campo da seleção atual, para reposicionar o chip se a tela se mexer (ex.: o teclado abrindo). */
    private var noAtual: AccessibilityNodeInfo? = null
    private val reposicionar = Runnable { noAtual?.let { if (runCatching { it.refresh() }.getOrDefault(false)) posicionar(it) } }

    private fun dp(v: Int) = (v * servico.resources.displayMetrics.density).toInt()

    /** Chamado pelo serviço a cada evento que ele recebe (já filtrado pelo nosso pacote). */
    fun aoEvento(e: AccessibilityEvent) {
        when (e.eventType) {
            AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED -> aoMudarSelecao(e)
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> if (chip != null) esconder()
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val p = e.packageName?.toString() ?: return
                // A barrinha Copiar/Colar e o teclado também mandam este evento; só outro app conta.
                if (p != pacoteAtual && p != "com.android.systemui" && !ehTeclado(p)) esconder()
            }
        }
    }

    /** Pacotes dos teclados instalados: o teclado subindo não deve esconder o chip. */
    private val teclados: Set<String> by lazy {
        runCatching {
            servico.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                .inputMethodList.map { it.packageName }.toSet()
        }.getOrDefault(emptySet())
    }

    private fun ehTeclado(pacote: String) = pacote in teclados

    private fun aoMudarSelecao(e: AccessibilityEvent) {
        if (e.isPassword) { esconder(); return }
        val no = e.source
        if (no?.isPassword == true) { esconder(); return }
        // 1) texto do próprio campo + índices da seleção; 2) se o app não expõe, o texto do evento.
        val doNo = no?.takeUnless { it.isShowingHintText }?.let { RegrasDoBalao.trecho(it.text, it.textSelectionStart, it.textSelectionEnd) }
        val texto = doNo ?: RegrasDoBalao.trecho(e.text.joinToString(""), e.fromIndex, e.toIndex)
        if (texto == null) { esconder(); return }
        val pacote = e.packageName?.toString()
        pacoteAtual = pacote
        // Espera a seleção "assentar" (arrastar as alças manda muitos eventos seguidos).
        pendente?.let { main.removeCallbacks(it) }
        pendente = Runnable { pendente = null; mostrar(texto, pacote, no) }.also { main.postDelayed(it, ESPERA_MS) }
    }

    // ------------------------------------------------------------------ Posição

    /** Onde está a seleção na tela: pelos caracteres selecionados, se o app informar; senão, o campo inteiro. */
    private fun retanguloDaSelecao(no: AccessibilityNodeInfo?): RegrasDoBalao.Retangulo? {
        no ?: return null
        val ini = minOf(no.textSelectionStart, no.textSelectionEnd)
        val fim = maxOf(no.textSelectionStart, no.textSelectionEnd)
        val chave = AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY
        if (ini >= 0 && fim > ini && no.availableExtraData?.contains(chave) == true) {
            val args = Bundle().apply {
                putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_START_INDEX, ini)
                putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_LENGTH, (fim - ini).coerceAtMost(MAX_CARACTERES))
            }
            if (runCatching { no.refreshWithExtraData(chave, args) }.getOrDefault(false)) {
                @Suppress("DEPRECATION")
                val rets = no.extras.getParcelableArray(chave)?.map { (it as? RectF)?.let { r -> RegrasDoBalao.Retangulo(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt()) } }
                RegrasDoBalao.unir(rets.orEmpty())?.let { return it }
            }
        }
        val r = Rect().also { no.getBoundsInScreen(it) }
        return RegrasDoBalao.Retangulo(r.left, r.top, r.right, r.bottom).takeUnless { it.vazio }
    }

    // ------------------------------------------------------------------ Chip

    private fun mostrar(texto: String, pacote: String?, no: AccessibilityNodeInfo?) {
        textoAtual = texto; pacoteAtual = pacote; noAtual = no
        if (!posicionar(no)) return
        main.removeCallbacks(esconderSozinho)
        main.postDelayed(esconderSozinho, VIDA_MS)
        // O app pode mudar de lugar logo depois (teclado subindo, barra aparecendo): confere de novo.
        main.removeCallbacks(reposicionar)
        main.postDelayed(reposicionar, 350)
        main.postDelayed(reposicionar, 900)
    }

    /** Coloca (ou move) o chip perto da seleção. false se a janela não pôde ser criada. */
    private fun posicionar(no: AccessibilityNodeInfo?): Boolean {
        val sel = retanguloDaSelecao(no)
        val dm = servico.resources.displayMetrics
        val v = chip ?: criarChip().also { chip = it }
        v.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val (larg, alt) = v.measuredWidth to v.measuredHeight
        // Sem posição conhecida: centralizado, um pouco acima do meio da tela.
        val ref = sel ?: RegrasDoBalao.Retangulo(dm.widthPixels / 2 - 1, dm.heightPixels / 2, dm.widthPixels / 2 + 1, dm.heightPixels / 2 + 1)
        val p = RegrasDoBalao.posicao(ref, larg, alt, dm.widthPixels, dm.heightPixels,
            folgaAcima = dp(60), folgaAbaixo = dp(34), topoMinimo = dp(32), margem = dp(8))
        val lp = (v.layoutParams as? WindowManager.LayoutParams) ?: WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        if (noAr && lp.x == p.x && lp.y == p.y) return true
        lp.x = p.x; lp.y = p.y
        return runCatching { if (noAr) wm.updateViewLayout(v, lp) else { wm.addView(v, lp); noAr = true } }
            .onFailure { if (!noAr) chip = null }.isSuccess
    }

    fun esconder() {
        pendente?.let { main.removeCallbacks(it) }; pendente = null
        main.removeCallbacks(esconderSozinho); main.removeCallbacks(reposicionar)
        chip?.let { if (noAr) runCatching { wm.removeView(it) } }
        chip = null; noAr = false; textoAtual = null; pacoteAtual = null; noAtual = null
    }

    private fun salvar(v: View) {
        val texto = textoAtual ?: return
        v.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        esconder()
        val app = servico.application as PlumaApp
        // 1.3: link de mídia vai pela tela invisível do "Pluma" (o download precisa começar com o app na frente).
        if (Baixador.ehLinkDeMidia(app, texto) != null) {
            runCatching {
                servico.startActivity(
                    android.content.Intent(app, SalvarSelecaoActivity::class.java)
                        .putExtra(android.content.Intent.EXTRA_PROCESS_TEXT, texto)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION),
                )
            }
            return
        }
        app.escopo.launch {
            val msg = when (app.repo.salvarTexto(texto, Origem.SELECTION)) {
                is Salvo.Novo -> "Salvo na Pluma ✓"
                is Salvo.JaExistia -> "Já estava na Pluma"
                is Salvo.Erro -> "Não foi possível salvar"
            }
            withContext(Dispatchers.Main) { Toast.makeText(app, msg, Toast.LENGTH_SHORT).show() }
        }
    }

    /** Pílula minimalista: pena + "Salvar", nas cores do sistema (Material You) quando houver. */
    private fun criarChip(): View {
        val ctx = servico
        val noturno = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val dinamica = Build.VERSION.SDK_INT >= 31 && (ctx.application as PlumaApp).ajustes.corDinamica
        val (fundo, frente) = if (dinamica) {
            if (noturno) ctx.getColor(android.R.color.system_accent1_700) to ctx.getColor(android.R.color.system_accent1_100)
            else ctx.getColor(android.R.color.system_accent1_100) to ctx.getColor(android.R.color.system_accent1_900)
        } else {
            if (noturno) 0xFF753800.toInt() to 0xFFFFDCC2.toInt() else 0xFFFFDCC2.toInt() to 0xFF331200.toInt()
        }
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(14), dp(6))
            background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(fundo) }
            elevation = dp(6).toFloat()
            // Uma folga transparente em volta deixa a sombra aparecer.
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_pena)
                setColorFilter(frente)
                scaleX = 1.6f; scaleY = 1.6f
            }, LinearLayout.LayoutParams(dp(22), dp(22)))
            addView(TextView(ctx).apply {
                text = "Salvar"
                setTextColor(frente)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(6) })
            contentDescription = "Salvar seleção na Pluma"
            isClickable = true
            setOnClickListener { salvar(it) }
        }
    }

    companion object {
        const val VIDA_MS = 4000L
        const val ESPERA_MS = 250L
        const val MAX_CARACTERES = 400
    }
}
