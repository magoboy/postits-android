package br.julio.postits.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import br.julio.postits.Cores
import br.julio.postits.Postit
import br.julio.postits.R
import br.julio.postits.Repositorio
import br.julio.postits.Tinta
import br.julio.postits.dias
import br.julio.postits.porTempo
import br.julio.postits.tempo
import java.time.LocalDate

/** Widget principal: um post-it amarelo com a lista de todos os processos (rolável). */
class WidgetListaProvider : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { atualizar(ctx, mgr, it) }
        @Suppress("DEPRECATION")
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.lista)
    }

    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, novas: Bundle) {
        // Redimensionado: refaz o papel no novo tamanho e troca entre modo completo e pequeno.
        atualizar(ctx, mgr, id)
        @Suppress("DEPRECATION")
        mgr.notifyAppWidgetViewDataChanged(intArrayOf(id), R.id.lista)
    }

    override fun onDeleted(ctx: Context, ids: IntArray) {
        ids.forEach { Widgets.desassociar(ctx, it) }
    }

    companion object {
        val PADRAO = Widgets.Tamanho(300, 260)

        fun atualizar(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val t = Widgets.tamanho(mgr, id, PADRAO)
            val rv = RemoteViews(ctx.packageName, R.layout.widget_lista)
            val op = Widgets.opcoes(ctx, id)
            val pasta = Repositorio.dados(ctx).grupo(op.grupo)
            val titulo = pasta?.nome?.trim()?.ifBlank { "Sem nome" } ?: when (op.estilo) {
                Widgets.Estilo.TEMPO -> "Mais parados"
                Widgets.Estilo.ETAPA -> "Etapas"
                else -> ctx.getString(R.string.titulo_lista)
            }
            rv.setImageViewBitmap(R.id.papel, Widgets.papel(ctx, t, Cores.parse(Cores.AMARELO)))
            rv.setContentDescription(R.id.titulo, titulo)
            val vazio = ctx.getString(R.string.vazio)
            rv.setImageViewBitmap(R.id.vazio, Desenho.texto(ctx, vazio, 15f, Tinta.ESCURA,
                Widgets.px(ctx, t.wDp - 2 * Widgets.RECUO_LADO_DP)))
            rv.setContentDescription(R.id.vazio, vazio)
            val larguraTitulo = Widgets.px(ctx, t.wDp - 2 * Widgets.RECUO_LADO_DP - 36f)
            rv.setImageViewBitmap(
                R.id.titulo,
                Desenho.titulo(ctx, titulo, if (t.pequeno) 22f else 29f, larguraMaxPx = larguraTitulo),
            )

            val servico = Intent(ctx, ListaService::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            // dado único por widget, senão o sistema reaproveita a mesma fábrica
            servico.data = Uri.parse(servico.toUri(Intent.URI_INTENT_SCHEME))
            @Suppress("DEPRECATION")
            rv.setRemoteAdapter(R.id.lista, servico)
            rv.setEmptyView(R.id.lista, R.id.vazio)
            rv.setPendingIntentTemplate(R.id.lista, Widgets.modeloEditar(ctx))
            rv.setOnClickPendingIntent(R.id.novo, Widgets.intentNovo(ctx, pasta?.id))
            rv.setOnClickPendingIntent(R.id.titulo, Widgets.intentAbrir(ctx))
            rv.setOnClickPendingIntent(R.id.vazio, Widgets.intentNovo(ctx, pasta?.id))
            mgr.updateAppWidget(id, rv)
        }
    }
}

class ListaService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Fabrica(applicationContext, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))
}

private class Fabrica(private val ctx: Context, private val widgetId: Int) : RemoteViewsService.RemoteViewsFactory {
    private var itens: List<Postit> = emptyList()
    private var tamanho = WidgetListaProvider.PADRAO

    private var op = Widgets.Opcoes()
    private var hoje = LocalDate.now()
    private val grade get() = op.estilo == Widgets.Estilo.GRADE && tamanho.wDp >= 260

    override fun onCreate() {}
    override fun onDestroy() {}

    override fun onDataSetChanged() {
        op = Widgets.opcoes(ctx, widgetId)
        hoje = LocalDate.now()
        val dados = Repositorio.dados(ctx)
        // pasta apagada: o widget volta a mostrar todos
        val lista = if (dados.grupo(op.grupo) == null) dados.postits else dados.postits.filter { it.grupo == op.grupo }
        itens = if (op.estilo == Widgets.Estilo.TEMPO) porTempo(lista, hoje) else lista
        tamanho = Widgets.tamanho(AppWidgetManager.getInstance(ctx), widgetId, WidgetListaProvider.PADRAO)
    }

    override fun getCount() = if (grade) (itens.size + 1) / 2 else itens.size
    override fun getViewTypeCount() = 2
    override fun hasStableIds() = false
    override fun getItemId(pos: Int) = pos.toLong()
    override fun getLoadingView(): RemoteViews? = null

    override fun getViewAt(pos: Int): RemoteViews {
        val largura = Widgets.px(ctx, tamanho.wDp - 2 * Widgets.RECUO_LADO_DP)
        if (grade) {
            val rv = RemoteViews(ctx.packageName, R.layout.par_processos)
            listOf(R.id.esquerda, R.id.direita).forEachIndexed { i, id ->
                val p = itens.getOrNull(pos * 2 + i)
                rv.setViewVisibility(id, if (p == null) android.view.View.INVISIBLE else android.view.View.VISIBLE)
                if (p != null) {
                    rv.setImageViewBitmap(id, Desenho.mini(ctx, p, largura / 2))
                    rv.setContentDescription(id, Desenho.descricao(ctx, p))
                    rv.setOnClickFillInIntent(id, Intent().putExtra(Widgets.EXTRA_ID, p.id))
                }
            }
            return rv
        }
        val rv = RemoteViews(ctx.packageName, R.layout.item_processo)
        val p = itens.getOrNull(pos) ?: return rv
        val idade = if (op.estilo == Widgets.Estilo.TEMPO) tempo(p.dias(hoje)) else ""
        val exibir = if (idade.isEmpty()) p else p.copy(tramite = "$idade · ${p.tramite}")
        val bmp = when (op.estilo) {
            Widgets.Estilo.ETAPA -> Desenho.etapa(ctx, p, largura, Tinta.ESCURA)
            Widgets.Estilo.GRADE -> Desenho.mini(ctx, p, largura)
            else -> Desenho.processo(
                ctx, exibir, largura,
                if (tamanho.pequeno || (idade.isNotEmpty() && tamanho.hDp < 220))
                    Desenho.LISTA_PEQUENA else Desenho.LISTA,
                Tinta.ESCURA, Tinta.SECUNDARIA,
                separador = pos != itens.lastIndex, bandeiras = Desenho.coresMarcadores(ctx, p),
            )
        }
        rv.setImageViewBitmap(R.id.cartao, bmp)
        rv.setContentDescription(R.id.cartao, Desenho.descricao(ctx, exibir))
        rv.setOnClickFillInIntent(R.id.item, Intent().putExtra(Widgets.EXTRA_ID, p.id))
        return rv
    }
}
