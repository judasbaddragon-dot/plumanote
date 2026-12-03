package app.toryu.plumanote.share

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.baixar.Baixador
import app.toryu.plumanote.data.Origem
import app.toryu.plumanote.data.Salvo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Salvar na Pluma" no menu que aparece ao selecionar um texto (ACTION_PROCESS_TEXT), versão 1.1.
 *
 * Funciona igual ao Compartilhar: uma tela invisível que salva o texto em Texto, mostra um toast
 * e se fecha na hora. O texto selecionado no outro app não é alterado (não devolvemos resultado).
 */
class SalvarSelecaoActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val texto = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()
        val app = application as PlumaApp
        // 1.3: link de vídeo/foto vira download (começa enquanto esta tela ainda está na frente).
        if (Baixador.tentar(this, texto)) {
            setResult(RESULT_CANCELED); finish(); overridePendingTransition(0, 0); return
        }
        // Fecha já: o salvamento continua no escopo do app, mesmo com esta tela fechada.
        setResult(RESULT_CANCELED)
        finish()
        overridePendingTransition(0, 0)
        if (texto.isNullOrEmpty()) { toast(app, "Nada para salvar"); return }
        app.escopo.launch {
            val msg = when (app.repo.salvarTexto(texto, Origem.SELECTION)) {
                is Salvo.Novo -> "Salvo na Pluma ✓"
                is Salvo.JaExistia -> "Já estava na Pluma"
                is Salvo.Erro -> "Não foi possível salvar"
            }
            withContext(Dispatchers.Main) { toast(app, msg) }
        }
    }

    private fun toast(app: PlumaApp, s: String) = Toast.makeText(app, s, Toast.LENGTH_SHORT).show()
}
