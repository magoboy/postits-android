package br.julio.postits.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import androidx.core.graphics.ColorUtils
import br.julio.postits.Cores
import br.julio.postits.Dados
import br.julio.postits.Fontes
import br.julio.postits.Postit
import br.julio.postits.Resumo
import br.julio.postits.Tinta
import kotlin.math.max
import kotlin.math.min

/**
 * Os quatro desenhos do widget de resumo (4x2), cada um num bitmap do tamanho do widget.
 * Junto com o desenho vêm as áreas de toque (abrir um post-it, criar um novo, abrir o app).
 */
object DesenhoResumo {
    enum class Visual(val nome: String, val explica: String) {
        MURAL("Mural de bolso", "Os post-its em miniatura, com a cor, as bandeirinhas e a etapa de cada um."),
        ESTEIRA("Esteira por etapa", "Quantos processos há em cada etapa do fluxo; os parados ficam com contorno vermelho."),
        PARADOS("Parados há mais tempo", "Os processos sem andar há mais tempo, com os dias em destaque."),
        PLACAR("Placar e destaque", "Abertos, parados e urgentes, e o post-it que mais precisa de atenção."),
    }

    sealed interface Acao {
        data class Editar(val id: String) : Acao
        data object Novo : Acao
        data object Abrir : Acao
    }

    class Zona(val area: RectF, val acao: Acao)
    class Resultado(val bitmap: Bitmap, val zonas: List<Zona>, val descricao: String)

    private const val CARTAO = 0xFFFBF7EE.toInt()
    private const val TINTA = 0xFF3B3A36.toInt()
    private const val NUMERO = 0xFF2B2A27.toInt()
    private const val VERMELHO = 0xFFC92A2A.toInt()
    private const val APAGADO = 0x553B3A36

