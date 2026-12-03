package app.toryu.plumanote.logic

import java.util.Locale

/**
 * Regras puras do baixador (1.3), sem Android, para testar no computador:
 * reconhecer links de mídia, montar o pedido de formato do yt-dlp, validar cookies.txt,
 * escrever o progresso e traduzir os erros do yt-dlp para português.
 */
object RegrasDoBaixador {

    enum class Plataforma(val rotulo: String) {
        YOUTUBE("YouTube"), KICK("Kick"), INSTAGRAM("Instagram"), X("X"), FACEBOOK("Facebook")
    }

    data class LinkDeMidia(val url: String, val plataforma: Plataforma)

    private val reUrl = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

    /** Quanto texto além do link ainda conta como "compartilhei só o link" (ex.: título curto). */
    const val TEXTO_EXTRA_MAX = 80

    /**
     * Se [texto] é (basicamente) um link de vídeo/foto de uma das plataformas, devolve o link.
     * Um parágrafo longo que só cita um link continua sendo salvo como texto.
     */
    fun detectar(texto: String?): LinkDeMidia? {
        val t = texto?.trim().orEmpty()
        if (t.isEmpty()) return null
        val m = reUrl.find(t) ?: return null
        val url = m.value.trimEnd('.', ',', ')', ']', '!', '?', ';', ':', '»', '"')
        val resto = (t.substring(0, m.range.first) + t.substring(m.range.last + 1)).trim()
        if (resto.length > TEXTO_EXTRA_MAX) return null
        val p = plataforma(url) ?: return null
        return LinkDeMidia(url, p)
    }

    /** Plataforma do link, só para endereços de um vídeo/post (não perfis nem a página inicial). */
    fun plataforma(url: String): Plataforma? {
        val sem = url.substringAfter("://")
        val host = sem.substringBefore('/').substringBefore('?').substringBefore(':').lowercase(Locale.ROOT).removePrefix("www.").removePrefix("m.")
        val caminho = "/" + sem.substringAfter('/', "")
        val c = caminho.lowercase(Locale.ROOT)
        fun comeca(vararg ps: String) = ps.any { c.startsWith(it) }
        return when {
            host == "youtu.be" -> Plataforma.YOUTUBE.takeIf { caminho.length > 2 }
            host == "youtube.com" || host == "music.youtube.com" -> Plataforma.YOUTUBE.takeIf {
                comeca("/watch", "/shorts/", "/live/", "/embed/", "/clip/") && (c.startsWith("/watch?") || c.startsWith("/watch/") || !c.startsWith("/watch"))
            }
            host == "kick.com" -> Plataforma.KICK.takeIf { "/clips/" in c || "/videos/" in c || c.startsWith("/video/") || "clip=" in c }
            host == "instagram.com" -> Plataforma.INSTAGRAM.takeIf { comeca("/p/", "/reel/", "/reels/", "/tv/", "/stories/", "/share/") || Regex("^/[^/]+/(p|reel)/").containsMatchIn(c) }
            host == "x.com" || host == "twitter.com" || host == "mobile.twitter.com" || host == "mobile.x.com" ->
                Plataforma.X.takeIf { Regex("^/[^/]+/status(es)?/\\d+").containsMatchIn(c) || c.startsWith("/i/status/") }
            host == "fb.watch" -> Plataforma.FACEBOOK.takeIf { caminho.length > 2 }
            host == "facebook.com" || host == "web.facebook.com" || host == "fb.com" -> Plataforma.FACEBOOK.takeIf {
                comeca("/watch", "/reel/", "/share/v/", "/share/r/", "/share/p/", "/videos/", "/photo", "/story.php", "/permalink.php") ||
                    Regex("^/[^/]+/(videos|posts|photos)/").containsMatchIn(c)
            }
            else -> null
        }
    }

