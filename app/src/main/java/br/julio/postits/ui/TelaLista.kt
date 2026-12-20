package br.julio.postits.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.julio.postits.Acoes
import br.julio.postits.Cores
import br.julio.postits.Dados
import br.julio.postits.Grupo
import br.julio.postits.Modo
import br.julio.postits.Postit
import br.julio.postits.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaLista(
    dados: Dados,
    snackbar: SnackbarHostState,
    aoAbrir: (Postit) -> Unit,
    aoNovo: (grupo: String?) -> Unit,
    aoAlterar: ((Dados) -> Dados) -> Unit,
    aoMarcarEtapa: (Postit, Int) -> Unit,
    aoExportar: () -> Unit,
    aoImportar: () -> Unit,
    aoAjuda: () -> Unit,
    aoFixarLista: (() -> Unit)?,
    aoSincronizar: () -> Unit,
    aoAtualizar: (() -> Unit)?,
    aoFixarResumo: (() -> Unit)?,
    /** Tablet: o post-it aberto ao lado, destacado na lista. */
    selecionado: String? = null,
) {
    var menu by remember { mutableStateOf(false) }
    var configurar by remember { mutableStateOf(false) }
    var marcadores by remember { mutableStateOf(false) }
    var editarPasta by remember { mutableStateOf<Grupo?>(null) }
    var novaPasta by remember { mutableStateOf(false) }
    var apagarPasta by remember { mutableStateOf<Grupo?>(null) }
    var filtro by rememberSaveable { mutableStateOf<String?>(null) }
    if (filtro != null && dados.marcadores.none { it.id == filtro }) filtro = null
    if (configurar) br.julio.postits.widget.EscolherWidget { configurar = false }
    val pref = LocalPreferencias.current
    val fundo = MaterialTheme.colorScheme.background
    val lista = if (filtro == null) dados.postits else dados.postits.filter { filtro in it.marcadores }

    Scaffold(
        containerColor = fundo,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = fundo),
                    actions = {
                        AlternarTema()
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Mais opções") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Nova pasta") }, onClick = { menu = false; novaPasta = true })
                            DropdownMenuItem(text = { Text("Marcadores") }, onClick = { menu = false; marcadores = true })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("Exportar JSON") }, onClick = { menu = false; aoExportar() })
                            DropdownMenuItem(text = { Text("Importar JSON") }, onClick = { menu = false; aoImportar() })
                            DropdownMenuItem(text = { Text("Sincronizar com Google Drive") }, onClick = { menu = false; aoSincronizar() })
                            aoAtualizar?.let { f ->
                                DropdownMenuItem(text = { Text("Atualizações") }, onClick = { menu = false; f() })
                            }
                            HorizontalDivider()
                            aoFixarLista?.let { f ->
                                DropdownMenuItem(text = { Text("Pôr a lista na tela inicial") }, onClick = { menu = false; f() })
                            }
                            aoFixarResumo?.let { f ->
                                DropdownMenuItem(text = { Text("Pôr o resumo na tela inicial") }, onClick = { menu = false; f() })
                            }
                            DropdownMenuItem(text = { Text("Configurar widgets") }, onClick = { menu = false; configurar = true })
                            DropdownMenuItem(text = { Text("Como pôr o widget") }, onClick = { menu = false; aoAjuda() })
                        }
                    },
                )
                Seletores(dados.marcadores, filtro) { filtro = it }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { aoNovo(null) },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Novo post-it") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { pad ->
        val vazio = when {
            dados.postits.isEmpty() -> "Nenhum post-it ainda.\nToque em “Novo post-it” para começar."
            lista.isEmpty() -> "Nenhum post-it com o marcador “${dados.marcadores.firstOrNull { it.id == filtro }?.nome}”."
            else -> null
        }
        if (vazio != null) {
            Box(Modifier.fillMaxSize().padding(pad).padding(32.dp), contentAlignment = Alignment.Center) {
                Text(vazio, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            }
            return@Scaffold
        }
        if (pref.modo != Modo.LISTA) {
            Box(Modifier.fillMaxSize().padding(pad)) { Visualizacoes(dados, lista, aoAbrir) }
            return@Scaffold
        }
        LazyVerticalStaggeredGrid(
            StaggeredGridCells.Adaptive(380.dp),
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 96.dp),
            verticalItemSpacing = 2.dp,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val cartao: LazyStaggeredGridScope.(List<Postit>, Grupo?) -> Unit = { itens, g ->
                items(itens, key = { it.id }) { p ->
                    ItemCartao(dados, p, g, p.id == selecionado, aoAbrir, aoAlterar, aoMarcarEtapa,
                        aoNovaPasta = { novaPasta = true }, Modifier.animateItem())
                }
            }
            if (dados.grupos.isEmpty()) cartao(lista, null)
            else {
                dados.grupos.forEachIndexed { i, g ->
                    val itens = lista.filter { it.grupo == g.id }
                    if (filtro != null && itens.isEmpty()) return@forEachIndexed
                    item(key = "g:${g.id}", span = StaggeredGridItemSpan.FullLine) {
                        CabecalhoPasta(
                            g, itens.size,
                            dados.marcadores.filter { m -> itens.any { m.id in it.marcadores } },
                            aoRecolher = { aoAlterar { Acoes.recolher(it, g.id, !g.recolhido) } },
                            aoNovo = { aoNovo(g.id) },
                            aoEditar = { editarPasta = g },
                            aoSubir = if (i > 0) ({ aoAlterar { Acoes.moverGrupo(it, g.id, -1) } }) else null,
                            aoDescer = if (i < dados.grupos.lastIndex) ({ aoAlterar { Acoes.moverGrupo(it, g.id, 1) } }) else null,
                            aoApagar = { apagarPasta = g },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    if (!g.recolhido) {
                        if (itens.isEmpty()) item(key = "v:${g.id}", span = StaggeredGridItemSpan.FullLine) {
                            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Nenhum post-it nesta pasta ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = { aoNovo(g.id) }) { Text("+ Novo post-it nesta pasta") }
                            }
                        }
                        cartao(itens, g)
                    }
                }
                val soltos = lista.filter { it.grupo == null }
                if (soltos.isNotEmpty()) {
                    item(key = "semgrupo", span = StaggeredGridItemSpan.FullLine) { CabecalhoSemGrupo(soltos.size) }
                    cartao(soltos, null)
                }
            }
            item(key = "dica", span = StaggeredGridItemSpan.FullLine) {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Toque para editar · toque numa bolinha para mudar a etapa · segure para mais opções",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    if (marcadores) GerenciarMarcadores(dados, aoSalvar = { l -> aoAlterar { Acoes.salvarMarcadores(it, l) } }, fechar = { marcadores = false })
    if (novaPasta) DialogoPasta(null, aoSalvar = { g -> aoAlterar { Acoes.criarGrupo(it, g) } }, fechar = { novaPasta = false })
    editarPasta?.let { g -> DialogoPasta(g, aoSalvar = { n -> aoAlterar { Acoes.salvarGrupo(it, n) } }, fechar = { editarPasta = null }) }
    apagarPasta?.let { g ->
        val n = dados.postits.count { it.grupo == g.id }
        AlertDialog(
            onDismissRequest = { apagarPasta = null },
            title = { Text("Apagar a pasta “${g.nome.ifBlank { "Sem nome" }}”?") },
            text = { Text(if (n == 0) "A pasta está vazia." else "Os $n post-its dela não são apagados: só saem da pasta e vão para “Sem grupo”.") },
            confirmButton = {
                TextButton(onClick = { aoAlterar { Acoes.apagarGrupo(it, g.id) }; apagarPasta = null }) {
                    Text("Apagar a pasta", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { apagarPasta = null }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemCartao(
    dados: Dados, p: Postit, pasta: Grupo?, selecionado: Boolean,
    aoAbrir: (Postit) -> Unit, aoAlterar: ((Dados) -> Dados) -> Unit, aoMarcarEtapa: (Postit, Int) -> Unit,
    aoNovaPasta: () -> Unit, modifier: Modifier,
) {
    var opcoes by remember { mutableStateOf(false) }
    var trocarPasta by remember { mutableStateOf(false) }
    var colar by remember { mutableStateOf(false) }
    val destaque = MaterialTheme.colorScheme.primary
    val corPasta = pasta?.let { Color(Cores.parse(it.cor)) }
    Box(
        modifier.fillMaxWidth()
            .drawBehind {
                if (selecionado) drawRoundRect(destaque.copy(.16f), cornerRadius = CornerRadius(16.dp.toPx()))
                // fio colorido da pasta, à esquerda dos post-its dela
                if (corPasta != null) drawRoundRect(corPasta, Offset(0f, 20.dp.toPx()),
                    Size(3.dp.toPx(), size.height - 40.dp.toPx()), CornerRadius(2.dp.toPx()))
            }
            .padding(start = if (pasta != null) 5.dp else 0.dp),
    ) {
        CartaoPostit(
            p,
            Modifier.combinedClickable(onClick = { aoAbrir(p) }, onLongClick = { opcoes = true }),
            marcadores = dados.marcadoresDe(p), nomesNasBandeiras = true,
            aoMarcarEtapa = { aoMarcarEtapa(p, it) },
        )
        DropdownMenu(expanded = opcoes, onDismissRequest = { opcoes = false }) {
            DropdownMenuItem(text = { Text("Editar") }, onClick = { opcoes = false; aoAbrir(p) })
            DropdownMenuItem(text = { Text("Mover para cima") }, onClick = { opcoes = false; aoAlterar { Acoes.mover(it, p.id, -1) } })
            DropdownMenuItem(text = { Text("Mover para baixo") }, onClick = { opcoes = false; aoAlterar { Acoes.mover(it, p.id, 1) } })
            DropdownMenuItem(text = { Text("Mudar de pasta…") }, onClick = { opcoes = false; trocarPasta = true })
            DropdownMenuItem(text = { Text("Marcadores…") }, onClick = { opcoes = false; colar = true })
        }
    }
    if (trocarPasta) {
        AlertDialog(
            onDismissRequest = { trocarPasta = false },
            title = { Text("Pasta de ${p.numero.ifBlank { "(sem número)" }}") },
            text = {
                LazyColumn {
                    item {
                        TextButton(onClick = { aoAlterar { Acoes.postitGrupo(it, p.id, null) }; trocarPasta = false }) {
                            Text(if (p.grupo == null) "✓ Sem grupo" else "Sem grupo")
                        }
                    }
                    items(dados.grupos, key = { it.id }) { g ->
                        TextButton(onClick = { aoAlterar { Acoes.postitGrupo(it, p.id, g.id) }; trocarPasta = false }) {
                            FitaPasta(g.cor, Modifier.padding(end = 8.dp))
                            Text((if (p.grupo == g.id) "✓ " else "") + g.nome.ifBlank { "Sem nome" })
                        }
                    }
                    item { TextButton(onClick = { trocarPasta = false; aoNovaPasta() }) { Text("+ Nova pasta…") } }
                }
            },
            confirmButton = { TextButton(onClick = { trocarPasta = false }) { Text("Fechar") } },
        )
    }
    if (colar) {
        AlertDialog(
            onDismissRequest = { colar = false },
            title = { Text("Marcadores de ${p.numero.ifBlank { "(sem número)" }}") },
            text = { SeletorMarcadores(dados.marcadores, p.marcadores, { id -> aoAlterar { Acoes.alternarMarcador(it, p.id, id) } }, null) },
            confirmButton = { TextButton(onClick = { colar = false }) { Text("Pronto") } },
        )
    }
}
