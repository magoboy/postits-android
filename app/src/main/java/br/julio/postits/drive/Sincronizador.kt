package br.julio.postits.drive

import android.content.Context
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import br.julio.postits.Canonico
import br.julio.postits.Repositorio
import br.julio.postits.Sincronia
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Sincronização com o arquivo postits-sync.json na pasta escondida do app no Google Drive.
 * Roda sempre pelo WorkManager (só com internet): ao abrir o app, alguns segundos depois de
 * salvar, a cada 15 minutos e pelo botão "Sincronizar agora".
 */
object Sincronizador {
    data class Estado(
        val ligado: Boolean = false,
        val conta: String? = null,
        /** Hora da última sincronização que deu certo (ms), 0 = nunca. */
        val ultima: Long = 0,
        val erro: String? = null,
        val rodando: Boolean = false,
    )

    class PrecisaEntrar : Exception("É preciso entrar de novo com a conta do Google.")

    private const val PREFS = "sincronia"
    private const val CACHE = "drive-ultimo.json"
    private const val AGORA = "sincronizar-agora"
    private const val PERIODICO = "sincronizar-periodico"
    private const val ESPERA_DEPOIS_DE_SALVAR = 5L
    private val trava = Any()

    private var _estado: MutableStateFlow<Estado>? = null

    fun estado(ctx: Context): StateFlow<Estado> = fluxo(ctx)

    private fun fluxo(ctx: Context): MutableStateFlow<Estado> = synchronized(this) {
        _estado ?: MutableStateFlow(lerEstado(ctx)).also { _estado = it }
    }

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun lerEstado(ctx: Context): Estado {
        val p = prefs(ctx)
        return Estado(p.getBoolean("ligado", false), p.getString("conta", null), p.getLong("ultima", 0), p.getString("erro", null))
    }

    private fun publicar(ctx: Context, rodando: Boolean = false) {
        fluxo(ctx).value = lerEstado(ctx).copy(rodando = rodando)
    }

    fun ligado(ctx: Context) = prefs(ctx).getBoolean("ligado", false)

    // ------------------------------------------------------------ ligar e agendar

    /** Depois de autorizado pelo Google: liga e já sincroniza. */
    fun ligar(ctx: Context, conta: String?) {
        prefs(ctx).edit {
            putBoolean("ligado", true)
            if (conta != null) putString("conta", conta)
            remove("erro")
        }
        publicar(ctx)
        agendarPeriodico(ctx)
        agendar(ctx, 0)
    }

    /** Sair: para de sincronizar e esquece o arquivo do Drive. Os post-its ficam no aparelho. */
    fun desligar(ctx: Context) {
        val conta = prefs(ctx).getString("conta", null)
        val wm = WorkManager.getInstance(ctx)
        wm.cancelUniqueWork(AGORA)
        wm.cancelUniqueWork(PERIODICO)
        prefs(ctx).edit { clear() }
        File(ctx.filesDir, CACHE).delete()
        ContaGoogle.sair(ctx, conta)
        publicar(ctx)
    }

    fun aoAbrir(ctx: Context) {
        if (!ligado(ctx)) return
        agendarPeriodico(ctx)
        agendar(ctx, 0)
    }

    fun depoisDeSalvar(ctx: Context) {
        if (ligado(ctx)) agendar(ctx, ESPERA_DEPOIS_DE_SALVAR)
    }

    fun agora(ctx: Context) {
        if (ligado(ctx)) agendar(ctx, 0)
    }