    /**
     * Pedido de formato para o yt-dlp, sem ffmpeg no aparelho. Preferimos H.264 + AAC (MP4/M4A),
     * que o MediaMuxer do Android sabe juntar; depois VP9 + Opus (WebM); por último o que houver.
     */
    fun formato(alturaMax: Int, soAudio: Boolean): String {
        if (soAudio) return "ba[ext=m4a][protocol^=http]/ba[ext=m4a]/ba[acodec^=mp4a]/ba[ext=webm]/ba/b[ext=mp4]/b"
        val h = alturaMax
        return listOf(
            "bv*[height<=$h][vcodec^=avc1][ext=mp4]+ba[ext=m4a]",
            "b[height<=$h][ext=mp4]",
            "bv*[height<=$h][ext=mp4]+ba[ext=m4a]",
            "bv*[height<=$h][ext=webm]+ba[ext=webm]",
            "b[height<=$h]",
            "b",
        ).joinToString("/")
    }

    /**
     * Arquivo vindo em pedaços (HLS/DASH) precisa ser "reempacotado": o resultado cru é MPEG-TS
     * ou MP4 fragmentado, sem a duração no cabeçalho (players e miniaturas se perdem).
     */
    fun precisaReempacotar(protocolo: String?): Boolean {
        val p = protocolo.orEmpty().lowercase(Locale.ROOT)
        return p.startsWith("m3u8") || p.contains("dash") || p.startsWith("f4m") || p.startsWith("ism")
    }

    /** Alturas oferecidas nos Ajustes (padrão: 1080p). */
    val QUALIDADES = listOf(1080, 720, 480)

    // ------------------------------------------------------------------ Cookies (formato Netscape)

    data class InfoCookies(val cookies: Int, val dominios: Set<String>)

    /** Confere um cookies.txt (Netscape: 7 campos separados por TAB). null se não houver nenhum cookie válido. */
    fun lerCookies(texto: String): InfoCookies? {
        var n = 0
        val dominios = sortedSetOf<String>()
        for (bruta in texto.lineSequence()) {
            var l = bruta.trimEnd('\r')
            if (l.startsWith("#HttpOnly_")) l = l.removePrefix("#HttpOnly_")
            else if (l.isBlank() || l.startsWith("#")) continue
            val c = l.split('\t')
            if (c.size != 7 || c[0].isBlank() || c[5].isBlank() || c[4].toLongOrNull() == null) continue
            if (c[1] !in setOf("TRUE", "FALSE") || c[3] !in setOf("TRUE", "FALSE")) continue
            n++
            dominios += c[0].trimStart('.').removePrefix("www.").lowercase(Locale.ROOT)
        }
        return if (n == 0) null else InfoCookies(n, dominios)
    }

    /**
     * Converte os cookies de uma sessão de WebView ("a=1; b=2", como o CookieManager devolve)
     * para linhas Netscape de [dominio] (ex.: "instagram.com"), válidas até [expiraEmSeg].
     */
    fun linhasDoWebView(dominio: String, cabecalho: String?, expiraEmSeg: Long): String =
        cabecalho.orEmpty().split(';').mapNotNull { par ->
            val nome = par.substringBefore('=').trim()
            val valor = par.substringAfter('=', "").trim()
            if (nome.isEmpty() || !par.contains('=')) null
            else "#HttpOnly_.$dominio\tTRUE\t/\tTRUE\t$expiraEmSeg\t$nome\t$valor"
        }.joinToString("\n")

    /** Nomes dos cookies de um cabeçalho "a=1; b=2" (o que o CookieManager devolve). */
    fun nomesDosCookies(cabecalho: String?): Set<String> =
        cabecalho.orEmpty().split(';').filter { it.contains('=') }.map { it.substringBefore('=').trim() }.filter { it.isNotEmpty() }.toSet()

    /** O login só vale quando TODOS os cookies-chave da sessão (sessionid, auth_token, c_user + xs) existem. */
    fun loginFeito(chaves: List<String>, cabecalho: String?): Boolean {
        val nomes = nomesDosCookies(cabecalho)
        return chaves.isNotEmpty() && chaves.all { it in nomes }
    }

