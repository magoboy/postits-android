package br.julio.postits.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.julio.postits.*
import br.julio.postits.R
import java.time.LocalDate

private val margens = PaddingValues(start = 10.dp, end = 10.dp, top = 5.dp, bottom = 100.dp)

/** Para os cartões saberem as bandeirinhas de cada post-it. */
private val LocalDados = compositionLocalOf { Dados() }

@Composable
fun Visualizacoes(dados: Dados, lista: List<Postit>, abrir: (Postit) -> Unit) {
    val pref = LocalPreferencias.current
    val hoje = hoje()
    CompositionLocalProvider(LocalDados provides dados) {
        when (pref.modo) {
            Modo.MURAL -> {
                Image(painterResource(R.drawable.cortica), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (LocalEscuro.current) Box(Modifier.fillMaxSize().background(Color.Black.copy(.56f)))
                LazyVerticalGrid(GridCells.Adaptive(152.dp), contentPadding = margens) {
                    items(lista, key = { it.id }) { p ->
                        val angulo = (p.id.hashCode() % 7) * .36f
                        CartaoPostit(p, Modifier.rotate(angulo).clickable { abrir(p) }, tipo = Cartao.MURAL,
                            marcadores = dados.marcadoresDe(p))
                    }
                }
            }
            Modo.ETAPAS -> Quadro(lista, dados.fluxoPadrao, abrir)
            Modo.COMPACTA -> LazyVerticalGrid(GridCells.Adaptive(380.dp), contentPadding = margens) {
                items(lista, key = { it.id }) { p ->
                    val cor = Color(Cores.parse(p.cor))
                    Column(Modifier.fillMaxWidth().clickable { abrir(p) }.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        Linha(p, cor, hoje, dados.marcadoresDe(p))
                        HorizontalDivider(Modifier.padding(horizontal = 12.dp))
                    }
                }
            }
            Modo.PAINEL -> Painel(lista, dados.fluxoPadrao, hoje, abrir)
            Modo.TEMPO -> PorTempo(lista, hoje, abrir)
            Modo.LISTA -> Unit
        }
    }
}

@Composable
private fun Linha(p: Postit, cor: Color, hoje: LocalDate, marcadores: List<Marcador>) {
    val cores = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 10.dp, vertical = 8.dp)) {
        Spacer(Modifier.width(6.dp).fillMaxHeight().background(cor, CircleShape).border(.5.dp, Color.Black.copy(.2f), CircleShape))
        Column(Modifier.padding(start = 10.dp).weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(p.numero.ifBlank { "(sem número)" }, Modifier.weight(1.3f), style = MaterialTheme.typography.headlineSmall,
                    fontSize = 21.sp, lineHeight = 24.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(p.etapa(), Modifier.weight(1f, fill = false)
                    .background(cor, RoundedCornerShape(7.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
                    color = Color(br.julio.postits.Tinta.principal(Cores.parse(p.cor))),
                    fontFamily = FontFamily.SansSerif, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(tempo(p.dias(hoje)), fontSize = 15.sp)
            }
            if (marcadores.isNotEmpty()) Row(Modifier.padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                marcadores.forEach { Bandeira(it, nome = true) }
            }
            Tramite(p.tramite, cores.onSurface, cores.primary, 1)
        }
    }
}

@Composable
private fun Quadro(lista: List<Postit>, fluxo: List<String>, abrir: (Postit) -> Unit) {
    val dados = LocalDados.current
    val grupos = remember(lista, fluxo) { porEtapa(lista, fluxo).entries.toList() }
    BoxWithConstraints {
        val largura = if (maxWidth < 340.dp) maxWidth * .8f else (maxWidth / 2 - 6.dp).coerceAtMost(300.dp)
        LazyRow(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 6.dp)) {
            items(grupos, key = { it.key }) { (etapa, itens) ->
                Column(Modifier.width(largura)) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(etapa, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                            fontSize = 24.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(itens.size.toString(), Modifier.background(MaterialTheme.colorScheme.primaryContainer,
                            CircleShape).padding(horizontal = 9.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 7.dp), 2.dp, MaterialTheme.colorScheme.primary)
                    LazyColumn(contentPadding = PaddingValues(top = 4.dp, bottom = 100.dp)) {
                        items(itens, key = { it.id }) { p ->
                            CartaoPostit(p, Modifier.clickable { abrir(p) }, tipo = Cartao.COLUNA,
                                marcadores = dados.marcadoresDe(p))
                        }
                    }
                }
            }
        }
    }
}

private enum class Faixa(val titulo: String, val cor: Color) {
    ANTIGOS("30 dias ou mais", Color(0xFFA62F28)), MEDIOS("15 a 29 dias", Color(0xFFAA4605)),
    RECENTES("Menos de 15 dias", Color(0xFF23653D)), FUTUROS("Datas futuras", Color(0xFF475666))
}

private fun faixa(dias: Long) = when {
    dias >= 30 -> Faixa.ANTIGOS
    dias >= 15 -> Faixa.MEDIOS
    dias >= 0 -> Faixa.RECENTES
    else -> Faixa.FUTUROS
}

@Composable
private fun PorTempo(lista: List<Postit>, hoje: LocalDate, abrir: (Postit) -> Unit) {
    val dados = LocalDados.current
    val grupos = remember(lista, hoje) { porTempo(lista, hoje).groupBy { faixa(it.dias(hoje)) } }
    LazyColumn(contentPadding = margens) {
        grupos.forEach { (grupo, notas) ->
            item {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.size(12.dp).background(grupo.cor, CircleShape))
                    Text(grupo.titulo, Modifier.padding(horizontal = 9.dp), fontFamily = FontFamily.SansSerif, fontSize = 16.sp)
                    HorizontalDivider()
                }
            }
            items(notas, key = { it.id }) { p ->
                CartaoPostit(p, Modifier.widthIn(max = 640.dp).clickable { abrir(p) }, tipo = Cartao.TEMPO,
                    idade = if (grupo == Faixa.FUTUROS) dataLonga(p.data) else tempo(p.dias(hoje)), selo = grupo.cor,
                    marcadores = dados.marcadoresDe(p))
            }
        }
    }
}

