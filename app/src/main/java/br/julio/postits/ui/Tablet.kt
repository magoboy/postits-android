package br.julio.postits.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.julio.postits.Cores

/** Lado direito do tablet quando nenhum post-it está aberto. */
@Composable
fun PainelVazio(semPostits: Boolean) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            PapelPostit(Cores.parse(Cores.AMARELO), Modifier.width(220.dp).rotate(-2f)) {
                Text(
                    if (semPostits) "Toque em “Novo post-it” para começar."
                    else "Toque num post-it da lista para editar aqui.",
                    fontFamily = PatrickHand, fontSize = 20.sp, lineHeight = 24.sp, color = Tinta,
                )
            }
            Text(
                "As mudanças são gravadas sozinhas, como no computador.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
