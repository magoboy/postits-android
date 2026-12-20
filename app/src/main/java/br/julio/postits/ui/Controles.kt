package br.julio.postits.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.julio.postits.Marcador
import br.julio.postits.Modo
import br.julio.postits.Tema

@Composable
fun AlternarTema() {
    val pref = LocalPreferencias.current
    val alterar = LocalAlterar.current
    var aberto by remember { mutableStateOf(false) }
    val tinta = MaterialTheme.colorScheme.onSurface
    val escuro = LocalEscuro.current
    Box {
        IconButton(onClick = { aberto = true }, modifier = Modifier.semantics { contentDescription = "Tema" }) {
            Canvas(Modifier.size(23.dp)) {
                val d = size.width
                if (escuro) {
                    drawCircle(tinta, d * .21f, style = Stroke(2.dp.toPx()))
                    repeat(8) {
                        val a = it * Math.PI / 4
                        val raio = Offset(kotlin.math.cos(a).toFloat(), kotlin.math.sin(a).toFloat()) * d
                        drawLine(tinta, center + raio * .34f, center + raio * .48f, 2.dp.toPx())
                    }
                } else {
                    drawPath(Path().apply {
                        moveTo(.42f*d, .08f*d)
                        cubicTo(-.18f*d, .23f*d, .14f*d, 1.33f*d, .92f*d, .69f*d)
                        cubicTo(.50f*d, .8f*d, .25f*d, .4f*d, .42f*d, .08f*d)
                    }, tinta, style = Stroke(2.dp.toPx()))
                }
            }
        }
        Opcoes(aberto, { aberto = false }, Tema.entries.map { it.titulo }, pref.tema.ordinal) {
            alterar(pref.copy(tema = Tema.entries[it]))
        }
    }
}

@Composable
private fun Opcoes(aberto: Boolean, fechar: () -> Unit, nomes: List<String>, atual: Int, escolher: (Int) -> Unit) {
    DropdownMenu(expanded = aberto, onDismissRequest = fechar) {
        nomes.forEachIndexed { i, nome ->
            DropdownMenuItem(text = { Text(nome, fontFamily = FontFamily.SansSerif, fontSize = 16.sp) },
                trailingIcon = { if (i == atual) Icon(Icons.Default.Check, "Selecionado") },
                onClick = { fechar(); escolher(i) })
        }
    }
}

@Composable
private fun BotaoSelecao(texto: String, abrir: () -> Unit) {
    OutlinedButton(onClick = abrir, contentPadding = PaddingValues(horizontal = 14.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .38f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        )) {
        Text(texto, fontFamily = FontFamily.SansSerif, fontSize = 15.sp)
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Default.ArrowDropDown, null)
    }
}

/** Organização da lista e filtro por marcador (null = todos). */
@Composable
fun Seletores(marcadores: List<Marcador>, filtro: String?, aoFiltrar: (String?) -> Unit) {
    val pref = LocalPreferencias.current
    val alterar = LocalAlterar.current
    var menu by remember { mutableStateOf("") }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 12.dp, bottom = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box {
            BotaoSelecao(pref.modo.titulo) { menu = "modo" }
            Opcoes(menu == "modo", { menu = "" }, Modo.entries.map { it.titulo }, pref.modo.ordinal) {
                alterar(pref.copy(modo = Modo.entries[it]))
            }
        }
        if (marcadores.isNotEmpty()) Box {
            val atual = marcadores.firstOrNull { it.id == filtro }
            BotaoSelecao(atual?.nome ?: "Todos os marcadores") { menu = "filtro" }
            Opcoes(menu == "filtro", { menu = "" }, listOf("Todos os marcadores") + marcadores.map { it.nome },
                marcadores.indexOfFirst { it.id == filtro } + 1) {
                aoFiltrar(if (it == 0) null else marcadores[it - 1].id)
            }
        }
    }
}
