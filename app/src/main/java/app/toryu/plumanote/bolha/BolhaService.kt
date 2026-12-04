package app.toryu.plumanote.bolha

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.R
import app.toryu.plumanote.a11y.PuxadorService
import app.toryu.plumanote.clipboard.AreaDeTransferencia
import app.toryu.plumanote.data.Item
import app.toryu.plumanote.ui.MainActivity
import app.toryu.plumanote.ui.TemaPluma
import app.toryu.plumanote.ui.compartilharArquivo
import app.toryu.plumanote.ui.compartilharTexto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Bolha flutuante da Pluma (1.1).
 *
 * - A bolha é uma janelinha redonda e discreta na borda da tela ("Aparecer sobre outros apps").
 * - Tocar nela abre o painel (uma folha arredondada que sobe de baixo) com Texto, Mídia e as abas
 *   do usuário, com rolagem sem limite.
 * - Tocar num item fecha o painel e cola o item no campo em que você estava, usando o serviço de
 *   acessibilidade que já existe (ACTION_PASTE; se o app ignorar, ACTION_SET_TEXT).
 * - Imagem/vídeo: vai para a área de transferência como Uri e a Pluma tenta colar. Como não dá para
 *   saber se o app aceitou, aparece por alguns segundos um "Não colou? Compartilhar".
 * - Com o painel aberto (janela nossa em foco) o Android deixa ler a área de transferência, então o
 *   botão "Salvar copiado" funciona mesmo por cima de outro app.
 *
 * Roda como serviço em primeiro plano (notificação discreta), senão o Android o encerraria.
 */
class BolhaService : Service() {

    private lateinit var wm: WindowManager
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val app get() = application as PlumaApp

