package br.julio.postits

import android.content.Context
import androidx.core.util.AtomicFile
import br.julio.postits.drive.Sincronizador
import br.julio.postits.widget.Widgets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File

/**
 * Guarda tudo num único arquivo JSON dentro do app, no mesmo formato da exportação.
 * Toda gravação atualiza os widgets na hora e marca o que mudou para a sincronização
 * pelo Google Drive (ver [Sincronia]), comparando com a foto do último salvamento.
 */
object Repositorio {
    private const val ARQUIVO = "postits.json"
    private val trava = Any()

    /** A foto do último salvamento: o que está no arquivo agora. */
    @Volatile private var cache: Dados? = null

    private val _deFora = MutableStateFlow(0L)
    /** Sobe quando a sincronização traz mudanças do Drive: a tela recarrega. */
    val mudancasDeFora: StateFlow<Long> get() = _deFora

    private fun arquivo(ctx: Context) = AtomicFile(File(ctx.applicationContext.filesDir, ARQUIVO))

    fun dados(ctx: Context): Dados = synchronized(trava) {
        cache?.let { return it }
        val af = arquivo(ctx)
        val d = if (af.baseFile.exists()) {
            val texto = String(af.readFully(), Charsets.UTF_8)
            runCatching { FormatoJson.ler(texto).dados }.getOrElse {
                // Arquivo ilegível: guarda uma cópia antes que a próxima gravação o substitua.
                runCatching {
                    File(af.baseFile.parentFile, "postits.corrompido-${System.currentTimeMillis()}.json").writeText(texto)
                }
                Dados(postits = emptyList())
            }.let(::migrarCores).let { lido ->
                // O que não tem mod ganha a data do arquivo, só na memória: abrir e olhar nunca regrava o
                // arquivo. Enquanto ninguém salva, a data do arquivo não muda, então o mod é sempre o mesmo;
                // na próxima gravação (edição ou sincronização) ele vai junto para o disco.
                Sincronia.preencherMod(lido, af.baseFile.lastModified())
            }
        } else {
            // os exemplos nascem "velhos" (mod 1): nunca passam por cima do que vier do computador
            Sincronia.preencherMod(Dados(postits = dadosIniciais()), 1).also { gravarArquivo(ctx, it) }
        }
        cache = d
        d
    }

    /** As cores da paleta antiga do celular passam para as do computador (mesmo nome, mesmo tom). */
    private fun migrarCores(d: Dados): Dados =
        if (d.postits.none { it.cor in Cores.ANTIGAS }) d
        else d.copy(postits = d.postits.map { p -> Cores.ANTIGAS[p.cor]?.let { p.copy(cor = it) } ?: p })

    fun carregar(ctx: Context): List<Postit> = dados(ctx).postits

    fun buscar(ctx: Context, id: String?): Postit? = id?.let { i -> carregar(ctx).firstOrNull { it.id == i } }

    fun salvarDados(ctx: Context, d: Dados) {
        synchronized(trava) {
            val n = Sincronia.marcar(dados(ctx), d.normalizada(), System.currentTimeMillis())
            gravarArquivo(ctx, n)
            cache = n
        }
        Widgets.atualizarTodos(ctx)
        Sincronizador.depoisDeSalvar(ctx)
    }

    /**
     * Junta o arquivo local com o que veio do Drive (sem marcar mudanças: os mod já vêm certos).
     * Se o resultado for diferente do local, grava, atualiza os widgets e avisa a tela.
     * Devolve a junção completa, para a sincronização decidir se regrava o Drive.
     */
    fun juntarComDrive(ctx: Context, drive: JSONObject, primeiraVez: Boolean): JSONObject {
        val r: Sincronia.Juntado
        var mudou = false
        synchronized(trava) {
            val local = JSONObject(FormatoJson.escrever(dados(ctx)))
            r = Sincronia.juntar(local, drive, primeiraVez)
            if (Canonico.texto(r.json) != Canonico.texto(local)) {
                val novo = FormatoJson.ler(r.json.toString()).dados
                gravarArquivo(ctx, novo)
                cache = novo
                mudou = true
            }
        }
        if (mudou) {
            Widgets.trocarIds(ctx, r.trocas)
            Widgets.atualizarTodos(ctx)
            _deFora.value++
        }
        return r.json
    }

    /** Aplica uma das [Acoes] e grava. */
    fun alterar(ctx: Context, acao: (Dados) -> Dados) {
        val antes = dados(ctx)
        val depois = acao(antes)
        if (depois != antes) salvarDados(ctx, depois)
    }

    fun salvarTodos(ctx: Context, lista: List<Postit>) = alterar(ctx) { it.copy(postits = lista) }
    fun salvar(ctx: Context, p: Postit) = alterar(ctx) { Acoes.salvarPostit(it, p) }
    fun apagar(ctx: Context, id: String) = alterar(ctx) { Acoes.apagarPostit(it, id) }
    fun mover(ctx: Context, id: String, delta: Int) = alterar(ctx) { Acoes.mover(it, id, delta) }

    fun exportar(ctx: Context): String = FormatoJson.escrever(dados(ctx))

    /** Ver [Acoes.importar]. Os widgets que mostravam um post-it ou pasta trocados passam a mostrar o novo. */
    fun importar(ctx: Context, arquivo: FormatoJson.Arquivo, substituir: Boolean) {
        val r = Acoes.importar(dados(ctx), arquivo, substituir)
        Widgets.trocarIds(ctx, r.trocaPostits, r.trocaGrupos)
        salvarDados(ctx, r.dados)
    }

    private fun gravarArquivo(ctx: Context, d: Dados) {
        val af = arquivo(ctx)
        val out = af.startWrite()
        try {
            out.write(FormatoJson.escrever(d).toByteArray(Charsets.UTF_8))
            af.finishWrite(out)
        } catch (e: Exception) {
            af.failWrite(out)
            throw e
        }
    }
}
