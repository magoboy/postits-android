package br.julio.postits.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import br.julio.postits.Fontes
import br.julio.postits.Cores
import br.julio.postits.Papel
import br.julio.postits.Bandeiras
import br.julio.postits.Repositorio
import br.julio.postits.etapa
import br.julio.postits.LinhaDoTempo
import br.julio.postits.Postit
import br.julio.postits.R
import br.julio.postits.Tinta
import br.julio.postits.dataCurta
import kotlin.math.ceil
import kotlin.math.max

/**
 * O Android monta os widgets num contexto restrito que ignora fontes embutidas
 * (android:fontFamily="@font/…" é descartado, no XML e no Glance). Por isso o texto
 * dos widgets é desenhado aqui, com Caveat e Patrick Hand, como imagem nítida na
 * densidade da tela.
 */
object Desenho {

    class Estilo(
        val numeroSp: Float, val dataSp: Float, val subSp: Float, val tramiteSp: Float,
        val subLinhas: Int, val tramiteLinhas: Int,
    )

    val LISTA = Estilo(23f, 14f, 15f, 16f, subLinhas = 1, tramiteLinhas = 2)
    val LISTA_PEQUENA = Estilo(20f, 0f, 0f, 14f, subLinhas = 0, tramiteLinhas = 2)
    val UNICO = Estilo(27f, 14.5f, 15.5f, 17f, subLinhas = 2, tramiteLinhas = 6)
    val UNICO_PEQUENO = Estilo(23f, 0f, 0f, 15.5f, subLinhas = 0, tramiteLinhas = 4)

    private class Medidas(val u: Float, val sp: Float) {
        fun dp(v: Float) = v * u
        fun sp(v: Float) = v * sp
    }

    private fun medidas(ctx: Context): Medidas {
        val dm = ctx.resources.displayMetrics
        return Medidas(dm.density, dm.density * ctx.resources.configuration.fontScale.coerceIn(0.85f, 1.3f))
    }

