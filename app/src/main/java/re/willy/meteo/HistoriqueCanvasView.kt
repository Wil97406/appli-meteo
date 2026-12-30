package re.willy.meteo

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat

class HistoriqueCanvasView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val fontScale get() = resources.configuration.fontScale.coerceIn(1f, 1.3f)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var points: List<HistPoint> = emptyList()
    private var capteur: String = "temp"
    private var periode: String = "jour"
    private var reveal = 1f
    private var animator: ValueAnimator? = null

    private fun color(id: Int): Int = ContextCompat.getColor(context, id)
    private val cBorder get() = color(R.color.meteo_border)
    private val cMuted get() = color(R.color.meteo_muted)
    private val couleurCapteur: Int get() = when (capteur) {
        "temp" -> color(R.color.accent_temp)
        "vent" -> color(R.color.accent_wind)
        "pluie" -> color(R.color.accent_rain)
        "pression" -> color(R.color.accent_press)
        "uv" -> color(R.color.accent_sun)
        else -> color(R.color.accent_rain)
    }

    fun rendre(data: HistoriqueData?, nouveauCapteur: String, nouvellePeriode: String) {
        points = data?.items.orEmpty()
        capteur = nouveauCapteur
        periode = nouvellePeriode
        animator?.cancel()
        if (Prefs.animationsEnabled(context)) {
            reveal = 0f
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 700
                addUpdateListener {
                    reveal = it.animatedValue as Float
                    invalidate()
                }
            }.also { it.start() }
        } else {
            reveal = 1f
        }
        invalidate()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width / density
        val h = height / density
        if (w <= 0f || h <= 0f) return
        val gauche = 44f
        val droite = w - 12f
        val haut = 16f
        val bas = h - 28f

        val estPluie = capteur == "pluie"
        val valeurs = points.map { p ->
            when {
                p.nul -> null
                estPluie -> p.sum ?: 0.0
                else -> p.av
            }
        }
        val numeriques = valeurs.filterNotNull()
        if (numeriques.isEmpty()) {
            text(canvas, "Aucune donnée sur cette période", w / 2f, h / 2f, 13f, cMuted, Paint.Align.CENTER)
            return
        }

        var minV = if (estPluie) {
            0.0
        } else {
            points.mapNotNull { if (it.nul) null else it.mn }.minOrNull() ?: numeriques.min()
        }
        var maxV = if (estPluie) {
            points.mapNotNull { if (it.nul) null else it.sum }.maxOrNull() ?: 1.0
        } else {
            points.mapNotNull { if (it.nul) null else it.mx }.maxOrNull() ?: numeriques.max()
        }
        if (maxV <= minV) maxV = minV + 1.0
        val marge = (maxV - minV) * 0.1
        if (!estPluie) minV -= marge
        maxV += marge

        fun xAt(i: Int): Float = gauche + (droite - gauche) * i / (points.size - 1).coerceAtLeast(1)
        fun yAt(v: Double): Float = bas - ((v - minV) / (maxV - minV)).toFloat() * (bas - haut)

        strokePaint.color = cBorder
        strokePaint.strokeWidth = dp(1f)
        for (i in 0..4) {
            val y = haut + (bas - haut) * i / 4f
            canvas.drawLine(dp(gauche), dp(y), dp(droite), dp(y), strokePaint)
            val v = maxV - (maxV - minV) * i / 4.0
            text(canvas, Formatters.format(v.toFloat(), 0, ""), gauche - 6f, y + 4f, 9f, cMuted, Paint.Align.RIGHT)
        }

        val visibles = (points.size * reveal).toInt().coerceIn(0, points.size)

        if (estPluie) {
            val largeurBarre = ((droite - gauche) / points.size.coerceAtLeast(1)) * 0.7f
            fillPaint.color = couleurCapteur
            for (i in 0 until visibles) {
                val v = valeurs[i] ?: continue
                val x = xAt(i)
                val y = yAt(v)
                canvas.drawRoundRect(RectF(dp(x - largeurBarre / 2f), dp(y), dp(x + largeurBarre / 2f), dp(bas)), dp(2f), dp(2f), fillPaint)
            }
        } else {
            strokePaint.color = withAlpha(couleurCapteur, 60)
            strokePaint.strokeWidth = dp(6f)
            for (i in 0 until visibles) {
                val p = points[i]
                if (p.nul || p.mn == null || p.mx == null) continue
                val x = xAt(i)
                canvas.drawLine(dp(x), dp(yAt(p.mn)), dp(x), dp(yAt(p.mx)), strokePaint)
            }
            strokePaint.color = couleurCapteur
            strokePaint.strokeWidth = dp(2.5f)
            var precedentY: Float? = null
            var precedentX = 0f
            for (i in 0 until visibles) {
                val v = valeurs[i]
                if (v == null) {
                    precedentY = null
                    continue
                }
                val x = xAt(i)
                val y = yAt(v)
                val py = precedentY
                if (py != null) {
                    canvas.drawLine(dp(precedentX), dp(py), dp(x), dp(y), strokePaint)
                }
                precedentY = y
                precedentX = x
            }
            fillPaint.color = couleurCapteur
            for (i in 0 until visibles) {
                val v = valeurs[i] ?: continue
                canvas.drawCircle(dp(xAt(i)), dp(yAt(v)), dp(2.5f), fillPaint)
            }
        }

        val pas = (points.size / 4).coerceAtLeast(1)
        var i = 0
        while (i < points.size) {
            val label = if (periode == "mois") {
                points[i].d?.toString() ?: ""
            } else {
                heureLabel(i, points.size)
            }
            text(canvas, label, xAt(i), bas + 16f, 9f, cMuted, Paint.Align.CENTER)
            i += pas
        }
    }

    private fun heureLabel(index: Int, total: Int): String {
        val heure = (index * 24f / total.coerceAtLeast(1)).toInt()
        return heure.toString() + "h"
    }

    private fun text(canvas: Canvas, texte: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align) {
        textPaint.color = color
        textPaint.textSize = size * density * fontScale
        textPaint.textAlign = align
        canvas.drawText(texte, dp(x), dp(y), textPaint)
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    private fun dp(value: Float): Float = value * density
}
