package app.toryu.plumanote.a11y

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.toryu.plumanote.R
import app.toryu.plumanote.bolha.BolhaService

/**
 * 1.4: bloco "Recortar" do painel rápido (Quick Settings).
 *
 * Por que esta ação: com a barra lateral removida, o recorte só abria segurando a bolha. O bloco
 * dá o recorte em um toque mesmo com a bolha desligada (ela pede "Aparecer sobre outros apps" e um
 * serviço em primeiro plano) e funciona por cima de jogos e vídeos em tela cheia. Outras ideias
 * (salvar o copiado, abrir o app) foram descartadas: o Android 10+ não deixa ler a área de
 * transferência a partir de um bloco, e abrir o app já está no ícone.
 *
 * Estado: ATIVO quando o serviço de acessibilidade está ligado (o toque recorta na hora);
 * INATIVO quando está desligado (o toque abre os ajustes de acessibilidade).
 */
class BlocoDeRecorte : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        pintar()
    }

    private fun pintar() {
        val t = qsTile ?: return
        val ligado = PuxadorService.ativo != null
        t.label = "Recortar"
        t.icon = Icon.createWithResource(this, R.drawable.ic_tile_pena)
        t.state = if (ligado) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.subtitle = if (ligado) "PlumaNote" else "Desligado"
        t.contentDescription = if (ligado) "Recortar a tela com a Pluma" else "Recortar: ligue a acessibilidade da Pluma"
        t.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val a11y = PuxadorService.ativo
        if (a11y == null) { abrirAcessibilidade(); return }
        // A cortina é recolhida pelo próprio serviço (ação global) antes do print; a bolha some durante o recorte.
        a11y.capturar(
            antes = { BolhaService.ativo?.ocultarBolha(true) },
            depois = { BolhaService.ativo?.ocultarBolha(false) },
            fecharPainelRapido = true,
        )
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun abrirAcessibilidade() {
        val i = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val abrir = {
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE))
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(i)
            }
        }
        if (isLocked) unlockAndRun { abrir() } else abrir()
    }

    companion object {
        /** Pede ao sistema para redesenhar o bloco (o serviço de acessibilidade ligou ou desligou). */
        fun atualizar(ctx: Context) {
            runCatching { requestListeningState(ctx, ComponentName(ctx, BlocoDeRecorte::class.java)) }
        }
    }
}
