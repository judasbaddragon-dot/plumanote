package app.toryu.plumanote.logic

/**
 * 1.4: regras do "Enviar ao assistente" (Kotlin puro, testável).
 *
 * Pacote e tipos conferidos no AndroidManifest do Grok 1.2.61 (versionCode 11261200, assinado pela
 * chave do Google Play), com `aapt2 dump xmltree`:
 *  - pacote: ai.x.grok (o mesmo da página da Play Store: play.google.com/store/apps/details?id=ai.x.grok);
 *  - ai.x.grok.main.GrokActivity recebe ACTION_SEND e SEND_MULTIPLE com
 *    application, audio, image e text (qualquer subtipo), video/mp4 e video/quicktime.
 *  - (o alias GrokBotShareActivity, "Share to a Bot", aceita os mesmos tipos; não é o alvo.)
 * Isso é só a referência: no aparelho, quem decide é o PackageManager (queryIntentActivities).
 */
object RegrasDoAssistente {
    const val PACOTE_GROK = "ai.x.grok"
    const val ATIVIDADE_GROK = "ai.x.grok.main.GrokActivity"

    /** Tipos que o Grok 1.2.61 declara no ACTION_SEND (terminado em barra-asterisco = qualquer subtipo). */
    val TIPOS_DO_GROK = listOf("application/*", "audio/*", "image/*", "text/*", "video/mp4", "video/quicktime")

    /** O tipo MIME a mandar: texto/link como text/plain; mídia com o tipo salvo (ou "image" com qualquer subtipo, se faltar). */
    fun tipo(ehMidia: Boolean, mimeSalvo: String?): String =
        if (!ehMidia) "text/plain" else mimeSalvo?.takeIf { it.contains('/') && !it.endsWith("/") } ?: "image/*"

    /** O Grok (versão conferida) aceitaria este tipo? Só para o relatório e os testes. */
    fun grokAceita(tipo: String): Boolean = TIPOS_DO_GROK.any { padrao ->
        if (padrao.endsWith("/*")) tipo.substringBefore('/') == padrao.substringBefore('/') else tipo.equals(padrao, ignoreCase = true)
    }

    /** Entre as atividades do Grok que aceitam o envio, prefere a principal (o chat). */
    fun escolherAtividade(nomes: List<String>): String? = nomes.firstOrNull { it == ATIVIDADE_GROK } ?: nomes.firstOrNull()
}
