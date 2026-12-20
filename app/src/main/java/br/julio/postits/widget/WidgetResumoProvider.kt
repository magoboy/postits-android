package br.julio.postits.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.widget.RemoteViews
import br.julio.postits.R
import br.julio.postits.Repositorio
import br.julio.postits.Resumo
import kotlin.math.min

/**
 * Resumo dos post-its (4x2): mural, esteira por etapa, parados há mais tempo ou placar,
 * conforme escolhido na configuração. O desenho é um bitmap só; por cima vão áreas
 * transparentes de toque que abrem cada post-it.
 */
class WidgetResumoProvider : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { atualizar(ctx, mgr, it) }
    }

    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, novas: Bundle) {
        atualizar(ctx, mgr, id)
    }

    override fun onDeleted(ctx: Context, ids: IntArray) {
        ids.forEach { Widgets.desassociar(ctx, it) }
    }

    companion object {
        private val PADRAO = Widgets.Tamanho(320, 160)

        fun atualizar(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val t = Widgets.tamanho(mgr, id, PADRAO)
            val op = Widgets.opcoes(ctx, id)
            val d = Repositorio.dados(ctx)
            val grupo = op.grupo?.takeIf { d.grupo(it) != null }
            val r = DesenhoResumo.desenhar(ctx, op.visual, d, Resumo.calcular(d, grupo), t.wDp, t.hDp)

            val rv = RemoteViews(ctx.packageName, R.layout.widget_resumo)
            rv.setImageViewBitmap(R.id.desenho, r.bitmap)
            rv.setContentDescription(R.id.desenho, r.descricao)
            rv.setOnClickPendingIntent(R.id.raiz, Widgets.intentAbrir(ctx))
            rv.removeAllViews(R.id.zonas)

            // as áreas vêm em px do bitmap; a tela usa a densidade inteira
            val dens = ctx.resources.displayMetrics.density
            val f = dens / min(dens, 3f)
            val wPx = t.wDp * dens
            val hPx = t.hDp * dens
            r.zonas.forEach { z ->
                val zv = RemoteViews(ctx.packageName, R.layout.zona_resumo)
                zv.setViewPadding(
                    R.id.zona_caixa,
                    (z.area.left * f).toInt(), (z.area.top * f).toInt(),
                    (wPx - z.area.right * f).toInt().coerceAtLeast(0), (hPx - z.area.bottom * f).toInt().coerceAtLeast(0),
                )
                zv.setOnClickPendingIntent(R.id.zona, when (val a = z.acao) {
                    is DesenhoResumo.Acao.Editar -> Widgets.intentEditar(ctx, a.id)
                    DesenhoResumo.Acao.Novo -> Widgets.intentNovo(ctx, grupo)
                    DesenhoResumo.Acao.Abrir -> Widgets.intentAbrir(ctx)
                })
                rv.addView(R.id.zonas, zv)
            }
            mgr.updateAppWidget(id, rv)
        }
    }
}
