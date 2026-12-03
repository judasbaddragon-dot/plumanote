package app.toryu.plumanote.baixar

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.toryu.plumanote.logic.RegrasDoBaixador
import app.toryu.plumanote.ui.TemaPluma

/**
 * Login opcional (1.3) para Stories e Reels que exigem conta.
 *
 * Abre a página oficial de login do site numa WebView. Ao tocar em "Pronto", os cookies da sessão
 * vão para o cofre criptografado da Pluma (só neste aparelho) e a WebView é limpa.
 * A senha é digitada direto no site: a Pluma não lê nem guarda a senha.
 */
class LoginActivity : ComponentActivity() {

    enum class Site(val rotulo: String, val dominio: String, val pagina: String, val base: String, val sessao: List<String>) {
        INSTAGRAM("Instagram", "instagram.com", "https://www.instagram.com/accounts/login/", "https://www.instagram.com", listOf("sessionid")),
        FACEBOOK("Facebook", "facebook.com", "https://m.facebook.com/login/", "https://www.facebook.com", listOf("c_user", "xs")),
        X("X", "x.com", "https://x.com/i/flow/login", "https://x.com", listOf("auth_token")),
    }

    private var web: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val site = Site.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_SITE) } ?: run { finish(); return }
        setContent {
            TemaPluma {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.safeDrawingPadding()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { limparWebView(); finish() }) { Text("Cancelar") }
                            Text("Entrar no ${site.rotulo}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                            Button(onClick = { concluir(site) }) { Text("Pronto") }
                        }
                        Text(
                            "Entre normalmente e toque em Pronto. A senha fica só no site; a Pluma guarda apenas a sessão, criptografada neste aparelho.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        AndroidView(
                            factory = { c ->
                                WebView(c).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    webViewClient = WebViewClient()
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                    loadUrl(site.pagina)
                                    web = this
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    private fun concluir(site: Site) {
        val cm = CookieManager.getInstance()
        cm.flush()
        val cabecalho = cm.getCookie(site.base)
        val nomes = cabecalho.orEmpty().split(';').map { it.substringBefore('=').trim() }
        if (site.sessao.none { it in nomes }) {
            Toast.makeText(this, "Ainda não entrou na conta. Termine o login e toque em Pronto.", Toast.LENGTH_LONG).show()
            return
        }
        val umAno = System.currentTimeMillis() / 1000 + 365L * 24 * 3600
        val linhas = RegrasDoBaixador.linhasDoWebView(site.dominio, cabecalho, umAno)
        val cofre = CofreDeCookies(this)
        cofre.gravar(RegrasDoBaixador.substituirDominio(cofre.ler(), site.dominio, linhas))
        limparWebView()
        Toast.makeText(this, "Conta do ${site.rotulo} ligada à Pluma ✓", Toast.LENGTH_SHORT).show()
        finish()
    }

    /** A WebView não guarda nada: a sessão fica só no cofre da Pluma. */
    private fun limparWebView() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        web?.clearCache(true); web?.clearHistory()
    }

    override fun onDestroy() { web?.destroy(); web = null; super.onDestroy() }

    companion object {
        private const val EXTRA_SITE = "site"
        fun abrir(ctx: Context, site: Site) = ctx.startActivity(Intent(ctx, LoginActivity::class.java).putExtra(EXTRA_SITE, site.name))
    }
}
