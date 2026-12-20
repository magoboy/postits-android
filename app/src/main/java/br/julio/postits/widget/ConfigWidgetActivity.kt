package br.julio.postits.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import br.julio.postits.Grupo
import br.julio.postits.Postit
import br.julio.postits.R
import br.julio.postits.Repositorio
import br.julio.postits.ui.*
import br.julio.postits.widget.Widgets.Estilo

/** Os três tipos de widget do app. */
private enum class Tipo { LISTA, POSTIT, RESUMO }

class ConfigWidgetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val resultado = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, resultado)
        val mgr = AppWidgetManager.getInstance(this)
        val tipo = when (mgr.getAppWidgetInfo(id)?.provider) {
            ComponentName(this, WidgetListaProvider::class.java) -> Tipo.LISTA
            ComponentName(this, WidgetPostitProvider::class.java) -> Tipo.POSTIT
            ComponentName(this, WidgetResumoProvider::class.java) -> Tipo.RESUMO
            else -> { finish(); return }
        }
        val lista = tipo == Tipo.LISTA

        fun concluir(postit: String?, op: Widgets.Opcoes) {
            Widgets.configurar(this, id, op)
            when (tipo) {
                Tipo.LISTA -> WidgetListaProvider().onUpdate(this, mgr, intArrayOf(id))
                Tipo.RESUMO -> WidgetResumoProvider.atualizar(this, mgr, id)
                Tipo.POSTIT -> {
                    if (postit != null) Widgets.associar(this, id, postit)
                    WidgetPostitProvider.atualizar(this, mgr, id)
                }
            }
            setResult(RESULT_OK, resultado)
            finish()
        }

        val associado = Widgets.postitDoWidget(this, id)
        val op = Widgets.opcoes(this, id)
        if (tipo == Tipo.POSTIT && associado == null) {
            val pendente = Fixar.consumirPendente(this)
            if (Repositorio.buscar(this, pendente) != null) {
                concluir(pendente, op)
                return
            }
        }
        val dados = Repositorio.dados(this)
        setContent {
            ComPreferencias {
                if (tipo == Tipo.RESUMO) ConfiguracaoResumo(dados.grupos, op, ::concluir) { finish() }
                else Configuracao(lista, dados.postits, dados.grupos, associado, op, ::concluir) { finish() }
            }
        }
    }
}

@Composable
private fun Configuracao(
    lista: Boolean, notas: List<Postit>, grupos: List<Grupo>, associado: String?, op: Widgets.Opcoes,
    salvar: (String?, Widgets.Opcoes) -> Unit, cancelar: () -> Unit,
) {
    var estilo by rememberSaveable { mutableStateOf(op.estilo) }
    var grupo by rememberSaveable { mutableStateOf(op.grupo?.takeIf { g -> grupos.any { it.id == g } }) }
    var escolha by rememberSaveable { mutableStateOf(associado) }
    val nota = notas.find { it.id == escolha }
    Scaffold(bottomBar = {
        Surface {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
                horizontalArrangement = Arrangement.End) {
                TextButton(onClick = cancelar) { Text("Cancelar") }
                Button(enabled = lista || nota != null,
                    onClick = { salvar(escolha, Widgets.Opcoes(estilo, if (lista) grupo else null)) }) { Text("Salvar widget") }
            }
        }
    }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp)) {
            item {
                Text(if (lista) "Lista de processos" else "Um post-it", style = MaterialTheme.typography.headlineLarge)
                Text("O que mostrar", style = MaterialTheme.typography.headlineSmall)
                Estilo.entries.filter { lista || it == Estilo.NORMAL || it == Estilo.ETAPA }.forEach { opcao ->
                    Row(Modifier.fillMaxWidth().clickable { estilo = opcao }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(estilo == opcao, null)
                        Text(opcao.nome, Modifier.padding(start = 12.dp))
                    }
                }
                if (estilo == Estilo.GRADE) Text("Aumente a largura do widget para ver duas colunas.")
                if (lista && grupos.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Quais post-its", style = MaterialTheme.typography.headlineSmall)
                    (listOf<Grupo?>(null) + grupos).forEach { g ->
                        Row(Modifier.fillMaxWidth().clickable { grupo = g?.id }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(grupo == g?.id, null)
                            if (g != null) FitaPasta(g.cor, Modifier.padding(start = 12.dp))
                            Text(if (g == null) "Todos" else "Pasta “${g.nome.trim().ifBlank { "Sem nome" }}”",
                                Modifier.padding(start = 12.dp))
                        }
                    }
                }
                if (!lista) {
                    Text("Qual post-it?", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.headlineSmall)
                    if (notas.isEmpty()) Text("Crie um post-it no app e adicione o widget de novo.")
                }
            }
            if (!lista) items(notas, key = { it.id }) { p ->
                Row(Modifier.fillMaxWidth().clickable { escolha = p.id }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(escolha == p.id, null)
                    Column(Modifier.padding(12.dp)) {
                        Text(p.numero.ifBlank { "(sem número)" }, style = MaterialTheme.typography.titleLarge)
                        Text(p.subtitulo.ifBlank { p.tramite }, maxLines = 2)
                    }
                }
            }
        }
    }
}

