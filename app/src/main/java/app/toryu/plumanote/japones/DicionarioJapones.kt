package app.toryu.plumanote.japones

import android.content.Context
import app.toryu.plumanote.logic.RegrasDeTexto
import app.toryu.plumanote.logic.Romaji
import com.atilika.kuromoji.dict.CharacterDefinitions
import com.atilika.kuromoji.dict.ConnectionCosts
import com.atilika.kuromoji.dict.InsertedDictionary
import com.atilika.kuromoji.dict.TokenInfoDictionary
import com.atilika.kuromoji.dict.UnknownDictionary
import com.atilika.kuromoji.ipadic.Tokenizer
import com.atilika.kuromoji.trie.DoubleArrayTrie
import com.atilika.kuromoji.util.ResourceResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * 1.4: romaji de textos em japonês, 100% no aparelho.
 *
 * O código do Kuromoji (Apache-2.0) vai no APK, mas o dicionário IPADIC (13 MB comprimido, 33 MB
 * aberto) NÃO: ele é baixado uma vez, quando o usuário pede, do Maven Central (o mesmo arquivo
 * kuromoji-ipadic-0.9.0.jar que a biblioteca publica), conferido por SHA-256 fixo e lido direto de
 * dentro do .jar. Assim o APK cresce só o código (~0,2 MB) em vez de +13 MB.
 */
object DicionarioJapones {
    const val URL_JAR = "https://repo1.maven.org/maven2/com/atilika/kuromoji/kuromoji-ipadic/0.9.0/kuromoji-ipadic-0.9.0.jar"
    const val SHA256_JAR = "24909fd751c0b439f7af5131b080eb65bc85062f0c4977ca4a71c76abe74e0b6"
    const val TAMANHO_MB = 13
    private const val PREFIXO = "com/atilika/kuromoji/ipadic/"

    private fun pasta(ctx: Context) = File(ctx.filesDir, "japones").apply { mkdirs() }
    fun arquivo(ctx: Context) = File(pasta(ctx), "kuromoji-ipadic-0.9.0.jar")
    fun pronto(ctx: Context) = arquivo(ctx).isFile

    @Volatile private var tokenizador: Tokenizer? = null

    /** Baixa o dicionário (se ainda não houver) e confere o SHA-256. [progresso] recebe 0..1. */
    suspend fun baixar(ctx: Context, progresso: (Float) -> Unit = {}) = withContext(Dispatchers.IO) {
        val destino = arquivo(ctx)
        if (destino.isFile) return@withContext
        val parcial = File(destino.path + ".parcial")
        val con = URL(URL_JAR).openConnection() as HttpURLConnection
        con.connectTimeout = 20_000; con.readTimeout = 60_000
        try {
            if (con.responseCode != 200) throw IOException("HTTP ${con.responseCode}")
            val total = con.contentLengthLong.takeIf { it > 0 } ?: (TAMANHO_MB * 1_000_000L)
            val md = MessageDigest.getInstance("SHA-256")
            var lidos = 0L
            con.inputStream.use { ent ->
                parcial.outputStream().use { sai ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = ent.read(buf); if (n < 0) break
                        sai.write(buf, 0, n); md.update(buf, 0, n); lidos += n
                        progresso((lidos.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            val hex = md.digest().joinToString("") { "%02x".format(it) }
            if (hex != SHA256_JAR) { parcial.delete(); throw IOException("Arquivo do dicionário não confere (SHA-256).") }
            if (!parcial.renameTo(destino)) throw IOException("Não consegui guardar o dicionário.")
        } finally { con.disconnect(); if (parcial.exists() && !destino.exists()) parcial.delete() }
    }

    /** Monta o tokenizador lendo o dicionário de dentro do .jar baixado (uma vez por processo). */
    private fun tokenizador(ctx: Context): Tokenizer {
        tokenizador?.let { return it }
        synchronized(this) {
            tokenizador?.let { return it }
            val jar = arquivo(ctx)
            if (!jar.isFile) throw FileNotFoundException("Dicionário japonês ainda não baixado.")
            // Confere de novo na primeira abertura (arquivo corrompido = baixar outra vez).
            if (RegrasDeTexto.sha256Hex(jar) != SHA256_JAR) { jar.delete(); throw IOException("Dicionário corrompido; baixe de novo.") }
            val zip = ZipFile(jar)
            val t = ConstrutorDoJar(ResourceResolver { nome ->
                val e = zip.getEntry(PREFIXO + nome) ?: throw FileNotFoundException(nome)
                zip.getInputStream(e)
            }).build()
            zip.close() // tudo já foi lido para a memória
            tokenizador = t
            return t
        }
    }

    /** Romaji das linhas que têm japonês (uma linha de romaji por linha do texto). */
    suspend fun romaji(ctx: Context, texto: String): String = withContext(Dispatchers.Default) {
        val t = tokenizador(ctx)
        texto.lines().filter { RegrasDeTexto.temJapones(it) }.joinToString("\n") { linha ->
            Romaji.frase(t.tokenize(linha).map {
                Romaji.Pedaco(it.surface, it.reading, it.pronunciation, it.partOfSpeechLevel1, it.partOfSpeechLevel2)
            })
        }
    }

    /**
     * O Builder do Kuromoji sempre lê o dicionário de dentro do próprio APK (SimpleResourceResolver).
     * Aqui refazemos o mesmo loadDictionaries() da versão 0.9.0, com os mesmos valores padrão
     * (penalidades 2/3000/7/1700, 9 campos), mas lendo do .jar baixado.
     */
    private class ConstrutorDoJar(private val leitor: ResourceResolver) : Tokenizer.Builder() {
        override fun loadDictionaries() {
            penalties = arrayListOf(2, 3000, 7, 1700)
            resolver = leitor
            try {
                doubleArrayTrie = DoubleArrayTrie.newInstance(resolver)
                connectionCosts = ConnectionCosts.newInstance(resolver)
                tokenInfoDictionary = TokenInfoDictionary.newInstance(resolver)
                characterDefinitions = CharacterDefinitions.newInstance(resolver)
                unknownDictionary = UnknownDictionary.newInstance(resolver, characterDefinitions, totalFeatures)
                insertedDictionary = InsertedDictionary(totalFeatures)
            } catch (e: IOException) {
                throw RuntimeException("Não consegui abrir o dicionário japonês.", e)
            }
        }
    }
}