    private var bolha: BolhaView? = null
    private var paramsBolha: WindowManager.LayoutParams? = null
    private var painel: View? = null
    private var donoDoPainel: DonoDeCiclo? = null
    private var chip: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WindowManager::class.java)
        ativo = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACAO_PARAR) { app.ajustes.bolhaAtiva = false; stopSelf(); return START_NOT_STICKY }
        iniciarEmPrimeiroPlano()
        if (!Settings.canDrawOverlays(this) || !app.ajustes.bolhaAtiva) { stopSelf(); return START_NOT_STICKY }
        if (bolha == null) mostrarBolha()
        return START_STICKY
    }

    override fun onDestroy() {
        ativo = null
        fecharPainel(); tirarChip()
        bolha?.let { runCatching { wm.removeView(it) } }; bolha = null
        escopo.cancel()
        super.onDestroy()
    }

    /** O tema claro/escuro mudou: redesenha a bolha com as cores novas. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        bolha?.invalidate()
        if (painel != null) { fecharPainel(); abrirPainel() }
    }

    // ------------------------------------------------------------------ Notificação

    private fun iniciarEmPrimeiroPlano() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CANAL) == null) {
            nm.createNotificationChannel(NotificationChannel(CANAL, "Bolha da Pluma", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Mantém a bolha flutuante ligada. Pode silenciar à vontade."
                setShowBadge(false)
            })
        }
        val abrir = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val parar = PendingIntent.getService(this, 1, Intent(this, BolhaService::class.java).setAction(ACAO_PARAR), PendingIntent.FLAG_IMMUTABLE)
        val n: Notification = NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_pena)
            .setContentTitle("Bolha da Pluma ligada")
            .setContentText("Toque na bolha para colar seus recortes.")
            .setOngoing(true).setSilent(true).setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(abrir)
            .addAction(0, "Desligar bolha", parar)
            .build()
        val tipo = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, 7, n, tipo)
    }

    // ------------------------------------------------------------------ Bolha

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun larguraTela() = wm.currentWindowMetrics.bounds.width()
    private fun alturaTela() = wm.currentWindowMetrics.bounds.height()

    private fun mostrarBolha() {
        val lado = dp(46)
        val v = BolhaView(this)
        val p = WindowManager.LayoutParams(
            lado, lado, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (app.ajustes.bolhaDireita) larguraTela() - lado - dp(6) else dp(6)
            y = (app.ajustes.bolhaAltura * (alturaTela() - lado)).toInt()
        }
        v.aoTocar = { abrirPainel() }
        // 1.4: segurar a bolha abre direto o recorte da tela (o mesmo da antiga barra lateral).
        v.aoSegurar = { recortar() }
        v.aoArrastar = { dx, dy ->
            p.x = (p.x + dx).coerceIn(0, larguraTela() - lado)
            p.y = (p.y + dy).coerceIn(0, alturaTela() - lado)
            runCatching { wm.updateViewLayout(v, p) }
        }
        v.aoSoltar = {
            // Gruda na borda mais próxima, com uma animação curta.
            val direita = p.x + lado / 2 > larguraTela() / 2
            val alvo = if (direita) larguraTela() - lado - dp(6) else dp(6)
            ValueAnimator.ofInt(p.x, alvo).apply {
                duration = 220; interpolator = DecelerateInterpolator()
                addUpdateListener { p.x = it.animatedValue as Int; runCatching { wm.updateViewLayout(v, p) } }
                start()
            }
            app.ajustes.bolhaDireita = direita
            app.ajustes.bolhaAltura = p.y.toFloat() / (alturaTela() - lado).coerceAtLeast(1)
        }
        runCatching { wm.addView(v, p); bolha = v; paramsBolha = p }
            .onFailure { Toast.makeText(this, "Não consegui mostrar a bolha.", Toast.LENGTH_SHORT).show() }
    }

    /** Esconde ou mostra a bolha (usado pelo bloco do painel rápido durante o recorte). */
    fun ocultarBolha(ocultar: Boolean) { bolha?.visibility = if (ocultar) View.INVISIBLE else View.VISIBLE }

    /** Segurar a bolha: esconde a bolha, fotografa a tela e abre o recorte congelado. */
    private fun recortar() {
        val a11y = PuxadorService.ativo
        if (a11y == null) { aviso("Para recortar, ligue a acessibilidade da Pluma nos Ajustes."); return }
        fecharPainel()
        a11y.capturar(antes = { ocultarBolha(true) }, depois = { ocultarBolha(false) })
    }

    // ------------------------------------------------------------------ Painel

    /** Recado curto mostrado no rodapé do painel (ex.: "Copiado salvo"). */
    private val recado = mutableStateOf<String?>(null)

    fun abrirPainel() {
        if (painel != null) return
        tirarChip()
        bolha?.visibility = View.INVISIBLE
        val dono = DonoDeCiclo()
        val raiz = object : FrameLayout(this) {
            // O botão voltar fecha o painel.
            override fun dispatchKeyEvent(e: KeyEvent): Boolean {
                if (e.keyCode == KeyEvent.KEYCODE_BACK) { if (e.action == KeyEvent.ACTION_UP) fecharPainel(); return true }
                return super.dispatchKeyEvent(e)
            }
        }
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                TemaPluma {
                    PainelDaBolha(
                        acessivel = PuxadorService.ativo != null,
                        abaInicial = app.ajustes.abaDoPainel,
                        recado = recado.value,
                        aoMudarAba = { app.ajustes.abaDoPainel = it },
                        aoFechar = { fecharPainel() },
                        aoColar = { colar(it) },
                        aoCompartilhar = { compartilhar(it) },
                        aoSalvarCopiado = { aba -> salvarCopiado(aba) },
                    )
                }
            }
        }
        raiz.addView(compose)
        dono.prender(raiz)
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // Sem FLAG_NOT_FOCUSABLE: o painel recebe foco (teclado para renomear abas e leitura do copiado).
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            dimAmount = 0f
        }
        runCatching { wm.addView(raiz, p); painel = raiz; donoDoPainel = dono }
            .onFailure { dono.encerrar(); bolha?.visibility = View.VISIBLE }
    }

    fun fecharPainel() {
        painel?.let { runCatching { wm.removeView(it) } }
        donoDoPainel?.encerrar()
        painel = null; donoDoPainel = null; recado.value = null
        bolha?.visibility = View.VISIBLE
    }

    /** "Salvar copiado": lê agora (o painel está em foco) e salva na aba aberta. */
    private fun salvarCopiado(aba: String?) {
        val c = AreaDeTransferencia.ler(this)
        if (c == null) { recado.value = "Nada copiado para salvar"; return }
        escopo.launch { recado.value = AreaDeTransferencia.mensagem(AreaDeTransferencia.salvar(this@BolhaService, c, aba)) }
    }

    /** Toque num item: fecha o painel, põe o item na área de transferência e cola no campo focado. */
    private fun colar(item: Item) {
        fecharPainel()
        escopo.launch {
            val a11y = PuxadorService.ativo
            if (item.ehMidia) {
                val arq = app.repo.arquivo(item.filePath) ?: return@launch
                AreaDeTransferencia.copiarMidia(this@BolhaService, arq)
                if (a11y != null) { delay(TEMPO_DO_FOCO); a11y.colarDaAreaDeTransferencia() }
                // Não há como saber se o app aceitou a imagem: oferece compartilhar por alguns segundos.
                mostrarChip(item)
            } else {
                AreaDeTransferencia.copiarTexto(this@BolhaService, item.body)
                if (a11y == null) { aviso("Copiado. Segure o campo e toque em Colar."); return@launch }
                delay(TEMPO_DO_FOCO)
                if (!a11y.colarTexto(item.body)) aviso("Copiado. Toque num campo de texto e cole.")
            }
        }
    }

    private fun compartilhar(item: Item) {
        fecharPainel()
        if (item.ehMidia) app.repo.arquivo(item.filePath)?.let { compartilharArquivo(this, it, item.mime ?: "image/*") }
        else compartilharTexto(this, item.body)
    }

    private fun aviso(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    // ------------------------------------------------------------------ "Não colou? Compartilhar"

    @SuppressLint("SetTextI18n")
    private fun mostrarChip(item: Item) {
        tirarChip()
        val noturno = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val t = TextView(this).apply {
            text = "Não colou? Compartilhar"
            textSize = 14f
            setTextColor(if (noturno) 0xFFEDE0D8.toInt() else 0xFF221A15.toInt())
            setPadding(dp(18), dp(10), dp(18), dp(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(50).toFloat(); setColor(if (noturno) 0xF02D2824.toInt() else 0xF0F7ECE4.toInt())
            }
            elevation = dp(4).toFloat()
            setOnClickListener { tirarChip(); compartilhar(item) }
        }
        val pb = paramsBolha
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            val direita = app.ajustes.bolhaDireita
            gravity = Gravity.TOP or (if (direita) Gravity.END else Gravity.START)
            x = dp(60); y = (pb?.y ?: dp(300)) + dp(4)
        }
        runCatching { wm.addView(t, p); chip = t }
        t.postDelayed({ if (chip === t) tirarChip() }, 7000)
    }

    private fun tirarChip() { chip?.let { runCatching { wm.removeView(it) } }; chip = null }

    companion object {
        private const val CANAL = "bolha"
        private const val ACAO_PARAR = "app.toryu.plumanote.PARAR_BOLHA"
        /** Tempo para o app de baixo recuperar o foco depois que o painel some. */
        private const val TEMPO_DO_FOCO = 260L

        @Volatile var ativo: BolhaService? = null
            private set

        /** Liga o serviço se a bolha estiver ligada nos ajustes e a permissão existir. */
        fun garantir(ctx: Context) {
            val a = (ctx.applicationContext as PlumaApp).ajustes
            if (!a.bolhaAtiva || !Settings.canDrawOverlays(ctx) || ativo != null) return
            runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, BolhaService::class.java)) }
        }

        fun parar(ctx: Context) { ctx.stopService(Intent(ctx, BolhaService::class.java)) }
    }
}