    private val rede get() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Um pedido novo substitui o que ainda espera: várias gravações seguidas viram uma sincronização. */
    private fun agendar(ctx: Context, segundos: Long) {
        val w = OneTimeWorkRequestBuilder<TrabalhoSincronia>()
            .setConstraints(rede)
            .setInitialDelay(segundos, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(AGORA, ExistingWorkPolicy.REPLACE, w)
    }

    private fun agendarPeriodico(ctx: Context) {
        val w = PeriodicWorkRequestBuilder<TrabalhoSincronia>(15, TimeUnit.MINUTES).setConstraints(rede).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(PERIODICO, ExistingPeriodicWorkPolicy.KEEP, w)
    }

    // ------------------------------------------------------------ sincronizar

    /** Pega o token e sincroniza; um token recusado (401) é trocado uma vez. Bloqueia. */
    fun executar(ctx: Context) = synchronized(trava) {
        if (!ligado(ctx)) return
        publicar(ctx, rodando = true)
        try {
            val conta = prefs(ctx).getString("conta", null)
            var token = ContaGoogle.tokenSilencioso(ctx, conta) ?: throw PrecisaEntrar()
            try {
                sincronizar(ctx, Drive(token))
            } catch (e: Drive.ErroHttp) {
                if (e.codigo != 401) throw e
                ContaGoogle.descartar(ctx, token)
                token = ContaGoogle.tokenSilencioso(ctx, conta) ?: throw PrecisaEntrar()
                sincronizar(ctx, Drive(token))
            }
            prefs(ctx).edit { putLong("ultima", System.currentTimeMillis()); remove("erro") }
        } catch (e: PrecisaEntrar) {
            prefs(ctx).edit { putString("erro", "A autorização do Google expirou. Toque em Entrar de novo.") }
            throw e
        } catch (e: IOException) {
            prefs(ctx).edit { putString("erro", "Não consegui falar com o Google Drive. Tento de novo depois.") }
            throw e
        } catch (e: Exception) {
            prefs(ctx).edit { putString("erro", "A sincronização falhou: ${e.message ?: e.javaClass.simpleName}") }
            throw e
        } finally {
            publicar(ctx)
        }
    }

    /** "Quando sincronizar", passos 1 a 4 da especificação. */
    private fun sincronizar(ctx: Context, drive: Drive) {
        val p = prefs(ctx)
        val cache = File(ctx.filesDir, CACHE)
        val achados = drive.procurar().sortedBy { it.id }

        if (achados.isEmpty()) {
            // primeiro aparelho a sincronizar: o Drive recebe o que está aqui
            val conteudo = Sincronia.paraDrive(JSONObject(Repositorio.exportar(ctx))).toString()
            val criado = drive.criar(conteudo)
            cache.writeText(conteudo)
            p.edit { putString("arquivo", criado.id); putLong("versao", criado.versao); putBoolean("jaSincronizou", true) }
            return
        }

        val alvo = achados.first()
        // 1. baixa só se a versão do Drive mudou desde a última vez
        val textoDrive = if (alvo.id == p.getString("arquivo", null) && alvo.versao == p.getLong("versao", -1) && cache.exists())
            cache.readText() else drive.baixar(alvo.id)
        var drv = JSONObject(textoDrive)
        // dois aparelhos criaram o arquivo ao mesmo tempo: junta os outros no de menor id
        val outros = achados.drop(1)
        outros.forEach { drv = Sincronia.juntar(drv, JSONObject(drive.baixar(it.id)), primeiraVez = false).json }

        // 2 e 3. junta com o local; se mudou, o repositório grava e atualiza tela e widgets
        val junto = Repositorio.juntarComDrive(ctx, drv, primeiraVez = !p.getBoolean("jaSincronizou", false))
        val subir = Sincronia.paraDrive(junto)

        // 4. regrava o Drive se o resultado for diferente do que está lá
        var versao = alvo.versao
        val texto: String
        if (outros.isNotEmpty() || Canonico.texto(subir) != Canonico.texto(JSONObject(textoDrive))) {
            texto = subir.toString()
            versao = drive.regravar(alvo.id, texto).versao
        } else texto = textoDrive
        cache.writeText(texto)
        p.edit { putString("arquivo", alvo.id); putLong("versao", versao); putBoolean("jaSincronizou", true) }
        outros.forEach { runCatching { drive.apagar(it.id) } }
    }
}

/** O trabalho do WorkManager: sem internet ou com erro de rede, tenta de novo mais tarde. */
class TrabalhoSincronia(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result = try {
        Sincronizador.executar(applicationContext)
        Result.success()
    } catch (e: Sincronizador.PrecisaEntrar) {
        Result.success() // só o usuário resolve, pelo app
    } catch (e: IOException) {
        if (runAttemptCount < 3) Result.retry() else Result.success()
    } catch (e: Exception) {
        Result.success()
    }
}
