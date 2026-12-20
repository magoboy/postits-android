package br.julio.postits

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Cores fixas do desenho. */
object Tinta {
    const val ESCURA = 0xFF2B2414.toInt()      // #2b2414
    const val SECUNDARIA = 0xFF6B5D2E.toInt()  // #6b5d2e
    const val LARANJA = 0xFFD9480F.toInt()     // #d9480f
    private const val CLARA = 0xFFFFF8E6.toInt()
    private const val CLARA_SEC = 0xFFE9DDBD.toInt()

    /** Papel escuro (cor livre) pede tinta clara para continuar legível. */
    fun papelEscuro(cor: Int) = ColorUtils.calculateLuminance(cor) < 0.33
    fun principal(cor: Int) = if (papelEscuro(cor)) CLARA else ESCURA
    fun secundaria(cor: Int) = if (papelEscuro(cor)) CLARA_SEC else SECUNDARIA
}

object Fontes {
    @Volatile private var caveat: Typeface? = null
    @Volatile private var patrick: Typeface? = null
    fun caveat(ctx: Context): Typeface =
        caveat ?: (ResourcesCompat.getFont(ctx, R.font.caveat_bold) ?: Typeface.DEFAULT_BOLD).also { caveat = it }
    fun patrick(ctx: Context): Typeface =
        patrick ?: (ResourcesCompat.getFont(ctx, R.font.patrick_hand) ?: Typeface.DEFAULT).also { patrick = it }
}

/**
 * Desenha o papel do post-it: degradê leve, fita adesiva translúcida no topo,
 * canto inferior direito curvado e sombra suave. Usado tanto no app (Compose)
 * quanto nos widgets (bitmap). [u] = pixels por dp.
 */
object Papel {
    /** Margens em dp reservadas fora do papel (sombra e fita). */
    const val MARGEM_LADO = 7f
    const val MARGEM_TOPO = 10f
    const val MARGEM_BASE = 11f

    /** Cor do canto de baixo do degradê: #ffe873 → #ffdf4d, e o equivalente para outras cores. */
    fun corFim(cor: Int): Int {
        if (cor and 0xFFFFFF == 0xFFE873) return 0xFFFFDF4D.toInt()
        val hsv = FloatArray(3)
        Color.colorToHSV(cor, hsv)
        hsv[1] = min(1f, hsv[1] + 0.15f)
        return Color.HSVToColor(hsv)
    }

