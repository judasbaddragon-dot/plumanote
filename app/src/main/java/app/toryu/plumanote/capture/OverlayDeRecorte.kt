package app.toryu.plumanote.capture

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.data.Origem
import app.toryu.plumanote.logic.NoDeTexto
import app.toryu.plumanote.logic.Retangulo
import app.toryu.plumanote.logic.TextoDaTela
import app.toryu.plumanote.ocr.LeitorOcr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Overlay de recorte (seções 7.6 e 8.2). Mostra a tela CONGELADA (o print), deixa arrastar
 * um retângulo e, ao soltar, abre um painel baixo com a miniatura e o texto detectado (editável).
 *
 * É feito com Views comuns (e não Compose) porque vive dentro do serviço de acessibilidade,
 * fora de qualquer Activity.
 */
class OverlayDeRecorte(
    contexto: Context,
    private val wm: WindowManager,
    private val print: Bitmap,
    private val nos: List<NoDeTexto>,
    private val aoFechar: () -> Unit,
) {
    private val ctx = ContextThemeWrapper(contexto, android.R.style.Theme_DeviceDefault)
    private val laranja = 0xFFF08300.toInt()
    private val raiz = Raiz(ctx)
    private val selecao = SelecaoView(ctx)
    private val topo = TextView(ctx)
    private var painel: View? = null
    private var aberto = false

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    fun abrir() {
        raiz.addView(selecao, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        // Barra de cima: título, dica e o ✕ para cancelar.
        val barra = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(36), dp(8), dp(8)); setBackgroundColor(0x99000000.toInt())
        }
        topo.apply { text = "Recortar · arraste um retângulo e solte"; setTextColor(Color.WHITE); textSize = 15f }
        barra.addView(topo, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        barra.addView(Button(ctx).apply { text = "✕"; contentDescription = "Cancelar"; setOnClickListener { fechar() } })
        raiz.addView(barra, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP))

        selecao.aoSoltar = { r -> mostrarPainel(r) }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE,
        ).apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        }
        wm.addView(raiz, p); aberto = true
    }

    fun fechar() {
        if (!aberto) return
        aberto = false
        runCatching { wm.removeView(raiz) }
        aoFechar()
    }

    /** Depois de soltar o dedo: recorta o print e mostra o painel de confirmação. */
    private fun mostrarPainel(naView: RectF) {
        // A View cobre a tela inteira; converte para pixels do print (normalmente a escala é 1).
        val local = IntArray(2).also { selecao.getLocationOnScreen(it) }
        val ex = print.width.toFloat() / selecao.width.coerceAtLeast(1)
        val ey = print.height.toFloat() / selecao.height.coerceAtLeast(1)
        val noPrint = Rect((naView.left * ex).toInt(), (naView.top * ey).toInt(), (naView.right * ex).toInt(), (naView.bottom * ey).toInt())
        if (!noPrint.intersect(0, 0, print.width, print.height) || noPrint.width() < 8 || noPrint.height() < 8) { selecao.limpar(); return }
        val recorte = Bitmap.createBitmap(print, noPrint.left, noPrint.top, noPrint.width(), noPrint.height())
        val naTela = Retangulo(
            (naView.left + local[0]).toInt(), (naView.top + local[1]).toInt(),
            (naView.right + local[0]).toInt(), (naView.bottom + local[1]).toInt(),
        )
        val textoDosNos = TextoDaTela.textoNaSelecao(nos, naTela)

        val app = ctx.applicationContext as PlumaApp
        val campo = EditText(ctx).apply {
            setText(textoDosNos); hint = "Texto (pode editar ou anotar aqui)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2; maxLines = 6; setTextColor(Color.WHITE); setHintTextColor(0xFF9A918A.toInt())
        }
        val status = TextView(ctx).apply { setTextColor(0xFFFFB060.toInt()); textSize = 12f }
        val salvarTexto = CheckBox(ctx).apply { text = "salvar texto"; isChecked = textoDosNos.isNotBlank(); setTextColor(Color.WHITE) }
        val salvarRecorte = CheckBox(ctx).apply { text = "salvar recorte"; isChecked = true; setTextColor(Color.WHITE) }

        // Camada 2: OCR, quando a acessibilidade não trouxe texto suficiente.
        if (TextoDaTela.textoPobre(textoDosNos, Retangulo(0, 0, noPrint.width(), noPrint.height()))) {
            status.text = "Lendo o texto da imagem (OCR, no aparelho)…"
            app.escopo.launch {
                val ocr = runCatching { LeitorOcr.ler(recorte) }.getOrDefault("")
                withContext(Dispatchers.Main) {
                    val atual = campo.text.toString()
                    if (ocr.isNotBlank() && atual == textoDosNos && ocr.length > atual.length) {
                        campo.setText(ocr); salvarTexto.isChecked = true
                        status.text = "Texto lido por OCR. Confira: o OCR pode errar."
                    } else status.text = if (ocr.isBlank() && atual.isBlank()) "Nenhum texto encontrado. Você pode anotar algo." else ""
                }
            }
        }

        val miniatura = ImageView(ctx).apply { setImageBitmap(recorte); adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER }
        val ajustar = Button(ctx).apply { text = "Ajustar"; setOnClickListener { removerPainel(); selecao.limpar() } }
        val ok = Button(ctx).apply {
            text = "OK"
            setOnClickListener {
                val t = campo.text.toString().trim()
                val querTexto = salvarTexto.isChecked && t.isNotEmpty()
                val querRecorte = salvarRecorte.isChecked
                if (!querTexto && !querRecorte) { fechar(); return@setOnClickListener }
                app.escopo.launch {
                    // Recorte + texto ficam ligados; o texto também vai no corpo da mídia, para a busca achar.
                    if (querRecorte) app.repo.salvarRecorte(recorte, if (querTexto) t else null, corpo = t)
                    else app.repo.salvarTexto(t, Origem.CAPTURE)
                    withContext(Dispatchers.Main) { Toast.makeText(ctx, "Salvo no PlumaNote", Toast.LENGTH_SHORT).show() }
                }
                fechar()
            }
        }

        val caixa = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(24))
            background = GradientDrawable().apply { setColor(0xF21C1814.toInt()); cornerRadii = floatArrayOf(dp(18).toFloat(), dp(18).toFloat(), dp(18).toFloat(), dp(18).toFloat(), 0f, 0f, 0f, 0f) }
            addView(TextView(ctx).apply { text = "Recorte"; setTextColor(laranja); textSize = 16f })
            val linha = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            linha.addView(miniatura, LinearLayout.LayoutParams(dp(96), dp(96)).apply { rightMargin = dp(12) })
            linha.addView(campo, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(linha)
            addView(status)
            addView(LinearLayout(ctx).apply { addView(salvarTexto); addView(salvarRecorte) })
            addView(LinearLayout(ctx).apply {
                gravity = Gravity.END
                addView(ajustar); addView(ok)
            })
        }
        painel = caixa
        raiz.addView(caixa, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        topo.text = "Recorte pronto"
    }

    private fun removerPainel() { painel?.let { raiz.removeView(it) }; painel = null; topo.text = "Recortar · arraste um retângulo e solte" }

    /** Raiz que fecha o overlay com o botão Voltar. */
    private inner class Raiz(c: Context) : FrameLayout(c) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                if (painel != null) { removerPainel(); selecao.limpar() } else fechar()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    /** Desenha o print congelado, escurece fora da seleção e contorna o retângulo em laranja. */
    @SuppressLint("ViewConstructor")
    private inner class SelecaoView(c: Context) : View(c) {
        var aoSoltar: (RectF) -> Unit = {}
        private var x0 = 0f; private var y0 = 0f
        private var r: RectF? = null
        private var travado = false
        private val escuro = Paint().apply { color = 0x88000000.toInt() }
        private val borda = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = laranja; style = Paint.Style.STROKE; strokeWidth = dp(2).toFloat() }
        private val destino = Rect()

        init { contentDescription = "Tela congelada para recorte" }

        fun limpar() { r = null; travado = false; invalidate() }

        override fun onDraw(c: Canvas) {
            destino.set(0, 0, width, height)
            c.drawBitmap(print, null, destino, null)
            val s = r
            if (s == null) { c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), escuro); return }
            // Escurece as quatro faixas fora da seleção.
            c.drawRect(0f, 0f, width.toFloat(), s.top, escuro)
            c.drawRect(0f, s.bottom, width.toFloat(), height.toFloat(), escuro)
            c.drawRect(0f, s.top, s.left, s.bottom, escuro)
            c.drawRect(s.right, s.top, width.toFloat(), s.bottom, escuro)
            c.drawRect(s, borda)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (travado) return true
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.x; y0 = e.y; r = RectF(x0, y0, x0, y0) }
                MotionEvent.ACTION_MOVE -> { r = RectF(minOf(x0, e.x), minOf(y0, e.y), maxOf(x0, e.x), maxOf(y0, e.y)); invalidate() }
                MotionEvent.ACTION_UP -> {
                    val s = r ?: return true
                    if (s.width() < dp(16) || s.height() < dp(16)) { limpar(); return true }
                    travado = true; invalidate(); aoSoltar(s)
                }
            }
            return true
        }
    }
}
