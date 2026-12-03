package app.toryu.plumanote.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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

/** Ajustes (seção 7.9) + Personalizar (padrão do Laboratório: ícone, nome, atalho e fundo). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaAjustes(act: MainActivity) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as PlumaApp
    val a = app.ajustes
    val escopo = rememberCoroutineScope()

    var acess by remember { mutableStateOf(acessibilidadeLigada(ctx)) }
    LifecycleResumeEffect(Unit) { acess = acessibilidadeLigada(ctx); onPauseOrDispose { } }
    var puxAtivo by remember { mutableStateOf(a.puxadorAtivo) }
    var direita by remember { mutableStateOf(a.puxadorDireita) }
    var medio by remember { mutableStateOf(a.puxadorMedio) }
    var capturas by remember { mutableStateOf(a.importarCapturas) }
    var clip by remember { mutableStateOf(a.lerAreaDeTransferencia) }
    var restaurarUri by remember { mutableStateOf<Uri?>(null) }
    var esvaziar by remember { mutableStateOf(false) }

    val pedirFotos = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (ImportadorDeCapturas.temPermissao(ctx)) { ImportadorDeCapturas.ligar(ctx); capturas = true; toast(ctx, "Capturas novas vão entrar em Mídia.") }
        else if (r.isNotEmpty()) toast(ctx, "Sem acesso a todas as fotos, não dá para importar sozinho. Escolha “Permitir tudo”.")
    }
    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) escopo.launch {
            val ok = runCatching { ctx.contentResolver.openOutputStream(uri)!!.use { CopiaDeSeguranca(ctx, app.repo).exportar(it) } }.isSuccess
            toast(ctx, if (ok) "Cópia de segurança salva." else "Não consegui salvar a cópia.")
        }
    }
    val abrirCopia = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> restaurarUri = uri }

    Scaffold(containerColor = Color.Transparent, topBar = { BarraSimples(act, "Ajustes") }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {

            Titulo("Puxador")
            Text(if (acess) "Serviço de acessibilidade: ligado ✓" else "Serviço de acessibilidade: desligado", color = if (acess) Cores.laranjaSuave else MaterialTheme.colorScheme.onSurfaceVariant)
            if (!acess) {
                Dica("O puxador precisa do serviço de acessibilidade do PlumaNote. Como o app foi instalado por fora da loja, antes libere: Informações do app > ⋮ > Permitir configurações restritas.")
                Row { TextButton(onClick = { abrirInfoDoApp(ctx) }) { Text("1. Configurações restritas") }; TextButton(onClick = { abrirAcessibilidade(ctx) }) { Text("2. Acessibilidade") } }
            }
            LinhaComChave("Ativo", puxAtivo) { puxAtivo = it; a.puxadorAtivo = it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Lado: ", Modifier.width(96.dp))
                Pilula("direita", direita) { direita = true; a.puxadorDireita = true }
                Pilula("esquerda", !direita) { direita = false; a.puxadorDireita = false }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tamanho: ", Modifier.width(96.dp))
                Pilula("fino", !medio) { medio = false; a.puxadorMedio = false }
                Pilula("médio", medio) { medio = true; a.puxadorMedio = true }
            }
            Dica("Arraste o puxador para cima/baixo; leve até o outro lado da tela para trocar de borda. Se ele sumir depois de um tempo, deixe o PlumaNote “sem restrições” na bateria (Informações do app > Bateria).")
            if (acess) TextButton(onClick = { PuxadorService.ativo?.capturar() ?: toast(ctx, "Serviço ainda iniciando…") }) { Text("Testar recorte agora") }

            Titulo("Compartilhar")
            Dica(DICA_SAMSUNG)

            Titulo("Capturas de tela")
            LinhaComChave("Importar capturas novas da pasta Screenshots", capturas) { liga ->
                if (liga) {
                    if (ImportadorDeCapturas.temPermissao(ctx)) { ImportadorDeCapturas.ligar(ctx); capturas = true }
                    else pedirFotos.launch(arrayOf(ImportadorDeCapturas.permissao))
                } else { ImportadorDeCapturas.desligar(ctx); capturas = false }
            }
            Dica("Só entram as capturas tiradas depois de ligar. Ficam em Mídia, com origem “captura de tela”. O original continua na galeria.")

            Titulo("Área de transferência")
            LinhaComChave("Salvar o que estiver copiado ao abrir o app", clip) { clip = it; a.lerAreaDeTransferencia = it }
            Dica("O Android só deixa ler a área de transferência com o app aberto. Para o resto, use Compartilhar ou o puxador.")

            Titulo("Revisão do dia")
            Dica("Só manual: abra pelo botão ✂ Revisão do dia na tela inicial. Não há lembrete nem notificação.")

            Titulo("Dados")
            OutlinedButton(onClick = { exportar.launch("plumanote-${LocalDate.now()}.plumanote.zip") }) { Text("Exportar cópia de segurança") }
            OutlinedButton(onClick = { abrirCopia.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) { Text("Restaurar de um arquivo") }
            OutlinedButton(onClick = { esvaziar = true }) { Text("Esvaziar lixeira") }
            Dica("A cópia é um .zip com textos, mídias e notas. Você escolhe onde guardar; o app não envia nada para nuvem nenhuma.")

            SecaoPersonalizar()

            Titulo("Sobre")
            Text("PlumaNote ${BuildConfig.VERSION_NAME} · licença MIT · código aberto", fontSize = 14.sp)
            TextButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/judasbaddragon-dot/plumanote"))) } }) { Text("github.com/judasbaddragon-dot/plumanote") }
            Text("Tudo fica neste aparelho.", color = Cores.laranjaSuave)
            TextButton(onClick = { a.onboardingVisto = false; act.abrir(Tela.BoasVindas) }) { Text("Ver as boas-vindas de novo") }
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
    if (esvaziar) AlertDialog(
        onDismissRequest = { esvaziar = false },
        title = { Text("Esvaziar a lixeira?") },
        text = { Text("Os itens da lixeira e os arquivos deles serão apagados de vez.") },
        confirmButton = { TextButton(onClick = { esvaziar = false; escopo.launch { app.repo.esvaziarLixeira(); toast(ctx, "Lixeira vazia.") } }) { Text("Apagar de vez") } },
        dismissButton = { TextButton(onClick = { esvaziar = false }) { Text("Cancelar") } },
    )
}

private fun restaurar(ctx: Context, uri: Uri, substituir: Boolean) {
    val app = ctx.applicationContext as PlumaApp
    app.escopo.launch {
        val r = runCatching { ctx.contentResolver.openInputStream(uri)!!.use { CopiaDeSeguranca(ctx, app.repo).restaurar(it, substituir) } }
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
            toast(ctx, r.fold({ n -> "Restaurado: $n itens." }, { e -> e.message ?: "Não consegui restaurar." }))
        }
    }
}

@Composable
private fun LinhaComChave(rotulo: String, ligado: Boolean, aoMudar: (Boolean) -> Unit) {
    // A linha inteira é tocável (não só a chavinha).
    Row(
        Modifier.fillMaxWidth().toggleable(ligado, role = Role.Switch, onValueChange = aoMudar).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(rotulo, Modifier.weight(1f)); Switch(ligado, null)
    }
}

/**
 * Personalizar (padrão dos APKs do Laboratório): nome dentro do app, ícone e nome no celular
 * (presets via activity-alias), atalho com nome e foto livres, e fundo do app (decisão 5).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecaoPersonalizar() {
    val ctx = LocalContext.current
    var icone by remember { mutableStateOf(Personalizar.icone(ctx)) }
    var chaveNome by remember { mutableStateOf(Personalizar.chaveDoNome(ctx)) }
    var nomeLivre by remember { mutableStateOf(Personalizar.nomeLivre(ctx)) }
    var tipoFundo by remember { mutableStateOf(Personalizar.tipoDeFundo(ctx)) }
    var escurecer by remember { mutableFloatStateOf(Personalizar.escurecimento(ctx)) }
    var rotuloAtalho by remember { mutableStateOf(Personalizar.nomeExibido(ctx)) }
    var fotoAtalho by remember { mutableStateOf<Uri?>(null) }
    val previas = remember { Personalizar.icones.associate { (k, _) -> k to ctx.getDrawable(Personalizar.iconeRes(k))!!.toBitmap(144, 144).asImageBitmap() } }
    val previaFoto = remember(fotoAtalho) { fotoAtalho?.let { Personalizar.abrirReduzida(ctx, it, 300)?.asImageBitmap() } }
    val mudou = icone != Personalizar.icone(ctx) || chaveNome != Personalizar.chaveDoNome(ctx)

    val escolherFundo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { if (Personalizar.salvarImagemDeFundo(ctx, uri)) tipoFundo = "imagem" else toast(ctx, "Não consegui abrir essa imagem.") }
    }
    val escolherFoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) fotoAtalho = uri }

    Titulo("Personalizar · nome dentro do app")
    OutlinedTextField(
        nomeLivre, { nomeLivre = it; Personalizar.definirNomeLivre(ctx, it) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(Personalizar.nomes.first { it.first == chaveNome }.second) },
    )

    Titulo("Personalizar · nome e ícone no celular")
    FlowRow { Personalizar.nomes.forEach { (k, r) -> Pilula(r, k == chaveNome) { chaveNome = k } } }
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        Personalizar.icones.forEach { (k, r) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(end = 12.dp).clickable { icone = k }) {
                Image(
                    previas[k]!!, r,
                    Modifier.size(56.dp).clip(CircleShape).border(if (k == icone) 3.dp else 0.dp, if (k == icone) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape),
                )
                Text(r, fontSize = 11.sp)
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Button(enabled = mudou, onClick = {
        Personalizar.aplicarIconeENome(ctx, icone, chaveNome)
        toast(ctx, "Pronto! O ícone muda em alguns segundos. Se sumir da tela inicial, adicione de novo.")
    }) { Text("Aplicar ícone e nome") }
    Dica("O Android só aceita nomes e ícones que já vêm no app. Para um nome livre ou uma foto sua, use o atalho abaixo.")

    Titulo("Personalizar · atalho com nome e foto seus")
    OutlinedTextField(rotuloAtalho, { rotuloAtalho = it }, singleLine = true, label = { Text("Nome do atalho") }, modifier = Modifier.fillMaxWidth())
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        val p = previaFoto
        if (p != null) Image(p, null, Modifier.size(48.dp).clip(CircleShape), contentScale = ContentScale.Crop)
        else Image(previas[icone]!!, null, Modifier.size(48.dp).clip(CircleShape))
        Spacer(Modifier.width(12.dp))
        TextButton(onClick = { escolherFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Escolher foto") }
        if (fotoAtalho != null) TextButton(onClick = { fotoAtalho = null }) { Text("Tirar foto") }
    }
    Button(enabled = rotuloAtalho.isNotBlank(), onClick = {
        val ok = runCatching { Personalizar.fixarAtalho(ctx, rotuloAtalho.trim(), fotoAtalho) }.getOrDefault(false)
        toast(ctx, if (ok) "Confirme na janela do celular para colocar o atalho na tela inicial." else "Este launcher não aceita atalhos fixados.")
    }) { Text("Criar atalho na tela inicial") }

    Titulo("Personalizar · fundo do app")
    FlowRow {
        Pilula("Nenhum", tipoFundo == "nenhum") { tipoFundo = "nenhum"; Personalizar.definirFundo(ctx, "nenhum") }
        Pilula("Cor sólida", tipoFundo == "cor") { tipoFundo = "cor"; Personalizar.definirFundo(ctx, "cor") }
        Pilula("Imagem da galeria", tipoFundo == "imagem") { escolherFundo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    }
    if (tipoFundo == "cor") {
        val cores = listOf(0xFF2A1A0C, 0xFF3A0E2A, 0xFF0E1E4A, 0xFF0B3326, 0xFF24104A, 0xFF5A3A0E, 0xFF000000, 0xFF6B3A10, 0xFFF08300, 0xFFFFFFFF)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            cores.forEach { c ->
                androidx.compose.foundation.layout.Box(
                    Modifier.padding(end = 10.dp).size(38.dp).clip(CircleShape).background(Color(c)).border(1.dp, Color.Gray, CircleShape)
                        .clickable { Personalizar.definirFundo(ctx, "cor", Color(c).toArgb()) },
                )
            }
        }
    }
    if (tipoFundo == "imagem") TextButton(onClick = { escolherFundo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Trocar imagem") }
    if (tipoFundo != "nenhum") {
        Text("Escurecer para o texto ficar legível: ${(escurecer * 100).toInt()}%", fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        Slider(escurecer, { escurecer = it; Personalizar.definirEscurecimento(ctx, it) }, valueRange = 0f..0.9f)
    }
}
