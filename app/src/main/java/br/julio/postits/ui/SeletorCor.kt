package br.julio.postits.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.julio.postits.Cores
import br.julio.postits.Postit
import android.graphics.Color as AColor
import br.julio.postits.Tinta as TintaPapel

@Composable
fun AmostraCor(hex: String, nome: String, selecionada: Boolean, aoTocar: () -> Unit) {
    val cor = Cores.parse(hex)
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Color(cor))
            .border(if (selecionada) 3.dp else 1.dp, if (selecionada) MaterialTheme.colorScheme.onSurface else Color(0x33000000), CircleShape)
            .clickable(onClick = aoTocar)
            .semantics { contentDescription = nome },
        contentAlignment = Alignment.Center,
    ) {
        if (selecionada) Icon(Icons.Default.Check, null, tint = Color(TintaPapel.principal(cor)))
    }
}

/** Botão “cor livre”: arco-íris, ou a própria cor quando ela não é da paleta. */
@Composable
fun AmostraCorLivre(corAtual: String, selecionada: Boolean, aoTocar: () -> Unit) {
    val arcoIris = Brush.sweepGradient(
        listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red),
    )
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .then(if (selecionada) Modifier.background(Color(Cores.parse(corAtual))) else Modifier.background(arcoIris))
            .border(if (selecionada) 3.dp else 1.dp, if (selecionada) MaterialTheme.colorScheme.onSurface else Color(0x33000000), CircleShape)
            .clickable(onClick = aoTocar)
            .semantics { contentDescription = "Cor livre" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (selecionada) Icons.Default.Check else Icons.Default.Add, null,
            tint = if (selecionada) Color(TintaPapel.principal(Cores.parse(corAtual))) else Color.White,
        )
    }
}

@Composable
fun SeletorCorLivre(inicial: String, aoEscolher: (String) -> Unit, aoCancelar: () -> Unit) {
    val hsv0 = remember { FloatArray(3).also { AColor.colorToHSV(Cores.parse(inicial), it) } }
    var h by remember { mutableFloatStateOf(hsv0[0]) }
    var s by remember { mutableFloatStateOf(hsv0[1]) }
    var v by remember { mutableFloatStateOf(hsv0[2]) }
    val corInt = AColor.HSVToColor(floatArrayOf(h, s, v))
    var hexTexto by remember { mutableStateOf(Cores.paraHex(corInt)) }

    fun deHsv() { hexTexto = Cores.paraHex(AColor.HSVToColor(floatArrayOf(h, s, v))) }

    AlertDialog(
        onDismissRequest = aoCancelar,
        title = { Text("Cor livre") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CartaoPostit(
                    Postit(numero = "12.345/2026", subtitulo = "Prévia da cor", tramite = "Assim fica o papel", cor = Cores.paraHex(corInt)),
                    pequeno = true,
                )
                Text("Matiz", style = MaterialTheme.typography.labelLarge)
                Box(
                    Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(
                        Brush.horizontalGradient((0..6).map { Color(AColor.HSVToColor(floatArrayOf(it * 60f, 1f, 1f))) }),
                    ),
                )
                Slider(h, { h = it; deHsv() }, valueRange = 0f..360f, colors = SliderDefaults.colors(thumbColor = Color(corInt)))
                Text("Intensidade", style = MaterialTheme.typography.labelLarge)
                Slider(s, { s = it; deHsv() })
                Text("Brilho", style = MaterialTheme.typography.labelLarge)
                Slider(v, { v = it; deHsv() })
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    hexTexto,
                    { novo ->
                        hexTexto = novo
                        val limpo = novo.trim().removePrefix("#")
                        if (limpo.length == 6 && limpo.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
                            val hsv = FloatArray(3)
                            AColor.colorToHSV(Cores.parse(limpo), hsv)
                            h = hsv[0]; s = hsv[1]; v = hsv[2]
                        }
                    },
                    label = { Text("Código (#rrggbb)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { aoEscolher(Cores.paraHex(corInt)) }) { Text("Usar esta cor") } },
        dismissButton = { TextButton(onClick = aoCancelar) { Text("Cancelar") } },
    )
}