    /**
     * User-agent de um Chrome de celular normal, derivado do padrão do aparelho: tira o "; wv"
     * (marca de WebView, que Google, Instagram e Facebook recusam) e o "Version/4.0 ".
     */
    fun userAgentDeChrome(padrao: String): String =
        padrao.replace("; wv)", ")").replace(Regex("\\s*Build/[^;)]*"), "").replace(Regex("\\s*Version/\\d+(\\.\\d+)*"), "").replace(Regex("\\s{2,}"), " ").trim()

    /** Passo a passo (plano B) para trazer a sessão de um site por um cookies.txt do computador. */
    val PASSOS_COOKIES = listOf(
        "No computador, instale no Chrome ou Firefox a extensão “Get cookies.txt LOCALLY”.",
        "Entre na sua conta no site (Instagram, Facebook, X ou YouTube) e deixe a página aberta.",
        "Clique na extensão e em Export. Vai sair um arquivo cookies.txt (ou o nome do site.txt).",
        "Mande o arquivo para o celular (cabo, Drive, e-mail ou Quick Share).",
        "Na Pluma: Ajustes → Downloads → Importar cookies.txt, e escolha o arquivo.",
    )

    /** Junta [novas] linhas de [dominio] ao arquivo [atual], trocando as antigas desse domínio. */
    fun substituirDominio(atual: String?, dominio: String, novas: String): String {
        val d = dominio.lowercase(Locale.ROOT)
        val mantidas = atual.orEmpty().lineSequence().filter { l ->
            val sem = l.removePrefix("#HttpOnly_")
            if (l.startsWith("#") && !l.startsWith("#HttpOnly_")) false
            else if (l.isBlank()) false
            else sem.substringBefore('\t').trimStart('.').removePrefix("www.").lowercase(Locale.ROOT).let { it != d && !it.endsWith(".$d") }
        }.toList()
        return (listOf("# Netscape HTTP Cookie File") + mantidas + novas.lines().filter { it.isNotBlank() }).joinToString("\n") + "\n"
    }

    // ------------------------------------------------------------------ Textos

    fun tamanho(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1) String.format(Locale("pt", "BR"), "%.1f MB", mb)
        else String.format(Locale("pt", "BR"), "%d KB", (bytes / 1024).coerceAtLeast(0))
    }

    /** "12,3 MB de 40,1 MB" (ou só "12,3 MB" quando o site não diz o total). */
    fun textoDoProgresso(baixado: Long, total: Long): String =
        if (total > 0) "${tamanho(baixado)} de ${tamanho(total)}" else tamanho(baixado)

    fun porcentagem(baixado: Long, total: Long): Int =
        if (total <= 0) -1 else ((baixado * 100) / total).toInt().coerceIn(0, 100)

    /** Explica em português por que não deu para baixar. */
    fun motivo(erro: String?): String {
        val e = erro.orEmpty().lowercase(Locale.ROOT)
        return when {
            "confirm you" in e && "bot" in e -> "o YouTube pediu para confirmar que não é robô (importe cookies do YouTube nos Ajustes)"
            "login" in e || "log in" in e || "cookies" in e || "sign in" in e || "logged-in" in e || "authentication" in e ->
                "este conteúdo exige conta (entre ou importe cookies nos Ajustes)"
            "private" in e -> "o conteúdo é privado"
            "no video" in e || "there is no video" in e || "no media" in e -> "não há vídeo neste post"
            "unsupported url" in e -> "link não suportado"
            "unavailable" in e || "not available" in e || "404" in e || "removed" in e -> "o conteúdo não está disponível"
            "ffmpeg" in e -> "este formato precisa de conversão; tente outra qualidade ou só áudio"
            "timed out" in e || "network" in e || "name resolution" in e || "connection" in e || "unreachable" in e -> "sem conexão com a internet"
            "cancelado" in e -> "download cancelado"
            else -> "o site recusou o download"
        }
    }

    /** O erro do yt-dlp indica post sem vídeo? (aí tentamos a foto da prévia da página). */
    fun talvezSejaFoto(erro: String?): Boolean {
        val e = erro.orEmpty().lowercase(Locale.ROOT)
        return "no video" in e || "there is no video" in e || "no media" in e || "requested format is not available" in e
    }
}
