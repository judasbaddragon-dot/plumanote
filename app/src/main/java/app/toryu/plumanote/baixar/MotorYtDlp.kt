package app.toryu.plumanote.baixar

import android.content.Context
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import org.json.JSONObject
import java.io.File

/**
 * O motor yt-dlp (1.3). O Python vem no APK (Chaquopy); o yt-dlp, não: ele é baixado do PyPI
 * na primeira vez e atualizado pelo botão dos Ajustes, porque os sites mudam toda hora.
 */
object MotorYtDlp {

    /** Interface chamada pelo Python durante o download. */
    interface Ouvinte {
        fun progresso(baixado: Long, total: Long)
        fun cancelado(): Boolean
    }

    data class Atualizacao(val versao: String, val mudou: Boolean)

    private fun pasta(ctx: Context) = File(ctx.noBackupFilesDir, "ytdlp").apply { mkdirs() }
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("ytdlp", Context.MODE_PRIVATE)

    @Synchronized
    private fun modulo(ctx: Context): PyObject {
        if (!Python.isStarted()) Python.start(AndroidPlatform(ctx.applicationContext))
        return Python.getInstance().getModule("pluma_dl")
    }

    /** Wheel instalado (ou null se ainda não baixado). */
    fun wheel(ctx: Context): File? = prefs(ctx).getString("arquivo", null)?.let { File(it) }?.takeIf { it.exists() }

    fun versao(ctx: Context): String? = if (wheel(ctx) != null) prefs(ctx).getString("versao", null) else null

    /** Baixa (ou atualiza) o yt-dlp. Bloqueante: chame fora da thread principal. */
    @Synchronized
    fun atualizar(ctx: Context): Atualizacao {
        val atual = versao(ctx).orEmpty()
        val r = JSONObject(modulo(ctx).callAttr("atualizar", pasta(ctx).path, atual).toString())
        if (!r.getBoolean("mudou")) return Atualizacao(r.getString("versao"), false)
        val novo = File(r.getString("arquivo"))
        val antigo = wheel(ctx)
        prefs(ctx).edit().putString("arquivo", novo.path).putString("versao", r.getString("versao")).commit()
        // A versão antiga do motor (arquivo interno do app, não um dado seu) dá lugar à nova.
        if (antigo != null && antigo != novo) antigo.delete()
        return Atualizacao(r.getString("versao"), true)
    }

    /** Garante que existe um yt-dlp instalado (baixa na primeira vez). */
    fun garantir(ctx: Context): File = wheel(ctx) ?: run { atualizar(ctx); wheel(ctx) ?: error("yt-dlp não instalado") }

    fun baixar(ctx: Context, url: String, destino: File, formato: String, cookies: File?, ouvinte: Ouvinte): JSONObject {
        val w = garantir(ctx)
        val r = modulo(ctx).callAttr("baixar", w.path, url, destino.path, formato, cookies?.path, ouvinte)
        return JSONObject(r.toString())
    }

    fun fotoDaPagina(ctx: Context, url: String, destino: File): JSONObject =
        JSONObject(modulo(ctx).callAttr("imagem_da_pagina", url, destino.path).toString())
}
