package app.toryu.plumanote.baixar

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Message
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import app.toryu.plumanote.logic.RegrasDoBaixador
import app.toryu.plumanote.ui.TemaPluma
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Login opcional (1.3) para Stories e Reels que exigem conta.
 *
 * Abre a página oficial de login do site numa WebView. Ao tocar em "Pronto", os cookies da sessão
 * vão para o cofre criptografado da Pluma (só neste aparelho) e a WebView é limpa.
 * A senha é digitada direto no site: a Pluma não lê nem guarda a senha.
 *
 * 1.3.1: a tela ficava toda preta. Causa: a WebView dentro de um AndroidView do Compose (ver montarTela).
 * Além disso: sem force-dark, user-agent de Chrome (sem "; wv"), sem o cabeçalho X-Requested-With,
 * WebChromeClient (progresso, popups), erro com "Tentar de novo" e o plano B (importar cookies.txt).
 */
class LoginActivity : ComponentActivity() {

    enum class Site(val rotulo: String, val dominio: String, val pagina: String, val base: String, val sessao: List<String>) {
        INSTAGRAM("Instagram", "instagram.com", "https://www.instagram.com/accounts/login/", "https://www.instagram.com", listOf("sessionid")),
        FACEBOOK("Facebook", "facebook.com", "https://m.facebook.com/login/", "https://www.facebook.com", listOf("c_user", "xs")),
        X("X", "x.com", "https://x.com/i/flow/login", "https://x.com", listOf("auth_token")),
    }

    private var web: WebView? = null
    private var site: Site = Site.X
    private var dominio = ""
    private var base = ""
    private var chaves: List<String> = emptyList()

    private var progresso by mutableIntStateOf(0)
    private var carregando by mutableStateOf(true)
    private var erro by mutableStateOf<String?>(null)

