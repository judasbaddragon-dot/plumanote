package app.toryu.plumanote.logic

import app.toryu.plumanote.logic.RegrasDoBaixador.Plataforma
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegrasDoBaixadorTest {

    private fun p(url: String) = RegrasDoBaixador.plataforma(url)

    @Test fun reconheceYouTube() {
        assertEquals(Plataforma.YOUTUBE, p("https://www.youtube.com/watch?v=aqz-KE-bpKQ"))
        assertEquals(Plataforma.YOUTUBE, p("https://youtu.be/aqz-KE-bpKQ?si=abc"))
        assertEquals(Plataforma.YOUTUBE, p("https://m.youtube.com/shorts/abcdEFGhijk"))
        assertEquals(Plataforma.YOUTUBE, p("https://music.youtube.com/watch?v=abc"))
        assertNull(p("https://www.youtube.com/"))
        assertNull(p("https://www.youtube.com/@Blender"))
    }

    @Test fun reconheceOutrasPlataformas() {
        assertEquals(Plataforma.X, p("https://x.com/NASA/status/2124940993489162256?s=20"))
        assertEquals(Plataforma.X, p("https://twitter.com/NASA/status/1"))
        assertNull(p("https://x.com/NASA"))
        assertEquals(Plataforma.INSTAGRAM, p("https://www.instagram.com/reel/C1a2b3c4/?igsh=xyz"))
        assertEquals(Plataforma.INSTAGRAM, p("https://instagram.com/p/C1a2b3c4/"))
        assertEquals(Plataforma.INSTAGRAM, p("https://www.instagram.com/stories/fulano/123/"))
        assertNull(p("https://www.instagram.com/fulano/"))
        assertEquals(Plataforma.KICK, p("https://kick.com/xqc/clips/clip_01ABC"))
        assertEquals(Plataforma.KICK, p("https://kick.com/xqc/videos/1234-abcd"))
        assertNull(p("https://kick.com/xqc"))
        assertEquals(Plataforma.FACEBOOK, p("https://www.facebook.com/share/v/1AbCd/"))
        assertEquals(Plataforma.FACEBOOK, p("https://fb.watch/abc123/"))
        assertEquals(Plataforma.FACEBOOK, p("https://m.facebook.com/watch/?v=123"))
        assertEquals(Plataforma.FACEBOOK, p("https://www.facebook.com/nasa/videos/123/"))
        assertNull(p("https://www.facebook.com/nasa"))
        assertNull(p("https://example.com/watch?v=1"))
    }

    @Test fun detectaLinkCompartilhadoComTituloCurto() {
        val l = RegrasDoBaixador.detectar("Big Buck Bunny https://youtu.be/aqz-KE-bpKQ.")!!
        assertEquals("https://youtu.be/aqz-KE-bpKQ", l.url)
        assertEquals(Plataforma.YOUTUBE, l.plataforma)
    }

    @Test fun textoLongoComLinkContinuaTexto() {
        val longo = "Lembrar de ver isso amanhã com calma, porque explica muito bem a parte de iluminação e tem dicas ótimas https://youtu.be/aqz-KE-bpKQ"
        assertNull(RegrasDoBaixador.detectar(longo))
        assertNull(RegrasDoBaixador.detectar("só um texto"))
        assertNull(RegrasDoBaixador.detectar(null))
        assertNull(RegrasDoBaixador.detectar("https://github.com/judasbaddragon-dot/plumanote"))
    }

    @Test fun formatoPrefereMp4AteAAltura() {
        val f = RegrasDoBaixador.formato(720, false)
        assertTrue(f.startsWith("bv*[height<=720][vcodec^=avc1][ext=mp4]+ba[ext=m4a]/"))
        assertTrue(f.endsWith("/b"))
        assertFalse(f.contains("1080"))
        assertTrue(RegrasDoBaixador.formato(1080, true).startsWith("ba[ext=m4a]"))
    }

    @Test fun reempacotaSoOQueVemEmPedacos() {
        assertTrue(RegrasDoBaixador.precisaReempacotar("m3u8_native"))
        assertTrue(RegrasDoBaixador.precisaReempacotar("http_dash_segments"))
        assertFalse(RegrasDoBaixador.precisaReempacotar("https"))
        assertFalse(RegrasDoBaixador.precisaReempacotar(null))
    }

    @Test fun validaCookiesNetscape() {
        val txt = """
            # Netscape HTTP Cookie File
            .instagram.com	TRUE	/	TRUE	1999999999	sessionid	abc
            #HttpOnly_.youtube.com	TRUE	/	TRUE	1999999999	SID	x
            linha quebrada
            www.x.com	FALSE	/	TRUE	0	auth_token	y
        """.trimIndent()
        val i = RegrasDoBaixador.lerCookies(txt)!!
        assertEquals(3, i.cookies)
        assertEquals(setOf("instagram.com", "youtube.com", "x.com"), i.dominios)
        assertNull(RegrasDoBaixador.lerCookies("isto não é um cookies.txt"))
        assertNull(RegrasDoBaixador.lerCookies(""))
    }

    @Test fun cookiesDoWebViewViramNetscape() {
        val l = RegrasDoBaixador.linhasDoWebView("instagram.com", "sessionid=abc; csrftoken=d=e; vazio", 1999999999)
        val linhas = l.lines()
        assertEquals(2, linhas.size)
        assertEquals("#HttpOnly_.instagram.com\tTRUE\t/\tTRUE\t1999999999\tsessionid\tabc", linhas[0])
        assertTrue(linhas[1].endsWith("\tcsrftoken\td=e"))
        assertEquals(2, RegrasDoBaixador.lerCookies(l)!!.cookies)
    }

    @Test fun substituiSoOsCookiesDoDominio() {
        val atual = "# Netscape HTTP Cookie File\n.instagram.com\tTRUE\t/\tTRUE\t1\tvelho\t1\n.youtube.com\tTRUE\t/\tTRUE\t1\tSID\t2\n"
        val novo = RegrasDoBaixador.substituirDominio(atual, "instagram.com", ".instagram.com\tTRUE\t/\tTRUE\t1\tnovo\t3")
        assertFalse(novo.contains("velho"))
        assertTrue(novo.contains("novo"))
        assertTrue(novo.contains("SID"))
        assertEquals(2, RegrasDoBaixador.lerCookies(novo)!!.cookies)
    }

    @Test fun progressoEmPortugues() {
        assertEquals("1,5 MB de 10,0 MB", RegrasDoBaixador.textoDoProgresso(1572864, 10485760))
        assertEquals("512 KB", RegrasDoBaixador.textoDoProgresso(524288, 0))
        assertEquals(15, RegrasDoBaixador.porcentagem(1572864, 10485760))
        assertEquals(-1, RegrasDoBaixador.porcentagem(5, 0))
    }

    @Test fun explicaErros() {
        assertTrue(RegrasDoBaixador.motivo("ERROR: [youtube] x: Sign in to confirm you’re not a bot").contains("robô"))
        assertTrue(RegrasDoBaixador.motivo("ERROR: [instagram] x: Requested content is not available, rate-limit reached or login required").contains("conta"))
        assertEquals("não há vídeo neste post", RegrasDoBaixador.motivo("ERROR: [twitter] 1: No video could be found in this tweet"))
        assertEquals("o conteúdo não está disponível", RegrasDoBaixador.motivo("ERROR: [youtube] x: This video is unavailable"))
        assertTrue(RegrasDoBaixador.talvezSejaFoto("No video could be found in this tweet"))
        assertFalse(RegrasDoBaixador.talvezSejaFoto("This video is unavailable"))
    }

    @Test fun userAgentDeWebViewViraChromeNormal() {
        val padrao = "Mozilla/5.0 (Linux; Android 14; SM-A546B Build/UP1A.231005.007; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0.6778.39 Mobile Safari/537.36"
        val ua = RegrasDoBaixador.userAgentDeChrome(padrao)
        assertFalse(ua.contains("wv"))
        assertFalse(ua.contains("Version/"))
        assertFalse(ua.contains("Build/"))
        assertTrue(ua.contains("Chrome/131.0.6778.39 Mobile Safari/537.36"))
        assertTrue(ua.startsWith("Mozilla/5.0 (Linux; Android 14; SM-A546B)"))
        // um UA que já é de Chrome não muda
        assertEquals(ua, RegrasDoBaixador.userAgentDeChrome(ua))
    }

    @Test fun loginSoValeComTodosOsCookiesChave() {
        assertTrue(RegrasDoBaixador.loginFeito(listOf("sessionid"), "csrftoken=a; sessionid=123; ds_user_id=9"))
        assertFalse(RegrasDoBaixador.loginFeito(listOf("sessionid"), "csrftoken=a; ds_user_id=9"))
        assertTrue(RegrasDoBaixador.loginFeito(listOf("auth_token"), "guest_id=x; auth_token=abc; ct0=z"))
        assertFalse(RegrasDoBaixador.loginFeito(listOf("c_user", "xs"), "c_user=1; datr=x"))
        assertTrue(RegrasDoBaixador.loginFeito(listOf("c_user", "xs"), "datr=x; c_user=1; xs=2%3A3"))
        assertFalse(RegrasDoBaixador.loginFeito(listOf("sessionid"), null))
        assertFalse(RegrasDoBaixador.loginFeito(emptyList(), "a=1"))
        // o nome tem de ser igual, não só parecido
        assertFalse(RegrasDoBaixador.loginFeito(listOf("sessionid"), "xsessionid=1"))
    }

    @Test fun cookiesDoWebViewViramNetscapeSemMisturarOutrosDominios() {
        val linhas = RegrasDoBaixador.linhasDoWebView("x.com", "guest_id=g; auth_token=abc; ct0=z=y", 2000000000)
        val arquivo = RegrasDoBaixador.substituirDominio("# Netscape HTTP Cookie File\n#HttpOnly_.instagram.com\tTRUE\t/\tTRUE\t2000000000\tsessionid\tkeep\n", "x.com", linhas)
        val info = RegrasDoBaixador.lerCookies(arquivo)!!
        assertEquals(setOf("x.com", "instagram.com"), info.dominios.toSet())
        assertTrue(arquivo.contains("auth_token\tabc"))
        assertTrue(arquivo.contains("ct0\tz=y"))
        assertTrue(arquivo.contains("sessionid\tkeep"))
    }

    @Test fun passoAPassoDeCookiesCitaAExtensaoEOCaminhoNoApp() {
        val texto = RegrasDoBaixador.PASSOS_COOKIES.joinToString(" ")
        assertTrue(texto.contains("Get cookies.txt LOCALLY"))
        assertTrue(texto.contains("Importar cookies.txt"))
        assertTrue(RegrasDoBaixador.PASSOS_COOKIES.size in 4..6)
    }
}
