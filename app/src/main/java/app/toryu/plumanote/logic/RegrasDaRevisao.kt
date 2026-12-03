package app.toryu.plumanote.logic

import java.time.Instant
import java.time.ZoneId

/** Regras puras da Revisão do dia e da lixeira. */
object RegrasDaRevisao {

    /** Itens ficam 30 dias na lixeira antes de sumirem de vez. */
    const val DIAS_NA_LIXEIRA = 30L
    const val MS_NA_LIXEIRA = DIAS_NA_LIXEIRA * 24 * 60 * 60 * 1000

    /** Início do dia (meia-noite) no fuso do aparelho, em milissegundos. */
    fun inicioDoDia(agora: Long, fuso: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(agora).atZone(fuso).toLocalDate().atStartOfDay(fuso).toInstant().toEpochMilli()

    /**
     * "Manter selecionados, apagar o restante de hoje": vai para a lixeira tudo o que é de hoje
     * e não foi nem selecionado nem mantido com o deslize para a direita.
     * Itens fixados nem chegam aqui (a lista da revisão já vem sem eles).
     */
    fun paraALixeira(deHoje: List<String>, selecionados: Set<String>, mantidos: Set<String>): List<String> =
        deHoje.filter { it !in selecionados && it !in mantidos }

    /** Já passou o prazo da lixeira? */
    fun venceuNaLixeira(apagadoEm: Long, agora: Long): Boolean = agora - apagadoEm >= MS_NA_LIXEIRA
}
