package br.julio.postits

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.unit.dp
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import br.julio.postits.atualizacao.Atualizador
import br.julio.postits.drive.ContaGoogle
import br.julio.postits.drive.Sincronizador
import br.julio.postits.ui.DialogoAtualizacao
import br.julio.postits.ui.DialogoSincronia
import br.julio.postits.ui.FolhaRapida
import com.google.android.gms.auth.api.identity.Identity
import br.julio.postits.ui.PainelVazio
import br.julio.postits.ui.TelaEditor
import br.julio.postits.ui.TelaLista
import br.julio.postits.ui.ComPreferencias
import br.julio.postits.widget.Fixar
import br.julio.postits.widget.Widgets
import kotlinx.coroutines.launch

sealed interface Destino {
    data object Lista : Destino
    data class Editar(val id: String) : Destino
    /** Editor completo de um post-it novo, já preenchido com [modelo]. */
    data class Novo(val modelo: Postit, val chave: Long = System.nanoTime()) : Destino
}

/** Pedido de folha rápida (post-it novo), talvez já numa pasta. */
data class PedidoFolha(val grupo: String?, val chave: Long = System.nanoTime())

/** A partir desta largura o app mostra lista e editor lado a lado (tablet, celular deitado grande). */
private val LARGURA_DUAS_COLUNAS = 700.dp

class MainActivity : ComponentActivity() {
    private var destino by mutableStateOf<Destino>(Destino.Lista)
    private var dados by mutableStateOf(Dados())
    private var folha by mutableStateOf<PedidoFolha?>(null)
    /** Sobe quando algo de fora do editor muda os dados: o editor do tablet recarrega. */
    private var revisao by mutableIntStateOf(0)
    /** Grava já o que o editor do tablet tiver pendente (antes de outra mudança). */
    private var descarregarEditor: (() -> Unit)? = null

