package app.toryu.plumanote.logic

/**
 * Regras puras (sem Android) que decidem para onde vai cada coisa recebida pelo Compartilhar.
 * Ficam separadas para poderem ser testadas no computador, sem celular (ver RoteamentoCompartilharTest).
 */

/** Aba de destino de um conteúdo. */
enum class Destino { TEXTO, IMAGEM, VIDEO, DESCONHECIDO }

/** Decide o destino a partir do tipo MIME ("image/png", "text/plain", ...). */
fun destinoDoMime(mime: String?): Destino {
    val m = mime?.lowercase()?.trim() ?: return Destino.DESCONHECIDO
    return when {
        m.startsWith("image/") -> Destino.IMAGEM
        m.startsWith("video/") -> Destino.VIDEO
        m.startsWith("text/") -> Destino.TEXTO
        else -> Destino.DESCONHECIDO
    }
}

/** Um arquivo recebido (o Uri real fica de fora para a regra continuar pura). */
data class Anexo(val indice: Int, val mime: String?)

/** O que o receptor deve fazer com um envio. */
data class PlanoDeSalvamento(
    /** Texto a salvar na aba Texto (ou null). */
    val texto: String?,
    /** Índices dos anexos que viram itens de Mídia. */
    val midias: List<Int>,
    /** Índices dos anexos que são arquivos de texto (ex.: .txt) e devem ser lidos e salvos em Texto. */
    val arquivosDeTexto: List<Int>,
    /** Se texto e mídia vieram juntos num envio simples, eles ficam ligados. */
    val ligarTextoEMidia: Boolean,
)

/**
 * Monta o plano a partir do que chegou.
 * - Texto puro (EXTRA_TEXT) vai para Texto.
 * - Cada anexo de imagem ou vídeo (image/..., video/...) vira um item de Mídia.
 * - Anexo de texto (text/...) é lido como texto.
 * - Num envio com UM anexo de mídia + texto, os dois ficam ligados (ex.: imagem + legenda).
 */
fun planejar(texto: String?, anexos: List<Anexo>): PlanoDeSalvamento {
    val t = texto?.trim()?.takeIf { it.isNotEmpty() }
    val midias = anexos.filter { destinoDoMime(it.mime).let { d -> d == Destino.IMAGEM || d == Destino.VIDEO } }.map { it.indice }
    val textos = anexos.filter { destinoDoMime(it.mime) == Destino.TEXTO }.map { it.indice }
    return PlanoDeSalvamento(
        texto = t,
        midias = midias,
        arquivosDeTexto = textos,
        ligarTextoEMidia = t != null && midias.size == 1,
    )
}

/** Resultado de um envio, usado para escolher a mensagem do toast. */
data class ResumoSalvamento(
    val textos: Int = 0,
    val midias: Int = 0,
    val textosDuplicados: Int = 0,
    val midiasDuplicadas: Int = 0,
    val erros: Int = 0,
)

/** Mensagens do toast, como na seção 7.10 da especificação. */
fun mensagemDoToast(r: ResumoSalvamento): String {
    val salvos = r.textos + r.midias
    return when {
        salvos == 0 && r.erros == 0 && r.textosDuplicados > 0 && r.midiasDuplicadas == 0 -> "Já estava em Texto"
        salvos == 0 && r.erros == 0 && r.midiasDuplicadas > 0 && r.textosDuplicados == 0 -> "Já estava em Mídia"
        salvos == 0 && r.erros == 0 && r.textosDuplicados + r.midiasDuplicadas > 0 -> "Já estava no PlumaNote"
        salvos == 0 -> "Não foi possível salvar"
        r.textos > 1 || r.midias > 1 -> "Salvos $salvos itens no PlumaNote"
        r.textos == 1 && r.midias == 1 -> "Salvo em Texto e Mídia"
        r.textos == 1 -> "Salvo em Texto"
        else -> "Salvo em Mídia"
    }
}
