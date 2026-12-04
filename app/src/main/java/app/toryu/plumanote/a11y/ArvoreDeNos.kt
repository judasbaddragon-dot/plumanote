package app.toryu.plumanote.a11y

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import app.toryu.plumanote.logic.NoDeTexto
import app.toryu.plumanote.logic.Retangulo

/**
 * Fotografa os textos da tela pela acessibilidade (seção 8.2, camada 1):
 * percorre todas as janelas visíveis e guarda cada texto com o retângulo dele na tela.
 * Isso só acontece quando o usuário pede um recorte, nunca em segundo plano.
 */
object ArvoreDeNos {
    private const val LIMITE_DE_NOS = 4000

    fun capturar(servico: AccessibilityService, ignorarPacote: String): List<NoDeTexto> {
        val saida = ArrayList<NoDeTexto>()
        val raizes = runCatching { servico.windows.mapNotNull { it.root } }.getOrDefault(emptyList())
            .ifEmpty { listOfNotNull(servico.rootInActiveWindow) }
        for (raiz in raizes) {
            if (raiz.packageName?.toString() == ignorarPacote) continue
            visitar(raiz, saida)
            if (saida.size >= LIMITE_DE_NOS) break
        }
        return saida
    }

    private fun visitar(no: AccessibilityNodeInfo, saida: MutableList<NoDeTexto>) {
        if (saida.size >= LIMITE_DE_NOS || !no.isVisibleToUser) return
        // Texto exato; se vazio, a descrição; a dica (hint) só quando não há texto digitado.
        val texto = no.text?.toString()?.takeIf { it.isNotBlank() }
            ?: no.contentDescription?.toString()?.takeIf { it.isNotBlank() }
            ?: no.hintText?.toString()?.takeIf { it.isNotBlank() && no.isEditable }
        if (texto != null) {
            val r = Rect(); no.getBoundsInScreen(r)
            saida.add(NoDeTexto(texto, Retangulo(r.left, r.top, r.right, r.bottom)))
        }
        for (i in 0 until no.childCount) no.getChild(i)?.let { visitar(it, saida) }
    }
}
