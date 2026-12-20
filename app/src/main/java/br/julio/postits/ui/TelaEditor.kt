package br.julio.postits.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.toMutableStateList
import br.julio.postits.Acoes
import br.julio.postits.Dados
import br.julio.postits.Postit
import br.julio.postits.dataLonga
import br.julio.postits.hojeIso
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private data class Etapa(val chave: Long, val nome: String)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TelaEditor(
    original: Postit,
    novo: Boolean,
    dados: Dados,
    aoSalvar: (Postit) -> Unit,
    aoApagar: (Postit) -> Unit,
    aoSair: () -> Unit,
    aoFixar: ((Postit) -> Unit)? = null,
    /** Mudanças que não são só deste post-it: fluxo padrão, pastas, marcadores. */
    aoAlterarDados: ((Dados) -> Dados) -> Unit = {},
    aoAvisar: (String) -> Unit = {},
    /** Tablet: grava sozinho a cada pausa (como no computador), sem botão Salvar. */
    autoSalvar: Boolean = false,
    /** Recebe a função que grava já o que estiver pendente (null ao sair da tela). */
    registrarDescarga: ((() -> Unit)?) -> Unit = {},
) {
    var numero by remember { mutableStateOf(original.numero) }
    var subtitulo by remember { mutableStateOf(original.subtitulo) }
    var tramite by remember { mutableStateOf(original.tramite) }
    var data by remember { mutableStateOf(original.data) }
    var cor by remember { mutableStateOf(original.cor) }
    var proximaChave by remember { mutableStateOf(0L) }
    val etapas = remember {
        mutableStateListOf<Etapa>().apply { original.etapas.forEach { add(Etapa(proximaChave++, it)) } }
    }
    var atual by remember { mutableIntStateOf(original.atualSeguro) }
    var grupo by remember { mutableStateOf(original.grupo) }
    val marcadores = remember { original.marcadores.toMutableStateList() }
    var gerenciarMarcadores by remember { mutableStateOf(false) }
    var novaPasta by remember { mutableStateOf(false) }
    // A data acompanha sozinha (vira "hoje") quando trâmite ou etapa mudam, até você mexer nela à mão.
    var dataManual by remember { mutableStateOf(false) }

    var confirmarSaida by remember { mutableStateOf(false) }
    var confirmarApagar by remember { mutableStateOf(false) }
    var confirmarFluxo by remember { mutableStateOf(false) }
    var escolherData by remember { mutableStateOf(false) }
    var corLivre by remember { mutableStateOf(false) }

    fun montar() = original.copy(
        numero = numero.trim(), subtitulo = subtitulo.trim(), tramite = tramite.trim(),
        etapas = etapas.map { it.nome.trim() }.filter { it.isNotEmpty() },
        etapaAtual = run {
            // reindexa a etapa atual descontando etapas vazias que serão descartadas
            if (atual !in etapas.indices || etapas[atual].nome.isBlank()) -1
            else etapas.take(atual).count { it.nome.isNotBlank() }
        },
        data = data, cor = cor,
        grupo = grupo?.takeIf { g -> dados.grupos.any { it.id == g } },
        marcadores = marcadores.filter { m -> dados.marcadores.any { it.id == m } },
    )

    val auto = autoSalvar && !novo
    var salvo by remember { mutableStateOf(montar()) }
    val descarregar: () -> Unit = {
        val m = montar()
        if (m != salvo) { salvo = m; aoSalvar(m) }
    }
    if (auto) {
        val agora = montar()
        LaunchedEffect(agora) {
            if (agora != salvo) { kotlinx.coroutines.delay(600); descarregar() }
        }
        val atualizado by rememberUpdatedState(descarregar)
        DisposableEffect(Unit) {
            registrarDescarga { atualizado() }
            onDispose { atualizado(); registrarDescarga(null) }
        }
    }

    fun marcouMudanca() { if (!dataManual) data = hojeIso() }
    fun sair() {
        when {
            auto -> { descarregar(); aoSair() }
            montar() != original.copy(etapaAtual = original.atualSeguro) -> confirmarSaida = true
            else -> aoSair()
        }
    }
    fun usarFluxo() {
        etapas.clear(); dados.fluxoPadrao.forEach { etapas.add(Etapa(proximaChave++, it)) }
        atual = 0; marcouMudanca()
    }

    BackHandler { sair() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (novo) "Novo post-it" else "Editar", style = MaterialTheme.typography.headlineMedium) },
                navigationIcon = {
                    IconButton(onClick = { sair() }) {
                        if (auto) Icon(Icons.Default.Close, "Fechar") else Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                actions = {
                    if (auto) Text(if (montar() == salvo) "Salvo" else "Salvando…", Modifier.padding(end = 16.dp),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else TextButton(onClick = { aoSalvar(montar()) }) {
                        Text("Salvar", style = MaterialTheme.typography.titleMedium)
                    }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 560.dp)) {
                // Prévia ao vivo, igual ao widget. Tocar numa bolinha marca a etapa.
                val previa = montar()
                CartaoPostit(previa, marcadores = dados.marcadoresDe(previa), nomesNasBandeiras = true,
                    aoMarcarEtapa = { i ->
                        // i conta só as etapas com nome (as vazias não aparecem na prévia)
                        val reais = etapas.indices.filter { etapas[it].nome.isNotBlank() }
                        reais.getOrNull(i)?.let { if (it != atual) { atual = it; marcouMudanca() } }
                    })

                Secao("Processo")
                OutlinedTextField(
                    numero, { numero = it }, label = { Text("Número") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    subtitulo, { subtitulo = it }, label = { Text("Instrumento") }, singleLine = true,
                    placeholder = { Text("Ex.: 1º Termo Aditivo ao Contrato 012/2026") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Pasta", Modifier.padding(end = 10.dp), style = MaterialTheme.typography.titleMedium)
                    SeletorPasta(dados, grupo, { grupo = it }, { novaPasta = true })
                }

                Secao("Marcadores")
                Text(
                    "Toque para colar ou tirar a bandeirinha.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                SeletorMarcadores(dados.marcadores, marcadores, { id ->
                    if (id in marcadores) marcadores.remove(id) else marcadores.add(id)
                }, aoEditar = { gerenciarMarcadores = true })

                Secao("Trâmite atual")
                OutlinedTextField(
                    tramite, { tramite = it; marcouMudanca() }, label = { Text("Trâmite") }, minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Última mudança", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(dataLonga(data), style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(onClick = { data = hojeIso(); dataManual = true }) { Text("Hoje") }
                    OutlinedButton(onClick = { escolherData = true }) {
                        Icon(Icons.Default.DateRange, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Escolher")
                    }
                }

                Secao("Etapas")
                if (etapas.isEmpty()) {
                    Text("Sem etapas. Adicione uma ou use o fluxo padrão.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "Marque a bolinha da etapa atual (ou toque na bolinha da prévia).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                etapas.forEachIndexed { i, e ->
                    key(e.chave) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = atual == i, onClick = { atual = i; marcouMudanca() })
                            OutlinedTextField(
                                e.nome, { etapas[i] = e.copy(nome = it) }, singleLine = true,
                                placeholder = { Text("Nome da etapa") },
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = {
                                if (i > 0) {
                                    etapas.add(i - 1, etapas.removeAt(i))
                                    atual = when (atual) { i -> i - 1; i - 1 -> i; else -> atual }
                                }
                            }, enabled = i > 0) { Icon(Icons.Default.KeyboardArrowUp, "Subir") }
                            IconButton(onClick = {
                                if (i < etapas.lastIndex) {
                                    etapas.add(i + 1, etapas.removeAt(i))
                                    atual = when (atual) { i -> i + 1; i + 1 -> i; else -> atual }
                                }
                            }, enabled = i < etapas.lastIndex) { Icon(Icons.Default.KeyboardArrowDown, "Descer") }
                            IconButton(onClick = {
                                etapas.removeAt(i)
                                atual = when {
                                    atual == i -> if (etapas.isEmpty()) -1 else minOf(i, etapas.lastIndex)
                                    atual > i -> atual - 1
                                    else -> atual
                                }
                            }) { Icon(Icons.Default.Close, "Remover etapa") }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { etapas.add(Etapa(proximaChave++, "")) }) {
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Spacer(Modifier.size(4.dp)); Text("Etapa")
                    }
                    TextButton(onClick = { if (etapas.isEmpty()) usarFluxo() else confirmarFluxo = true }) {
                        Text("Usar fluxo padrão")
                    }
                    val nomes = etapas.map { it.nome.trim() }.filter { it.isNotEmpty() }
                    TextButton(enabled = nomes.isNotEmpty() && nomes != dados.fluxoPadrao, onClick = {
                        aoAlterarDados { Acoes.salvarFluxo(it, nomes) }
                        aoAvisar("Fluxo padrão: ${nomes.joinToString(" › ")}")
                    }) { Text("Salvar como fluxo padrão") }
                }

                Secao("Cor")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    br.julio.postits.Cores.PALETA.forEach { (nome, hex) ->
                        AmostraCor(hex, nome, selecionada = cor.equals(hex, true)) { cor = hex }
                    }
                    val livre = br.julio.postits.Cores.PALETA.none { it.second.equals(cor, true) }
                    AmostraCorLivre(cor, selecionada = livre) { corLivre = true }
                }

                if (!novo) {
                    Spacer(Modifier.height(28.dp))
                    HorizontalDivider()
                    aoFixar?.let { f ->
                        OutlinedButton(
                            onClick = { f(montar()) },
                            modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
                        ) { Text("Pôr este post-it na tela inicial") }
                    }
                    OutlinedButton(
                        onClick = { confirmarApagar = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text("Apagar post-it")
                    }
                }
                Spacer(Modifier.height(40.dp))
            }
        }
    }

    if (escolherData) {
        val inicial = runCatching {
            LocalDate.parse(data).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()
        val estado = rememberDatePickerState(initialSelectedDateMillis = inicial)
        DatePickerDialog(
            onDismissRequest = { escolherData = false },
            confirmButton = {
                TextButton(onClick = {
                    estado.selectedDateMillis?.let {
                        data = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        dataManual = true
                    }
                    escolherData = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { escolherData = false }) { Text("Cancelar") } },
        ) { DatePicker(estado) }
    }

    if (corLivre) {
        SeletorCorLivre(inicial = cor, aoEscolher = { cor = it; corLivre = false }, aoCancelar = { corLivre = false })
    }

    if (confirmarFluxo) {
        AlertDialog(
            onDismissRequest = { confirmarFluxo = false },
            title = { Text("Trocar as etapas?") },
            text = { Text("As etapas atuais serão substituídas pelo fluxo padrão: ${dados.fluxoPadrao.joinToString(" › ")}.") },
            confirmButton = {
                TextButton(onClick = { usarFluxo(); confirmarFluxo = false }) { Text("Trocar") }
            },
            dismissButton = { TextButton(onClick = { confirmarFluxo = false }) { Text("Cancelar") } },
        )
    }

    if (gerenciarMarcadores) {
        GerenciarMarcadores(dados, aoSalvar = { l -> aoAlterarDados { Acoes.salvarMarcadores(it, l) } },
            fechar = { gerenciarMarcadores = false })
    }

    if (novaPasta) {
        DialogoPasta(null, aoSalvar = { g ->
            // no tablet o post-it já está gravado: entra na pasta junto com a criação
            aoAlterarDados { Acoes.criarGrupo(it, g, if (auto) original.id else null) }
            grupo = g.id
        }, fechar = { novaPasta = false })
    }

    if (confirmarSaida) {
        AlertDialog(
            onDismissRequest = { confirmarSaida = false },
            title = { Text("Sair sem salvar?") },
            text = { Text("As alterações deste post-it serão perdidas.") },
            confirmButton = { TextButton(onClick = { confirmarSaida = false; aoSalvar(montar()) }) { Text("Salvar") } },
            dismissButton = {
                TextButton(onClick = { confirmarSaida = false; aoSair() }) {
                    Text("Descartar", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    if (confirmarApagar) {
        AlertDialog(
            onDismissRequest = { confirmarApagar = false },
            title = { Text("Apagar este post-it?") },
            text = { Text("“${original.numero}” será removido do app e dos widgets. Não dá para desfazer (a não ser importando um JSON exportado antes).") },
            confirmButton = {
                TextButton(onClick = { confirmarApagar = false; aoApagar(original) }) {
                    Text("Apagar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmarApagar = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Secao(titulo: String) {
    Text(
        titulo, style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(top = 20.dp, bottom = 6.dp),
    )
}