    private val depurando get() = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        site = Site.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_SITE) } ?: run { finish(); return }
        dominio = site.dominio; base = site.base; chaves = site.sessao
        var pagina = site.pagina
        // Só em build de depuração: página local que define cookies, para testar a captura sem conta real.
        if (depurando) intent.getStringExtra("teste_url")?.let { u ->
            val x = Uri.parse(u)
            pagina = u; base = "${x.scheme}://${x.authority}"; dominio = x.host.orEmpty(); chaves = listOf("sessionid")
        }
        val urlInicial = pagina
        if (depurando) WebView.setWebContentsDebuggingEnabled(true) // só debug: inspecionar a página nos testes
        val criada = runCatching { criarWebView(urlInicial) }
        web = criada.getOrNull()
        if (web == null) { erro = "Este aparelho não conseguiu abrir o navegador interno (WebView)."; carregando = false }
        montarTela()
    }

    /**
     * Causa da tela preta (1.3.0): a WebView ficava dentro de um AndroidView do Compose. Lá a página
     * recebia altura 0 para "height: 100%" (html e body com 0 px, com overflow escondido), então Instagram,
     * Facebook e X desenhavam só o fundo: preto no tema escuro, branco no claro. Aqui a WebView fica num
     * layout de Views comum (tamanho exato); o Compose cuida só da barra de cima e da mensagem de erro.
     */
    private fun montarTela() {
        val raiz = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL }
        val corFundo = android.util.TypedValue().also { theme.resolveAttribute(android.R.attr.colorBackground, it, true) }.data
        raiz.setBackgroundColor(corFundo)
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(raiz) { v, ins ->
            val baixo = ins.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars() or androidx.core.view.WindowInsetsCompat.Type.ime())
            v.setPadding(0, 0, 0, baixo.bottom)
            ins
        }
        val topo = androidx.compose.ui.platform.ComposeView(this).apply { setContent { TemaPluma { BarraDeCima() } } }
        raiz.addView(topo, android.widget.LinearLayout.LayoutParams(-1, -2))
        val miolo = android.widget.FrameLayout(this)
        raiz.addView(miolo, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
        web?.let { miolo.addView(it, android.widget.FrameLayout.LayoutParams(-1, -1)) }
        val aviso = androidx.compose.ui.platform.ComposeView(this).apply { setContent { TemaPluma { AvisoDeErro() } } }
        avisoView = aviso
        aviso.visibility = if (erro != null) android.view.View.VISIBLE else android.view.View.GONE
        miolo.addView(aviso, android.widget.FrameLayout.LayoutParams(-1, -1))
        setContentView(raiz)
    }

    private var avisoView: android.view.View? = null

    @Composable
    private fun BarraDeCima() {
        Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { limparWebView(); finish() }) { Text("Cancelar") }
                    Text("Entrar no ${site.rotulo}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                    Button(onClick = { concluir() }, enabled = web != null) { Text("Pronto") }
                }
                Text(
                    "Entre normalmente e toque em Pronto. A senha fica só no site; a Pluma guarda apenas a sessão, criptografada neste aparelho.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                Box(Modifier.fillMaxWidth().height(3.dp)) {
                    if (carregando && erro == null) {
                        if (progresso in 1..99) LinearProgressIndicator(progress = { progresso / 100f }, modifier = Modifier.fillMaxSize())
                        else LinearProgressIndicator(modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
    }

    @Composable
    private fun AvisoDeErro() {
        var passos by remember { mutableStateOf(false) }
        val escolherArquivo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) importar(uri) }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Não deu para abrir a página de login", style = MaterialTheme.typography.titleMedium)
                Text(
                    erro.orEmpty(), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                )
                if (web != null) Button(onClick = { tentarDeNovo() }, modifier = Modifier.padding(top = 16.dp)) { Text("Tentar de novo") }
                OutlinedButton(onClick = { passos = true }, modifier = Modifier.padding(top = 8.dp)) { Text("Entrar com cookies.txt") }
            }
        }
        if (passos) DialogoPassosDeCookies(
            aoFechar = { passos = false },
            aoEscolherArquivo = { escolherArquivo.launch(arrayOf("text/plain", "text/*", "application/octet-stream", "*/*")) },
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun criarWebView(urlInicial: String): WebView {
        val w = WebView(this)
        w.setBackgroundColor(Color.WHITE)
        configurar(w)
        w.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progresso = newProgress
                if (newProgress >= 100) carregando = false
            }

            // Popups (target=_blank, "Continuar com…"): abrem na mesma WebView, sem janelas soltas.
            override fun onConsoleMessage(m: android.webkit.ConsoleMessage?): Boolean = true

            override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?): Boolean {
                val transporte = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val temp = WebView(this@LoginActivity)
                temp.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                        if (request.url.scheme in setOf("http", "https")) web?.loadUrl(request.url.toString())
                        v.post { v.destroy() }
                        return true
                    }
                }
                transporte.webView = temp
                resultMsg.sendToTarget()
                return true
            }
        }
        w.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) { carregando = true }
            override fun onPageFinished(view: WebView?, url: String?) { carregando = false; CookieManager.getInstance().flush() }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (u.scheme == "http" || u.scheme == "https") return false // fica dentro da WebView
                // intent:// e esquemas de app (instagram://, fb://): não abre outro app; usa o endereço de reserva.
                if (u.scheme == "intent") {
                    val reserva = runCatching { Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url") }.getOrNull()
                    if (reserva != null && (reserva.startsWith("https://") || reserva.startsWith("http://"))) view.loadUrl(reserva)
                }
                return true
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) mostrarErro("${error.description} (${error.errorCode}). Confira a internet.")
            }

            override fun onReceivedSslError(view: WebView, handler: android.webkit.SslErrorHandler, error: android.net.http.SslError) {
                handler.cancel()
                mostrarErro("A conexão segura com o site falhou. Confira a data e a hora do aparelho.")
            }
        }
        if (depurando && Uri.parse(urlInicial).host == "teste.local") w.loadDataWithBaseURL(urlInicial, PAGINA_DE_TESTE, "text/html", "utf-8", null)
        else w.loadUrl(urlInicial)
        return w
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configurar(w: WebView) {
        val s = w.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        @Suppress("DEPRECATION") run { s.databaseEnabled = true }
        s.loadWithOverviewMode = true
        s.useWideViewPort = true
        s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        s.mediaPlaybackRequiresUserGesture = true
        s.javaScriptCanOpenWindowsAutomatically = true
        s.setSupportMultipleWindows(true)
        s.allowFileAccess = false
        s.allowContentAccess = false
        s.setSupportZoom(true); s.builtInZoomControls = true; s.displayZoomControls = false
        // Sem escurecimento forçado: o escuro do sistema deixava a página preta.
        if (Build.VERSION.SDK_INT >= 33) s.isAlgorithmicDarkeningAllowed = false
        // FORCE_DARK_OFF também faz o site enxergar prefers-color-scheme: light (senão ele se pinta de escuro).
        @Suppress("DEPRECATION") run { s.forceDark = WebSettings.FORCE_DARK_OFF }
        // Parece um Chrome de celular normal (sem "; wv" nem "Version/4.0"), derivado do padrão do aparelho.
        s.userAgentString = RegrasDoBaixador.userAgentDeChrome(WebSettings.getDefaultUserAgent(this))
        // Sem o cabeçalho X-Requested-With (que entrega o nome do app): Instagram e Facebook mostram página em branco a WebViews.
        if (WebViewFeature.isFeatureSupported("REQUESTED_WITH_HEADER_ALLOW_LIST")) {
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(s, emptySet())
        }
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(w, true)
    }

    private fun mostrarErro(msg: String) { erro = msg; carregando = false; avisoView?.visibility = android.view.View.VISIBLE }

    private fun tentarDeNovo() {
        erro = null; carregando = true; progresso = 0; avisoView?.visibility = android.view.View.GONE
        web?.let { if (it.url.isNullOrEmpty() || it.url == "about:blank") it.loadUrl(urlAtual()) else it.reload() }
    }

    private fun urlAtual(): String = if (depurando) intent.getStringExtra("teste_url") ?: site.pagina else site.pagina

    private fun concluir() {
        val cm = CookieManager.getInstance()
        cm.flush()
        val cabecalho = cm.getCookie(base)
        if (!RegrasDoBaixador.loginFeito(chaves, cabecalho)) {
            Toast.makeText(this, "Ainda não entrou na conta. Termine o login e toque em Pronto.", Toast.LENGTH_LONG).show()
            return
        }
        val umAno = System.currentTimeMillis() / 1000 + 365L * 24 * 3600
        val linhas = RegrasDoBaixador.linhasDoWebView(dominio, cabecalho, umAno)
        val cofre = CofreDeCookies(this)
        cofre.gravar(RegrasDoBaixador.substituirDominio(cofre.ler(), dominio, linhas))
        limparWebView()
        Toast.makeText(this, "Conta do ${site.rotulo} ligada à Pluma ✓", Toast.LENGTH_SHORT).show()
        finish()
    }

    /** Plano B: cookies.txt escolhido pelo usuário (formato Netscape), direto para o cofre. */
    private fun importar(uri: Uri) {
        lifecycleScope.launch {
            val info = withContext(Dispatchers.IO) {
                runCatching { contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()?.let { CofreDeCookies(this@LoginActivity).importar(it) }
            }
            if (info == null) Toast.makeText(this@LoginActivity, "Esse arquivo não parece um cookies.txt (formato Netscape).", Toast.LENGTH_LONG).show()
            else {
                Toast.makeText(this@LoginActivity, "${info.cookies} cookies de ${info.dominios.joinToString()} guardados, criptografados.", Toast.LENGTH_LONG).show()
                limparWebView(); finish()
            }
        }
    }

    /** A WebView não guarda nada: a sessão fica só no cofre da Pluma. */
    private fun limparWebView() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        web?.clearCache(true); web?.clearHistory()
    }

    override fun onPause() { CookieManager.getInstance().flush(); super.onPause() }

    override fun onDestroy() { web?.destroy(); web = null; super.onDestroy() }

    companion object {
        private const val EXTRA_SITE = "site"

        /** Só em build de depuração (host teste.local): página que define cookies, para testar a captura sem conta real. */
        private const val PAGINA_DE_TESTE = "<!doctype html><meta name=viewport content='width=device-width,initial-scale=1'>" +
            "<body style='font:20px sans-serif;padding:24px'><h2>Login de teste (local)</h2>" +
            "<input id=u placeholder='usuário' style='font-size:20px;width:90%'><br><br>" +
            "<button onclick=\"document.cookie='csrftoken=abc; path=/';document.cookie='sessionid=VALOR-DE-TESTE; path=/';" +
            "document.getElementById('s').textContent='cookies definidos'\" style='font-size:20px'>Entrar</button><p id=s></p>"
        fun abrir(ctx: Context, site: Site) = ctx.startActivity(Intent(ctx, LoginActivity::class.java).putExtra(EXTRA_SITE, site.name))
    }
}
