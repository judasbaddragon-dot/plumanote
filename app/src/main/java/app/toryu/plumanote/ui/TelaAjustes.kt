package app.toryu.plumanote.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import app.toryu.plumanote.bolha.BolhaService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.toryu.plumanote.BuildConfig
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.baixar.CofreDeCookies
import app.toryu.plumanote.baixar.DialogoPassosDeCookies
import app.toryu.plumanote.baixar.LoginActivity
import app.toryu.plumanote.baixar.MotorYtDlp
import app.toryu.plumanote.logic.RegrasDoBaixador
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import app.toryu.plumanote.a11y.PuxadorService
import app.toryu.plumanote.custom.Personalizar
import app.toryu.plumanote.data.CopiaDeSeguranca
import app.toryu.plumanote.screenshots.ImportadorDeCapturas
import kotlinx.coroutines.launch
import java.time.LocalDate

/** O serviço de acessibilidade do puxador está ligado nos ajustes do Android? */
fun acessibilidadeLigada(ctx: Context): Boolean {
    val nome = ComponentName(ctx, PuxadorService::class.java).flattenToString()
    val lista = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
    return lista.split(':').any { it.equals(nome, ignoreCase = true) }
}

fun abrirAcessibilidade(ctx: Context) = ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

/** Tela "Informações do app", onde fica o ⋮ > Permitir configurações restritas e a bateria. */
fun abrirInfoDoApp(ctx: Context) = ctx.startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
)

/** Texto curto da dica de fixar no painel Compartilhar da Samsung (seção 8.1). */
const val DICA_SAMSUNG = "Para deixar o PlumaNote no topo do Compartilhar: abra o painel Compartilhar em qualquer app, " +
    "mantenha pressionado o ícone do PlumaNote (ou toque no lápis/Editar do painel) e escolha Fixar."

