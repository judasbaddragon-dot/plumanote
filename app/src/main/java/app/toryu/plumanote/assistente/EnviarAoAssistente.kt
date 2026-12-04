package app.toryu.plumanote.assistente

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.core.content.FileProvider
import app.toryu.plumanote.data.Item
import app.toryu.plumanote.logic.RegrasDoAssistente
import java.io.File

/**
 * 1.4: "Enviar ao assistente". Manda o item para o app Grok pelo Compartilhar do Android (ACTION_SEND):
 *  - texto e link: text/plain em EXTRA_TEXT;
 *  - imagem/vídeo: o arquivo pelo FileProvider (EXTRA_STREAM + ClipData), com permissão só de leitura.
 * Se o Grok estiver instalado e aceitar o tipo, vai direto para ele; senão abre a folha do Compartilhar.
 * Nada é enviado sem o toque do usuário, e o PlumaNote não fala com servidor nenhum aqui.
 */
object EnviarAoAssistente {

    enum class Como { DIRETO, ESCOLHA }

    fun montar(ctx: Context, item: Item, arquivo: File?): Intent? {
        val tipo = RegrasDoAssistente.tipo(item.ehMidia, item.mime)
        val i = Intent(Intent.ACTION_SEND).setType(tipo)
        if (!item.ehMidia) {
            if (item.body.isBlank()) return null
            i.putExtra(Intent.EXTRA_TEXT, item.body)
        } else {
            val f = arquivo?.takeIf { it.isFile } ?: return null
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.arquivos", f)
            i.putExtra(Intent.EXTRA_STREAM, uri)
            i.clipData = ClipData.newRawUri(null, uri)
            // Legenda/OCR vai junto como texto, se houver.
            if (item.body.isNotBlank()) i.putExtra(Intent.EXTRA_TEXT, item.body)
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return i
    }

    /** Envia e devolve como foi (direto ao Grok ou pela escolha de app). */
    fun enviar(ctx: Context, item: Item, arquivo: File?): Como? {
        val base = montar(ctx, item, arquivo) ?: run { Toast.makeText(ctx, "Nada para enviar.", Toast.LENGTH_SHORT).show(); return null }
        val novaTarefa = ctx !is android.app.Activity
        val direto = Intent(base).setPackage(RegrasDoAssistente.PACOTE_GROK)
        val nomes = ctx.packageManager.queryIntentActivities(direto, PackageManager.MATCH_DEFAULT_ONLY).map { it.activityInfo.name }
        val alvo = RegrasDoAssistente.escolherAtividade(nomes)
        if (alvo != null) {
            direto.setClassName(RegrasDoAssistente.PACOTE_GROK, alvo)
            if (novaTarefa) direto.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = runCatching { ctx.startActivity(direto) }.isSuccess
            if (ok) return Como.DIRETO
        }
        val escolha = Intent.createChooser(base, "Enviar ao assistente")
        // A própria Pluma não aparece na lista (mandar o item para ela mesma não faz sentido).
        val proprios = ctx.packageManager.queryIntentActivities(Intent(base).setPackage(ctx.packageName), 0)
            .map { android.content.ComponentName(ctx.packageName, it.activityInfo.name) }
        if (proprios.isNotEmpty()) escolha.putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, proprios.toTypedArray())
        if (novaTarefa) escolha.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        Toast.makeText(ctx, if (nomes.isEmpty()) "Grok não encontrado: escolha um app." else "Escolha o app.", Toast.LENGTH_SHORT).show()
        ctx.startActivity(escolha)
        return Como.ESCOLHA
    }
}
