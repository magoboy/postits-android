package br.julio.postits.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.julio.postits.Cores
import br.julio.postits.Dados
import br.julio.postits.Grupo
import br.julio.postits.Marcador

/** Pedacinho de fita adesiva na cor da pasta. */
@Composable
fun FitaPasta(cor: String, modifier: Modifier = Modifier) {
    val c = Color(Cores.parse(cor))
    Canvas(modifier.size(28.dp, 16.dp)) {
        rotate(-8f) {
            val h = size.height * .62f
            val top = (size.height - h) / 2
            drawRect(c.copy(alpha = .9f), Offset(1.dp.toPx(), top), Size(size.width - 2.dp.toPx(), h))
            drawRect(Color.White.copy(.35f), Offset(1.dp.toPx(), top), Size(size.width - 2.dp.toPx(), h * .3f))
        }
    }
}

private val Parda = Color(0xFFE2CC97)
private val PardaEscura = Color(0xFF5E4E31)

/**
 * Cabeçalho de uma pasta na lista: aba de papel pardo, fita colorida com o nome,
 * quantidade e seta para recolher. O menu tem as ações da pasta.
 */
@Composable
fun CabecalhoPasta(
    g: Grupo, quantos: Int, marcadores: List<Marcador>,
    aoRecolher: () -> Unit, aoNovo: () -> Unit, aoEditar: () -> Unit,
    aoSubir: (() -> Unit)?, aoDescer: (() -> Unit)?, aoApagar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val escuro = LocalEscuro.current
    val papel = if (escuro) PardaEscura else Parda
    val tinta = if (escuro) Color(0xFFF3E6C8) else Tinta
    val giro by animateFloatAsState(if (g.recolhido) -90f else 0f, label = "seta")
    var menu by remember { mutableStateOf(false) }
    val nome = g.nome.ifBlank { "Sem nome" }
    Row(
        modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp)
            .drawBehind {
                // aba no alto à esquerda + corpo da pasta
                val aba = 14.dp.toPx(); val r = 8.dp.toPx()
                val p = Path().apply {
                    moveTo(0f, aba + r)
                    lineTo(0f, r); quadraticTo(0f, 0f, r, 0f)
                    lineTo(size.width * .34f, 0f)
                    quadraticTo(size.width * .34f + aba * .6f, 0f, size.width * .34f + aba, aba)
                    lineTo(size.width - r, aba); quadraticTo(size.width, aba, size.width, aba + r)
                    lineTo(size.width, size.height - r); quadraticTo(size.width, size.height, size.width - r, size.height)
                    lineTo(r, size.height); quadraticTo(0f, size.height, 0f, size.height - r)
                    close()
                }
                drawPath(p, Color.Black.copy(.08f), style = androidx.compose.ui.graphics.drawscope.Fill)
                translate(0f, -1.5.dp.toPx()) { drawPath(p, papel) }
                drawRoundRect(Color(Cores.parse(g.cor)).copy(.85f), Offset(0f, aba + 2.dp.toPx()), Size(4.dp.toPx(), size.height - aba - 6.dp.toPx()), CornerRadius(2.dp.toPx()))
            }
            .clickable(onClickLabel = if (g.recolhido) "Abrir pasta" else "Recolher pasta", onClick = aoRecolher)
            .semantics(mergeDescendants = true) {
                contentDescription = "Pasta $nome, $quantos post-its"
                stateDescription = if (g.recolhido) "Recolhida" else "Aberta"
            }
            .padding(start = 8.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.KeyboardArrowDown, null, Modifier.rotate(giro), tint = tinta)
        FitaPasta(g.cor, Modifier.padding(start = 2.dp, end = 6.dp))
        // nome, quantidade e pontinhas juntos; o menu fica na ponta direita
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(nome, Modifier.weight(1f, fill = false), fontFamily = Caveat, fontSize = 26.sp, lineHeight = 28.sp,
                color = tinta, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(quantos.toString(), Modifier.padding(start = 8.dp).background(tinta.copy(.12f), CircleShape)
                .padding(horizontal = 8.dp, vertical = 1.dp), color = tinta, fontSize = 14.sp)
            if (marcadores.isNotEmpty()) Row(Modifier.padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                marcadores.forEach { Spacer(Modifier.size(12.dp, 8.dp).background(Color(Cores.parse(it.cor)), androidx.compose.foundation.shape.RoundedCornerShape(1.dp, 3.dp, 3.dp, 1.dp))) }
            }
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Opções da pasta $nome", tint = tinta) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Novo post-it nesta pasta") }, onClick = { menu = false; aoNovo() })
                DropdownMenuItem(text = { Text("Renomear e trocar a fita") }, onClick = { menu = false; aoEditar() })
                aoSubir?.let { f -> DropdownMenuItem(text = { Text("Subir a pasta") }, onClick = { menu = false; f() }) }
                aoDescer?.let { f -> DropdownMenuItem(text = { Text("Descer a pasta") }, onClick = { menu = false; f() }) }
                DropdownMenuItem(text = { Text("Apagar a pasta", color = MaterialTheme.colorScheme.error) },
                    onClick = { menu = false; aoApagar() })
            }
        }
    }
}