    /** Pincel e medidas de um desenho: [u] px por dp e [s] a escala do conteúdo (1 = 320x160 dp). */
    private class Pincel(ctx: Context, val u: Float, val s: Float) {
        val caveat: Typeface = Fontes.caveat(ctx)
        val patrick: Typeface = Fontes.patrick(ctx)
        fun d(v: Float) = v * s * u
        fun texto(tf: Typeface, tamanho: Float, cor: Int) =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = d(tamanho); color = cor }
        val cheio = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val linha = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    }

    fun desenhar(ctx: Context, visual: Visual, d: Dados, v: Resumo.Visao, wDp: Int, hDp: Int): Resultado {
        val u = min(ctx.resources.displayMetrics.density, 3f)
        val s = (min(wDp / 320f, hDp / 160f)).coerceIn(0.7f, 1.5f)
        val w = max(1, (wDp * u).toInt())
        val h = max(1, (hDp * u).toInt())
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Pincel(ctx, u, s)

        // o cartão creme, com cantos redondos como os dos widgets do sistema
        val borda = 2f * u
        p.cheio.color = 0x22000000
        c.drawRoundRect(RectF(borda, borda * 2, w - borda, h - borda * 0.5f), 20 * u, 20 * u, p.cheio)
        p.cheio.color = CARTAO
        c.drawRoundRect(RectF(borda, borda, w - borda, h - borda * 1.5f), 20 * u, 20 * u, p.cheio)

        val area = RectF(borda + p.d(12f), borda + p.d(10f), w - borda - p.d(12f), h - borda * 1.5f - p.d(10f))
        val zonas = ArrayList<Zona>()
        if (v.todos.isEmpty()) {
            val tp = p.texto(p.patrick, 17f, TINTA).apply { textAlign = Paint.Align.CENTER }
            c.drawText("Nenhum post-it ainda.", area.centerX(), area.centerY() - p.d(4f), tp)
            tp.textSize = p.d(14f); tp.color = ColorUtils.setAlphaComponent(TINTA, 0xAA)
            c.drawText("Toque para criar o primeiro.", area.centerX(), area.centerY() + p.d(16f), tp)
            zonas += Zona(RectF(0f, 0f, w.toFloat(), h.toFloat()), Acao.Novo)
            return Resultado(bmp, zonas, "Resumo dos post-its: nenhum post-it ainda.")
        }
        val descricao = when (visual) {
            Visual.MURAL -> mural(c, p, d, v, area, zonas)
            Visual.ESTEIRA -> esteira(c, p, v, area)
            Visual.PARADOS -> parados(c, p, d, v, area, zonas)
            Visual.PLACAR -> placar(c, p, d, v, area, zonas)
        }
        return Resultado(bmp, zonas, descricao)
    }

    // ------------------------------------------------------------ A · mural de bolso

    private fun mural(c: Canvas, p: Pincel, d: Dados, v: Resumo.Visao, a: RectF, zonas: MutableList<Zona>): String {
        val gap = p.d(7f)
        val cols = if (a.width() / a.height() > 2.6f) 4 else 3
        val linhas = if (a.height() > p.d(200f)) 3 else 2
        val vagas = cols * linhas
        val mostrar = v.todos.take(vagas - 1) // a última vaga é do "+ novo" ou do "+N no app"
        val sobra = v.todos.size - mostrar.size
        val cw = (a.width() - gap * (cols - 1)) / cols
        val ch = (a.height() - gap * (linhas - 1)) / linhas
        fun celula(i: Int) = RectF(
            a.left + (i % cols) * (cw + gap), a.top + (i / cols) * (ch + gap),
            a.left + (i % cols) * (cw + gap) + cw, a.top + (i / cols) * (ch + gap) + ch,
        )
        mostrar.forEachIndexed { i, nota ->
            val r = celula(i)
            miniPostit(c, p, d, v, nota, r)
            zonas += Zona(r, Acao.Editar(nota.id))
        }
        // a última vaga: quantos faltam (abre o app) ou um post-it novo
        val r = celula(mostrar.size)
        p.linha.color = APAGADO; p.linha.strokeWidth = p.d(1.5f)
        p.linha.pathEffect = DashPathEffect(floatArrayOf(p.d(5f), p.d(4f)), 0f)
        c.drawRoundRect(r, p.d(4f), p.d(4f), p.linha)
        p.linha.pathEffect = null
        val tp = p.texto(p.patrick, 15f, TINTA).apply { textAlign = Paint.Align.CENTER }
        val rotulo = if (sobra > 0) "+$sobra no app" else "+ novo"
        c.drawText(rotulo, r.centerX(), r.centerY() + tp.textSize * 0.35f, tp)
        zonas += Zona(r, if (sobra > 0) Acao.Abrir else Acao.Novo)
        return "Resumo dos post-its, mural: " + mostrar.joinToString("; ") { descricaoCurta(v, it) }
    }

    private fun miniPostit(c: Canvas, p: Pincel, d: Dados, v: Resumo.Visao, nota: Postit, r: RectF) {
        val cor = Cores.parse(nota.cor)
        val tinta = Tinta.principal(cor)
        p.cheio.color = cor
        c.drawRoundRect(r, p.d(4f), p.d(4f), p.cheio)
        // bandeirinhas: abas na borda de cima, da direita para a esquerda
        val marcas = d.marcadoresDe(nota)
        marcas.take(3).forEachIndexed { i, m ->
            p.cheio.color = Cores.parse(m.cor)
            val x = r.right - p.d(9f) - i * p.d(11f)
            c.drawRoundRect(RectF(x - p.d(8f), r.top - p.d(2f), x, r.top + p.d(13f)), p.d(1.5f), p.d(1.5f), p.cheio)
        }
        val pad = p.d(7f)
        val larg = r.width() - 2 * pad - marcas.size.coerceAtMost(3) * p.d(11f) * 0.6f
        val tpNum = p.texto(p.caveat, 21f, if (tinta == Tinta.ESCURA) NUMERO else tinta)
        val numero = ajustar(nota.numero.ifBlank { "(sem número)" }, tpNum, larg, Resumo.numeroCurto(nota.numero))
        val alturaUtil = r.height()
        val yNum = r.top + pad + tpNum.textSize * 0.8f
        c.drawText(numero, r.left + pad, yNum, tpNum)

        val tp = p.texto(p.patrick, 13f, tinta)
        val etapa = nota.etapas.getOrNull(nota.atualSeguro) ?: "Sem etapa"
        val dias = v.dias(nota)
        val yLin = yNum + tp.textSize * 1.25f
        if (yLin < r.top + alturaUtil - p.d(10f)) {
            val sufixo = " · " + Resumo.diasTexto(dias)
            val etapaCabe = TextUtils.ellipsize(etapa, tp, r.width() - 2 * pad - tp.measureText(sufixo), TextUtils.TruncateAt.END)
            c.drawText(etapaCabe.toString(), r.left + pad, yLin, tp)
            if (v.parado(nota)) tp.color = VERMELHO
            c.drawText(sufixo, r.left + pad + tp.measureText(etapaCabe.toString()), yLin, tp)
        }
        val yPontos = r.bottom - pad - p.d(3f)
        if (yPontos > yLin + p.d(6f)) pontos(c, p, nota, r.left + pad, yPontos, r.width() - 2 * pad, tinta)
    }

    /** A linha do tempo em miniatura: feitas cheias, a atual em vermelho, as futuras apagadas. */
    private fun pontos(c: Canvas, p: Pincel, nota: Postit, x0: Float, y: Float, largura: Float, tinta: Int) {
        val n = nota.etapas.size
        if (n == 0) return
        val raio = p.d(3.2f)
        val passo = min(p.d(10f), (largura - 2 * raio) / max(1, n - 1))
        for (i in 0 until n) {
            val x = x0 + raio + i * passo
            val atual = i == nota.atualSeguro
            p.cheio.color = when {
                atual -> 0xFFE03131.toInt()
                i < nota.atualSeguro -> tinta
                else -> ColorUtils.setAlphaComponent(tinta, 0x40)
            }
            if (atual) {
                p.cheio.color = 0x40E03131
                c.drawCircle(x, y, raio + p.d(2f), p.cheio)
                p.cheio.color = 0xFFE03131.toInt()
            }
            c.drawCircle(x, y, raio, p.cheio)
        }
    }

    // ------------------------------------------------------------ B · esteira por etapa

    private fun esteira(c: Canvas, p: Pincel, v: Resumo.Visao, a: RectF): String {
        val tp = p.texto(p.patrick, 15f, TINTA)
        val yTopo = a.top + tp.textSize * 0.85f
        val cabeca = "${v.abertos.size} em andamento · ${v.concluidos} no fim"
        c.drawText(TextUtils.ellipsize(cabeca, tp, a.width() * 0.66f, TextUtils.TruncateAt.END).toString(), a.left, yTopo, tp)
        val nParados = v.parados.size
        tp.textAlign = Paint.Align.RIGHT
        tp.color = if (nParados > 0) VERMELHO else ColorUtils.setAlphaComponent(TINTA, 0x99)
        c.drawText(if (nParados == 0) "nenhum parado" else if (nParados == 1) "1 parado" else "$nParados parados", a.right, yTopo, tp)

        val cols = v.colunas
        val gap = p.d(7f)
        val cw = (a.width() - gap * (cols.size - 1)) / max(1, cols.size)
        val tpNome = p.texto(p.patrick, 12.5f, TINTA).apply { textAlign = Paint.Align.CENTER }
        val tpConta = p.texto(p.caveat, 27f, NUMERO).apply { textAlign = Paint.Align.CENTER }
        val base = a.bottom - p.d(3f)
        val yNome = base - p.d(5f)
        val yConta = yNome - tpNome.textSize * 1.15f
        val topoFichas = yTopo + p.d(10f)
        val fundoFichas = yConta - tpConta.textSize * 0.85f
        val fichaGap = p.d(3f)
        val maior = max(3, cols.maxOf { it.postits.size })
        val fichaH = ((fundoFichas - topoFichas + fichaGap) / maior - fichaGap).coerceIn(p.d(10f), p.d(24f))
        val cabem = max(1, ((fundoFichas - topoFichas + fichaGap) / (fichaH + fichaGap)).toInt())
        // com ficha alta, o número curto do processo vai escrito nela
        val tpFicha = p.texto(p.patrick, 11f, TINTA).apply { textAlign = Paint.Align.CENTER }
        val escreve = fichaH >= tpFicha.textSize * 1.35f

        cols.forEachIndexed { i, col ->
            val x = a.left + i * (cw + gap)
            val cx = x + cw / 2
            val alfa = if (col.fim) 0x88 else 0xFF
            tpNome.color = ColorUtils.setAlphaComponent(TINTA, alfa)
            tpConta.color = ColorUtils.setAlphaComponent(NUMERO, alfa)
            c.drawText(TextUtils.ellipsize(col.nome, tpNome, cw, TextUtils.TruncateAt.END).toString(), cx, yNome, tpNome)
            c.drawText(col.postits.size.toString(), cx, yConta, tpConta)
            // uma ficha por post-it, na cor dele, empilhadas de baixo para cima
            val fichas = col.postits.take(cabem)
            fichas.forEachIndexed { k, nota ->
                val y2 = fundoFichas - k * (fichaH + fichaGap)
                val margem = if (escreve) 0.05f else 0.12f
                val r = RectF(x + cw * margem, y2 - fichaH, x + cw * (1 - margem), y2)
                p.cheio.color = ColorUtils.setAlphaComponent(Cores.parse(nota.cor), alfa)
                c.drawRoundRect(r, p.d(2f), p.d(2f), p.cheio)
                if (v.parado(nota)) {
                    p.linha.color = VERMELHO; p.linha.strokeWidth = p.d(2f)
                    c.drawRoundRect(r, p.d(2f), p.d(2f), p.linha)
                }
                if (escreve) {
                    val cor = Cores.parse(nota.cor)
                    tpFicha.color = ColorUtils.setAlphaComponent(Tinta.principal(cor), alfa)
                    val curto = Resumo.numeroCurto(nota.numero).ifBlank { nota.subtitulo }
                    val rotulo = if (tpFicha.measureText(curto) <= r.width() - p.d(4f)) curto else Resumo.numeroSemAno(curto)
                    c.drawText(TextUtils.ellipsize(rotulo, tpFicha, r.width() - p.d(4f), TextUtils.TruncateAt.END).toString(),
                        r.centerX(), r.centerY() + tpFicha.textSize * 0.33f, tpFicha)
                }
            }
        }
        p.cheio.color = 0x333B3A36
        c.drawRect(a.left, base, a.right, base + p.d(1.5f), p.cheio)
        return "Resumo dos post-its por etapa: " + cols.joinToString("; ") { "${it.nome}, ${it.postits.size}" } +
            ". ${v.abertos.size} em andamento, ${v.parados.size} parados."
    }

    // ------------------------------------------------------------ C · parados há mais tempo

    private fun parados(c: Canvas, p: Pincel, d: Dados, v: Resumo.Visao, a: RectF, zonas: MutableList<Zona>): String {
        val tp = p.texto(p.patrick, 15f, TINTA)
        val yTopo = a.top + tp.textSize * 0.85f
        c.drawText("Parados há mais tempo", a.left, yTopo, tp)
        tp.textAlign = Paint.Align.RIGHT
        c.drawText(if (v.abertos.size == 1) "1 aberto" else "${v.abertos.size} abertos", a.right, yTopo, tp)

        val topo = yTopo + p.d(7f)
        val gap = p.d(5f)
        val alturaLinha = p.d(28f)
        // linhas de 28 dp, que encolhem até 23 dp para caber mais uma
        val cabem = max(1, ((a.bottom - topo + gap) / (p.d(23f) + gap)).toInt())
        val lista = v.maisParados.take(cabem)
        if (lista.isEmpty()) {
            val t = p.texto(p.patrick, 16f, TINTA).apply { textAlign = Paint.Align.CENTER }
            c.drawText("Tudo concluído.", a.centerX(), (topo + a.bottom) / 2 + p.d(5f), t)
            return "Resumo dos post-its: nenhum processo em aberto."
        }
        val h = min(alturaLinha, (a.bottom - topo - gap * (lista.size - 1)) / lista.size)
        lista.forEachIndexed { i, nota ->
            val r = RectF(a.left, topo + i * (h + gap), a.right, topo + i * (h + gap) + h)
            val cor = Cores.parse(nota.cor)
            val tinta = Tinta.principal(cor)
            p.cheio.color = cor
            c.drawRoundRect(r, p.d(4f), p.d(4f), p.cheio)
            var x = r.left + p.d(9f)
            d.marcadoresDe(nota).firstOrNull()?.let { m ->
                p.cheio.color = Cores.parse(m.cor)
                c.drawRect(x, r.centerY() - h * 0.32f, x + p.d(4.5f), r.centerY() + h * 0.32f, p.cheio)
                x += p.d(11f)
            }
            // a pílula dos dias, à direita
            val dias = v.dias(nota)
            val tpDias = p.texto(p.patrick, 14f, if (v.parado(nota)) 0xFFFFFFFF.toInt() else TINTA)
            val txtDias = Resumo.diasTexto(dias)
            val pw = tpDias.measureText(txtDias) + p.d(16f)
            val pilula = RectF(r.right - p.d(6f) - pw, r.centerY() - h * 0.33f, r.right - p.d(6f), r.centerY() + h * 0.33f)
            p.cheio.color = if (v.parado(nota)) VERMELHO else 0x223B3A36
            c.drawRoundRect(pilula, pilula.height() / 2, pilula.height() / 2, p.cheio)
            tpDias.textAlign = Paint.Align.CENTER
            c.drawText(txtDias, pilula.centerX(), pilula.centerY() + tpDias.textSize * 0.33f, tpDias)
            // etapa, antes da pílula
            val tpEtapa = p.texto(p.patrick, 13f, tinta).apply { textAlign = Paint.Align.RIGHT }
            val etapa = nota.etapas.getOrNull(nota.atualSeguro) ?: ""
            val espacoEtapa = min(tpEtapa.measureText(etapa), r.width() * 0.3f)
            val etapaCabe = TextUtils.ellipsize(etapa, tpEtapa, espacoEtapa, TextUtils.TruncateAt.END).toString()
            c.drawText(etapaCabe, pilula.left - p.d(8f), r.centerY() + tpEtapa.textSize * 0.33f, tpEtapa)
            // número, no espaço que sobra
            val tpNum = p.texto(p.caveat, min(22f, h / (p.s * p.u) * 0.8f), if (tinta == Tinta.ESCURA) NUMERO else tinta)
            val larg = pilula.left - p.d(14f) - espacoEtapa - x
            c.drawText(ajustar(nota.numero.ifBlank { "(sem número)" }, tpNum, larg, Resumo.numeroCurto(nota.numero)),
                x, r.centerY() + tpNum.textSize * 0.32f, tpNum)
            zonas += Zona(r, Acao.Editar(nota.id))
        }
        return "Parados há mais tempo: " + lista.joinToString("; ") { descricaoCurta(v, it) }
    }

    // ------------------------------------------------------------ D · placar e destaque

    private fun placar(c: Canvas, p: Pincel, d: Dados, v: Resumo.Visao, a: RectF, zonas: MutableList<Zona>): String {
        val esquerda = a.width() * 0.44f
        val linhas = listOf(
            Triple(v.abertos.size, "em andamento", NUMERO),
            Triple(v.parados.size, if (v.parados.size == 1) "parado +7 d" else "parados +7 d", VERMELHO),
            Triple(v.urgentes.size, if (v.urgentes.size == 1) "urgente" else "urgentes", 0xFFE03131.toInt()),
        )
        val tpN = p.texto(p.caveat, 36f, NUMERO)
        val tpR = p.texto(p.patrick, 14.5f, TINTA)
        val passo = a.height() / 3
        linhas.forEachIndexed { i, (n, rotulo, cor) ->
            val y = a.top + passo * i + passo * 0.5f + tpN.textSize * 0.3f
            tpN.color = if (n == 0) APAGADO else cor
            c.drawText(n.toString(), a.left, y, tpN)
            val xr = a.left + tpN.measureText(n.toString()) + p.d(6f)
            c.drawText(TextUtils.ellipsize(rotulo, tpR, esquerda - (xr - a.left), TextUtils.TruncateAt.END).toString(), xr, y, tpR)
        }

        val r = RectF(a.left + esquerda + p.d(6f), a.top, a.right, a.bottom)
        val nota = v.destaque
        if (nota == null) {
            p.cheio.color = 0xFFC8EC9C.toInt()
            c.drawRoundRect(r, p.d(4f), p.d(4f), p.cheio)
            val t = p.texto(p.caveat, 26f, NUMERO).apply { textAlign = Paint.Align.CENTER }
            c.drawText("Tudo em dia", r.centerX(), r.centerY() + p.d(8f), t)
            zonas += Zona(r, Acao.Abrir)
            return "Placar: nenhum processo em aberto."
        }
        val cor = Cores.parse(nota.cor)
        val tinta = Tinta.principal(cor)
        c.save()
        c.rotate(1.5f, r.centerX(), r.centerY())
        p.cheio.color = 0x22000000
        c.drawRect(r.left + p.d(1.5f), r.top + p.d(2.5f), r.right + p.d(1.5f), r.bottom + p.d(2.5f), p.cheio)
        p.cheio.color = cor
        c.drawRect(r, p.cheio)
        d.marcadoresDe(nota).take(3).forEachIndexed { i, m ->
            p.cheio.color = Cores.parse(m.cor)
            val x = r.right - p.d(10f) - i * p.d(12f)
            c.drawRoundRect(RectF(x - p.d(9f), r.top - p.d(3f), x, r.top + p.d(17f)), p.d(1.5f), p.d(1.5f), p.cheio)
        }
        val pad = p.d(10f)
        val larg = r.width() - 2 * pad
        var y = r.top + pad + p.d(10f)
        val tpPeq = p.texto(p.patrick, 12.5f, Tinta.secundaria(cor))
        c.drawText(if (Resumo.urgente(d, nota)) "Urgente" else "Precisa de atenção", r.left + pad, y, tpPeq)
        val tpNum = p.texto(p.caveat, 27f, if (tinta == Tinta.ESCURA) NUMERO else tinta)
        y += tpNum.textSize * 0.95f
        c.drawText(ajustar(nota.numero.ifBlank { "(sem número)" }, tpNum, larg - p.d(20f), Resumo.numeroCurto(nota.numero)), r.left + pad, y, tpNum)
        val tp = p.texto(p.patrick, 14f, tinta)
        if (nota.subtitulo.isNotBlank() && y + tp.textSize * 2.6f < r.bottom - pad) {
            y += tp.textSize * 1.25f
            c.drawText(TextUtils.ellipsize(nota.subtitulo, tp, larg, TextUtils.TruncateAt.END).toString(), r.left + pad, y, tp)
        }
        y += tp.textSize * 1.25f
        val etapa = nota.etapas.getOrNull(nota.atualSeguro)
        val dias = v.dias(nota)
        val linha = listOfNotNull(etapa, if (dias == 0) "mudou hoje" else Resumo.diasTexto(dias, longo = true)).joinToString(" · ")
        if (v.parado(nota)) tp.color = VERMELHO
        c.drawText(TextUtils.ellipsize(linha, tp, larg, TextUtils.TruncateAt.END).toString(), r.left + pad, y, tp)
        val yPontos = r.bottom - pad
        val livre = yPontos - p.d(14f) - (y + tp.textSize * 0.6f)
        if (nota.tramite.isNotBlank() && livre > tp.textSize * 1.3f) {
            tp.color = tinta
            val seta = "→ "
            val linhas = max(1, (livre / (tp.textSize * 1.2f)).toInt())
            val texto = SpannableString(seta + nota.tramite).apply {
                setSpan(ForegroundColorSpan(0xFFD9480F.toInt()), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            val lay = StaticLayout.Builder.obtain(texto, 0, texto.length, tp, larg.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1f).setIncludePad(false)
                .setMaxLines(linhas).setEllipsize(TextUtils.TruncateAt.END).build()
            c.save()
            c.translate(r.left + pad, y + tp.textSize * 0.6f)
            lay.draw(c)
            c.restore()
        }
        if (yPontos > y + p.d(8f)) pontos(c, p, nota, r.left + pad, yPontos, larg, tinta)
        c.restore()
        zonas += Zona(r, Acao.Editar(nota.id))
        return "Placar: ${v.abertos.size} em andamento, ${v.parados.size} parados, ${v.urgentes.size} urgentes. " +
            "Precisa de atenção: " + descricaoCurta(v, nota)
    }

    // ------------------------------------------------------------ ajudantes

    /**
     * O texto inteiro se couber; senão a forma curta; senão a curta com a letra até 30% menor;
     * só então com reticências. Pode diminuir o [tp].
     */
    private fun ajustar(texto: String, tp: TextPaint, largura: Float, curto: String): String {
        if (tp.measureText(texto) <= largura) return texto
        if (tp.measureText(curto) <= largura) return curto
        tp.textSize = max(tp.textSize * 0.7f, tp.textSize * largura / tp.measureText(curto))
        if (tp.measureText(curto) <= largura) return curto
        val semAno = Resumo.numeroSemAno(curto)
        if (tp.measureText(semAno) <= largura) return semAno
        return TextUtils.ellipsize(curto, tp, max(0f, largura), TextUtils.TruncateAt.END).toString()
    }

    private fun descricaoCurta(v: Resumo.Visao, n: Postit): String {
        val etapa = n.etapas.getOrNull(n.atualSeguro)?.let { ", etapa $it" }.orEmpty()
        val dias = v.dias(n)
        return "processo ${n.numero}$etapa, " + if (dias == 0) "mudou hoje" else Resumo.diasTexto(dias, longo = true)
    }
}
