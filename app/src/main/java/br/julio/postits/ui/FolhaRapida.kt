package br.julio.postits.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.julio.postits.Acoes
import br.julio.postits.Cores
import br.julio.postits.Dados
import br.julio.postits.Grupo
import br.julio.postits.Postit
import br.julio.postits.R
import br.julio.postits.dataCurta
import br.julio.postits.hojeIso
import br.julio.postits.Tinta as TintaPapel

/** Cor e pasta da última folha: ficam lembradas para a próxima, como no computador. */
private object Lembranca {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("folha_rapida", Context.MODE_PRIVATE)
    fun cor(ctx: Context) = prefs(ctx).getString("cor", null)?.takeIf { Cores.valida(it) } ?: Cores.AMARELO
    fun grupo(ctx: Context) = prefs(ctx).getString("grupo", null)
    fun guardar(ctx: Context, cor: String, grupo: String?) =
        prefs(ctx).edit().putString("cor", cor).putString("grupo", grupo).apply()
}

/**
 * Folha rápida: um post-it em branco para escrever direto no papel — número,
 * instrumento, etapa do fluxo padrão, trâmite, cor, pasta e bandeirinhas.
 * [grupoInicial] (vindo de uma pasta) vale mais que a pasta lembrada.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolhaRapida(
    dados: Dados, grupoInicial: String?,
    aoCriar: (Postit) -> Unit, aoEditorCompleto: (Postit) -> Unit,
    aoCriarPasta: (Grupo) -> Unit, fechar: () -> Unit,
) {
    val ctx = LocalContext.current
    var numero by remember { mutableStateOf("") }
    var instrumento by remember { mutableStateOf("") }
    var tramite by remember { mutableStateOf("") }
    var etapa by remember { mutableIntStateOf(0) }
    var cor by remember { mutableStateOf(Lembranca.cor(ctx)) }
    var grupo by remember { mutableStateOf(grupoInicial ?: Lembranca.grupo(ctx)) }
    val marcados = remember { mutableStateListOf<String>() }
    var novaPasta by remember { mutableStateOf(false) }
    var corLivre by remember { mutableStateOf(false) }
    if (dados.grupo(grupo) == null) grupo = null
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }

    fun montar() = Acoes.novoPostit(
        dados,
        Postit(numero = numero.trim().ifBlank { "Novo processo" }, subtitulo = instrumento.trim(),
            tramite = tramite.trim(), cor = cor, grupo = grupo, marcadores = marcados.toList(), data = hojeIso()),
        etapa,
    )
    fun criar() {
        Lembranca.guardar(ctx, cor, grupo)
        aoCriar(montar())
        fechar()
    }

    val corInt = Cores.parse(cor)
    val tinta = Color(TintaPapel.principal(corInt))
    val sec = Color(TintaPapel.secundaria(corInt))
    val destaque = if (TintaPapel.papelEscuro(corInt)) Color(0xFFFFC095) else Laranja

    Dialog(onDismissRequest = fechar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth().widthIn(max = 560.dp).imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth()) {
                PapelPostit(corInt, Modifier.weight(1f)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Campo(numero, { numero = it }, "Número do processo", Caveat, 31.sp, tinta, sec,
                                Modifier.weight(1f).focusRequester(foco), negrito = true)
                            Text(dataCurta(hojeIso()), fontFamily = PatrickHand, fontSize = 15.sp, color = sec)
                        }
                        Campo(instrumento, { instrumento = it }, "Instrumento", PatrickHand, 18.sp, sec, sec.copy(.6f), Modifier.fillMaxWidth())
                        Tracejado(sec)
                        if (dados.fluxoPadrao.isNotEmpty()) {
                            FlowRow(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("ETAPA", Modifier.padding(end = 8.dp), fontSize = 12.sp, color = sec, letterSpacing = 1.sp)
                                dados.fluxoPadrao.forEachIndexed { i, nome ->
                                    val sel = i == etapa
                                    Text(nome, Modifier.clickable { etapa = i }
                                        .semantics { selected = sel; contentDescription = "Etapa $nome" }
                                        .background(if (sel) destaque else Color.Transparent, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                        fontFamily = PatrickHand, fontSize = 17.sp, color = if (sel) Color.White else tinta)
                                    if (i < dados.fluxoPadrao.lastIndex) Text("›", Modifier.padding(horizontal = 2.dp), color = sec.copy(.6f))
                                }
                            }
                            Tracejado(sec)
                        }
                        Row(verticalAlignment = Alignment.Top) {
                            Image(painterResource(R.drawable.seta), null, colorFilter = ColorFilter.tint(destaque),
                                modifier = Modifier.padding(top = 5.dp, end = 6.dp).size(17.dp))
                            Campo(tramite, { tramite = it }, "Trâmite atual", PatrickHand, 18.sp, tinta, sec.copy(.6f),
                                Modifier.fillMaxWidth(), linhas = 3, ultimo = true, aoConcluir = ::criar)
                        }
                    }
                }
                // bandeirinhas: tocar cola ou tira
                Column(Modifier.padding(top = 62.dp).offset(x = (-23).dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    dados.marcadores.forEach { m ->
                        val ligado = m.id in marcados
                        Bandeira(m, nome = true, apagada = !ligado, modifier = Modifier.clickable(
                            onClickLabel = if (ligado) "Tirar ${m.nome}" else "Colar ${m.nome}",
                        ) { if (ligado) marcados.remove(m.id) else marcados.add(m.id) })
                    }
                }
            }

            Surface(shape = RoundedCornerShape(28.dp), tonalElevation = 3.dp, modifier = Modifier.padding(top = 10.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Cores.PALETA.forEach { (n, hex) -> AmostraCor(hex, n, selecionada = cor.equals(hex, true)) { cor = hex } }
                        AmostraCorLivre(cor, selecionada = Cores.PALETA.none { it.second.equals(cor, true) }) { corLivre = true }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Pasta", Modifier.padding(end = 8.dp))
                        SeletorPasta(dados, grupo, { grupo = it }, { novaPasta = true })
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { Lembranca.guardar(ctx, cor, grupo); aoEditorCompleto(montar()); fechar() }) {
                            Text("Editor completo")
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = fechar) { Text("Cancelar") }
                        Button(onClick = ::criar) { Text("Criar") }
                    }
                }
            }
        }
    }
    if (novaPasta) DialogoPasta(null, aoSalvar = { g -> aoCriarPasta(g); grupo = g.id }, fechar = { novaPasta = false })
    if (corLivre) SeletorCorLivre(inicial = cor, aoEscolher = { cor = it; corLivre = false }, aoCancelar = { corLivre = false })
}

@Composable
private fun Campo(
    valor: String, mudar: (String) -> Unit, dica: String, fonte: androidx.compose.ui.text.font.FontFamily,
    tamanho: TextUnit, cor: Color, corDica: Color, modifier: Modifier,
    negrito: Boolean = false, linhas: Int = 1, ultimo: Boolean = false, aoConcluir: () -> Unit = {},
) {
    val estilo = TextStyle(fontFamily = fonte, fontSize = tamanho, color = cor, lineHeight = tamanho * 1.15f,
        fontWeight = if (negrito) FontWeight.Bold else FontWeight.Normal)
    BasicTextField(
        valor, mudar, modifier.semantics { contentDescription = dica }, textStyle = estilo,
        singleLine = linhas == 1, maxLines = linhas, cursorBrush = SolidColor(cor),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences,
            imeAction = if (ultimo) ImeAction.Done else ImeAction.Next),
        keyboardActions = KeyboardActions(onDone = { aoConcluir() }),
        decorationBox = { campo ->
            Box { if (valor.isEmpty()) Text(dica, style = estilo.copy(color = corDica)); campo() }
        },
    )
}

@Composable
private fun Tracejado(cor: Color) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().padding(vertical = 7.dp).height(1.dp)) {
        drawLine(cor.copy(.45f), androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f),
            1.2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
    }
}