/**
 * Ajustes (seção 7.9), reorganizados na 1.1: à vista só o que se usa (bolha, recorte, aparência,
 * dados). O resto fica fechado em "Avançado".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaAjustes(act: MainActivity) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as PlumaApp
    val a = app.ajustes
    val escopo = rememberCoroutineScope()

    var acess by remember { mutableStateOf(acessibilidadeLigada(ctx)) }
    var sobrepor by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    var bolha by remember { mutableStateOf(a.bolhaAtiva) }
    // Ao voltar das telas do Android (acessibilidade, sobreposição), relê as permissões.
    LifecycleResumeEffect(Unit) {
        acess = acessibilidadeLigada(ctx); sobrepor = Settings.canDrawOverlays(ctx)
        if (bolha && sobrepor) BolhaService.garantir(ctx)
        onPauseOrDispose { }
    }
    // 1.3: baixador
    var baixar by remember { mutableStateOf(a.baixarLinks) }
    var qualidade by remember { mutableStateOf(a.qualidadeDownload) }
    var soAudio by remember { mutableStateOf(a.soAudio) }
    var versaoYt by remember { mutableStateOf(MotorYtDlp.versao(ctx)) }
    var atualizando by remember { mutableStateOf(false) }
    val cofre = remember { CofreDeCookies(ctx) }
    var cookies by remember { mutableStateOf<RegrasDoBaixador.InfoCookies?>(null) }
    var escolherSite by remember { mutableStateOf(false) }
    var passosCookies by remember { mutableStateOf(false) }
    var apagarCookies by remember { mutableStateOf(false) }
    var licencas by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { cookies = withContext(Dispatchers.IO) { cofre.info() } }
    LifecycleResumeEffect(Unit) {
        escopo.launch { cookies = withContext(Dispatchers.IO) { cofre.info() } }
        onPauseOrDispose { }
    }
    val importarCookies = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) escopo.launch {
            val info = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()?.let { cofre.importar(it) }
            }
            if (info == null) toast(ctx, "Esse arquivo não parece um cookies.txt (formato Netscape).")
            else { cookies = withContext(Dispatchers.IO) { cofre.info() }; toast(ctx, "${info.cookies} cookies de ${info.dominios.joinToString()} guardados, criptografados.") }
        }
    }
    var puxAtivo by remember { mutableStateOf(a.puxadorAtivo) }
    var balao by remember { mutableStateOf(a.balaoSelecao) }
    var direita by remember { mutableStateOf(a.puxadorDireita) }
    var medio by remember { mutableStateOf(a.puxadorMedio) }
    var capturas by remember { mutableStateOf(a.importarCapturas) }
    var clip by remember { mutableStateOf(a.lerAreaDeTransferencia) }
    var dinamica by remember { mutableStateOf(a.corDinamica) }
    var avancado by remember { mutableStateOf(false) }
    var restaurarUri by remember { mutableStateOf<Uri?>(null) }
    var esvaziar by remember { mutableStateOf(false) }

    val pedirFotos = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (ImportadorDeCapturas.temPermissao(ctx)) { ImportadorDeCapturas.ligar(ctx); capturas = true; toast(ctx, "Capturas novas vão entrar em Mídia.") }
        else if (r.isNotEmpty()) toast(ctx, "Sem acesso a todas as fotos, não dá para importar sozinho. Escolha “Permitir tudo”.")
    }
    val pedirAviso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) escopo.launch {
            val ok = runCatching { ctx.contentResolver.openOutputStream(uri)!!.use { CopiaDeSeguranca(ctx, app.repo).exportar(it) } }.isSuccess
            toast(ctx, if (ok) "Cópia de segurança salva." else "Não consegui salvar a cópia.")
        }
    }
    val abrirCopia = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> restaurarUri = uri }

    Scaffold(containerColor = Color.Transparent, topBar = { BarraSimples(act, "Ajustes") }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {

            Grupo("Bolha") {
                LinhaComChave("Bolha flutuante", "Um toque abre seus recortes por cima de qualquer app", bolha) { liga ->
                    bolha = liga; a.bolhaAtiva = liga
                    sobrepor = Settings.canDrawOverlays(ctx)
                    if (liga) {
                        if (!Settings.canDrawOverlays(ctx)) abrirSobreposicao(ctx)
                        else BolhaService.garantir(ctx)
                        if (Build.VERSION.SDK_INT >= 33) pedirAviso.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    } else BolhaService.parar(ctx)
                }
                if (bolha && !sobrepor) Passo("Permita “Aparecer sobre outros apps” para a bolha surgir.", "Permitir") { abrirSobreposicao(ctx) }
                if (bolha && !acess) Passo("Para colar direto no campo, ligue a acessibilidade da Pluma. Sem ela, tocar num item só copia.", "Ligar") { abrirAcessibilidade(ctx) }
            }

            Grupo("Seleção de texto") {
                LinhaComChave("Balão ao selecionar texto", if (acess) "Um chip “Salvar” surge perto do texto selecionado em qualquer app" else "Precisa da acessibilidade da Pluma", balao && acess) { liga ->
                    balao = liga; a.balaoSelecao = liga
                    if (liga && !acess) abrirAcessibilidade(ctx)
                }
                if (!acess) Passo("Ligue a acessibilidade da Pluma para o balão aparecer.", "Ligar") { abrirAcessibilidade(ctx) }
            }

            Grupo("Recorte da tela") {
                LinhaComChave("Puxador na borda", if (acess) "Toque para congelar a tela, recortar e ler o texto" else "Precisa da acessibilidade da Pluma", puxAtivo && acess) { liga ->
                    puxAtivo = liga; a.puxadorAtivo = liga
                    if (liga && !acess) abrirAcessibilidade(ctx)
                }
                if (!acess) Passo("Instalado por fora da loja? Antes libere em Informações do app › ⋮ › Permitir configurações restritas.", "Abrir") { abrirInfoDoApp(ctx) }
            }

            Grupo("Downloads") {
                LinhaComChave("Baixar vídeos de links", "YouTube, Kick, Instagram, X e Facebook vão direto para Mídia, em vez de salvar só o link", baixar) {
                    baixar = it; a.baixarLinks = it
                }
                AnimatedVisibility(baixar) {
                    Column {
                        Text("Qualidade", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                        FlowRow {
                            RegrasDoBaixador.QUALIDADES.forEach { h ->
                                Pilula(if (h == 1080) "Melhor até 1080p" else "${h}p", qualidade == h) { qualidade = h; a.qualidadeDownload = h }
                            }
                        }
                        LinhaComChave("Só áudio", "Guarda só o som (M4A ou WebM), com a capa do vídeo", soAudio) { soAudio = it; a.soAudio = it }
                        LinhaDeAcao(
                            if (atualizando) "Atualizando o yt-dlp…" else "Atualizar o yt-dlp",
                            versaoYt?.let { "Versão instalada: $it. Os sites mudam muito; atualize se um link parar de baixar." }
                                ?: "Ainda não baixado: vem sozinho no primeiro download (cerca de 3 MB).",
                        ) {
                            if (!atualizando) {
                                atualizando = true
                                escopo.launch {
                                    val r = withContext(Dispatchers.IO) { runCatching { MotorYtDlp.atualizar(ctx) } }
                                    atualizando = false
                                    r.onSuccess { versaoYt = it.versao; toast(ctx, if (it.mudou) "yt-dlp atualizado: ${it.versao}" else "Já está na versão mais nova (${it.versao}).") }
                                        .onFailure { toast(ctx, "Não consegui atualizar agora. Confira a internet.") }
                                }
                            }
                        }
                        LinhaDeAcao(
                            "Importar cookies.txt",
                            cookies?.let { "Guardados (criptografados, só neste aparelho): ${it.dominios.joinToString()}" }
                                ?: "Para Stories, Reels e vídeos que exigem conta. Arquivo no formato Netscape.",
                        ) { importarCookies.launch(arrayOf("text/plain", "text/*", "application/octet-stream", "*/*")) }
                        LinhaDeAcao("Como importar o cookies.txt", "Passo a passo curto, pelo computador. Funciona mesmo se o login do app falhar.") { passosCookies = true }
                        LinhaDeAcao("Entrar numa conta", "Instagram, Facebook ou X, na página oficial do site. A senha não passa pela Pluma.") { escolherSite = true }
                        if (cookies != null) LinhaDeAcao("Apagar cookies e sair das contas", null) { apagarCookies = true }
                    }
                }
            }

            Grupo("Aparência") {
                if (Build.VERSION.SDK_INT >= 31) LinhaComChave("Cores do sistema", "Material You, a partir do papel de parede", dinamica) {
                    dinamica = it; a.corDinamica = it; act.recreate()
                }
                SecaoFundo()
            }

            Grupo("Ícone e nome") { SecaoIconeENome() }

            Grupo("Dados") {
                LinhaDeAcao("Exportar cópia de segurança", "Um .zip com textos, mídias e notas. Você escolhe onde guardar.") {
                    exportar.launch("plumanote-${LocalDate.now()}.plumanote.zip")
                }
                LinhaDeAcao("Restaurar de um arquivo", null) { abrirCopia.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
            }

            // ---------------- Avançado (fechado por padrão)
            Row(
                Modifier.fillMaxWidth().padding(top = 20.dp).clip(RoundedCornerShape(24.dp)).clickable { avancado = !avancado }.padding(horizontal = 4.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Avançado", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                Icon(if (avancado) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.primary)
            }
            AnimatedVisibility(avancado) {
                Column {
                    Grupo {
                        Text("Puxador", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                        FlowRow {
                            Pilula("Direita", direita) { direita = true; a.puxadorDireita = true }
                            Pilula("Esquerda", !direita) { direita = false; a.puxadorDireita = false }
                            Pilula("Fino", !medio) { medio = false; a.puxadorMedio = false }
                            Pilula("Médio", medio) { medio = true; a.puxadorMedio = true }
                        }
                        Dica("Arraste o puxador para cima ou para baixo; leve até o outro lado para trocar de borda. Se ele sumir com o tempo, deixe a Pluma “sem restrições” na bateria.")
                        if (acess) TextButton(onClick = { PuxadorService.ativo?.capturar() ?: toast(ctx, "Serviço ainda iniciando…") }) { Text("Testar recorte agora") }
                    }
                    Spacer(Modifier.height(10.dp))
                    Grupo {
                        LinhaComChave("Importar capturas de tela", "Só as tiradas depois de ligar. O original fica na galeria.", capturas) { liga ->
                            if (liga) {
                                if (ImportadorDeCapturas.temPermissao(ctx)) { ImportadorDeCapturas.ligar(ctx); capturas = true }
                                else pedirFotos.launch(arrayOf(ImportadorDeCapturas.permissao))
                            } else { ImportadorDeCapturas.desligar(ctx); capturas = false }
                        }
                        LinhaComChave("Salvar o copiado ao abrir o app", "O Android só deixa ler com o app (ou a bolha) aberto.", clip) { clip = it; a.lerAreaDeTransferencia = it }
                    }
                    Spacer(Modifier.height(10.dp))
                    Grupo { SecaoAtalhoENomeLivre() }
                    Spacer(Modifier.height(10.dp))
                    Grupo {
                        Text("Compartilhar no topo (Samsung)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                        Dica(DICA_SAMSUNG)
                        Spacer(Modifier.height(8.dp))
                        LinhaDeAcao("Esvaziar lixeira", null) { esvaziar = true }
                        LinhaDeAcao("Ver as boas-vindas de novo", null) { a.onboardingVisto = false; act.abrir(Tela.BoasVindas) }
                        LinhaDeAcao("Licenças de terceiros", "yt-dlp, Python, Chaquopy e outras peças usadas pela Pluma") { licencas = true }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Text(
                "PlumaNote ${BuildConfig.VERSION_NAME} · MIT · tudo fica neste aparelho",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/judasbaddragon-dot/plumanote"))) } }.padding(4.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Folga()
        }
    }

    restaurarUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restaurarUri = null },
            title = { Text("Restaurar cópia") },
            text = { Text("Mesclar junta a cópia com o que já está no app. Substituir apaga tudo o que está aqui e coloca a cópia no lugar.") },
            confirmButton = {
                Row {
                    TextButton(onClick = { restaurarUri = null; restaurar(ctx, uri, false) }) { Text("Mesclar") }
                    TextButton(onClick = { restaurarUri = null; restaurar(ctx, uri, true) }) { Text("Substituir") }
                }
            },
            dismissButton = { TextButton(onClick = { restaurarUri = null }) { Text("Cancelar") } },
        )
    }
    if (passosCookies) DialogoPassosDeCookies(
        aoFechar = { passosCookies = false },
        aoEscolherArquivo = { importarCookies.launch(arrayOf("text/plain", "text/*", "application/octet-stream", "*/*")) },
    )
    if (escolherSite) AlertDialog(
        onDismissRequest = { escolherSite = false },
        title = { Text("Entrar em qual conta?") },
        text = {
            Column {
                LoginActivity.Site.entries.forEach { site ->
                    LinhaDeAcao(site.rotulo, null) { escolherSite = false; LoginActivity.abrir(ctx, site) }
                }
                Dica("Se a página não abrir ou não deixar entrar, use o plano B: “Como importar o cookies.txt”. YouTube: o Google bloqueia login dentro de apps, use o cookies.txt também.")
                TextButton(onClick = { escolherSite = false; passosCookies = true }) { Text("Ver o passo a passo") }
            }
        },
        confirmButton = { TextButton(onClick = { escolherSite = false }) { Text("Fechar") } },
    )
    if (apagarCookies) AlertDialog(
        onDismissRequest = { apagarCookies = false },
        title = { Text("Apagar os cookies?") },
        text = { Text("A Pluma esquece as sessões guardadas. Conteúdos que exigem conta deixam de baixar até você entrar de novo.") },
        confirmButton = { TextButton(onClick = { apagarCookies = false; cofre.apagar(); cookies = null; toast(ctx, "Cookies apagados.") }) { Text("Apagar") } },
        dismissButton = { TextButton(onClick = { apagarCookies = false }) { Text("Cancelar") } },
    )
    if (licencas) AlertDialog(
        onDismissRequest = { licencas = false },
        title = { Text("Licenças de terceiros") },
        text = {
            val texto = remember { runCatching { ctx.assets.open("NOTICE.txt").bufferedReader().readText() }.getOrDefault("") }
            Text(texto, style = MaterialTheme.typography.bodySmall, modifier = Modifier.verticalScroll(rememberScrollState()))
        },
        confirmButton = { TextButton(onClick = { licencas = false }) { Text("Fechar") } },
    )
    if (esvaziar) AlertDialog(
        onDismissRequest = { esvaziar = false },
        title = { Text("Esvaziar a lixeira?") },
        text = { Text("Os itens da lixeira e os arquivos deles serão apagados de vez.") },
        confirmButton = { TextButton(onClick = { esvaziar = false; escopo.launch { app.repo.esvaziarLixeira(); toast(ctx, "Lixeira vazia.") } }) { Text("Apagar de vez") } },
        dismissButton = { TextButton(onClick = { esvaziar = false }) { Text("Cancelar") } },
    )
}

/** Tela do Android "Aparecer sobre outros apps" para a Pluma. */
fun abrirSobreposicao(ctx: Context) = ctx.startActivity(
    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
)

private fun restaurar(ctx: Context, uri: Uri, substituir: Boolean) {
    val app = ctx.applicationContext as PlumaApp
    app.escopo.launch {
        val r = runCatching { ctx.contentResolver.openInputStream(uri)!!.use { CopiaDeSeguranca(ctx, app.repo).restaurar(it, substituir) } }
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
            toast(ctx, r.fold({ n -> "Restaurado: $n itens." }, { e -> e.message ?: "Não consegui restaurar." }))
        }
    }
}

/** Uma linha com chave liga/desliga. A linha inteira é tocável (não só a chavinha). */
@Composable
fun LinhaComChave(rotulo: String, detalhe: String?, ligado: Boolean, aoMudar: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).toggleable(ligado, role = Role.Switch, onValueChange = aoMudar).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(rotulo, style = MaterialTheme.typography.bodyLarge)
            if (detalhe != null) Text(detalhe, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(ligado, null)
    }
}