    private val lista get() = dados.postits

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        dados = Repositorio.dados(this)
        if (savedInstanceState == null) tratar(intent)
        criarAtalho()
        setContent { ComPreferencias { App() } }
    }

    override fun onStart() {
        super.onStart()
        Sincronizador.aoAbrir(this)
        Atualizador.aoAbrir(this)
    }

    override fun onStop() {
        super.onStop()
        descarregarEditor?.invoke()
        // só o editor do tablet grava sozinho; no celular, o que está aberto ainda não foi salvo
        val rascunho = folha != null || (destino != Destino.Lista && descarregarEditor == null)
        Atualizador.aoSair(this, rascunho)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        descarregarEditor?.invoke()
        recarregar(); revisao++
        tratar(intent)
    }

    /** Toque no widget ou no atalho: abre direto a edição daquele post-it (ou a folha rápida). */
    private fun tratar(i: Intent?) {
        when (i?.action) {
            Widgets.ACAO_EDITAR -> {
                val id = i.getStringExtra(Widgets.EXTRA_ID)
                destino = if (id != null && lista.any { it.id == id }) Destino.Editar(id) else Destino.Lista
            }
            Widgets.ACAO_NOVO -> folha = PedidoFolha(i.getStringExtra(Widgets.EXTRA_GRUPO))
            Intent.ACTION_MAIN -> destino = Destino.Lista
        }
    }

    private fun recarregar() { dados = Repositorio.dados(this) }

    /** Toque e segure o ícone do app: "Novo post-it" abre direto a folha rápida. */
    private fun criarAtalho() = runCatching {
        val atalho = androidx.core.content.pm.ShortcutInfoCompat.Builder(this, "novo")
            .setShortLabel("Novo post-it")
            .setLongLabel("Novo post-it (folha rápida)")
            .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(this, R.drawable.atalho_novo))
            .setIntent(Intent(this, MainActivity::class.java).setAction(Widgets.ACAO_NOVO))
            .build()
        androidx.core.content.pm.ShortcutManagerCompat.setDynamicShortcuts(this, listOf(atalho))
    }

    /** Mudança vinda da lista ou de um diálogo (não do próprio editor): grava e avisa o editor do tablet. */
    private fun alterar(deFora: Boolean = true, acao: (Dados) -> Dados) {
        descarregarEditor?.invoke()
        Repositorio.alterar(this, acao)
        recarregar()
        if (deFora) revisao++
    }

    @Composable
    private fun App() {
        val snackbar = remember { SnackbarHostState() }
        val escopo = rememberCoroutineScope()
        var importados by remember { mutableStateOf<FormatoJson.Arquivo?>(null) }
        var ajuda by remember { mutableStateOf(false) }
        var sincronia by remember { mutableStateOf(false) }
        val estadoSync by Sincronizador.estado(this).collectAsState()
        var atualizacao by remember { mutableStateOf(false) }
        val estadoAtualizacao by Atualizador.estado(this).collectAsState()
        fun aviso(t: String) = escopo.launch { snackbar.showSnackbar(t) }

        LaunchedEffect(Unit) {
            if (Atualizador.convidar(this@MainActivity)) atualizacao = true
            Atualizador.acabouDeAtualizar(this@MainActivity)?.let { aviso("Post-its atualizado para a versão $it") }
        }
        // quando o Android não deixa instalar sozinho, avisa uma vez por abertura
        LaunchedEffect(estadoAtualizacao.pronta?.codigo, estadoAtualizacao.precisaToque) {
            val nova = estadoAtualizacao.pronta
            if (nova != null && estadoAtualizacao.precisaToque && estadoAtualizacao.automatica && !atualizacao) {
                val r = snackbar.showSnackbar("Versão ${nova.nome} pronta", "Atualizar", duration = SnackbarDuration.Long)
                if (r == SnackbarResult.ActionPerformed) atualizacao = true
            }
        }

        // mudanças que chegaram do Drive: recarrega a lista e o editor do tablet
        val deFora by Repositorio.mudancasDeFora.collectAsState()
        LaunchedEffect(deFora) { if (deFora > 0) { recarregar(); revisao++ } }

        val autorizar = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
            runCatching { Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(r.data) }
                .onSuccess { res ->
                    if (res.accessToken != null) { Sincronizador.ligar(this, ContaGoogle.contaDe(res)); aviso("Ligado ao Google Drive") }
                }
                .onFailure { aviso(ContaGoogle.mensagem(it)) }
        }
        fun entrar() {
            Identity.getAuthorizationClient(this).authorize(ContaGoogle.pedido(null))
                .addOnSuccessListener { res ->
                    val pi = res.pendingIntent
                    if (res.hasResolution() && pi != null) autorizar.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                    else { Sincronizador.ligar(this, ContaGoogle.contaDe(res)); aviso("Ligado ao Google Drive") }
                }
                .addOnFailureListener { aviso(ContaGoogle.mensagem(it)) }
        }

        val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            runCatching {
                contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Repositorio.exportar(this).toByteArray()) }
            }.onSuccess { aviso("Exportado: ${lista.size} post-its") }
                .onFailure { aviso("Não consegui salvar o arquivo: ${it.message}") }
        }
        val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            runCatching {
                val txt = contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                FormatoJson.ler(txt)
            }.onSuccess { if (it.postits.isEmpty()) aviso("O arquivo não tem nenhum post-it.") else importados = it }
                .onFailure { aviso("Não consegui ler o arquivo: ${it.message}") }
        }

        @Composable
        fun Lista(selecionado: String?) = TelaLista(
            dados = dados,
            snackbar = snackbar,
            aoAbrir = { descarregarEditor?.invoke(); destino = Destino.Editar(it.id) },
            aoNovo = { folha = PedidoFolha(it) },
            aoAlterar = { acao -> alterar(acao = acao) },
            aoMarcarEtapa = { p, i ->
                if (i != p.atualSeguro) {
                    alterar { Acoes.marcarEtapa(it, p.id, i) }
                    escopo.launch {
                        snackbar.currentSnackbarData?.dismiss()
                        val r = snackbar.showSnackbar("${p.numero}: etapa ${p.etapas[i]}", "Desfazer", duration = SnackbarDuration.Short)
                        if (r == SnackbarResult.ActionPerformed) alterar { Acoes.salvarPostit(it, p) }
                    }
                }
            },
            aoExportar = { exportar.launch("postits-${hojeIso()}.json") },
            aoImportar = { importar.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) },
            aoAjuda = { ajuda = true },
            aoFixarLista = if (Fixar.suportado(this)) ({ Fixar.lista(this) }) else null,
            aoSincronizar = { sincronia = true },
            aoAtualizar = if (Atualizador.ativo) ({ atualizacao = true }) else null,
            aoFixarResumo = if (Fixar.suportado(this)) ({ Fixar.resumo(this) }) else null,
            selecionado = selecionado,
        )

        /** [lado] = no tablet, ao lado da lista: grava sozinho e não volta para a lista ao salvar. */
        @Composable
        fun Editor(d: Destino, lado: Boolean) {
            val fechar = { destino = Destino.Lista }
            when (d) {
                Destino.Lista -> Unit
                is Destino.Editar -> {
                    val p = lista.firstOrNull { it.id == d.id }
                    if (p == null) destino = Destino.Lista
                    else key(d.id, if (lado) revisao else 0) {
                        TelaEditor(
                            original = p, novo = false, dados = dados,
                            aoSalvar = {
                                Repositorio.salvar(this, it); recarregar()
                                if (!lado) { fechar(); aviso("Salvo") }
                            },
                            aoApagar = {
                                descarregarEditor = null
                                Repositorio.apagar(this, it.id); recarregar(); fechar(); aviso("Post-it apagado")
                            },
                            aoSair = fechar,
                            aoFixar = if (Fixar.suportado(this)) ({ editado ->
                                // salva antes, para o widget nascer já com o que está na tela
                                Repositorio.salvar(this, editado); recarregar()
                                Fixar.postit(this, editado.id)
                                if (!lado) fechar()
                            }) else null,
                            aoAlterarDados = { acao -> alterar(deFora = false, acao = acao) },
                            aoAvisar = { aviso(it) },
                            autoSalvar = lado,
                            registrarDescarga = { descarregarEditor = it },
                        )
                    }
                }
                is Destino.Novo -> key(d.chave) {
                    TelaEditor(
                        original = d.modelo, novo = true, dados = dados,
                        aoSalvar = {
                            Repositorio.salvar(this, it); recarregar(); aviso("Salvo")
                            destino = if (lado) Destino.Editar(it.id) else Destino.Lista
                        },
                        aoApagar = { fechar() },
                        aoSair = fechar,
                        aoAlterarDados = { acao -> alterar(deFora = false, acao = acao) },
                        aoAvisar = { aviso(it) },
                    )
                }
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth >= LARGURA_DUAS_COLUNAS) {
                // Tablet: lista à esquerda, editor à direita (como o editor do computador).
                val larguraEditor = (maxWidth * .46f).coerceIn(380.dp, 600.dp)
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) { Lista((destino as? Destino.Editar)?.id) }
                    VerticalDivider()
                    Box(Modifier.width(larguraEditor).fillMaxHeight()) {
                        if (destino == Destino.Lista) PainelVazio(lista.isEmpty())
                        else Editor(destino, lado = true)
                    }
                }
            } else {
                if (destino == Destino.Lista) Lista(null) else Editor(destino, lado = false)
            }
        }

        folha?.let { pedido ->
            key(pedido.chave) {
                FolhaRapida(
                    dados = dados, grupoInicial = pedido.grupo,
                    aoCriar = { p ->
                        Repositorio.salvar(this, p); recarregar(); revisao++
                        aviso("Post-it criado: ${p.numero}")
                    },
                    aoEditorCompleto = { modelo -> descarregarEditor?.invoke(); destino = Destino.Novo(modelo) },
                    aoCriarPasta = { g -> alterar(deFora = false) { Acoes.criarGrupo(it, g) } },
                    fechar = { folha = null },
                )
            }
        }

        importados?.let { arq ->
            AlertDialog(
                onDismissRequest = { importados = null },
                title = { Text("Importar ${arq.postits.size} post-its") },
                text = {
                    val extras = listOfNotNull(
                        arq.dados.grupos.size.takeIf { arq.temGrupos && it > 0 }?.let { if (it == 1) "1 pasta" else "$it pastas" },
                        arq.dados.marcadores.size.takeIf { arq.temMarcadores && it > 0 }?.let { if (it == 1) "1 marcador" else "$it marcadores" },
                        "o fluxo padrão".takeIf { arq.temFluxo },
                    )
                    Text(
                        (if (extras.isEmpty()) "" else "O arquivo também traz ${extras.joinToString()}.\n\n") +
                        "Mesclar: os processos, pastas e marcadores que já estão aqui (mesmo número ou nome) são " +
                            "atualizados com o que veio no arquivo, os novos são acrescentados e os demais ficam como estão.\n\n" +
                            "Substituir: apaga os ${lista.size} post-its atuais e fica só com o que veio no arquivo.",
                    )
                },
                confirmButton = {
                    Row {
                        TextButton(onClick = { importados = null }) { Text("Cancelar") }
                        TextButton(onClick = {
                            descarregarEditor?.invoke()
                            Repositorio.importar(this@MainActivity, arq, substituir = true)
                            recarregar(); revisao++; importados = null; aviso("Substituído")
                        }) { Text("Substituir", color = MaterialTheme.colorScheme.error) }
                        TextButton(onClick = {
                            descarregarEditor?.invoke()
                            Repositorio.importar(this@MainActivity, arq, substituir = false)
                            recarregar(); revisao++; importados = null; aviso("Mesclado")
                        }) { Text("Mesclar") }
                    }
                },
            )
        }

        if (sincronia) {
            DialogoSincronia(
                estado = estadoSync,
                aoEntrar = { entrar() },
                aoSincronizar = { descarregarEditor?.invoke(); Sincronizador.agora(this) },
                aoSair = { Sincronizador.desligar(this); aviso("Sincronização desligada. Os post-its continuam aqui.") },
                fechar = { sincronia = false },
            )
        }

        if (atualizacao) {
            DialogoAtualizacao(
                estado = estadoAtualizacao,
                aoLigar = { Atualizador.ligar(this, it) },
                aoPermitir = {
                    runCatching { startActivity(Atualizador.telaPermissao(this)) }
                        .onFailure { aviso("Abra as configurações do Android e permita ao Post-its instalar apps.") }
                },
                aoProcurar = { Atualizador.procurarAgora(this) },
                aoInstalar = { descarregarEditor?.invoke(); Atualizador.instalarAgora(this) },
                fechar = { atualizacao = false },
            )
        }

        if (ajuda) {
            AlertDialog(
                onDismissRequest = { ajuda = false },
                title = { Text("Widgets na tela inicial") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            "1. Toque e segure num espaço vazio da tela inicial.\n" +
                                "2. Toque em “Widgets” e procure “Post-its”.\n" +
                                "3. Arraste “Lista de processos” (todos num post-it) ou “Um post-it” (um só, na cor dele).\n" +
                                "4. No “Um post-it”, escolha o processo e toque em Salvar widget.\n5. Use Configurar widgets no menu para trocar o estilo ou mostrar só uma pasta.\n\n" +
                                "Para mudar o tamanho, toque e segure o widget e arraste as bordas. " +
                                "Pequeno, ele mostra só o número e o trâmite.\n\n" +
                                "Tocar num processo do widget abre a edição dele aqui. " +
                                "O widget se atualiza sozinho quando você salva.",
                        )
                    }
                },
                confirmButton = { TextButton(onClick = { ajuda = false }) { Text("Entendi") } },
            )
        }
    }
}
