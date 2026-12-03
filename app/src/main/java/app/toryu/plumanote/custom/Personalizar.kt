package app.toryu.plumanote.custom

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import app.toryu.plumanote.R
import app.toryu.plumanote.ui.MainActivity
import java.io.File

/**
 * Padrão de personalização dos APKs do Laboratório: ícone, nome e fundo do app.
 *
 * - ÍCONE e NOME no celular: o Android só deixa trocar entre opções que já vêm no APK.
 *   Cada combinação (ícone × nome) é um <activity-alias> no AndroidManifest; trocar = ligar um
 *   alias e desligar os outros.
 * - NOME LIVRE ou FOTO SUA: vira um atalho fixado na tela inicial (pinned shortcut).
 * - FUNDO (decisão 5): cor sólida ou imagem da galeria, com escurecimento ajustável.
 */
object Personalizar {

    /** Ícones disponíveis: chave → nome na tela. As cores ficam em res/drawable/bg_<chave>.xml. */
    val icones = listOf("laranja" to "Laranja", "escuro" to "Escuro", "azul" to "Azul", "verde" to "Verde", "roxo" to "Roxo", "rosa" to "Rosa")

    /** Nomes disponíveis no celular: chave → rótulo. */
    val nomes = listOf("plumanote" to "PlumaNote", "pluma" to "Pluma", "notas" to "Notas", "clipboard" to "Clipboard")

    const val ICONE_PADRAO = "laranja"
    const val NOME_PADRAO = "plumanote"

    /** Muda sempre que algo da personalização muda; as telas observam para se redesenhar. */
    var versao by mutableIntStateOf(0)
        private set

    private var cacheFundo: Pair<Long, ImageBitmap>? = null

    private fun p(ctx: Context) = ctx.getSharedPreferences("personalizar", Context.MODE_PRIVATE)

    fun icone(ctx: Context) = p(ctx).getString("icone", ICONE_PADRAO)!!
    fun chaveDoNome(ctx: Context) = p(ctx).getString("nome", NOME_PADRAO)!!

    /** Nome mostrado dentro do app (o nome livre, ou o nome escolhido nos presets). */
    fun nomeLivre(ctx: Context) = p(ctx).getString("nomeLivre", "")!!
    fun nomeExibido(ctx: Context) = nomeLivre(ctx).ifBlank { nomes.firstOrNull { it.first == chaveDoNome(ctx) }?.second ?: "PlumaNote" }
    fun definirNomeLivre(ctx: Context, s: String) { p(ctx).edit().putString("nomeLivre", s.trim()).apply(); versao++ }

    /** Recurso do ícone (adaptive icon) de uma chave. */
    fun iconeRes(chave: String): Int = when (chave) {
        "escuro" -> R.mipmap.ic_main_escuro
        "azul" -> R.mipmap.ic_main_azul
        "verde" -> R.mipmap.ic_main_verde
        "roxo" -> R.mipmap.ic_main_roxo
        "rosa" -> R.mipmap.ic_main_rosa
        else -> R.mipmap.ic_main_laranja
    }

    /** Nome do alias de uma combinação. Tem que bater com o AndroidManifest. */
    fun alias(icone: String, nome: String) = "Main_${icone}_$nome"
    fun todosOsAliases() = icones.flatMap { (i, _) -> nomes.map { (n, _) -> alias(i, n) } }

    /**
     * Troca o ícone e o nome do app na tela inicial. Liga o novo alias ANTES de desligar os
     * outros, para nunca ficar sem nenhum ícone.
     */
    fun aplicarIconeENome(ctx: Context, icone: String, nome: String) {
        val pm = ctx.packageManager
        fun cn(a: String) = ComponentName(ctx.packageName, "${ctx.packageName}.$a")
        val novo = alias(icone, nome)
        pm.setComponentEnabledSetting(cn(novo), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        for (a in todosOsAliases() - novo) pm.setComponentEnabledSetting(cn(a), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        p(ctx).edit().putString("icone", icone).putString("nome", nome).apply(); versao++
    }

    // ------------------------------------------------------------------ Fundo

    /** "nenhum", "cor" ou "imagem". */
    fun tipoDeFundo(ctx: Context) = p(ctx).getString("fundo", "nenhum")!!
    fun corDoFundo(ctx: Context) = p(ctx).getInt("corFundo", 0xFF2A1A0C.toInt())
    /** Escurecimento por cima do fundo, de 0 (nada) a 0.9 (quase preto). */
    fun escurecimento(ctx: Context) = p(ctx).getFloat("escurecer", 0.5f)
    fun arquivoDoFundo(ctx: Context) = File(ctx.filesDir, "fundo.jpg")

    fun definirFundo(ctx: Context, tipo: String, cor: Int? = null) {
        p(ctx).edit().putString("fundo", tipo).apply { if (cor != null) putInt("corFundo", cor) }.apply(); versao++
    }

    fun definirEscurecimento(ctx: Context, v: Float) { p(ctx).edit().putFloat("escurecer", v).apply(); versao++ }

    /** Abre uma imagem reduzida (para não estourar a memória com fotos enormes). */
    fun abrirReduzida(ctx: Context, uri: Uri, max: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1
        while (o.outWidth / (s * 2) >= max || o.outHeight / (s * 2) >= max) s *= 2
        return ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) }
    }

    /** Copia a imagem escolhida na galeria para dentro do app e usa como fundo. */
    fun salvarImagemDeFundo(ctx: Context, uri: Uri): Boolean {
        val b = abrirReduzida(ctx, uri, 1600) ?: return false
        arquivoDoFundo(ctx).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        definirFundo(ctx, "imagem"); return true
    }

    fun imagemDoFundo(ctx: Context): ImageBitmap? {
        val f = arquivoDoFundo(ctx); if (!f.exists()) return null
        cacheFundo?.let { if (it.first == f.lastModified()) return it.second }
        return BitmapFactory.decodeFile(f.path)?.asImageBitmap()?.also { cacheFundo = f.lastModified() to it }
    }

    // ------------------------------------------------------------------ Atalho fixado

    /** Pede ao launcher um atalho com qualquer nome e, se quiser, uma foto sua. */
    fun fixarAtalho(ctx: Context, rotulo: String, foto: Uri?): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(ctx)) return false
        val icone = foto?.let { abrirReduzida(ctx, it, 864) }?.let { src ->
            // Corta um quadrado no meio da foto.
            val lado = 432
            val out = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
            val m = minOf(src.width, src.height)
            val l = (src.width - m) / 2; val t = (src.height - m) / 2
            Canvas(out).drawBitmap(src, Rect(l, t, l + m, t + m), Rect(0, 0, lado, lado), null)
            IconCompat.createWithAdaptiveBitmap(out)
        } ?: IconCompat.createWithResource(ctx, iconeRes(icone(ctx)))
        val intent = Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val info = ShortcutInfoCompat.Builder(ctx, "atalho_${System.currentTimeMillis()}")
            .setShortLabel(rotulo.take(25)).setLongLabel(rotulo).setIcon(icone).setIntent(intent).build()
        return ShortcutManagerCompat.requestPinShortcut(ctx, info, null)
    }
}