/**
 * A bolha em si: um círculo pequeno com a pena, meio translúcido para não atrapalhar.
 * Toque = abrir o painel; segurar = recortar a tela (1.4); arrastar = mover (ao soltar, gruda na borda).
 */
@SuppressLint("ViewConstructor")
class BolhaView(ctx: Context) : View(ctx) {
    var aoTocar: () -> Unit = {}
    var aoSegurar: () -> Unit = {}
    var aoArrastar: (dx: Int, dy: Int) -> Unit = { _, _ -> }
    var aoSoltar: () -> Unit = {}

    private var segurou = false
    private val segurar = Runnable {
        if (!arrastando) {
            segurou = true
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            aoSegurar()
        }
    }

    private val pena = ContextCompat.getDrawable(ctx, R.drawable.ic_pena)!!.mutate()
    private val tinta = Paint(Paint.ANTI_ALIAS_FLAG)
    private val limiar = ViewConfiguration.get(ctx).scaledTouchSlop
    private var x0 = 0f; private var y0 = 0f; private var xa = 0f; private var ya = 0f
    private var arrastando = false

    init {
        contentDescription = "Bolha da Pluma: toque para abrir seus recortes, segure para recortar a tela"
        alpha = 0.9f
        elevation = 6 * resources.displayMetrics.density
        outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(view: View, o: android.graphics.Outline) { o.setOval(0, 0, view.width, view.height) }
        }
    }

    override fun onDraw(c: Canvas) {
        val noturno = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        tinta.color = if (noturno) 0xFF2D2824.toInt() else 0xFFFFFBF7.toInt()
        val r = width / 2f
        c.drawCircle(r, r, r, tinta)
        // O desenho da pena ocupa só o miolo da área de 108 (é feito para ícone adaptativo):
        // por isso a área do desenho é maior que a bolha, para a pena preencher ~60% dela.
        val m = (width * 0.31f).toInt()
        pena.setBounds(-m, -m, width + m, height + m)
        pena.setTint(0xFFF08300.toInt())
        pena.draw(c)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                x0 = e.rawX; y0 = e.rawY; xa = e.rawX; ya = e.rawY; arrastando = false; segurou = false
                animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).start()
                postDelayed(segurar, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE -> {
                if (segurou) return true
                if (!arrastando && (abs(e.rawX - x0) > limiar || abs(e.rawY - y0) > limiar)) { arrastando = true; removeCallbacks(segurar) }
                if (arrastando) { aoArrastar((e.rawX - xa).toInt(), (e.rawY - ya).toInt()); xa = e.rawX; ya = e.rawY }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(segurar)
                animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                if (segurou) Unit
                else if (arrastando) aoSoltar() else if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
            }
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); aoTocar(); return true }
}
