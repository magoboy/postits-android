package br.julio.postits.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Pede ao Android para pôr um widget na tela inicial (o sistema mostra o diálogo “Adicionar”).
 * Para o widget individual, o post-it escolhido fica anotado como “pendente” e é associado
 * assim que o widget nasce: pelo retorno do sistema ou pela tela de configuração, o que vier antes.
 */
object Fixar {
    private const val PENDENTE = "pendente"
    private const val PENDENTE_QUANDO = "pendente_quando"

    fun suportado(ctx: Context) = AppWidgetManager.getInstance(ctx).isRequestPinAppWidgetSupported

    fun lista(ctx: Context): Boolean =
        AppWidgetManager.getInstance(ctx)
            .requestPinAppWidget(ComponentName(ctx, WidgetListaProvider::class.java), null, null)

    fun resumo(ctx: Context): Boolean =
        AppWidgetManager.getInstance(ctx)
            .requestPinAppWidget(ComponentName(ctx, WidgetResumoProvider::class.java), null, null)

    fun postit(ctx: Context, postitId: String): Boolean {
        prefs(ctx).edit().putString(PENDENTE, postitId).putLong(PENDENTE_QUANDO, System.currentTimeMillis()).apply()
        val retorno = PendingIntent.getBroadcast(
            ctx, postitId.hashCode(),
            Intent(ctx, RetornoFixar::class.java).putExtra(Widgets.EXTRA_ID, postitId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        return AppWidgetManager.getInstance(ctx)
            .requestPinAppWidget(ComponentName(ctx, WidgetPostitProvider::class.java), null, retorno)
    }

    /** Post-it pedido há menos de 2 minutos (e ainda não usado), ou null. */
    fun consumirPendente(ctx: Context): String? {
        val p = prefs(ctx)
        val id = p.getString(PENDENTE, null) ?: return null
        val recente = System.currentTimeMillis() - p.getLong(PENDENTE_QUANDO, 0) < 120_000
        p.edit().remove(PENDENTE).remove(PENDENTE_QUANDO).apply()
        return if (recente) id else null
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("fixar", Context.MODE_PRIVATE)
}

class RetornoFixar : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val postitId = intent.getStringExtra(Widgets.EXTRA_ID) ?: return
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        if (Widgets.postitDoWidget(ctx, widgetId) == null) {
            Widgets.associar(ctx, widgetId, postitId)
            Fixar.consumirPendente(ctx)
        }
        WidgetPostitProvider.atualizar(ctx, AppWidgetManager.getInstance(ctx), widgetId)
    }
}