    private fun layout(texto: CharSequence, tp: TextPaint, largura: Int, linhas: Int): StaticLayout =
        StaticLayout.Builder.obtain(texto, 0, texto.length, tp, max(1, largura))
            .setMaxLines(linhas)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.0f)
            .build()

    /**
     * Desenha um processo (número, data, subtítulo, linha do tempo, trâmite).
     * [alturaMaxPx] > 0 faz o desenho caber, abrindo mão de partes menos importantes.
     */
    fun processo(
        ctx: Context, p: Postit, larguraPx: Int, estilo: Estilo, tinta: Int, sec: Int,
        separador: Boolean, alturaMaxPx: Int = 0, bandeiras: List<Int> = emptyList(),
    ): Bitmap {
        val m = medidas(ctx)
        val w = max(1, larguraPx)
        val caveat = Fontes.caveat(ctx)
        val patrick = Fontes.patrick(ctx)

        val tpNum = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = caveat; textSize = m.sp(estilo.numeroSp); color = tinta }
        val tpData = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = patrick; textSize = m.sp(estilo.dataSp); color = sec }
        val tpSub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = patrick; textSize = m.sp(estilo.subSp); color = sec }
        val tpTram = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = patrick; textSize = m.sp(estilo.tramiteSp); color = tinta }

        val data = if (estilo.dataSp > 0f) dataCurta(p.data) else ""
        val larguraBandeiras = if (bandeiras.isEmpty()) 0f else bandeiras.size * m.dp(15f) + m.dp(4f)
        val larguraData = (if (data.isEmpty()) 0f else tpData.measureText(data) + m.dp(8f)) + larguraBandeiras
        val numero = TextUtils.ellipsize(
            p.numero.ifBlank { "(sem número)" }, tpNum, w - larguraData, TextUtils.TruncateAt.END,
        ).toString()
        val fmNum = tpNum.fontMetrics
        val altNum = ceil(fmNum.descent - fmNum.ascent).toInt()

        val recuoSeta = m.dp(20f)
        val larguraTram = (w - recuoSeta).toInt()
        val altSep = if (separador) m.dp(12f) else m.dp(4f)
        val altLinha = m.dp(LinhaDoTempo.ALTURA_DP + 5f)

        // Vai abrindo mão do menos importante até caber.
        var subLinhas = if (p.subtitulo.isBlank()) 0 else estilo.subLinhas
        var comLinha = estilo.subLinhas > 0 && p.etapas.isNotEmpty()
        var tramLinhas = estilo.tramiteLinhas
        fun montar(): Triple<StaticLayout?, StaticLayout, Int> {
            val sub = if (subLinhas > 0) layout(p.subtitulo, tpSub, w, subLinhas) else null
            val tram = layout(p.tramite.ifBlank { "—" }, tpTram, larguraTram, tramLinhas)
            val total = m.dp(2f) + altNum + (sub?.height ?: 0) +
                (if (comLinha) altLinha else m.dp(2f)) + tram.height + altSep
            return Triple(sub, tram, ceil(total).toInt())
        }
        var (sub, tram, altura) = montar()
        if (alturaMaxPx > 0) {
            while (altura > alturaMaxPx) {
                when {
                    tramLinhas > 3 -> tramLinhas--
                    subLinhas > 1 -> subLinhas--
                    comLinha -> comLinha = false
                    subLinhas > 0 -> subLinhas = 0
                    tramLinhas > 1 -> tramLinhas--
                    else -> break
                }
                val r = montar(); sub = r.first; tram = r.second; altura = r.third
            }
        }

        val bmp = Bitmap.createBitmap(w, max(1, altura), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        var y = m.dp(2f)

        // número + data (mesma linha de base)
        val base = y - fmNum.ascent
        c.drawText(numero, 0f, base, tpNum)
        var xDireita = w.toFloat()
        if (data.isNotEmpty()) {
            tpData.textAlign = Paint.Align.RIGHT
            c.drawText(data, w.toFloat(), base, tpData)
            xDireita -= tpData.measureText(data) + m.dp(7f)
        }
        Bandeiras.pontas(c, xDireita, y + altNum * 0.5f, bandeiras, m.u)
        y += altNum

        sub?.let { c.save(); c.translate(0f, y - m.dp(2f)); it.draw(c); c.restore(); y += it.height - m.dp(2f) }

        if (comLinha) {
            y += m.dp(4f)
            c.save(); c.translate(0f, y)
            LinhaDoTempo.desenhar(c, ctx, w.toFloat(), p.etapas, p.atualSeguro, m.u, tinta, sec)
            c.restore()
            y += m.dp(LinhaDoTempo.ALTURA_DP + 1f)
        } else {
            y += m.dp(2f)
        }

        // seta laranja + trâmite
        val seta = ContextCompat.getDrawable(ctx, R.drawable.seta)!!.mutate()
        val tamSeta = (tpTram.textSize * 0.95f).toInt()
        val primeiraLinhaMeio = y + (tram.getLineTop(0) + tram.getLineBottom(0)) / 2f
        seta.setBounds(0, (primeiraLinhaMeio - tamSeta / 2f).toInt(), tamSeta, (primeiraLinhaMeio + tamSeta / 2f).toInt())
        seta.draw(c)
        c.save(); c.translate(recuoSeta, y); tram.draw(c); c.restore()
        y += tram.height

        if (separador) {
            val yy = y + m.dp(7f)
            c.drawLine(0f, yy, w.toFloat(), yy, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorUtils.setAlphaComponent(sec, 128)
                strokeWidth = m.dp(1.3f)
                pathEffect = DashPathEffect(floatArrayOf(m.dp(5f), m.dp(4f)), 0f)
            })
        }
        return bmp
    }

    /** Título manuscrito (Caveat), p. ex. “Processos”. */
    fun titulo(ctx: Context, texto: String, sp: Float, cor: Int = Tinta.ESCURA, larguraMaxPx: Int = 0): Bitmap {
        val m = medidas(ctx)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fontes.caveat(ctx); textSize = m.sp(sp); color = cor }
        // Em widget estreito, diminui um pouco a letra antes de cortar com reticências.
        if (larguraMaxPx > 0) {
            val cabe = larguraMaxPx / tp.measureText(texto)
            if (cabe < 1f) tp.textSize *= cabe.coerceAtLeast(0.75f)
        }
        val t = if (larguraMaxPx > 0) TextUtils.ellipsize(texto, tp, larguraMaxPx.toFloat(), TextUtils.TruncateAt.END).toString() else texto
        val fm = tp.fontMetrics
        val bmp = Bitmap.createBitmap(
            max(1, ceil(tp.measureText(t) + m.dp(2f)).toInt()), max(1, ceil(fm.descent - fm.ascent).toInt()),
            Bitmap.Config.ARGB_8888,
        )
        Canvas(bmp).drawText(t, 0f, -fm.ascent, tp)
        return bmp
    }

    /** Texto simples em Patrick Hand (mensagens do widget). */
    fun texto(ctx: Context, texto: String, sp: Float, cor: Int, larguraPx: Int, linhas: Int = 4): Bitmap {
        val m = medidas(ctx)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fontes.patrick(ctx); textSize = m.sp(sp); color = cor }
        val l = layout(texto, tp, larguraPx, linhas)
        val bmp = Bitmap.createBitmap(max(1, larguraPx), max(1, l.height), Bitmap.Config.ARGB_8888)
        l.draw(Canvas(bmp))
        return bmp
    }

    /** Número e etapa em destaque. A descrição acessível mantém o trâmite completo. */
    fun etapa(ctx: Context, p: Postit, largura: Int, tinta: Int): Bitmap {
        val m = medidas(ctx)
        val numero = texto(ctx, p.numero.ifBlank { "(sem número)" }, 15f, tinta, largura, 1)
        val nome = titulo(ctx, p.etapa(), 27f, tinta, largura)
        val bmp = Bitmap.createBitmap(largura, numero.height + nome.height + m.dp(6f).toInt(),
            Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply {
            drawBitmap(numero, 0f, 0f, null)
            drawBitmap(nome, 0f, numero.height.toFloat(), null)
        }
        return bmp
    }

    fun mini(ctx: Context, p: Postit, largura: Int): Bitmap {
        val u = medidas(ctx).u
        val cor = Cores.parse(p.cor)
        val tinta = Tinta.principal(cor)
        val margem = 13 * u
        val cartao = processo(ctx, p, max(1, (largura - 2 * margem).toInt()),
            LISTA_PEQUENA, tinta, tinta, separador = false, bandeiras = coresMarcadores(ctx, p))
        val h = cartao.height + (38 * u).toInt()
        val bmp = Bitmap.createBitmap(largura, h, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply {
            Papel.desenhar(this, largura.toFloat(), h.toFloat(), cor, u)
            drawBitmap(cartao, margem, 21 * u, null)
        }
        return bmp
    }

    /** Cores das bandeirinhas coladas no post-it, na ordem da lista de marcadores. */
    fun coresMarcadores(ctx: Context, p: Postit): List<Int> =
        if (p.marcadores.isEmpty()) emptyList()
        else Repositorio.dados(ctx).marcadoresDe(p).map { Cores.parse(it.cor) }

    /** Texto lido pelo leitor de tela no lugar da imagem. */
    fun descricao(ctx: Context, p: Postit): String = buildString {
        append("Processo ").append(p.numero)
        if (p.subtitulo.isNotBlank()) append(", ").append(p.subtitulo)
        val marcas = if (p.marcadores.isEmpty()) emptyList() else Repositorio.dados(ctx).marcadoresDe(p)
        if (marcas.isNotEmpty()) append(". Marcadores: ").append(marcas.joinToString { it.nome })
        p.etapas.getOrNull(p.atualSeguro)?.let { append(". Etapa atual: ").append(it) }
        if (p.tramite.isNotBlank()) append(". Trâmite: ").append(p.tramite)
        append(". Atualizado em ").append(dataCurta(p.data))
    }
}