    fun desenhar(c: Canvas, w: Float, h: Float, cor: Int, u: Float, comFita: Boolean = true) {
        val l = MARGEM_LADO * u
        val t = MARGEM_TOPO * u
        val r = w - MARGEM_LADO * u
        val b = h - MARGEM_BASE * u
        if (r - l < 4 * u || b - t < 4 * u) return
        val curva = min(28f * u, 0.2f * min(r - l, b - t))

        val papel = Path().apply {
            moveTo(l, t)
            lineTo(r, t)
            lineTo(r, b - curva)
            quadTo(r - curva * 0.12f, b - curva * 0.12f, r - curva, b)
            lineTo(l, b)
            close()
        }

        // Sombra mais funda sob o canto levantado (fica visível só além da curva).
        val sombraCanto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                r - curva * 0.35f, b - curva * 0.2f, curva * 1.25f,
                intArrayOf(Color.argb(70, 40, 30, 0), Color.argb(0, 40, 30, 0)), null, Shader.TileMode.CLAMP,
            )
        }
        c.drawCircle(r - curva * 0.35f, b - curva * 0.2f, curva * 1.25f, sombraCanto)

        // Papel com sombra suave.
        val fundo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cor
            setShadowLayer(7f * u, 0f, 2.5f * u, Color.argb(60, 30, 22, 0))
        }
        c.drawPath(papel, fundo)
        val degrade = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(l, t, r, b, cor, corFim(cor), Shader.TileMode.CLAMP)
        }
        c.drawPath(papel, degrade)

        // Leve sombreado no canto curvado, como se o papel se afastasse da luz.
        val dobra = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                r - curva * 1.9f, b - curva * 1.9f, r - curva * 0.2f, b - curva * 0.2f,
                Color.argb(0, 60, 40, 0), Color.argb(38, 60, 40, 0), Shader.TileMode.CLAMP,
            )
        }
        // pinta o papel inteiro: o degradê é transparente até perto do canto, então não sobra borda reta
        c.drawPath(papel, dobra)
        // Brilho fino na borda da curva.
        val borda = Path().apply {
            moveTo(r, b - curva)
            quadTo(r - curva * 0.12f, b - curva * 0.12f, r - curva, b)
        }
        c.drawPath(borda, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.1f * u
            color = Color.argb(90, 255, 255, 255)
        })

        if (comFita) desenharFita(c, (l + r) / 2f, t + 1f * u, r - l, u)
    }

    private fun desenharFita(c: Canvas, cx: Float, cy: Float, larguraPapel: Float, u: Float) {
        val fw = (larguraPapel * 0.34f).coerceIn(52f * u, 112f * u)
        val fh = 19f * u
        val dente = 2.2f * u
        val passos = 4
        val x0 = -fw / 2
        val x1 = fw / 2
        val y0 = -fh / 2
        val y1 = fh / 2
        val fita = Path().apply {
            moveTo(x0, y0)
            lineTo(x1, y0)
            // ponta direita serrilhada
            for (i in 1..passos) {
                val y = y0 + fh * i / passos
                lineTo(if (i % 2 == 1) x1 - dente else x1, y - fh / passos / 2)
                lineTo(if (i % 2 == 1) x1 else x1 - dente * 0.3f, y)
            }
            lineTo(x0, y1)
            // ponta esquerda serrilhada
            for (i in passos - 1 downTo 0) {
                val y = y0 + fh * i / passos
                lineTo(if (i % 2 == 0) x0 + dente else x0, y + fh / passos / 2)
                lineTo(x0, y)
            }
            close()
        }
        c.save()
        c.translate(cx, cy)
        c.rotate(-2.5f)
        c.drawPath(fita, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(118, 255, 253, 244)
            setShadowLayer(1.6f * u, 0f, 0.6f * u, Color.argb(34, 40, 30, 0))
        })
        // fibras/brilho da fita
        c.drawPath(fita, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, y0, 0f, y1, Color.argb(55, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
        })
        c.restore()
    }

    /**
     * Bitmap do papel para o fundo de um widget de [wDp] x [hDp].
     * A resolução é limitada para respeitar o teto de memória dos widgets.
     */
    fun bitmap(densidade: Float, wDp: Float, hDp: Float, cor: Int): Bitmap {
        var u = densidade
        val maxPx = 1_300_000f
        val area = wDp * u * hDp * u
        if (area > maxPx) u *= sqrt(maxPx / area)
        val w = max(1, (wDp * u).toInt())
        val h = max(1, (hDp * u).toInt())
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        desenhar(Canvas(bmp), w.toFloat(), h.toFloat(), cor, u)
        return bmp
    }
}

/**
 * Linha do tempo das etapas em bolinhas: feitas cheias em tom escuro,
 * a atual maior em laranja, futuras só com contorno. Rótulos embaixo.
 */
object LinhaDoTempo {
    const val ALTURA_DP = 31f

    /** Qual bolinha fica sob o toque em [x] (px), numa linha de largura [w] com [n] etapas. */
    fun indice(x: Float, w: Float, n: Int, u: Float): Int {
        if (n <= 0 || w <= 0f) return -1
        val margem = 2f * u
        val seg = (w - 2 * margem) / n
        return ((x - margem) / seg).toInt().coerceIn(0, n - 1)
    }

