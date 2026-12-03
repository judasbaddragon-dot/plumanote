package app.toryu.plumanote.logic

/**
 * Regras puras do recorte: quais textos da tela caem dentro do retângulo escolhido,
 * em que ordem ler, e quando o texto é "pobre" e precisa de OCR.
 */

/** Retângulo simples, em pixels da tela (igual ao android.graphics.Rect, mas testável). */
data class Retangulo(val esquerda: Int, val topo: Int, val direita: Int, val base: Int) {
    val largura get() = (direita - esquerda).coerceAtLeast(0)
    val altura get() = (base - topo).coerceAtLeast(0)
    val area get() = largura.toLong() * altura

    /** A parte em comum com outro retângulo, ou null se não se tocam. */
    fun intersecao(o: Retangulo): Retangulo? {
        val l = maxOf(esquerda, o.esquerda); val t = maxOf(topo, o.topo)
        val r = minOf(direita, o.direita); val b = minOf(base, o.base)
        return if (l < r && t < b) Retangulo(l, t, r, b) else null
    }

    companion object {
        /** Cria a partir de dois cantos quaisquer (o dedo pode arrastar para qualquer lado). */
        fun deCantos(x1: Int, y1: Int, x2: Int, y2: Int) = Retangulo(minOf(x1, x2), minOf(y1, y2), maxOf(x1, x2), maxOf(y1, y2))
    }
}

/** Um pedaço de texto lido da árvore de acessibilidade, com o lugar dele na tela. */
data class NoDeTexto(val texto: String, val caixa: Retangulo)

object TextoDaTela {

    /** Fração mínima do nó que precisa estar dentro da seleção para contar. */
    const val FRACAO_MINIMA = 0.35

    /**
     * Junta o texto dos nós que caem dentro da seleção, na ordem de leitura
     * (de cima para baixo e, na mesma linha, da esquerda para a direita).
     * Nós repetidos (pai e filho com o mesmo texto) aparecem uma vez só.
     */
    fun textoNaSelecao(nos: List<NoDeTexto>, selecao: Retangulo): String {
        val dentro = nos.filter { n ->
            val t = n.texto.trim()
            if (t.isEmpty() || n.caixa.area == 0L) return@filter false
            val i = n.caixa.intersecao(selecao) ?: return@filter false
            i.area.toDouble() / n.caixa.area >= FRACAO_MINIMA
        }
        // Mesma "linha" quando os topos estão a menos de meia altura de distância.
        val ordenados = dentro.sortedWith { a, b ->
            val tolerancia = minOf(a.caixa.altura, b.caixa.altura) / 2
            if (kotlin.math.abs(a.caixa.topo - b.caixa.topo) <= tolerancia) a.caixa.esquerda.compareTo(b.caixa.esquerda)
            else a.caixa.topo.compareTo(b.caixa.topo)
        }
        val vistos = LinkedHashSet<String>()
        for (n in ordenados) {
            val t = n.texto.trim()
            // Se um texto já visto contém este (pai com o texto dos filhos), pula.
            if (vistos.any { it.contains(t) }) continue
            // Se este contém textos já vistos (filho veio antes do pai), troca pelo maior.
            vistos.removeAll { t.contains(it) }
            vistos.add(t)
        }
        return vistos.joinToString("\n")
    }

    /**
     * O texto da acessibilidade é "pobre" quando é muito pouco para o tamanho do recorte.
     * Aí vale rodar o OCR. Regra simples: menos de 1 caractere a cada 4000 px² (≈ 63×63 px).
     */
    fun textoPobre(texto: String, selecao: Retangulo): Boolean {
        val chars = texto.count { !it.isWhitespace() }
        if (chars == 0) return true
        return chars < selecao.area / 4000.0
    }

    /**
     * Une o resultado dos dois OCRs (japonês e latino).
     * O reconhecedor japonês também lê letras latinas; se ele achou japonês, fica com ele.
     * Senão, fica com o mais completo dos dois.
     */
    fun unirOcr(japones: String, latino: String): String {
        val ja = japones.trim(); val la = latino.trim()
        return when {
            RegrasDeTexto.temJapones(ja) -> ja
            la.length >= ja.length -> la
            else -> ja
        }
    }
}