/** Widget de resumo: qual dos quatro desenhos e quais post-its. */
@Composable
private fun ConfiguracaoResumo(
    grupos: List<Grupo>, op: Widgets.Opcoes,
    salvar: (String?, Widgets.Opcoes) -> Unit, cancelar: () -> Unit,
) {
    var visual by rememberSaveable { mutableStateOf(op.visual) }
    var grupo by rememberSaveable { mutableStateOf(op.grupo?.takeIf { g -> grupos.any { it.id == g } }) }
    Scaffold(bottomBar = {
        Surface {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = cancelar) { Text("Cancelar") }
                Button(onClick = { salvar(null, op.copy(grupo = grupo, visual = visual)) }) { Text("Salvar widget") }
            }
        }
    }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp)) {
            item {
                Text("Resumo dos post-its", style = MaterialTheme.typography.headlineLarge)
                Text("Desenho", style = MaterialTheme.typography.headlineSmall)
            }
            items(DesenhoResumo.Visual.entries) { v ->
                Row(Modifier.fillMaxWidth().clickable { visual = v }.heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(visual == v, null)
                    Column(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp)) {
                        Text(v.nome, style = MaterialTheme.typography.titleLarge)
                        Text(v.explica, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (grupos.isNotEmpty()) item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text("Quais post-its", style = MaterialTheme.typography.headlineSmall)
                (listOf<Grupo?>(null) + grupos).forEach { g ->
                    Row(Modifier.fillMaxWidth().clickable { grupo = g?.id }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(grupo == g?.id, null)
                        if (g != null) FitaPasta(g.cor, Modifier.padding(start = 12.dp))
                        Text(if (g == null) "Todos" else "Pasta “${g.nome.trim().ifBlank { "Sem nome" }}”",
                            Modifier.padding(start = 12.dp))
                    }
                }
            }
            item {
                Text("Processo parado = sem mudança há ${br.julio.postits.Resumo.DIAS_PARADO} dias ou mais.",
                    Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Acesso à configuração mesmo em launchers que não exibem o botão de reconfigurar. */
@Composable
fun EscolherWidget(fechar: () -> Unit) {
    val ctx = LocalContext.current
    val mgr = AppWidgetManager.getInstance(ctx)
    val ids = remember {
        val listas = mgr.getAppWidgetIds(ComponentName(ctx, WidgetListaProvider::class.java))
        val individuais = mgr.getAppWidgetIds(ComponentName(ctx, WidgetPostitProvider::class.java))
        val resumos = mgr.getAppWidgetIds(ComponentName(ctx, WidgetResumoProvider::class.java))
        listas.map { Triple(it, ctx.getString(R.string.widget_lista_nome), false) } + individuais.map {
            val nota = Repositorio.buscar(ctx, Widgets.postitDoWidget(ctx, it))
            Triple(it, nota?.numero ?: ctx.getString(R.string.widget_postit_nome), false)
        } + resumos.map { Triple(it, ctx.getString(R.string.widget_resumo_nome), true) }
    }
    AlertDialog(onDismissRequest = fechar, title = { Text("Configurar widgets") },
        text = {
            if (ids.isEmpty()) Text("Adicione um widget à tela inicial para configurá-lo aqui.")
            else LazyColumn {
                items(ids) { (id, titulo, resumo) ->
                    val op = Widgets.opcoes(ctx, id)
                    TextButton(onClick = {
                        fechar()
                        ctx.startActivity(Intent(ctx, ConfigWidgetActivity::class.java)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                    }) {
                        val pasta = Repositorio.dados(ctx).grupo(op.grupo)?.let { " · pasta ${it.nome}" }.orEmpty()
                        Text("$titulo\n${if (resumo) op.visual.nome else op.estilo.nome}$pasta")
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = fechar) { Text("Fechar") } })
}
