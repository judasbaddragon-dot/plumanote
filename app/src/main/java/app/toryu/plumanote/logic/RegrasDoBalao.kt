package app.toryu.plumanote.logic

/**
 * Regras puras do balão de seleção (1.2), sem Android, para poder testar.
 *  - [trecho]: recorta o texto selecionado a partir do texto do campo e dos índices da seleção;
 *  - [posicao]: decide onde o chip "Salvar" fica na tela, acima da seleção (ou abaixo, se não couber).
 */
object RegrasDoBalao {

    /** Texto selecionado entre [ini] e [fim] (em qualquer ordem). null se vazio, inválido ou só espaços. */
    fun trecho(texto: CharSequence?, ini: Int, fim: Int): String? {
        if (texto.isNullOrEmpty()) return null
        val a = minOf(ini, fim)
        val b = maxOf(ini, fim)
        if (a < 0 || a == b || b > texto.length) return null
        return texto.subSequence(a, b).toString().trim().ifEmpty { null }
    }

    data class Retangulo(val esquerda: Int, val topo: Int, val direita: Int, val base: Int) {
        val vazio get() = direita <= esquerda || base <= topo
    }

    data class Ponto(val x: Int, val y: Int)

    /**
     * Posição (canto superior esquerdo) do chip.
     * Fica centralizado na seleção, [folgaAcima] px acima dela, para não cobrir a barrinha do sistema
     * (Copiar/Colar) que costuma surgir logo em cima do texto. Se não couber em cima (passaria de
     * [topoMinimo], a barra de status), vai para baixo da seleção, a [folgaAbaixo] px (deixando as alças).
     * Nunca sai da tela: respeita [margem] nas laterais e embaixo.
     */
    fun posicao(
        selecao: Retangulo,
        larguraChip: Int, alturaChip: Int,
        larguraTela: Int, alturaTela: Int,
        folgaAcima: Int, folgaAbaixo: Int,
        topoMinimo: Int, margem: Int,
    ): Ponto {
        val centro = (selecao.esquerda + selecao.direita) / 2
        val maxX = (larguraTela - larguraChip - margem).coerceAtLeast(margem)
        val x = (centro - larguraChip / 2).coerceIn(margem, maxX)
        var y = selecao.topo - folgaAcima - alturaChip
        if (y < topoMinimo) y = selecao.base + folgaAbaixo
        val maxY = (alturaTela - alturaChip - margem).coerceAtLeast(topoMinimo)
        return Ponto(x, y.coerceIn(topoMinimo, maxY))
    }

    /** Junta vários retângulos (um por caractere selecionado) num só. null se nenhum servir. */
    fun unir(rets: List<Retangulo?>): Retangulo? {
        val bons = rets.filterNotNull().filterNot { it.vazio }
        if (bons.isEmpty()) return null
        return Retangulo(bons.minOf { it.esquerda }, bons.minOf { it.topo }, bons.maxOf { it.direita }, bons.maxOf { it.base })
    }
}