    fun desenhar(
        c: Canvas, ctx: Context, w: Float, etapas: List<String>, atual: Int,
        u: Float, tinta: Int, secundaria: Int, rotulos: Boolean = true, destaque: Int = Tinta.LARANJA,
    ) {
        val n = etapas.size
        if (n == 0 || w <= 0f) return
        val margem = 2f * u
        val seg = (w - 2 * margem) / n
        val cy = 8.5f * u
        val xs = FloatArray(n) { margem + seg * (it + 0.5f) }

        val linhaFeita = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tinta; strokeWidth = 1.8f * u; strokeCap = Paint.Cap.ROUND
        }
        val linhaFutura = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(secundaria, 150); strokeWidth = 1.4f * u
            pathEffect = DashPathEffect(floatArrayOf(3f * u, 2.6f * u), 0f)
        }
        for (i in 0 until n - 1) {
            val p = if (atual >= 0 && i < atual) linhaFeita else linhaFutura
            c.drawLine(xs[i], cy, xs[i + 1], cy, p)
        }

        val cheia = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tinta }
        val contorno = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.5f * u; color = secundaria
        }
        val laranja = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = destaque }
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(destaque, 60) }
        val raio = 4f * u
        for (i in 0 until n) {
            when {
                i == atual -> {
                    c.drawCircle(xs[i], cy, 8.5f * u, halo)
                    c.drawCircle(xs[i], cy, 6.3f * u, laranja)
                }
                atual >= 0 && i < atual -> c.drawCircle(xs[i], cy, raio, cheia)
                else -> {
                    // fundo no tom do papel não é conhecido aqui: o contorno basta
                    c.drawCircle(xs[i], cy, raio - 0.75f * u, contorno)
                }
            }
        }

        if (!rotulos) return
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Fontes.patrick(ctx); textSize = 11.5f * u; textAlign = Paint.Align.CENTER
        }
        // Rótulos apertados: a letra diminui (até 9 sp) antes de cortar com reticências.
        val maiorRotulo = etapas.maxOf { tp.measureText(it) }
        val folga = seg - 4f * u
        if (maiorRotulo > folga) tp.textSize = max(9f * u, tp.textSize * folga / maiorRotulo)
        val base = cy + 10f * u + tp.textSize * 0.8f
        val estreito = seg < 30f * u
        for (i in 0 until n) {
            if (estreito && i != atual) continue
            val ehAtual = i == atual
            tp.color = when {
                ehAtual -> destaque
                atual >= 0 && i < atual -> tinta
                else -> secundaria
            }
            tp.isFakeBoldText = ehAtual
            val maxW = if (estreito) w - 2 * margem else seg - 2f * u
            val txt = TextUtils.ellipsize(etapas[i], tp, maxW, TextUtils.TruncateAt.END).toString()
            // não deixa o rótulo sair pelas bordas
            val meia = tp.measureText(txt) / 2
            val x = xs[i].coerceIn(meia + 1f, w - meia - 1f)
            c.drawText(txt, x, base, tp)
        }
    }

    fun bitmap(
        ctx: Context, wPx: Int, etapas: List<String>, atual: Int, tinta: Int, secundaria: Int,
    ): Bitmap? {
        if (etapas.isEmpty() || wPx <= 0) return null
        val u = ctx.resources.displayMetrics.density
        val bmp = Bitmap.createBitmap(wPx, (ALTURA_DP * u).toInt(), Bitmap.Config.ARGB_8888)
        desenhar(Canvas(bmp), ctx, wPx.toFloat(), etapas, atual, u, tinta, secundaria)
        return bmp
    }
}

/**
 * Pontinhas das bandeirinhas (marcadores), sem texto: em fila, terminando em [xDireita].
 * Devolve a largura ocupada (0 sem marcadores).
 */
object Bandeiras {
    fun pontas(c: Canvas, xDireita: Float, yCentro: Float, cores: List<Int>, u: Float): Float {
        if (cores.isEmpty()) return 0f
        val w = 12f * u
        val h = 8f * u
        val gap = 3f * u
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        var x = xDireita - cores.size * (w + gap) + gap
        val inicio = x
        for (cor in cores) {
            p.color = cor
            p.setShadowLayer(1f * u, .6f * u, .6f * u, 0x38000000)
            c.drawRoundRect(x, yCentro - h / 2, x + w, yCentro + h / 2, 1.5f * u, 1.5f * u, p)
            p.clearShadowLayer()
            // a parte translúcida (o adesivo) na ponta de dentro
            p.color = ColorUtils.setAlphaComponent(Color.WHITE, 110)
            c.drawRect(x, yCentro - h / 2, x + 3.5f * u, yCentro + h / 2, p)
            x += w + gap
        }
        return xDireita - inicio
    }
}