/** Título da seção dos post-its que não estão em nenhuma pasta. */
@Composable
fun CabecalhoSemGrupo(quantos: Int, modifier: Modifier = Modifier) {
    Text("SEM GRUPO · $quantos", modifier.padding(start = 12.dp, top = 16.dp, bottom = 2.dp),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
}

/** Criar ([inicial] = null) ou editar uma pasta: nome e cor da fita. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogoPasta(inicial: Grupo?, aoSalvar: (Grupo) -> Unit, fechar: () -> Unit) {
    val base = remember { inicial ?: Grupo(nome = "") }
    var nome by remember { mutableStateOf(base.nome) }
    var cor by remember { mutableStateOf(base.cor) }
    var livre by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(if (inicial == null) "Nova pasta" else "Pasta", fontFamily = Caveat, fontSize = 30.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(nome, { nome = it }, label = { Text("Nome da pasta") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth())
                Text("Cor da fita", Modifier.padding(top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Cores.FITAS.forEach { (n, hex) -> AmostraCor(hex, n, selecionada = cor.equals(hex, true)) { cor = hex } }
                    AmostraCorLivre(cor, selecionada = Cores.FITAS.none { it.second.equals(cor, true) }) { livre = true }
                }
                Text(Cores.nome(cor, Cores.FITAS), Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { aoSalvar(base.copy(nome = nome.trim().ifBlank { "Nova pasta" }, cor = cor)); fechar() }) {
                Text(if (inicial == null) "Criar" else "Salvar")
            }
        },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar") } },
    )
    if (livre) SeletorCorLivre(inicial = cor, aoEscolher = { cor = it; livre = false }, aoCancelar = { livre = false })
}

/** Botão "Pasta: …" com a lista das pastas, "Sem grupo" e "Nova pasta…". */
@Composable
fun SeletorPasta(dados: Dados, atual: String?, aoEscolher: (String?) -> Unit, aoNova: () -> Unit, modifier: Modifier = Modifier) {
    var aberto by remember { mutableStateOf(false) }
    val g = dados.grupo(atual)
    Box(modifier) {
        OutlinedButton(onClick = { aberto = true }) {
            if (g != null) FitaPasta(g.cor, Modifier.padding(end = 6.dp))
            Text(g?.nome?.ifBlank { "Sem nome" } ?: "Sem grupo", maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Default.KeyboardArrowDown, null)
        }
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            DropdownMenuItem(text = { Text("Sem grupo") }, onClick = { aberto = false; aoEscolher(null) })
            dados.grupos.forEach { x ->
                DropdownMenuItem(
                    text = { Text(x.nome.ifBlank { "Sem nome" }) },
                    leadingIcon = { FitaPasta(x.cor) },
                    onClick = { aberto = false; aoEscolher(x.id) },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(text = { Text("Nova pasta…") }, leadingIcon = { Icon(Icons.Default.Add, null) },
                onClick = { aberto = false; aoNova() })
        }
    }
}
