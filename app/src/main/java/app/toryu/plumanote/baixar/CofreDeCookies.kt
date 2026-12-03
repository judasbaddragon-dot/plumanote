package app.toryu.plumanote.baixar

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import app.toryu.plumanote.logic.RegrasDoBaixador
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Cookies de login (1.3), guardados só neste aparelho e criptografados.
 *
 * O arquivo fica no armazenamento privado do app (fora do backup) cifrado com AES-256-GCM.
 * A chave mora no Android Keystore e nunca sai dele. Na hora de um download, o yt-dlp
 * recebe uma cópia temporária em texto que é apagada logo depois.
 */
class CofreDeCookies(private val ctx: Context) {

    private val arquivo get() = File(ctx.noBackupFilesDir, "cookies.bin")

    private fun chave(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    fun existe() = arquivo.exists()

    /** Texto Netscape guardado (ou null). */
    @Synchronized
    fun ler(): String? {
        if (!arquivo.exists()) return null
        return runCatching {
            val bytes = arquivo.readBytes()
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, chave(), GCMParameterSpec(128, bytes, 0, 12))
            String(c.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
        }.getOrNull()
    }

    @Synchronized
    fun gravar(texto: String) {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, chave())
        val cifrado = c.doFinal(texto.toByteArray(Charsets.UTF_8))
        val tmp = File(arquivo.path + ".tmp")
        tmp.outputStream().use { it.write(c.iv); it.write(cifrado) }
        tmp.renameTo(arquivo)
    }

    /** Junta cookies novos (de um cookies.txt importado) aos que já existiam, domínio por domínio. */
    fun importar(texto: String): RegrasDoBaixador.InfoCookies? {
        val info = RegrasDoBaixador.lerCookies(texto) ?: return null
        var atual = ler()
        for (d in info.dominios) {
            val linhas = texto.lineSequence().filter { l ->
                val sem = l.removePrefix("#HttpOnly_")
                (!l.startsWith("#") || l.startsWith("#HttpOnly_")) && sem.split('\t').size == 7 &&
                    sem.substringBefore('\t').trimStart('.').removePrefix("www.").lowercase() == d
            }.joinToString("\n")
            atual = RegrasDoBaixador.substituirDominio(atual, d, linhas)
        }
        gravar(atual ?: return null)
        return info
    }

    fun info(): RegrasDoBaixador.InfoCookies? = ler()?.let { RegrasDoBaixador.lerCookies(it) }

    /** Apaga os cookies guardados (pedido explícito do usuário nos Ajustes). */
    fun apagar() { arquivo.delete() }

    /**
     * Executa [bloco] com uma cópia temporária dos cookies (ou null se não houver).
     * O yt-dlp pode renovar os cookies durante o download: a versão nova volta cifrada para o cofre.
     */
    fun <T> comArquivoTemporario(bloco: (File?) -> T): T {
        val texto = ler() ?: return bloco(null)
        val pasta = File(ctx.noBackupFilesDir, "tmp").apply { mkdirs() }
        val tmp = File(pasta, "c-${UUID.randomUUID()}.txt")
        try {
            tmp.writeText(texto)
            tmp.setReadable(false, false); tmp.setReadable(true, true)
            val r = bloco(tmp)
            runCatching { tmp.readText().takeIf { RegrasDoBaixador.lerCookies(it) != null && it != texto }?.let { gravar(it) } }
            return r
        } finally {
            tmp.delete()
        }
    }

    companion object { private const val ALIAS = "pluma_cookies" }
}
