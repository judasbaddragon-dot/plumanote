package app.toryu.plumanote.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Preferências simples do app (SharedPreferences). Cada ajuste tem um nome fixo aqui,
 * para que a tela de Ajustes e o serviço do puxador leiam o mesmo valor.
 */
class Ajustes(ctx: Context) {
    val prefs: SharedPreferences = ctx.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    var onboardingVisto: Boolean
        get() = prefs.getBoolean("onboarding", false)
        set(v) = prefs.edit().putBoolean("onboarding", v).apply()

    /** Puxador ligado (só aparece se o serviço de acessibilidade também estiver ligado). */
    var puxadorAtivo: Boolean
        get() = prefs.getBoolean(PUXADOR_ATIVO, true)
        set(v) = prefs.edit().putBoolean(PUXADOR_ATIVO, v).apply()

    /** true = borda direita; false = borda esquerda. */
    var puxadorDireita: Boolean
        get() = prefs.getBoolean(PUXADOR_DIREITA, true)
        set(v) = prefs.edit().putBoolean(PUXADOR_DIREITA, v).apply()

    /** false = fino; true = médio. */
    var puxadorMedio: Boolean
        get() = prefs.getBoolean(PUXADOR_MEDIO, false)
        set(v) = prefs.edit().putBoolean(PUXADOR_MEDIO, v).apply()

    /** Posição vertical do puxador, de 0 (topo) a 1 (base). */
    var puxadorAltura: Float
        get() = prefs.getFloat(PUXADOR_ALTURA, 0.4f)
        set(v) = prefs.edit().putFloat(PUXADOR_ALTURA, v).apply()

    /** Importar as capturas de tela novas (decisão 2: já no MVP, desligado por padrão). */
    var importarCapturas: Boolean
        get() = prefs.getBoolean(IMPORTAR_CAPTURAS, false)
        set(v) = prefs.edit().putBoolean(IMPORTAR_CAPTURAS, v).apply()

    /** Só importa capturas tiradas depois deste momento (segundos, como o MediaStore usa). */
    var capturasDesde: Long
        get() = prefs.getLong("capturasDesde", 0)
        set(v) = prefs.edit().putLong("capturasDesde", v).apply()

    /** Salvar o que estiver copiado quando o app está aberto (só em primeiro plano). */
    var lerAreaDeTransferencia: Boolean
        get() = prefs.getBoolean("lerClipboard", true)
        set(v) = prefs.edit().putBoolean("lerClipboard", v).apply()

    /** Hash do último texto copiado que já foi salvo, para não salvar de novo a cada abertura. */
    var ultimoClipboard: String
        get() = prefs.getString("ultimoClip", "")!!
        set(v) = prefs.edit().putString("ultimoClip", v).apply()

    /** O aviso honesto sobre a área de transferência só aparece na primeira vez. */
    var avisoClipboardVisto: Boolean
        get() = prefs.getBoolean("avisoClip", false)
        set(v) = prefs.edit().putBoolean("avisoClip", v).apply()

    // ---------------- 1.1

    /** Usar as cores do sistema (Material You) quando o Android oferece. */
    var corDinamica: Boolean
        get() = prefs.getBoolean("corDinamica", true)
        set(v) = prefs.edit().putBoolean("corDinamica", v).apply()

    /** Bolha flutuante ligada (desligada por padrão; precisa de "Aparecer sobre outros apps"). */
    var bolhaAtiva: Boolean
        get() = prefs.getBoolean(BOLHA_ATIVA, false)
        set(v) = prefs.edit().putBoolean(BOLHA_ATIVA, v).apply()

    /** Posição da bolha: borda (direita/esquerda) e altura de 0 a 1. */
    var bolhaDireita: Boolean
        get() = prefs.getBoolean("bolhaDireita", true)
        set(v) = prefs.edit().putBoolean("bolhaDireita", v).apply()

    var bolhaAltura: Float
        get() = prefs.getFloat("bolhaAltura", 0.62f)
        set(v) = prefs.edit().putFloat("bolhaAltura", v).apply()

    /** Última aba aberta no painel da bolha ("texto", "midia" ou o id de uma aba do usuário). */
    var abaDoPainel: String
        get() = prefs.getString("abaDoPainel", "texto")!!
        set(v) = prefs.edit().putString("abaDoPainel", v).apply()

    // ---------------- 1.2

    /** Balão "Salvar" ao selecionar texto (ligado por padrão; só funciona com a acessibilidade ligada). */
    var balaoSelecao: Boolean
        get() = prefs.getBoolean(BALAO_SELECAO, true)
        set(v) = prefs.edit().putBoolean(BALAO_SELECAO, v).apply()

    // ---------------- 1.3

    /** Baixar a mídia de links do YouTube, Kick, Instagram, X e Facebook (em vez de salvar só o link). */
    var baixarLinks: Boolean
        get() = prefs.getBoolean("baixarLinks", true)
        set(v) = prefs.edit().putBoolean("baixarLinks", v).apply()

    /** Altura máxima do vídeo baixado (padrão: 1080p). */
    var qualidadeDownload: Int
        get() = prefs.getInt("qualidadeDownload", 1080)
        set(v) = prefs.edit().putInt("qualidadeDownload", v).apply()

    /** Baixar só o áudio. */
    var soAudio: Boolean
        get() = prefs.getBoolean("soAudio", false)
        set(v) = prefs.edit().putBoolean("soAudio", v).apply()

    companion object {
        const val BALAO_SELECAO = "balaoSelecao"
        const val BOLHA_ATIVA = "bolhaAtiva"
        const val PUXADOR_ATIVO = "puxadorAtivo"
        const val PUXADOR_DIREITA = "puxadorDireita"
        const val PUXADOR_MEDIO = "puxadorMedio"
        const val PUXADOR_ALTURA = "puxadorAltura"
        const val IMPORTAR_CAPTURAS = "importarCapturas"
    }
}