@Composable
private fun Painel(lista: List<Postit>, fluxo: List<String>, hoje: LocalDate, abrir: (Postit) -> Unit) {
    val dados = LocalDados.current
    val grupos = remember(lista, fluxo) { porEtapa(lista, fluxo) }
    val antigos = remember(lista, hoje) { porTempo(lista.filter { it.dias(hoje) >= 30 }, hoje) }
    var etapa by rememberSaveable { mutableStateOf<String?>(null) }
    var somenteAntigos by rememberSaveable { mutableStateOf(false) }
    val filtrados = if (somenteAntigos) antigos else grupos[etapa] ?: lista
    val maior = grupos.values.maxOf { it.size }
    LazyColumn(contentPadding = margens) {
        item {
            Row {
                Indicador("Processos", lista.size, Cores.AMARELO, Modifier.weight(1f)) {
                    somenteAntigos = false; etapa = null
                }
                Indicador("30 dias ou mais", antigos.size, "#ffc1ac", Modifier.weight(1f)) {
                    somenteAntigos = !somenteAntigos; etapa = null
                }
            }
            Text("Por etapa", Modifier.padding(8.dp), style = MaterialTheme.typography.headlineSmall)
        }
        itemsIndexed(grupos.entries.toList()) { i, (nome, processos) ->
            val cor = Color(Cores.parse(Cores.PALETA[i % Cores.PALETA.size].second))
            Row(Modifier.fillMaxWidth().clickable {
                etapa = if (etapa == nome) null else nome
                somenteAntigos = false
            }.padding(horizontal = 8.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(nome, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = if (etapa == nome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                Box(Modifier.weight(1.8f).height(12.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(.1f))) {
                    Spacer(Modifier.fillMaxHeight().fillMaxWidth(processos.size.toFloat() / maior)
                        .background(cor, CircleShape).border(.7.dp, Color.Black.copy(.2f), CircleShape))
                }
                Text(processos.size.toString(), Modifier.padding(start = 12.dp).width(32.dp))
            }
        }
        item {
            Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (somenteAntigos) "30 dias ou mais" else etapa ?: "Todos os processos",
                    Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                if (somenteAntigos || etapa != null) TextButton(onClick = {
                    etapa = null; somenteAntigos = false
                }) { Text("Limpar filtro") }
            }
            if (filtrados.isEmpty()) Text("Nenhum processo nesse filtro.", Modifier.padding(8.dp))
        }
        items(filtrados, key = { it.id }) { p ->
            val dias = p.dias(hoje)
            CartaoPostit(p, Modifier.widthIn(max = 640.dp).clickable { abrir(p) }, tipo = Cartao.TEMPO, idade = tempo(dias),
                selo = faixa(dias).cor, marcadores = dados.marcadoresDe(p))
        }
    }
}

@Composable
private fun Indicador(titulo: String, n: Int, cor: String, modifier: Modifier, clicar: () -> Unit) {
    Superficie(Cores.parse(cor), modifier.clickable(onClick = clicar)) { tinta, _, _ ->
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(n.toString(), color = tinta, style = MaterialTheme.typography.displayLarge)
            Text(titulo, color = tinta)
        }
    }
}
