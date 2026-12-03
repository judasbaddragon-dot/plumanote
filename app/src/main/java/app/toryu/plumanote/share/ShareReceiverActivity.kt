package app.toryu.plumanote.share

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.IntentCompat
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.baixar.Baixador
import app.toryu.plumanote.data.Origem
import app.toryu.plumanote.data.Salvo
import app.toryu.plumanote.logic.Anexo
import app.toryu.plumanote.logic.ResumoSalvamento
import app.toryu.plumanote.logic.mensagemDoToast
import app.toryu.plumanote.logic.planejar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Receptor do Compartilhar (seções 7.10 e 8.1): uma tela invisível que salva o que chegou,
 * mostra um toast e se fecha. O PlumaNote não vem para a frente e o app de origem continua aberto.
 *
 * Observação: a especificação sugere noHistory, mas ele faria o Android fechar esta tela
 * no meio da cópia de um vídeo grande (e a permissão de leitura do arquivo acabaria junto).
 * Por isso a tela só se fecha sozinha quando termina de copiar.
 */
class ShareReceiverActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) { finish(); return }
        val intent = intent
        val app = application as PlumaApp

        // Junta o texto (EXTRA_TEXT) e os anexos (EXTRA_STREAM) do envio.
        val texto = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        val assunto = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        val uris: List<Uri> = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) ?: emptyList()
            else -> emptyList()
        }
        // Alguns apps mandam o Uri só no ClipData.
        val todos = uris.ifEmpty { intent.clipData?.let { c -> (0 until c.itemCount).mapNotNull { c.getItemAt(it).uri } } ?: emptyList() }
        val anexos = todos.mapIndexed { i, u -> Anexo(i, contentResolver.getType(u) ?: intent.type) }
        val plano = planejar(texto, anexos)

        // 1.3: só um link de vídeo/foto (YouTube, Kick, Instagram, X, Facebook)? Baixa para Mídia.
        if (anexos.isEmpty() && app.ajustes.baixarLinks && Baixador.tentar(this, texto)) { finish(); return }

        app.escopo.launch {
            // Se a cópia demorar (vídeo), avisa que está salvando.
            val aviso = launch { delay(400); withContext(Dispatchers.Main) { toast("Salvando…") } }
            var r = ResumoSalvamento()
            val repo = app.repo

            // 1) Mídias. Com um anexo só + texto, o texto vira legenda ligada.
            val legenda = if (plano.ligarTextoEMidia) plano.texto else null
            for (i in plano.midias) {
                r = when (val s = repo.salvarMidia(todos[i], anexos[i].mime, Origem.SHARE, legenda)) {
                    is Salvo.Novo -> r.copy(midias = r.midias + 1, textos = r.textos + if (legenda != null) 1 else 0)
                    is Salvo.JaExistia -> r.copy(midiasDuplicadas = r.midiasDuplicadas + 1)
                    is Salvo.Erro -> r.copy(erros = r.erros + 1)
                }
            }
            // 2) Texto solto (quando não virou legenda).
            if (plano.texto != null && !plano.ligarTextoEMidia) r = r.somarTexto(repo.salvarTexto(plano.texto, Origem.SHARE, assunto))
            // 3) Arquivos de texto (.txt etc.).
            for (i in plano.arquivosDeTexto) {
                val conteudo = repo.lerTexto(todos[i])
                r = if (conteudo == null) r.copy(erros = r.erros + 1) else r.somarTexto(repo.salvarTexto(conteudo, Origem.SHARE))
            }
            if (plano.texto == null && plano.midias.isEmpty() && plano.arquivosDeTexto.isEmpty()) r = r.copy(erros = 1)

            aviso.cancel()
            withContext(Dispatchers.Main) {
                toast(mensagemDoToast(r))
                finish()
            }
        }
    }

    private fun ResumoSalvamento.somarTexto(s: Salvo) = when (s) {
        is Salvo.Novo -> copy(textos = textos + 1)
        is Salvo.JaExistia -> copy(textosDuplicados = textosDuplicados + 1)
        is Salvo.Erro -> copy(erros = erros + 1)
    }

    private fun toast(s: String) = Toast.makeText(applicationContext, s, Toast.LENGTH_SHORT).show()
}