/** Uma linha que faz uma coisa ao tocar (sem botão quadrado). */
@Composable
fun LinhaDeAcao(rotulo: String, detalhe: String?, aoTocar: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = aoTocar).padding(vertical = 12.dp)) {
        Text(rotulo, style = MaterialTheme.typography.bodyLarge)
        if (detalhe != null) Text(detalhe, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Um passo pendente (permissão), com um botão macio. */
@Composable
private fun Passo(texto: String, botao: String, aoTocar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)).padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.weight(1f))
        TextButton(onClick = aoTocar) { Text(botao) }
    }
}

/**
 * Personalizar (padrão dos APKs do Laboratório), dividido em três partes na 1.1:
 * fundo (Aparência), ícone e nome no celular (à vista) e atalho/nome livre (Avançado).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecaoFundo() {
    val ctx = LocalContext.current
    var tipoFundo by remember { mutableStateOf(Personalizar.tipoDeFundo(ctx)) }
    var veu by remember { mutableFloatStateOf(Personalizar.escurecimento(ctx)) }
    val escolherFundo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { if (Personalizar.salvarImagemDeFundo(ctx, uri)) tipoFundo = "imagem" else toast(ctx, "Não consegui abrir essa imagem.") }
    }
    Text("Fundo", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
    FlowRow {
        Pilula("Nenhum", tipoFundo == "nenhum") { tipoFundo = "nenhum"; Personalizar.definirFundo(ctx, "nenhum") }
        Pilula("Cor", tipoFundo == "cor") { tipoFundo = "cor"; Personalizar.definirFundo(ctx, "cor") }
        Pilula(if (tipoFundo == "imagem") "Trocar imagem" else "Imagem", tipoFundo == "imagem") { escolherFundo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    }
    AnimatedVisibility(tipoFundo == "cor") {
        // Tons suaves (claros e escuros): o véu do tema por cima mantém o texto legível.
        val cores = listOf(0xFFFFE7D1, 0xFFF6E3EC, 0xFFE2ECF8, 0xFFE3F1E7, 0xFFEDE6F6, 0xFFF08300, 0xFF2A1A0C, 0xFF0E1E4A, 0xFF0B3326, 0xFF24104A, 0xFF000000)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
            cores.forEach { c ->
                Box(
                    Modifier.padding(end = 10.dp).size(36.dp).clip(CircleShape).background(Color(c)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .clickable { Personalizar.definirFundo(ctx, "cor", Color(c).toArgb()) },
                )
            }
        }
    }
    AnimatedVisibility(tipoFundo != "nenhum") {
        Column {
            Text("Véu para leitura · ${(veu * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            Slider(veu, { veu = it; Personalizar.definirEscurecimento(ctx, it) }, valueRange = 0f..0.9f)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecaoIconeENome() {
    val ctx = LocalContext.current
    var icone by remember { mutableStateOf(Personalizar.icone(ctx)) }
    var chaveNome by remember { mutableStateOf(Personalizar.chaveDoNome(ctx)) }
    val previas = remember { Personalizar.icones.associate { (k, _) -> k to ctx.getDrawable(Personalizar.iconeRes(k))!!.toBitmap(144, 144).asImageBitmap() } }
    val mudou = icone != Personalizar.icone(ctx) || chaveNome != Personalizar.chaveDoNome(ctx)
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp)) {
        Personalizar.icones.forEach { (k, r) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(end = 14.dp).clip(RoundedCornerShape(16.dp)).clickable { icone = k }.padding(4.dp)) {
                Image(
                    previas[k]!!, r,
                    Modifier.size(52.dp).clip(CircleShape).border(if (k == icone) 3.dp else 0.dp, if (k == icone) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape),
                )
                Text(r, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    FlowRow(Modifier.padding(top = 10.dp)) { Personalizar.nomes.forEach { (k, r) -> Pilula(r, k == chaveNome) { chaveNome = k } } }
    AnimatedVisibility(mudou) {
        TextButton(onClick = {
            Personalizar.aplicarIconeENome(ctx, icone, chaveNome)
            toast(ctx, "Pronto! O ícone muda em alguns segundos. Se sumir da tela inicial, adicione de novo.")
        }) { Text("Aplicar ícone e nome") }
    }
}

@Composable
fun SecaoAtalhoENomeLivre() {
    val ctx = LocalContext.current
    val icone = remember { Personalizar.icone(ctx) }
    val chaveNome = remember { Personalizar.chaveDoNome(ctx) }
    var nomeLivre by remember { mutableStateOf(Personalizar.nomeLivre(ctx)) }
    var rotuloAtalho by remember { mutableStateOf(Personalizar.nomeExibido(ctx)) }
    var fotoAtalho by remember { mutableStateOf<Uri?>(null) }
    val previa = remember { ctx.getDrawable(Personalizar.iconeRes(icone))!!.toBitmap(144, 144).asImageBitmap() }
    val previaFoto = remember(fotoAtalho) { fotoAtalho?.let { Personalizar.abrirReduzida(ctx, it, 300)?.asImageBitmap() } }
    val escolherFoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) fotoAtalho = uri }

    Text("Nome dentro do app", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
    OutlinedTextField(
        nomeLivre, { nomeLivre = it; Personalizar.definirNomeLivre(ctx, it) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(Personalizar.nomes.first { it.first == chaveNome }.second) }, shape = RoundedCornerShape(16.dp),
    )
    Text("Atalho com nome e foto seus", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
    OutlinedTextField(rotuloAtalho, { rotuloAtalho = it }, singleLine = true, label = { Text("Nome do atalho") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        val p = previaFoto
        if (p != null) Image(p, null, Modifier.size(44.dp).clip(CircleShape), contentScale = ContentScale.Crop)
        else Image(previa, null, Modifier.size(44.dp).clip(CircleShape))
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = { escolherFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Foto") }
        if (fotoAtalho != null) TextButton(onClick = { fotoAtalho = null }) { Text("Tirar") }
        Spacer(Modifier.weight(1f))
        TextButton(enabled = rotuloAtalho.isNotBlank(), onClick = {
            val ok = runCatching { Personalizar.fixarAtalho(ctx, rotuloAtalho.trim(), fotoAtalho) }.getOrDefault(false)
            toast(ctx, if (ok) "Confirme na janela do celular para colocar o atalho na tela inicial." else "Este launcher não aceita atalhos fixados.")
        }) { Text("Criar") }
    }
}
