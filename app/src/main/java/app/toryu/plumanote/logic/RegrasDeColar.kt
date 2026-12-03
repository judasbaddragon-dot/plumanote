package app.toryu.plumanote.logic

/**
 * Regra pura do "plano B" da colagem da bolha (1.1): quando o app ignora o Colar, a Pluma escreve
 * o texto inteiro do campo de novo, com o item inserido no lugar do cursor (ou da seleção).
 */
object RegrasDeColar {

    /**
     * Devolve o texto novo do campo e a posição do cursor depois da inserção.
     * Cursor inválido (-1, fora do texto) = insere no fim.
     */
    fun inserir(atual: String, inicioSel: Int, fimSel: Int, texto: String): Pair<String, Int> {
        val ini = if (inicioSel in 0..atual.length) inicioSel else atual.length
        val fim = if (fimSel in ini..atual.length) fimSel else ini
        val novo = atual.substring(0, ini) + texto + atual.substring(fim)
        return novo to (ini + texto.length)
    }
}
