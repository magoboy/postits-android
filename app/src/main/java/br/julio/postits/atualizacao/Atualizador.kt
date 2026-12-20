package br.julio.postits.atualizacao

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.IntentCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import br.julio.postits.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Atualização automática a partir das versões publicadas no GitHub.
 *
 * Procura ao abrir o app e a cada hora, baixa o APK e confere o SHA-256. No Android 12 ou
 * mais novo, com a permissão de instalar, a instalação é silenciosa e só acontece com o app
 * fechado (instalar encerra o app). Nos outros casos o app avisa e o Android pede a confirmação.
 * O Android recusa qualquer APK que não tenha a mesma assinatura do app instalado.
 */
object Atualizador {
    data class Estado(
        val automatica: Boolean = true,
        /** O Android já deixa o Post-its instalar apps (permissão dada uma vez pelo usuário). */
        val permitido: Boolean = false,
        /** Última consulta que deu certo (ms), 0 = nunca. */
        val ultima: Long = 0,
        /** Versão mais nova que a instalada, já baixada e conferida. */
        val pronta: Versao? = null,
        /** [pronta] só entra com um toque do usuário. */
        val precisaToque: Boolean = false,
        val rodando: Boolean = false,
        val erro: String? = null,
    )

    private const val PREFS = "atualizacao"
    private const val AGORA = "atualizar-agora"
    private const val AO_SAIR = "atualizar-ao-sair"
    private const val PERIODICO = "atualizar-periodico"
    /** Tempo fora do app antes de instalar: ir a outro app e voltar logo não pode fechar o Post-its. */
    private const val ESPERA_FORA_MIN = 5L
    private const val TAMANHO_MAXIMO = 100L * 1024 * 1024
    private val trava = Any()

    @Volatile private var visivel = false
    @Volatile private var rascunho = false
    @Volatile private var saiuEm = 0L

    private var _estado: MutableStateFlow<Estado>? = null

    /** O app de teste (debug) não se atualiza por aqui. */
    val ativo: Boolean get() = BuildConfig.VERSAO_URL.isNotEmpty()

    fun estado(ctx: Context): StateFlow<Estado> = fluxo(ctx)

    private fun fluxo(ctx: Context): MutableStateFlow<Estado> = synchronized(this) {
        _estado ?: MutableStateFlow(lerEstado(ctx)).also { _estado = it }
    }

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun lerEstado(ctx: Context): Estado {
        val p = prefs(ctx)
        val pronta = p.getString("pronta", null)?.let(Versao::ler)
            ?.takeIf { it.codigo > BuildConfig.VERSION_CODE && arquivo(ctx, it).exists() }
        val permitido = permitido(ctx)
        return Estado(
            automatica = p.getBoolean("automatica", true),
            permitido = permitido,
            ultima = p.getLong("ultima", 0),
            pronta = pronta,
            precisaToque = pronta != null &&
                (!permitido || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || p.getLong("precisaToque", 0) == pronta.codigo),
            erro = p.getString("erro", null),
        )
    }

    private fun publicar(ctx: Context, rodando: Boolean = false) {
        fluxo(ctx).value = lerEstado(ctx).copy(rodando = rodando)
    }

