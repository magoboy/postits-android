package br.julio.postits.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.widget.RemoteViews
import br.julio.postits.Cores
import br.julio.postits.R
import br.julio.postits.Repositorio
import br.julio.postits.Tinta

/** Um widget por post-it, no papel da cor daquele post-it. */
class WidgetPostitProvider : AppWidgetProvider() {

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
        private val PADRAO = Widgets.Tamanho(250, 180)

        // recuos do conteúdo dentro do widget (iguais aos paddings de widget_postit.xml)
        private const val RECUO_TOPO = 24f
        private const val RECUO_BASE = 20f

        fun atualizar(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val t = Widgets.tamanho(mgr, id, PADRAO)
            val op = Widgets.opcoes(ctx, id)
            val postitId = Widgets.postitDoWidget(ctx, id)
            val p = Repositorio.buscar(ctx, postitId)
            val rv = RemoteViews(ctx.packageName, R.layout.widget_postit)
            val largura = Widgets.px(ctx, t.wDp - 2 * Widgets.RECUO_LADO_DP)
            val altura = Widgets.px(ctx, t.hDp - RECUO_TOPO - RECUO_BASE)

            if (p == null) {
                // Ainda não configurado, ou o post-it foi apagado.
                rv.setImageViewBitmap(R.id.papel, Widgets.papel(ctx, t, Cores.parse(Cores.AMARELO)))
                val msg = if (postitId == null) "Escolha um post-it." else "Este post-it foi apagado."
                rv.setImageViewBitmap(
                    R.id.cartao,
                    Desenho.texto(ctx, "$msg Toque e segure o widget para trocar, ou ponha o widget de novo.", 15f, Tinta.ESCURA, largura),
                )
                rv.setContentDescription(R.id.cartao, msg)
                rv.setOnClickPendingIntent(R.id.raiz, Widgets.intentAbrir(ctx))
                mgr.updateAppWidget(id, rv)
                return
            }

            val cor = Cores.parse(p.cor)
            val tinta = Tinta.principal(cor)
            val sec = Tinta.secundaria(cor)
            val bandeiras = Desenho.coresMarcadores(ctx, p)
            rv.setImageViewBitmap(R.id.papel, Widgets.papel(ctx, t, cor))
            rv.setImageViewBitmap(
                R.id.cartao,
                if (op.estilo == Widgets.Estilo.ETAPA) Desenho.etapa(ctx, p, largura, tinta)
                else Desenho.processo(
                    ctx, p, largura, if (t.pequeno) Desenho.UNICO_PEQUENO else Desenho.UNICO,
                    tinta, sec, separador = false, alturaMaxPx = altura, bandeiras = bandeiras,
                ),
            )
            rv.setContentDescription(R.id.cartao, Desenho.descricao(ctx, p))
            rv.setOnClickPendingIntent(R.id.raiz, Widgets.intentEditar(ctx, p.id))
            mgr.updateAppWidget(id, rv)
        }
    }
}
