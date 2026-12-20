package br.julio.postits.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.julio.postits.Cores
import br.julio.postits.Dados
import br.julio.postits.Marcador
import br.julio.postits.Marcadores
import br.julio.postits.Papel

private fun corDe(m: Marcador) = Color(Cores.parse(m.cor))

/**
 * Uma bandeirinha adesiva: a ponta translúcida (o adesivo) e a parte colorida.
 * [nome] = true escreve o nome na parte colorida; false, só a pontinha.
 * [apagada]: desligada (no seletor de marcadores).
 */
@Composable
fun Bandeira(m: Marcador, nome: Boolean, modifier: Modifier = Modifier, apagada: Boolean = false) {
    // apagada continua opaca: translúcida, deixava ver o que está atrás da folha
    val cor = corDe(m).let { if (apagada) lerp(it, Color(0xFFA8A8A8), .6f) else it }
    val adesivo = if (nome) 15.dp else 8.dp
    Row(modifier.height(if (nome) 21.dp else 11.dp).shadow(if (apagada) 0.dp else 1.5.dp, RoundedCornerShape(1.dp, 4.dp, 4.dp, 1.dp))) {
        Spacer(Modifier.width(adesivo).fillMaxHeight().background(lerp(cor, Color.White, .55f).copy(alpha = .72f)))
        Spacer(Modifier.width(1.dp).fillMaxHeight().background(Color.Black.copy(.12f)))
        Box(Modifier.fillMaxHeight().background(cor, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
            .then(if (nome) Modifier.widthIn(max = 96.dp).padding(horizontal = 7.dp) else Modifier.width(12.dp)),
            contentAlignment = Alignment.CenterStart) {
            if (nome) Text(m.nome.ifBlank { "—" }, color = Color.White, fontFamily = PatrickHand, fontSize = 13.5.sp,
                lineHeight = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * As bandeirinhas de um post-it, coladas na beirada direita do papel e saindo para
 * fora dele. Não ocupam espaço no layout: quem chama reserva o lugar, se precisar.
 */
@Composable
fun Bandeirinhas(marcadores: List<Marcador>, nomes: Boolean, modifier: Modifier, topo: Dp) {
    if (marcadores.isEmpty()) return
    // a ponta adesiva fica sobre o papel, que termina MARGEM_LADO antes da borda do cartão
    val recuo = (Papel.MARGEM_LADO + if (nomes) 16f else 9f).dp
    Column(
        modifier
            .semantics { contentDescription = "Marcadores: " + marcadores.joinToString { it.nome } }
            .layout { medida, _ ->
                val c = medida.measure(androidx.compose.ui.unit.Constraints())
                layout(0, 0) { c.place(-recuo.roundToPx(), topo.roundToPx()) }
            },
        verticalArrangement = Arrangement.spacedBy(if (nomes) 5.dp else 4.dp),
    ) {
        marcadores.forEach { Bandeira(it, nomes) }
    }
}

/** Para colar ou tirar bandeirinhas: as ligadas aparecem cheias, as outras apagadas. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeletorMarcadores(
    todos: List<Marcador>, marcados: List<String>, aoAlternar: (String) -> Unit, aoEditar: (() -> Unit)?,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        todos.forEach { m ->
            val ligado = m.id in marcados
            Bandeira(m, nome = true, apagada = !ligado,
                modifier = Modifier.clickable(onClickLabel = if (ligado) "Tirar ${m.nome}" else "Colar ${m.nome}") {
                    aoAlternar(m.id)
                }.heightIn(min = 21.dp))
        }
        aoEditar?.let { TextButton(onClick = it, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Editar marcadores…") } }
    }
}

/**
 * As bandeirinhas que se colam nos post-its. Mudar nome ou cor vale para todos os
 * post-its; apagar tira a bandeirinha de todos eles. Só grava em "Pronto".
 */
@Composable
fun GerenciarMarcadores(dados: Dados, aoSalvar: (List<Marcador>) -> Unit, fechar: () -> Unit) {
    val lista = remember { dados.marcadores.toMutableStateList() }
    var trocarCor by remember { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("Marcadores", fontFamily = Caveat, fontSize = 30.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("As bandeirinhas que você cola nos post-its. Mude o nome ou a cor; a mudança vale para todos os post-its.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                lista.forEachIndexed { i, m ->
                    val usos = dados.postits.count { m.id in it.marcadores }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            Spacer(Modifier.size(34.dp).clip(CircleShape).background(corDe(m), CircleShape)
                                .border(2.dp, Color.White.copy(.8f), CircleShape)
                                .clickable(onClickLabel = "Trocar a cor de ${m.nome}") { trocarCor = i })
                            DropdownMenu(expanded = trocarCor == i, onDismissRequest = { trocarCor = null }) {
                                Cores.MARCADORES.chunked(4).forEach { linha ->
                                    Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        linha.forEach { hex ->
                                            Spacer(Modifier.size(36.dp).clip(CircleShape).background(Color(Cores.parse(hex)))
                                                .border(if (hex.equals(m.cor, true)) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                                .clickable { lista[i] = m.copy(cor = hex); trocarCor = null })
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            m.nome, { lista[i] = m.copy(nome = it.take(Marcadores.MAX_NOME)) },
                            singleLine = true, modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            supportingText = { Text(if (usos == 0) "Em nenhum post-it" else if (usos == 1) "1 post-it" else "$usos post-its") },
                        )
                        IconButton(onClick = { lista.removeAt(i) }) { Icon(Icons.Default.Close, "Apagar ${m.nome}") }
                    }
                }
                TextButton(onClick = {
                    val livre = Cores.MARCADORES.firstOrNull { c -> lista.none { it.cor.equals(c, true) } } ?: Cores.MARCADOR
                    lista.add(Marcador(nome = "Novo marcador", cor = livre))
                }) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Novo marcador")
                }
            }
        },
        confirmButton = { TextButton(onClick = { aoSalvar(lista.toList()); fechar() }) { Text("Pronto") } },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar") } },
    )
}
