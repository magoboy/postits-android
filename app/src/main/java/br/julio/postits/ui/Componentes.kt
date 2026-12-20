package br.julio.postits.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import br.julio.postits.etapa
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import br.julio.postits.Cores
import br.julio.postits.Marcador
import br.julio.postits.LinhaDoTempo
import br.julio.postits.Papel
import br.julio.postits.Postit
import br.julio.postits.R
import br.julio.postits.dataCurta
import br.julio.postits.Tinta as TintaPapel

/** Fundo de post-it desenhado com o mesmo código do widget. */
@Composable
fun PapelPostit(corArgb: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .drawBehind {
                drawIntoCanvas { Papel.desenhar(it.nativeCanvas, size.width, size.height, corArgb, density) }
            }
            .padding(start = 19.dp, top = 25.dp, end = 19.dp, bottom = 22.dp),
    ) { content() }
}

/** [aoTocar]: tocar numa bolinha marca aquela etapa como a atual (como no computador). */
@Composable
fun LinhaDoTempoView(
    etapas: List<String>, atual: Int, tinta: Int, sec: Int, modifier: Modifier = Modifier,
    destaque: Int = TintaPapel.LARANJA, aoTocar: ((Int) -> Unit)? = null,
) {
    if (etapas.isEmpty()) return
    val ctx = LocalContext.current
    val toque = if (aoTocar == null) Modifier else Modifier.pointerInput(etapas, aoTocar) {
        detectTapGestures { o -> aoTocar(LinhaDoTempo.indice(o.x, size.width.toFloat(), etapas.size, density)) }
    }
    Canvas(modifier.fillMaxWidth().height(LinhaDoTempo.ALTURA_DP.dp).then(toque).semantics {
        contentDescription = (etapas.getOrNull(atual)?.let { "Etapa atual: $it" } ?: "Sem etapa atual") +
            if (aoTocar != null) ". Toque numa bolinha para mudar a etapa." else ""
    }) {
        drawIntoCanvas {
            LinhaDoTempo.desenhar(it.nativeCanvas, ctx, size.width, etapas, atual, density, tinta, sec, destaque = destaque)
        }
    }
}

/** Papel do post-it com a tinta certa para a cor dele (clara em papel escuro). */
@Composable
fun Superficie(cor: Int, modifier: Modifier, content: @Composable (Color, Color, Color) -> Unit) {
    PapelPostit(cor, modifier) {
        val escuro = TintaPapel.papelEscuro(cor)
        content(Color(TintaPapel.principal(cor)), Color(TintaPapel.secundaria(cor)),
            if (escuro) Color(0xFFFFC095) else Laranja)
    }
}

enum class Cartao { LISTA, MURAL, COLUNA, TEMPO }

/** Espaço à direita que um cartão com bandeirinhas com nome precisa. */
val ESPACO_BANDEIRAS = 84.dp

/**
 * [marcadores]: bandeirinhas coladas saindo da beirada direita do papel. Com
 * [nomesNasBandeiras] elas mostram o nome e o cartão encolhe para caber
 * ([ESPACO_BANDEIRAS]); sem, só as pontinhas coloridas.
 * [aoMarcarEtapa]: tocar numa bolinha da linha do tempo marca a etapa.
 */
@Composable
fun CartaoPostit(
    p: Postit, modifier: Modifier = Modifier, pequeno: Boolean = false,
    tipo: Cartao = Cartao.LISTA, idade: String = "", selo: Color = Laranja,
    marcadores: List<Marcador> = emptyList(), nomesNasBandeiras: Boolean = false,
    aoMarcarEtapa: ((Int) -> Unit)? = null,
) {
    val mini = pequeno || tipo == Cartao.MURAL || tipo == Cartao.COLUNA
    val completo = !mini && tipo == Cartao.LISTA
    val nomes = nomesNasBandeiras && marcadores.isNotEmpty()
    Box(modifier.fillMaxWidth().padding(end = if (nomes) ESPACO_BANDEIRAS else 0.dp)) {
        CartaoPapel(p, mini, completo, tipo, pequeno, idade, selo, aoMarcarEtapa)
        Bandeirinhas(marcadores, nomes, Modifier.align(Alignment.TopEnd), topo = if (mini) 40.dp else 58.dp)
    }
}

@Composable
private fun CartaoPapel(
    p: Postit, mini: Boolean, completo: Boolean, tipo: Cartao, pequeno: Boolean, idade: String, selo: Color,
    aoMarcarEtapa: ((Int) -> Unit)?,
) {
    Superficie(Cores.parse(p.cor), Modifier.fillMaxWidth()) { tinta, sec, destaque ->
        Column(Modifier.fillMaxWidth().heightIn(min = if (mini) 94.dp else 0.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    p.numero.ifBlank { "(sem número)" },
                    fontFamily = Caveat, fontWeight = FontWeight.Bold, fontSize = if (mini) 22.sp else 28.sp,
                    lineHeight = if (mini) 25.sp else 31.sp,
                    color = tinta, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                if (completo) Text(dataCurta(p.data), fontFamily = PatrickHand, fontSize = 15.sp, color = sec)
                if (tipo == Cartao.TEMPO) Text(idade, color = Color.White, fontSize = 15.sp,
                    modifier = Modifier.background(selo, CircleShape).padding(horizontal = 10.dp, vertical = 2.dp))
            }
            if (tipo == Cartao.MURAL) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.size(8.dp).background(destaque, CircleShape))
                    Text(p.etapa(), Modifier.padding(start = 5.dp), color = tinta, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            } else if (!pequeno) {
                val sub = if (tipo == Cartao.TEMPO) listOf(p.subtitulo, p.etapa())
                    .filter { it.isNotBlank() }.joinToString(" · ") else p.subtitulo
                if (sub.isNotBlank()) Text(
                    sub, fontFamily = PatrickHand, fontSize = 16.sp, color = sec, lineHeight = 19.sp,
                    maxLines = if (mini) 1 else 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (completo && p.etapas.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                LinhaDoTempoView(p.etapas, p.atualSeguro, tinta.toArgb(), sec.toArgb(), destaque = destaque.toArgb(),
                    aoTocar = aoMarcarEtapa)
            }
            Spacer(Modifier.height(4.dp))
            Tramite(p.tramite, tinta, destaque, if (mini) 2 else Int.MAX_VALUE)
        }
    }
}

@Composable
fun Tramite(texto: String, tinta: Color, destaque: Color = Laranja, linhas: Int = Int.MAX_VALUE) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Image(
            painterResource(R.drawable.seta), contentDescription = null,
            colorFilter = ColorFilter.tint(destaque),
            modifier = Modifier.padding(top = 4.dp).size(16.dp),
        )
        Text(
            texto.ifBlank { "—" }, fontFamily = PatrickHand, fontSize = 17.sp, lineHeight = 21.sp, color = tinta,
            maxLines = linhas, overflow = TextOverflow.Ellipsis,
        )
    }
}
