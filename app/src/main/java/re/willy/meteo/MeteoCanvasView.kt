package re.willy.meteo

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class MeteoCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var section: Section = Section.TEMPERATURE
        set(value) {
            field = value
            invalidate()
        }

    private var state: UiState? = null
    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.5f)
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var phase = 0f
    private var continuousAnimator: ValueAnimator? = null
    private var valueAnimator: ValueAnimator? = null

    private var tempShown = 0f
    private var humShown = 0f
    private var windShown = 0f
    private var dirShown = 0f
    private var pressureShown = 1013f
    private var uvShown = 0f

    private val orange = Color.rgb(250, 128, 60)
    private val blue = Color.rgb(42, 154, 240)
    private val green = Color.rgb(58, 164, 117)
    private val purple = Color.rgb(151, 52, 181)

    private val primaryText: Int
        get() = if (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES) {
            Color.WHITE
        } else {
            Color.rgb(24, 32, 42)
        }

    private val mutedText: Int
        get() = if (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES) {
            Color.rgb(154, 166, 184)
        } else {
            Color.rgb(90, 100, 115)
        }

    fun render(newState: UiState) {
        state = newState
        val data = newState.data
        val oldTemp = tempShown
        val oldHum = humShown
        val oldWind = windShown
        val oldDir = dirShown
        val oldPressure = pressureShown
        val oldUv = uvShown
        val targetTemp = data?.valeur("temp")?.toFloat() ?: oldTemp
        val targetHum = data?.valeur("hum")?.toFloat() ?: oldHum
        val targetWind = data?.valeur("wind")?.toFloat() ?: oldWind
        val targetDir = data?.valeur("dir")?.toFloat() ?: oldDir
        val targetPressure = data?.valeur("prel")?.toFloat() ?: oldPressure
        val targetUv = data?.valeur("uv")?.toFloat() ?: oldUv

        valueAnimator?.cancel()
        if (Prefs.animationsEnabled(context)) {
            valueAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 600
                addUpdateListener { animator ->
                    val t = animator.animatedFraction
                    tempShown = lerp(oldTemp, targetTemp, t)
                    humShown = lerp(oldHum, targetHum, t)
                    windShown = lerp(oldWind, targetWind, t)
                    dirShown = lerp(oldDir, targetDir, t)
                    pressureShown = lerp(oldPressure, targetPressure, t)
                    uvShown = lerp(oldUv, targetUv, t)
                    invalidate()
                }
            }.also { it.start() }
        } else {
            tempShown = targetTemp
            humShown = targetHum
            windShown = targetWind
            dirShown = targetDir
            pressureShown = targetPressure
            uvShown = targetUv
            invalidate()
        }

        contentDescription = "${section.name} · ${data?.maj ?: "en attente de mesures"}"
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startContinuousAnimation()
    }

    override fun onDetachedFromWindow() {
        stopAnimations()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) startContinuousAnimation() else stopContinuousAnimation()
    }

    private fun startContinuousAnimation() {
        if (continuousAnimator?.isRunning == true || !Prefs.animationsEnabled(context)) return
        continuousAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 4_000
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
        }.also { it.start() }
    }

    private fun stopContinuousAnimation() {
        continuousAnimator?.cancel()
        continuousAnimator = null
    }

    private fun stopAnimations() {
        stopContinuousAnimation()
        valueAnimator?.cancel()
        valueAnimator = null
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredWidth = dp(360f).toInt()
        val width = resolveSize(desiredWidth, widthMeasureSpec)
        val desiredHeight = (width * 640f / 360f).toInt()
        setMeasuredDimension(width, resolveSize(desiredHeight, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scale = width / dp(360f)
        canvas.save()
        canvas.scale(scale, scale)
        when (section) {
            Section.TEMPERATURE -> drawTemperature(canvas)
            Section.PLUIE -> drawRain(canvas)
            Section.VENT -> drawWind(canvas)
            Section.PRESSION -> drawPressure(canvas)
            Section.SOLEIL -> drawSun(canvas)
        }
        canvas.restore()
    }

    private fun drawTemperature(canvas: Canvas) {
        title(canvas, "Température + Humidité")
        card(canvas, 16f, 45f, 344f, 210f, orange)
        text(canvas, "Température", 32f, 74f, 13f, mutedText)
        text(canvas, format(tempShown, 1, "°C"), 32f, 126f, 32f, orange, bold = true)
        drawThermometer(canvas, 300f, 78f, tempShown)

        card(canvas, 16f, 225f, 344f, 365f, blue)
        text(canvas, "Humidité relative", 32f, 254f, 13f, mutedText)
        text(canvas, format(humShown, 0, "%"), 32f, 306f, 32f, blue, bold = true)
        drawDrop(canvas, 295f, 285f)

        smallCard(canvas, 16f, 380f, 112f, 465f, "Ressenti", value("feels", 1, "°C"), orange)
        smallCard(canvas, 124f, 380f, 228f, 465f, "Point de rosée", value("dew", 1, "°C"), blue)
        smallCard(canvas, 240f, 380f, 344f, 465f, "VPD", value("vpd", 2, "hPa"), green)
        timestamp(canvas, 610f)
    }

    private fun drawRain(canvas: Canvas) {
        title(canvas, "Pluie")
        card(canvas, 16f, 45f, 344f, 205f, blue)
        text(canvas, "Intensité actuelle", 32f, 74f, 13f, mutedText)
        text(canvas, value("rrate", 1, "mm/h"), 32f, 120f, 27f, blue, bold = true)
        text(canvas, "Épisode · ${value("revent", 1, "mm")}", 32f, 158f, 13f, primaryText)
        val raining = (state?.data?.valeur("rrate")?.toFloat() ?: 0f) > 0f
        drawCloud(canvas, 275f, 88f, raining)

        card(canvas, 16f, 220f, 344f, 345f, blue)
        text(canvas, "Aujourd’hui", 32f, 249f, 13f, mutedText)
        text(canvas, value("rday", 1, "mm"), 32f, 295f, 28f, blue, bold = true)
        val rainDay = state?.data?.valeur("rday")?.toFloat() ?: 0f
        drawGauge(canvas, 290f, 238f, 320f, 326f, rainDay / max(10f, rainDay), blue)

        val items = listOf(
            Triple("Épisode", value("revent", 1, "mm"), "1 heure"),
            Triple("1 heure", value("rhour", 1, "mm"), "24 heures"),
            Triple("24 heures", value("r24", 1, "mm"), "Semaine"),
            Triple("Semaine", value("rweek", 1, "mm"), "Mois"),
            Triple("Mois", value("rmonth", 1, "mm"), "Année"),
            Triple("Année", value("ryear", 1, "mm"), "")
        )
        items.forEachIndexed { index, item ->
            gridCard(canvas, index, item.first, item.second, blue)
        }
        timestamp(canvas, 610f)
    }

    private fun drawWind(canvas: Canvas) {
        title(canvas, "Vent")
        card(canvas, 16f, 45f, 344f, 205f, green)
        text(canvas, "Vent moyen", 32f, 74f, 13f, mutedText)
        text(canvas, format(windShown, 1, "km/h"), 32f, 122f, 28f, green, bold = true)
        text(canvas, "Direction · ${cardinal(dirShown)}", 32f, 160f, 14f, primaryText)
        drawTurbine(canvas, 285f, 112f, windShown)

        card(canvas, 16f, 220f, 344f, 350f, green)
        drawCompass(canvas, 88f, 285f, dirShown)
        text(canvas, "Rafale", 160f, 252f, 12f, mutedText)
        text(canvas, value("gust", 1, "km/h"), 160f, 280f, 19f, green, bold = true)
        text(canvas, "Max. jour", 160f, 312f, 12f, mutedText)
        text(canvas, value("maxgust", 1, "km/h"), 160f, 337f, 16f, primaryText, bold = true)

        smallCard(canvas, 16f, 365f, 172f, 450f, "Direction 10 min", cardinal(state?.data?.valeur("dir10")?.toFloat() ?: 0f), green)
        smallCard(canvas, 184f, 365f, 344f, 450f, "Refroidissement", value("chill", 1, "°C"), blue)
        timestamp(canvas, 610f)
    }

    private fun drawPressure(canvas: Canvas) {
        title(canvas, "Pression atmosphérique")
        card(canvas, 16f, 45f, 344f, 285f, purple)
        text(canvas, "Pression au niveau de la mer", 180f, 75f, 13f, mutedText, Paint.Align.CENTER)
        val ratio = clamp((pressureShown - 960f) / 100f, 0f, 1f)
        val arc = RectF(dp(65f), dp(90f), dp(295f), dp(320f))
        strokePaint.color = withAlpha(purple, 45)
        strokePaint.strokeWidth = dp(10f)
        canvas.drawArc(arc, 180f, 180f, false, strokePaint)
        strokePaint.color = purple
        canvas.drawArc(arc, 180f, 180f * ratio, false, strokePaint)
        val angle = Math.toRadians((180f + 180f * ratio).toDouble())
        val cx = dp(180f)
        val cy = dp(205f)
        strokePaint.strokeWidth = dp(3f)
        canvas.drawLine(cx, cy, (cx + cos(angle) * dp(82f)).toFloat(), (cy + sin(angle) * dp(82f)).toFloat(), strokePaint)
        fillPaint.color = purple
        canvas.drawCircle(cx, cy, dp(6f), fillPaint)
        text(canvas, format(pressureShown, 1, "hPa"), 180f, 260f, 26f, purple, Paint.Align.CENTER, true)

        card(canvas, 16f, 300f, 344f, 395f, purple)
        text(canvas, "Pression absolue", 32f, 329f, 13f, mutedText)
        text(canvas, value("pabs", 1, "hPa"), 32f, 372f, 25f, purple, bold = true)
        timestamp(canvas, 610f)
    }

    private fun drawSun(canvas: Canvas) {
        title(canvas, "Soleil + UV")
        card(canvas, 16f, 45f, 344f, 230f, orange)
        text(canvas, "Indice UV", 32f, 74f, 13f, mutedText)
        text(canvas, format(uvShown, 1, ""), 32f, 126f, 34f, orange, bold = true)
        text(canvas, uvLabel(uvShown), 32f, 158f, 14f, orange, bold = true)
        if (uvShown <= 0f) {
            drawMoon(canvas, 282f, 122f)
        } else {
            drawSun(canvas, 282f, 122f, uvShown)
        }

        val active = uvShown.roundToInt().coerceIn(0, 11)
        for (i in 0 until 11) {
            val left = 28f + i * 28f
            val color = when {
                i >= active -> Color.GRAY
                i < 2 -> green
                else -> orange
            }
            fillPaint.color = withAlpha(color, if (i >= active) 35 else 190)
            canvas.drawRoundRect(RectF(dp(left), dp(190f), dp(left + 23f), dp(201f)), dp(3f), dp(3f), fillPaint)
        }

        smallCard(canvas, 16f, 245f, 172f, 340f, "Rayonnement", value("rad", 1, "W/m²"), orange)
        smallCard(canvas, 184f, 245f, 344f, 340f, "Luminosité", value("lux", 0, "lx"), orange)
        timestamp(canvas, 610f)
    }

    private fun drawThermometer(canvas: Canvas, x: Float, y: Float, temperature: Float) {
        val ratio = clamp((temperature + 10f) / 50f, 0f, 1f)
        strokePaint.color = orange
        strokePaint.strokeWidth = dp(2f)
        canvas.drawRoundRect(RectF(dp(x - 8f), dp(y), dp(x + 8f), dp(y + 92f)), dp(8f), dp(8f), strokePaint)
        val top = y + 92f - 82f * ratio
        fillPaint.color = withAlpha(orange, 180)
        canvas.drawRoundRect(RectF(dp(x - 4f), dp(top), dp(x + 4f), dp(y + 92f)), dp(4f), dp(4f), fillPaint)
        canvas.drawCircle(dp(x), dp(y + 103f), dp(14f), strokePaint)
        canvas.drawCircle(dp(x), dp(y + 103f), dp(9f), fillPaint)
    }

    private fun drawDrop(canvas: Canvas, x: Float, y: Float) {
        val path = Path()
        path.moveTo(dp(x), dp(y - 38f))
        path.cubicTo(dp(x), dp(y - 38f), dp(x - 24f), dp(y - 4f), dp(x - 24f), dp(y + 12f))
        path.cubicTo(dp(x - 24f), dp(y + 38f), dp(x + 24f), dp(y + 38f), dp(x + 24f), dp(y + 12f))
        path.cubicTo(dp(x + 24f), dp(y - 4f), dp(x), dp(y - 38f), dp(x), dp(y - 38f))
        path.close()
        fillPaint.color = withAlpha(blue, 45)
        strokePaint.color = blue
        strokePaint.strokeWidth = dp(2f)
        canvas.drawPath(path, fillPaint)
        canvas.drawPath(path, strokePaint)
        strokePaint.strokeWidth = dp(2f)
        canvas.drawLine(dp(x - 15f), dp(y + 14f), dp(x + 15f), dp(y + 14f + (4f * sin(phase * 6.28f)).toFloat()), strokePaint)
    }

    private fun drawCloud(canvas: Canvas, x: Float, y: Float, raining: Boolean) {
        fillPaint.color = withAlpha(blue, 35)
        strokePaint.color = blue
        strokePaint.strokeWidth = dp(2f)
        canvas.drawCircle(dp(x), dp(y), dp(18f), fillPaint)
        canvas.drawCircle(dp(x + 25f), dp(y - 8f), dp(23f), fillPaint)
        canvas.drawCircle(dp(x + 50f), dp(y + 2f), dp(16f), fillPaint)
        canvas.drawRoundRect(RectF(dp(x - 18f), dp(y), dp(x + 66f), dp(y + 22f)), dp(11f), dp(11f), fillPaint)
        if (raining) {
            for (i in 0 until 4) {
                val dx = x - 5f + i * 18f
                val dy = y + 38f + ((phase * 35f + i * 9f) % 28f)
                canvas.drawLine(dp(dx), dp(dy), dp(dx - 4f), dp(dy + 10f), strokePaint)
            }
        }
    }

    private fun drawGauge(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, ratioValue: Float, color: Int) {
        val ratio = clamp(ratioValue, 0f, 1f)
        strokePaint.color = color
        strokePaint.strokeWidth = dp(2f)
        canvas.drawRoundRect(RectF(dp(left), dp(top), dp(right), dp(bottom)), dp(6f), dp(6f), strokePaint)
        if (ratio > 0f) {
            val fillTop = bottom - (bottom - top) * ratio
            fillPaint.color = withAlpha(color, 110)
            canvas.drawRoundRect(RectF(dp(left + 5f), dp(fillTop), dp(right - 5f), dp(bottom - 5f)), dp(4f), dp(4f), fillPaint)
        }
    }

    private fun drawTurbine(canvas: Canvas, x: Float, y: Float, wind: Float) {
        strokePaint.color = green
        strokePaint.strokeWidth = dp(4f)
        canvas.drawLine(dp(x), dp(y + 12f), dp(x), dp(y + 72f), strokePaint)
        canvas.drawLine(dp(x - 14f), dp(y + 72f), dp(x + 14f), dp(y + 72f), strokePaint)
        val angle = if (wind > 0f) phase * 360f * (wind / 35f) else 0f
        canvas.save()
        canvas.rotate(angle, dp(x), dp(y))
        strokePaint.strokeWidth = dp(5f)
        for (i in 0 until 3) {
            val a = Math.toRadians((i * 120).toDouble())
            canvas.drawLine(dp(x), dp(y), dp((x + cos(a) * 42f).toFloat()), dp((y + sin(a) * 42f).toFloat()), strokePaint)
        }
        canvas.restore()
        fillPaint.color = green
        canvas.drawCircle(dp(x), dp(y), dp(7f), fillPaint)
    }

    private fun drawCompass(canvas: Canvas, x: Float, y: Float, direction: Float) {
        strokePaint.color = green
        strokePaint.strokeWidth = dp(2f)
        canvas.drawCircle(dp(x), dp(y), dp(48f), strokePaint)
        text(canvas, "N", x, y - 54f, 10f, mutedText, Paint.Align.CENTER)
        text(canvas, "S", x, y + 64f, 10f, mutedText, Paint.Align.CENTER)
        text(canvas, "O", x - 58f, y + 4f, 10f, mutedText, Paint.Align.CENTER)
        text(canvas, "E", x + 58f, y + 4f, 10f, mutedText, Paint.Align.CENTER)
        canvas.save()
        canvas.rotate(direction, dp(x), dp(y))
        val path = Path()
        path.moveTo(dp(x), dp(y - 38f))
        path.lineTo(dp(x + 8f), dp(y))
        path.lineTo(dp(x), dp(y - 7f))
        path.lineTo(dp(x - 8f), dp(y))
        path.close()
        fillPaint.color = green
        canvas.drawPath(path, fillPaint)
        canvas.restore()
    }

    private fun drawMoon(canvas: Canvas, x: Float, y: Float) {
        val moon = Path()
        moon.addCircle(dp(x), dp(y), dp(30f), Path.Direction.CW)
        val cutout = Path()
        cutout.addCircle(dp(x + 14f), dp(y - 9f), dp(27f), Path.Direction.CW)
        moon.op(cutout, Path.Op.DIFFERENCE)
        fillPaint.color = withAlpha(blue, 190)
        canvas.drawPath(moon, fillPaint)

        fillPaint.color = withAlpha(orange, 180)
        canvas.drawCircle(dp(x - 45f), dp(y - 28f), dp(2f), fillPaint)
        canvas.drawCircle(dp(x + 38f), dp(y - 35f), dp(2.5f), fillPaint)
        canvas.drawCircle(dp(x + 48f), dp(y + 18f), dp(2f), fillPaint)
    }

    private fun drawSun(canvas: Canvas, x: Float, y: Float, uv: Float) {
        val intensity = clamp(uv / 11f, 0.15f, 1f)
        fillPaint.color = withAlpha(orange, (45 + 150 * intensity).toInt())
        canvas.drawCircle(dp(x), dp(y), dp(31f), fillPaint)
        fillPaint.color = withAlpha(orange, 220)
        canvas.drawCircle(dp(x), dp(y), dp(19f), fillPaint)
        canvas.save()
        canvas.rotate(phase * 360f, dp(x), dp(y))
        strokePaint.color = orange
        strokePaint.strokeWidth = dp(3f)
        for (i in 0 until 8) {
            val angle = Math.toRadians((i * 45).toDouble())
            canvas.drawLine(
                dp((x + cos(angle) * 39f).toFloat()), dp((y + sin(angle) * 39f).toFloat()),
                dp((x + cos(angle) * 51f).toFloat()), dp((y + sin(angle) * 51f).toFloat()),
                strokePaint
            )
        }
        canvas.restore()
    }

    private fun smallCard(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, label: String, valueText: String, color: Int) {
        card(canvas, left, top, right, bottom, color)
        val center = (left + right) / 2f
        text(canvas, label, center, top + 25f, 11f, mutedText, Paint.Align.CENTER)
        text(canvas, valueText, center, top + 59f, 16f, color, Paint.Align.CENTER, true)
    }

    private fun gridCard(canvas: Canvas, index: Int, label: String, valueText: String, color: Int) {
        val column = index % 3
        val row = index / 3
        val left = 16f + column * 110f
        val top = 360f + row * 80f
        smallCard(canvas, left, top, left + 104f, top + 70f, label, valueText, color)
    }

    private fun card(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, color: Int) {
        val rect = RectF(dp(left), dp(top), dp(right), dp(bottom))
        fillPaint.color = withAlpha(color, 22)
        canvas.drawRoundRect(rect, dp(14f), dp(14f), fillPaint)
        strokePaint.color = withAlpha(color, 150)
        strokePaint.strokeWidth = dp(1.3f)
        canvas.drawRoundRect(rect, dp(14f), dp(14f), strokePaint)
    }

    private fun title(canvas: Canvas, valueText: String) {
        text(canvas, valueText, 20f, 29f, 18f, primaryText, bold = true)
    }

    private fun timestamp(canvas: Canvas, y: Float) {
        val data = state?.data
        val prefix = if (state?.fromCache == true) "Cache · " else "Mis à jour · "
        text(canvas, prefix + (data?.maj ?: "en attente"), 180f, y, 11f, mutedText, Paint.Align.CENTER)
    }

    private fun text(
        canvas: Canvas,
        valueText: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        align: Paint.Align = Paint.Align.LEFT,
        bold: Boolean = false
    ) {
        textPaint.color = color
        textPaint.textSize = size * scaledDensity
        textPaint.textAlign = align
        textPaint.isFakeBoldText = bold
        canvas.drawText(valueText, dp(x), dp(y), textPaint)
    }

    private fun value(cle: String, decimals: Int, unit: String): String {
        val valeur = state?.data?.valeur(cle) ?: return "—"
        return format(valeur.toFloat(), decimals, unit)
    }

    private fun format(valeur: Float, decimals: Int, unit: String): String {
        val nombre = String.format(Locale.FRANCE, "%.${decimals}f", valeur)
        return if (unit.isEmpty()) nombre else "$nombre $unit"
    }

    private fun cardinal(degrees: Float): String {
        val points = arrayOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSO", "SO", "OSO", "O", "ONO", "NO", "NNO")
        val normalized = ((degrees % 360f) + 360f) % 360f
        return points[(normalized / 22.5f).roundToInt() % 16] + " · " + normalized.roundToInt() + "°"
    }

    private fun uvLabel(uv: Float): String = when {
        uv <= 2f -> "Faible"
        uv <= 5f -> "Modéré"
        uv <= 7f -> "Élevé"
        uv <= 10f -> "Très élevé"
        else -> "Extrême"
    }

    private fun clamp(value: Float, minValue: Float, maxValue: Float): Float = max(minValue, min(maxValue, value))

    private fun lerp(start: Float, end: Float, fraction: Float): Float = start + (end - start) * fraction

    private fun withAlpha(color: Int, alpha: Int): Int = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    private fun dp(value: Float): Float = value * density
}