    private fun permitido(ctx: Context) = runCatching { ctx.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

    // ------------------------------------------------------------ o que a tela chama

    fun aoAbrir(ctx: Context) {
        if (!ativo) return
        visivel = true
        WorkManager.getInstance(ctx).cancelUniqueWork(AO_SAIR)
        publicar(ctx)
        if (!prefs(ctx).getBoolean("automatica", true)) return
        agendarPeriodico(ctx)
        enfileirar(ctx, AGORA, 0)
    }

    /** [comRascunho]: há algo na tela que se perderia se o app fosse encerrado agora. */
    fun aoSair(ctx: Context, comRascunho: Boolean) {
        if (!ativo) return
        visivel = false
        rascunho = comRascunho
        saiuEm = SystemClock.elapsedRealtime()
        if (prefs(ctx).getBoolean("automatica", true) && !comRascunho) enfileirar(ctx, AO_SAIR, ESPERA_FORA_MIN + 1)
    }

    fun procurarAgora(ctx: Context) {
        publicar(ctx, rodando = true)
        enfileirar(ctx, AGORA, 0)
    }

    fun ligar(ctx: Context, automatica: Boolean) {
        prefs(ctx).edit { putBoolean("automatica", automatica) }
        publicar(ctx)
        if (automatica) aoAbrir(ctx)
        else WorkManager.getInstance(ctx).run { cancelUniqueWork(PERIODICO); cancelUniqueWork(AO_SAIR) }
    }

    /** A tela do Android em que se permite ao Post-its instalar apps. */
    fun telaPermissao(ctx: Context) =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${ctx.packageName}".toUri())

    /** Uma vez só: o convite para dar a permissão, na primeira abertura. */
    fun convidar(ctx: Context): Boolean {
        if (!ativo || permitido(ctx) || prefs(ctx).getBoolean("convidou", false)) return false
        prefs(ctx).edit { putBoolean("convidou", true) }
        return true
    }

    /** O nome da versão nova, na primeira abertura depois de uma atualização. */
    fun acabouDeAtualizar(ctx: Context): String? {
        if (!ativo) return null
        val vista = prefs(ctx).getInt("vista", 0)
        if (vista == BuildConfig.VERSION_CODE) return null
        prefs(ctx).edit { putInt("vista", BuildConfig.VERSION_CODE); remove("erro") }
        return BuildConfig.VERSION_NAME.takeIf { vista in 1 until BuildConfig.VERSION_CODE }
    }

    /** Pedido do usuário: instala já, mesmo com o app aberto. */
    fun instalarAgora(ctx: Context) {
        val app = ctx.applicationContext
        Thread {
            synchronized(trava) {
                runCatching { lerEstado(app).pronta?.let { instalar(app, it) } }.onFailure { falhou(app, mensagem(it)) }
            }
        }.start()
    }

    // ------------------------------------------------------------ agendar

    private val rede get() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    private fun enfileirar(ctx: Context, nome: String, minutos: Long) {
        val w = OneTimeWorkRequestBuilder<TrabalhoAtualizacao>()
            .setConstraints(rede)
            .setInitialDelay(minutos, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(nome, ExistingWorkPolicy.REPLACE, w)
    }

    private fun agendarPeriodico(ctx: Context) {
        val w = PeriodicWorkRequestBuilder<TrabalhoAtualizacao>(1, TimeUnit.HOURS).setConstraints(rede).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(PERIODICO, ExistingPeriodicWorkPolicy.KEEP, w)
    }

    // ------------------------------------------------------------ procurar, baixar, instalar

    /** Bloqueia: só fora da thread principal. */
    internal fun executar(ctx: Context) = synchronized(trava) {
        if (!ativo) return
        publicar(ctx, rodando = true)
        try {
            val v = Versao.ler(baixarTexto(BuildConfig.VERSAO_URL)) ?: throw IOException("versao.json inválido")
            if (v.codigo > BuildConfig.VERSION_CODE) {
                baixarApk(ctx, v)
                prefs(ctx).edit { putString("pronta", v.texto()) }
            } else {
                pasta(ctx).deleteRecursively()
                prefs(ctx).edit { remove("pronta") }
            }
            prefs(ctx).edit { putLong("ultima", System.currentTimeMillis()); remove("erro") }
        } catch (e: Exception) {
            prefs(ctx).edit { putString("erro", mensagem(e)) }
            throw e
        } finally {
            publicar(ctx)
        }
        val e = lerEstado(ctx)
        if (e.pronta != null && e.automatica && !e.precisaToque && podeFechar()) instalar(ctx, e.pronta)
    }

    /** Instalar encerra o app: só com ele fora da tela há um tempo e sem nada por salvar. */
    private fun podeFechar() = !visivel && !rascunho &&
        (saiuEm == 0L || SystemClock.elapsedRealtime() - saiuEm >= TimeUnit.MINUTES.toMillis(ESPERA_FORA_MIN))

    private fun mensagem(e: Throwable) =
        if (e is IOException) "Não consegui baixar do GitHub. Tento de novo depois."
        else "A atualização falhou: ${e.message ?: e.javaClass.simpleName}"

    private fun pasta(ctx: Context) = File(ctx.cacheDir, "atualizacao")
    private fun arquivo(ctx: Context, v: Versao) = File(pasta(ctx), "Postits-${v.codigo}.apk")

    private fun <T> abrir(url: String, ler: (HttpURLConnection) -> T): T {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 20_000
            c.readTimeout = 30_000
            c.useCaches = false
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            return ler(c)
        } finally {
            c.disconnect()
        }
    }

    private fun baixarTexto(url: String) = abrir(url) { c -> c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) } }

    private fun baixarApk(ctx: Context, v: Versao) {
        val destino = arquivo(ctx, v)
        if (destino.exists()) return // só recebe este nome depois de conferido
        pasta(ctx).deleteRecursively()
        pasta(ctx).mkdirs()
        val parcial = File(pasta(ctx), "parcial")
        val sha = MessageDigest.getInstance("SHA-256")
        abrir(v.apk) { c ->
            c.inputStream.use { de ->
                parcial.outputStream().use { para ->
                    val bloco = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = de.read(bloco)
                        if (n < 0) break
                        total += n
                        if (total > TAMANHO_MAXIMO) throw IOException("arquivo grande demais")
                        sha.update(bloco, 0, n)
                        para.write(bloco, 0, n)
                    }
                }
            }
        }
        val obtido = sha.digest().joinToString("") { "%02x".format(it) }
        if (obtido != v.sha256) { parcial.delete(); throw IOException("o APK veio diferente do publicado") }
        if (!parcial.renameTo(destino)) throw IOException("não consegui guardar o APK")
    }

    private fun instalar(ctx: Context, v: Versao) {
        val instalador = ctx.packageManager.packageInstaller
        instalador.mySessions.forEach { runCatching { instalador.abandonSession(it.sessionId) } }
        val apk = arquivo(ctx, v)
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = instalador.createSession(params)
        instalador.openSession(id).use { s ->
            s.openWrite("postits.apk", 0, apk.length()).use { para ->
                apk.inputStream().use { it.copyTo(para) }
                s.fsync(para)
            }
            val retorno = Intent(ctx, RetornoInstalacao::class.java).putExtra(RetornoInstalacao.CODIGO, v.codigo)
            // mutável: o instalador preenche o resultado; o destino é explícito
            val mutavel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            s.commit(PendingIntent.getBroadcast(ctx, id, retorno, PendingIntent.FLAG_UPDATE_CURRENT or mutavel).intentSender)
        }
    }

    // ------------------------------------------------------------ resposta do instalador

    /** O Android quer a confirmação do usuário: mostra já, se o app está na tela, ou deixa para a próxima abertura. */
    internal fun pedirConfirmacao(ctx: Context, codigo: Long, sessao: Int, tela: Intent?) {
        if (visivel && tela != null) {
            ctx.startActivity(tela.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else {
            runCatching { ctx.packageManager.packageInstaller.abandonSession(sessao) }
            prefs(ctx).edit { putLong("precisaToque", codigo) }
            publicar(ctx)
        }
    }

    internal fun falhou(ctx: Context, erro: String, codigo: Long = 0) {
        prefs(ctx).edit {
            putString("erro", erro)
            if (codigo > 0) putLong("precisaToque", codigo) // não fica tentando sozinho a cada hora
        }
        publicar(ctx)
    }
}

class RetornoInstalacao : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val codigo = i.getLongExtra(CODIGO, 0)
        when (val r = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> Atualizador.pedirConfirmacao(
                ctx, codigo, i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1),
                IntentCompat.getParcelableExtra(i, Intent.EXTRA_INTENT, Intent::class.java),
            )
            PackageInstaller.STATUS_SUCCESS -> Unit // o app já foi trocado pelo novo
            PackageInstaller.STATUS_FAILURE_ABORTED -> Atualizador.falhou(ctx, "A instalação foi cancelada.", codigo)
            PackageInstaller.STATUS_FAILURE_STORAGE -> Atualizador.falhou(ctx, "Falta espaço no aparelho para atualizar.", codigo)
            else -> Atualizador.falhou(ctx, "O Android recusou a atualização (código $r).", codigo)
        }
    }

    companion object { const val CODIGO = "codigo" }
}

class TrabalhoAtualizacao(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result = try {
        Atualizador.executar(applicationContext)
        Result.success()
    } catch (e: IOException) {
        if (runAttemptCount < 3) Result.retry() else Result.success()
    } catch (e: Exception) {
        Result.success()
    }
}
