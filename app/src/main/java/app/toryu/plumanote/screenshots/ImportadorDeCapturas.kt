package app.toryu.plumanote.screenshots

import android.Manifest
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.data.Origem
import app.toryu.plumanote.data.Salvo
import kotlinx.coroutines.launch

/**
 * Importação das capturas de tela (seção 8.6; decisão 2: já no MVP, com interruptor, desligada por padrão).
 *
 * Como funciona: um "job" do sistema fica de olho no MediaStore de imagens. Quando aparece imagem nova,
 * o Android acorda o PlumaNote, que copia só as que estão na pasta Screenshots (DCIM/Screenshots ou
 * Pictures/Screenshots) e foram tiradas depois que a opção foi ligada. Também confere ao abrir o app.
 */
object ImportadorDeCapturas {
    private const val JOB_ID = 4201

    /** Permissão de leitura de fotos certa para a versão do Android. */
    val permissao: String
        get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE

    fun temPermissao(ctx: Context) = ctx.checkSelfPermission(permissao) == PackageManager.PERMISSION_GRANTED

    /** Liga a observação. A partir de agora, só as capturas novas entram. */
    fun ligar(ctx: Context) {
        val a = (ctx.applicationContext as PlumaApp).ajustes
        a.importarCapturas = true
        a.capturasDesde = System.currentTimeMillis() / 1000
        agendar(ctx)
    }

    fun desligar(ctx: Context) {
        (ctx.applicationContext as PlumaApp).ajustes.importarCapturas = false
        ctx.getSystemService(JobScheduler::class.java).cancel(JOB_ID)
    }

    /** (Re)agenda o job que dispara quando o MediaStore de imagens muda. */
    fun agendar(ctx: Context) {
        val info = JobInfo.Builder(JOB_ID, ComponentName(ctx, JobDeCapturas::class.java))
            .addTriggerContentUri(JobInfo.TriggerContentUri(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS))
            .setTriggerContentUpdateDelay(1500)
            .setTriggerContentMaxDelay(10_000)
            .build()
        ctx.getSystemService(JobScheduler::class.java).schedule(info)
    }

    /** Procura capturas novas e copia para Mídia. Devolve quantas entraram. */
    suspend fun importarNovas(ctx: Context): Int {
        val app = ctx.applicationContext as PlumaApp
        val a = app.ajustes
        if (!a.importarCapturas || !temPermissao(ctx)) return 0
        val colunas = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DATE_ADDED, MediaStore.Images.Media.MIME_TYPE)
        val filtro = "${MediaStore.Images.Media.DATE_ADDED} > ? AND ${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        val args = arrayOf(a.capturasDesde.toString(), "%Screenshots%")
        var maisRecente = a.capturasDesde
        var total = 0
        val achadas = ArrayList<Triple<Long, Long, String?>>()
        ctx.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, colunas, filtro, args, "${MediaStore.Images.Media.DATE_ADDED} ASC")?.use { c ->
            while (c.moveToNext()) achadas.add(Triple(c.getLong(0), c.getLong(1), c.getString(2)))
        }
        for ((id, quando, mime) in achadas) {
            val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            if (app.repo.salvarMidia(uri, mime, Origem.SCREENSHOT) is Salvo.Novo) total++
            maisRecente = maxOf(maisRecente, quando)
        }
        a.capturasDesde = maisRecente
        return total
    }
}

/** O job em si: importa e se reagenda (jobs de conteúdo valem uma vez só). */
class JobDeCapturas : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val app = application as PlumaApp
        app.escopo.launch {
            runCatching { ImportadorDeCapturas.importarNovas(this@JobDeCapturas) }
            if (app.ajustes.importarCapturas) ImportadorDeCapturas.agendar(this@JobDeCapturas)
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true
}

/** Depois de reiniciar o celular, o job de conteúdo precisa ser agendado de novo. */
class AoLigarOCelular : android.content.BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: android.content.Intent) {
        if (intent.action != android.content.Intent.ACTION_BOOT_COMPLETED) return
        if ((ctx.applicationContext as PlumaApp).ajustes.importarCapturas) ImportadorDeCapturas.agendar(ctx)
        // 1.1: a bolha volta sozinha depois de reiniciar, se estiver ligada.
        runCatching { app.toryu.plumanote.bolha.BolhaService.garantir(ctx) }
    }
}
