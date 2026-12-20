package br.julio.postits.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.RemoteViews
import br.julio.postits.MainActivity
import br.julio.postits.Papel
import br.julio.postits.R
import kotlin.math.min

/** Utilidades comuns aos dois tipos de widget. */
object Widgets {
    const val ACAO_EDITAR = "br.julio.postits.EDITAR"
    const val ACAO_NOVO = "br.julio.postits.NOVO"
    const val EXTRA_ID = "postit_id"
    const val EXTRA_GRUPO = "grupo_id"

    /** Abaixo disso (dp) o widget mostra só o número e o trâmite. */
    private const val LARGURA_PEQUENA = 180
    private const val ALTURA_PEQUENA = 115

    /** Espaço horizontal (dp) entre a borda do widget e o texto: margem da sombra + respiro. */
    const val RECUO_LADO_DP = 19f

    data class Tamanho(val wDp: Int, val hDp: Int) {
        val pequeno get() = wDp < LARGURA_PEQUENA || hDp < ALTURA_PEQUENA
    }

    fun tamanho(mgr: AppWidgetManager, id: Int, padrao: Tamanho): Tamanho {
        val o = mgr.getAppWidgetOptions(id)
        // MIN_WIDTH x MAX_HEIGHT = tamanho em retrato.
        val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        return Tamanho(if (w > 0) w else padrao.wDp, if (h > 0) h else padrao.hDp)
    }

    fun px(ctx: Context, dp: Float): Int = (dp * ctx.resources.displayMetrics.density).toInt()

    fun papel(ctx: Context, t: Tamanho, cor: Int): Bitmap {
        // Até ~2,25 px/dp: o papel é só degradê, não precisa de mais, e o widget fica leve.
        val u = min(ctx.resources.displayMetrics.density, 2.25f)
        return Papel.bitmap(u, t.wDp.toFloat(), t.hDp.toFloat(), cor)
    }

    fun intentEditar(ctx: Context, id: String): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java)
            .setAction(ACAO_EDITAR)
            .setData(Uri.parse("postits://editar/$id"))
            .putExtra(EXTRA_ID, id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Modelo para os itens da lista: cada item completa com o próprio id (fill-in). */
    fun modeloEditar(ctx: Context): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java)
            .setAction(ACAO_EDITAR)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(ctx, 1, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
    }

    /** Folha rápida de post-it novo; vinda do widget de uma pasta, já nasce nela. */
    fun intentNovo(ctx: Context, grupo: String? = null): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).setAction(ACAO_NOVO).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (grupo != null) i.setData(Uri.parse("postits://novo/$grupo")).putExtra(EXTRA_GRUPO, grupo)
        return PendingIntent.getActivity(ctx, 2, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun intentAbrir(ctx: Context): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(ctx, 3, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Redesenha todos os widgets. Chamado a cada gravação. */
    fun atualizarTodos(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val lista = mgr.getAppWidgetIds(ComponentName(ctx, WidgetListaProvider::class.java))
        lista.forEach { WidgetListaProvider.atualizar(ctx, mgr, it) }
        if (lista.isNotEmpty()) {
            @Suppress("DEPRECATION")
            mgr.notifyAppWidgetViewDataChanged(lista, R.id.lista)
        }
        mgr.getAppWidgetIds(ComponentName(ctx, WidgetPostitProvider::class.java))
            .forEach { WidgetPostitProvider.atualizar(ctx, mgr, it) }
        mgr.getAppWidgetIds(ComponentName(ctx, WidgetResumoProvider::class.java))
            .forEach { WidgetResumoProvider.atualizar(ctx, mgr, it) }
    }

    enum class Estilo(val nome: String) {
        NORMAL("Padrão"), TEMPO("Parados há mais tempo"), GRADE("Grade"), ETAPA("Etapa atual")
    }
    /**
     * [grupo]: só os post-its dessa pasta (null = todos), nos widgets de lista e de resumo.
     * [visual]: qual dos quatro desenhos do widget de resumo.
     */
    data class Opcoes(
        val estilo: Estilo = Estilo.NORMAL,
        val grupo: String? = null,
        val visual: DesenhoResumo.Visual = DesenhoResumo.Visual.MURAL,
    )

    fun opcoes(ctx: Context, id: Int): Opcoes {
        val p = prefs(ctx)
        val estilo = Estilo.entries.find { it.name == p.getString("estilo_$id", null) }
        val visual = DesenhoResumo.Visual.entries.find { it.name == p.getString("resumo_$id", null) }
        return Opcoes(estilo ?: Estilo.NORMAL, p.getString("grupo_$id", null), visual ?: DesenhoResumo.Visual.MURAL)
    }

    fun configurar(ctx: Context, id: Int, opcoes: Opcoes) {
        prefs(ctx).edit().putString("estilo_$id", opcoes.estilo.name)
            .putString("grupo_$id", opcoes.grupo)
            .putString("resumo_$id", opcoes.visual.name)
            .remove("vidro_$id") // o modo vidro saiu na 1.2
            .apply()
    }

    // ---- associação widget individual → post-it ----
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("widgets", Context.MODE_PRIVATE)
    fun postitDoWidget(ctx: Context, widgetId: Int): String? = prefs(ctx).getString("w_$widgetId", null)
    fun associar(ctx: Context, widgetId: Int, postitId: String) =
        prefs(ctx).edit().putString("w_$widgetId", postitId).apply()
    fun desassociar(ctx: Context, widgetId: Int) = prefs(ctx).edit().remove("w_$widgetId")
        .remove("estilo_$widgetId").remove("grupo_$widgetId").remove("vidro_$widgetId").remove("resumo_$widgetId").apply()

    /** Depois de uma importação que trocou ids: aponta cada widget para o post-it ou a pasta de id novo. */
    fun trocarIds(ctx: Context, postits: Map<String, String>, grupos: Map<String, String> = emptyMap()) {
        if (postits.isEmpty() && grupos.isEmpty()) return
        val p = prefs(ctx)
        val ed = p.edit()
        p.all.forEach { (k, v) ->
            if (v !is String) return@forEach
            if (k.startsWith("w_")) postits[v]?.let { ed.putString(k, it) }
            if (k.startsWith("grupo_")) grupos[v]?.let { ed.putString(k, it) }
        }
        ed.commit()
    }
}
