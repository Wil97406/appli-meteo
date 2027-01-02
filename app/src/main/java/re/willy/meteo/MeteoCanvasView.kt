package re.willy.meteo

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import kotlin.math.cos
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
            requestLayout()
            invalidate()
        }

    private var state: UiState? = null
    private val density = resources.displayMetrics.density
    private val fontScale get() = resources.configuration.fontScale.coerceIn(1f, 1.3f)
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

    // Couleurs centralisées dans les ressources (variantes clair / sombre)
    private fun color(id: Int): Int = ContextCompat.getColor(context, id)
    private val cTemp get() = color(R.color.accent_temp)
    private val cRain get() = color(R.color.accent_rain)
    private val cWind get() = color(R.color.accent_wind)
    private val cPress get() = color(R.color.accent_press)
    private val cSun get() = color(R.color.accent_sun)
    private val cSurface get() = color(R.color.meteo_surface)
    private val cSurfaceVariant get() = color(R.color.meteo_surface_variant)
    private val cBorder get() = color(R.color.meteo_border)
    private val cText get() = color(R.color.meteo_text)
    private val cMuted get() = color(R.color.meteo_muted)
    private val cInfo get() = color(R.color.semantic_info)
    private val cOk get() = color(R.color.semantic_ok)
    private val cWarn get() = color(R.color.semantic_warn)
    private val cDanger get() = color(R.color.semantic_danger)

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
                    tempShown = Formatters.lerp(oldTemp, targetTemp, t)
                    humShown = Formatters.lerp(oldHum, targetHum, t)
                    windShown = Formatters.lerp(oldWind, targetWind, t)
                    dirShown = Formatters.lerp(oldDir, targetDir, t)
                    pressureShown = Formatters.lerp(oldPressure, targetPressure, t)
                    uvShown = Formatters.lerp(oldUv, targetUv, t)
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

        contentDescription = descriptionAccessibilite()
    }

    private fun descriptionAccessibilite(): String {
        val parties = when (section) {
            Section.TEMPERATURE -> listOf(
                "Température " + mainValue("temp", tempShown, 1, "°C") + ", " + if (state?.data?.capteurs?.get("temp")?.valeur != null) etatTemperature(tempShown).first else "donnée absente",
                "Humidité " + mainValue("hum", humShown, 0, "%"),
                "Ressenti " + value("feels", 1, "°C"),
                "Point de rosée " + value("dew", 1, "°C"),
                "VPD " + value("vpd", 2, "hPa"),
                "Température min / max du jour " + minMaxText(stats()?.tempMin, stats()?.tempMax, 1, "°C"),
                "Humidité min / max du jour " + minMaxText(stats()?.humMin, stats()?.humMax, 0, "%")
            )
            Section.PLUIE -> listOf(
                "Intensité " + value("rrate", 1, "mm/h"),
                "Aujourd’hui " + value("rday", 1, "mm"),
                "Épisode " + value("revent", 1, "mm"),
                "Une heure " + value("rhour", 1, "mm"),
                "Vingt-quatre heures " + value("r24", 1, "mm"),
                "Semaine " + value("rweek", 1, "mm"),
                "Mois " + value("rmonth", 1, "mm"),
                "Année " + value("ryear", 1, "mm")
            )
            Section.VENT -> listOf(
                "Vent moyen " + mainValue("wind", windShown, 1, "km/h"),
                "Direction " + directionText("dir", dirShown),
                "Rafale " + value("gust", 1, "km/h"),
                "Rafale maximale du jour " + value("maxgust", 1, "km/h") + ", heure " + maxGustTime(),
                "Direction dix minutes " + directionText("dir10", state?.data?.valeur("dir10")?.toFloat() ?: 0f),
                "Refroidissement " + value("chill", 1, "°C"),
                "Vent dominant du jour " + dominantText()
            )
            Section.PRESSION -> listOf(
                "Pression au niveau de la mer " + mainValue("prel", pressureShown, 1, "hPa"),
                "Pression absolue " + value("pabs", 1, "hPa"),
                "Pression mer min / max du jour " + minMaxText(stats()?.prelMin, stats()?.prelMax, 1, "hPa"),
                "Pression absolue min / max du jour " + minMaxText(stats()?.pabsMin, stats()?.pabsMax, 1, "hPa")
            )
            Section.SOLEIL -> listOf(
                "Indice UV " + mainValue("uv", uvShown, 1, ""),
                "Rayonnement " + value("rad", 1, "W/m²"),
                "Luminosité " + value("lux", 0, "lx"),
                "UV max du jour " + statsValue(stats()?.uvMax, 1, ""),
                "Rayonnement max du jour " + statsValue(stats()?.radMax, 1, "W/m²"),
                "Luminosité max du jour " + statsValue(stats()?.luxMax, 0, "lx")
            )
            Section.HISTORIQUE -> emptyList()
        }
        val maj = state?.data?.maj ?: "en attente de mesures"
        return parties.joinToString(". ") + ". Dernière mise à jour : " + maj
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

    private fun designHeight(): Float = when (section) {
        Section.TEMPERATURE -> 520f
        Section.PLUIE -> 520f
        Section.VENT -> 520f
        Section.PRESSION -> 520f
        Section.SOLEIL -> 520f
        Section.HISTORIQUE -> 500f
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredWidth = dp(360f).toInt()
        val width = resolveSize(desiredWidth, widthMeasureSpec)
        val desiredHeight = (width * designHeight() / 360f).toInt()
        setMeasuredDimension(width, resolveSize(desiredHeight, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val hauteurDesign = designHeight()
        val scale = min(width / dp(360f), height / dp(hauteurDesign))
        val dx = (width - dp(360f) * scale) / 2f
        val dy = (height - dp(hauteurDesign) * scale) / 2f
        canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(scale, scale)
        when (section) {
            Section.TEMPERATURE -> drawTemperature(canvas)
            Section.PLUIE -> drawRain(canvas)
            Section.VENT -> drawWind(canvas)
            Section.PRESSION -> drawPressure(canvas)
            Section.SOLEIL -> drawSunSection(canvas)
            Section.HISTORIQUE -> {}
        }
        canvas.restore()
    }

    private fun drawTemperature(canvas: Canvas) {
        val tempPresente = state?.data?.capteurs?.get("temp")?.valeur != null
        val (etatLabel, etatCouleur) = if (tempPresente) etatTemperature(tempShown) else "donnée absente" to cInfo

        card(canvas, 16f, 16f, 344f, 238f)
        text(canvas, "Température", 32f, 46f, 13f, cMuted)
        valueUnit(canvas, "temp", tempShown, 1, "°C", 32f, 106f, 44f, cTemp)
        text(canvas, "Ressenti · " + value("feels", 1, "°C"), 32f, 144f, 14f, cText)
        text(canvas, "Aujourd’hui", 32f, 176f, 11f, cMuted)
        text(canvas, "Min " + statsValue(stats()?.tempMin, 1, "°C") + " · Max " + statsValue(stats()?.tempMax, 1, "°C"), 32f, 196f, 11f, cText)
        drawThermometer(canvas, 304f, 40f, 160f, tempShown, tempPresente)

        // Pastille d'état sous le thermomètre, comme sur le dashboard web
        textPaint.textSize = 11f * density * fontScale
        textPaint.isFakeBoldText = true
        val labelWidth = textPaint.measureText(etatLabel) / (density * fontScale)
        val pillW = labelWidth + 24f
        val pillLeft = 304f - pillW / 2f
        val pillRect = RectF(dp(pillLeft), dp(190f), dp(pillLeft + pillW), dp(214f))
        fillPaint.color = withAlpha(etatCouleur, 30)
        canvas.drawRoundRect(pillRect, dp(12f), dp(12f), fillPaint)
        strokePaint.color = etatCouleur
        strokePaint.strokeWidth = dp(1.5f)
        canvas.drawRoundRect(pillRect, dp(12f), dp(12f), strokePaint)
        text(canvas, etatLabel, 304f, 206f, 11f, etatCouleur, Paint.Align.CENTER, true)
        text(canvas, "Échelle de −10 à 40 °C", 180f, 226f, 10f, cMuted, Paint.Align.CENTER)

        card(canvas, 16f, 252f, 344f, 404f)
        text(canvas, "Humidité relative", 32f, 282f, 13f, cMuted)
        valueUnit(canvas, "hum", humShown, 0, "%", 32f, 340f, 44f, cRain)
        text(canvas, "Point de rosée · " + value("dew", 1, "°C"), 32f, 370f, 14f, cText)
        text(canvas, "Aujourd’hui · Min " + statsValue(stats()?.humMin, 0, "%") + " · Max " + statsValue(stats()?.humMax, 0, "%"), 32f, 390f, 10f, cMuted)
        drawDrop(canvas, 295f, 306f)

        compactSmallCard(canvas, 16f, 418f, 122f, 474f, "Ressenti", value("feels", 1, "°C"), cTemp)
        compactSmallCard(canvas, 133f, 418f, 239f, 474f, "Point de rosée", value("dew", 1, "°C"), cRain)
        compactSmallCard(canvas, 250f, 418f, 344f, 474f, "VPD", value("vpd", 2, "hPa"), cWind)
        timestamp(canvas, 494f)
    }

    private fun drawRain(canvas: Canvas) {
        card(canvas, 16f, 16f, 344f, 176f)
        text(canvas, "Intensité actuelle", 32f, 46f, 13f, cMuted)
        valueUnit(canvas, "rrate", state?.data?.valeur("rrate")?.toFloat() ?: 0f, 1, "mm/h", 32f, 100f, 36f, cRain)
        text(canvas, "Épisode · " + value("revent", 1, "mm"), 32f, 142f, 14f, cText)
        val raining = (state?.data?.valeur("rrate")?.toFloat() ?: 0f) > 0f
        drawCloud(canvas, 262f, 62f, raining)

        card(canvas, 16f, 190f, 344f, 330f)
        text(canvas, "Aujourd’hui", 32f, 220f, 13f, cMuted)
        valueUnit(canvas, "rday", state?.data?.valeur("rday")?.toFloat() ?: 0f, 1, "mm", 32f, 272f, 36f, cRain)
        val rainDay = state?.data?.valeur("rday")?.toFloat() ?: 0f
        drawRainGauge(canvas, 32f, 292f, 328f, rainDay / 100f)
        text(canvas, "0", 32f, 322f, 10f, cMuted)
        text(canvas, "50", 180f, 322f, 10f, cMuted, Paint.Align.CENTER)
        text(canvas, "100 mm", 328f, 322f, 10f, cMuted, Paint.Align.RIGHT)

        val items = listOf(
            "Épisode" to value("revent", 1, "mm"),
            "1 heure" to value("rhour", 1, "mm"),
            "24 heures" to value("r24", 1, "mm"),
            "Semaine" to value("rweek", 1, "mm"),
            "Mois" to value("rmonth", 1, "mm"),
            "Année" to value("ryear", 1, "mm")
        )
        items.forEachIndexed { index, item -> gridCard(canvas, index, item.first, item.second, cRain) }
        timestamp(canvas, 502f)
    }

    private fun drawWind(canvas: Canvas) {
        card(canvas, 16f, 16f, 344f, 176f)
        text(canvas, "Vent moyen", 32f, 46f, 13f, cMuted)
        valueUnit(canvas, "wind", windShown, 1, "km/h", 32f, 100f, 36f, cWind)
        text(canvas, "Direction · " + directionText("dir", dirShown), 32f, 142f, 14f, cText)
        drawTurbine(canvas, 285f, 66f, windShown)

        card(canvas, 16f, 190f, 344f, 488f)
        drawCompass(canvas, 88f, 275f, dirShown)
        text(canvas, "Rafale", 160f, 232f, 12f, cMuted)
        valueUnit(canvas, "gust", state?.data?.valeur("gust")?.toFloat() ?: 0f, 1, "km/h", 160f, 264f, 26f, cWind)
        text(canvas, "Max. jour", 160f, 302f, 12f, cMuted)
        valueUnit(canvas, "maxgust", state?.data?.valeur("maxgust")?.toFloat() ?: 0f, 1, "km/h", 160f, 332f, 20f, cText)
        text(canvas, "Heure · " + maxGustTime(), 160f, 356f, 11f, cMuted)

        smallCard(canvas, 16f, 374f, 172f, 454f, "Direction 10 min", directionText("dir10", state?.data?.valeur("dir10")?.toFloat() ?: 0f), cWind)
        smallCard(canvas, 184f, 374f, 344f, 454f, "Refroidissement", value("chill", 1, "°C"), cRain)
        text(canvas, "Vent dominant du jour · " + dominantText(), 32f, 468f, 11f, cMuted)
        timestamp(canvas, 504f)
    }

    private fun drawPressure(canvas: Canvas) {
        card(canvas, 16f, 16f, 344f, 330f)
        text(canvas, "Pression au niveau de la mer", 180f, 46f, 13f, cMuted, Paint.Align.CENTER)
        val ratio = Formatters.clamp((pressureShown - 960f) / 100f, 0f, 1f)
        val arc = RectF(dp(65f), dp(80f), dp(295f), dp(310f))
        strokePaint.color = withAlpha(cPress, 45)
        strokePaint.strokeWidth = dp(12f)
        canvas.drawArc(arc, 180f, 180f, false, strokePaint)
        strokePaint.color = cPress
        canvas.drawArc(arc, 180f, 180f * ratio, false, strokePaint)
        val angle = Math.toRadians((180f + 180f * ratio).toDouble())
        val cx = dp(180f)
        val cy = dp(195f)
        strokePaint.strokeWidth = dp(3f)
        canvas.drawLine(cx, cy, (cx + cos(angle) * dp(82f)).toFloat(), (cy + sin(angle) * dp(82f)).toFloat(), strokePaint)
        fillPaint.color = cPress
        canvas.drawCircle(cx, cy, dp(6f), fillPaint)
        text(canvas, "960", 62f, 326f, 10f, cMuted)
        text(canvas, "1010", 180f, 72f, 10f, cMuted, Paint.Align.CENTER)
        text(canvas, "1060", 298f, 326f, 10f, cMuted, Paint.Align.RIGHT)
        text(canvas, mainValue("prel", pressureShown, 1, "hPa"), 180f, 292f, 30f, cPress, Paint.Align.CENTER, true)

        card(canvas, 16f, 344f, 344f, 474f)
        text(canvas, "Pression absolue (station)", 32f, 374f, 13f, cMuted)
        valueUnit(canvas, "pabs", state?.data?.valeur("pabs")?.toFloat() ?: 0f, 1, "hPa", 32f, 416f, 30f, cPress)
        text(canvas, "Niveau mer · min / max · " + minMaxText(stats()?.prelMin, stats()?.prelMax, 1, "hPa"), 32f, 442f, 10f, cMuted)
        text(canvas, "Absolue · min / max · " + minMaxText(stats()?.pabsMin, stats()?.pabsMax, 1, "hPa"), 32f, 462f, 10f, cMuted)
        timestamp(canvas, 502f)
    }

    private fun drawSunSection(canvas: Canvas) {
        card(canvas, 16f, 16f, 344f, 260f)
        text(canvas, "Indice UV", 32f, 46f, 13f, cMuted)
        valueUnit(canvas, "uv", uvShown, 1, "", 32f, 106f, 44f, cSun)
        if (state?.data?.capteurs?.get("uv")?.valeur != null) {
            text(canvas, Formatters.uvLabel(uvShown), 32f, 142f, 15f, cSun, bold = true)
        }
        if (uvShown <= 0f) {
            drawMoon(canvas, 282f, 90f)
        } else {
            drawSun(canvas, 282f, 90f, uvShown)
        }

        val active = uvShown.roundToInt().coerceIn(0, 11)
        for (i in 0 until 11) {
            val left = 28f + i * 28f
            fillPaint.color = if (i < active) cSun else cSurfaceVariant
            canvas.drawRoundRect(RectF(dp(left), dp(176f), dp(left + 23f), dp(188f)), dp(4f), dp(4f), fillPaint)
        }
        text(canvas, "0", 28f, 210f, 10f, cMuted)
        text(canvas, "11+", 328f, 210f, 10f, cMuted, Paint.Align.RIGHT)

        smallCard(canvas, 16f, 274f, 172f, 360f, "Rayonnement", value("rad", 1, "W/m²"), cSun)
        smallCard(canvas, 184f, 274f, 344f, 360f, "Luminosité", value("lux", 0, "lx"), cSun)
        statsCard(canvas, 366f, "Max aujourd’hui", listOf(
            "Indice UV" to statsValue(stats()?.uvMax, 1, ""),
            "Rayonnement" to statsValue(stats()?.radMax, 1, "W/m²"),
            "Luminosité" to statsValue(stats()?.luxMax, 0, "lx")
        ))
        timestamp(canvas, 500f)
    }

    private fun drawThermometer(canvas: Canvas, x: Float, topY: Float, bottomY: Float, temperature: Float, presente: Boolean) {
        val ratio = if (presente) Formatters.clamp((temperature + 10f) / 50f, 0f, 1f) else 0f
        val couleur = if (presente) etatTemperature(temperature).second else cBorder

        // Graduations de −10 à 40 °C, comme sur le dashboard web
        val marques = listOf("40°", "30°", "20°", "10°", "0°", "−10°")
        strokePaint.color = cBorder
        strokePaint.strokeWidth = dp(1f)
        for (i in marques.indices) {
            val y = topY + (bottomY - topY) * i / (marques.size - 1)
            text(canvas, marques[i], x - 26f, y + 4f, 10f, cMuted, Paint.Align.RIGHT)
            canvas.drawLine(dp(x - 20f), dp(y), dp(x - 12f), dp(y), strokePaint)
        }

        // Tube
        strokePaint.strokeWidth = dp(2f)
        canvas.drawRoundRect(RectF(dp(x - 8f), dp(topY), dp(x + 8f), dp(bottomY)), dp(8f), dp(8f), strokePaint)

        // Mercure coloré selon l'état de l'air
        if (ratio > 0f) {
            val mercuryTop = bottomY - (bottomY - topY) * ratio
            fillPaint.color = couleur
            canvas.drawRoundRect(RectF(dp(x - 4f), dp(mercuryTop), dp(x + 4f), dp(bottomY)), dp(4f), dp(4f), fillPaint)
        }

        // Bulbe
        canvas.drawCircle(dp(x), dp(bottomY + 14f), dp(14f), strokePaint)
        fillPaint.color = couleur
        canvas.drawCircle(dp(x), dp(bottomY + 14f), dp(10f), fillPaint)
    }

    private fun etatTemperature(t: Float): Pair<String, Int> = when {
        t <= 0f -> "air glacé" to cInfo
        t < 10f -> "air frais" to cInfo
        t < 18f -> "air tempéré" to cOk
        t < 26f -> "air doux" to cOk
        t < 32f -> "air chaud" to cWarn
        else -> "chaleur forte" to cDanger
    }

    private fun drawDrop(canvas: Canvas, x: Float, y: Float) {
        val path = Path()
        path.moveTo(dp(x), dp(y - 38f))
        path.cubicTo(dp(x), dp(y - 38f), dp(x - 24f), dp(y - 4f), dp(x - 24f), dp(y + 12f))
        path.cubicTo(dp(x - 24f), dp(y + 38f), dp(x + 24f), dp(y + 38f), dp(x + 24f), dp(y + 12f))
        path.cubicTo(dp(x + 24f), dp(y - 4f), dp(x), dp(y - 38f), dp(x), dp(y - 38f))
        path.close()
        fillPaint.color = withAlpha(cRain, 45)
        strokePaint.color = cRain
        strokePaint.strokeWidth = dp(2f)
        canvas.drawPath(path, fillPaint)
        canvas.drawPath(path, strokePaint)
        canvas.drawLine(dp(x - 15f), dp(y + 14f), dp(x + 15f), dp(y + 14f + (4f * sin(phase * 6.28f)).toFloat()), strokePaint)
    }

    private fun drawCloud(canvas: Canvas, x: Float, y: Float, raining: Boolean) {
        fillPaint.color = withAlpha(cRain, 35)
        strokePaint.color = cRain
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

    private fun drawRainGauge(canvas: Canvas, left: Float, top: Float, right: Float, ratioValue: Float) {
        val ratio = Formatters.clamp(ratioValue, 0f, 1f)
        fillPaint.color = cSurfaceVariant
        canvas.drawRoundRect(RectF(dp(left), dp(top), dp(right), dp(top + 10f)), dp(5f), dp(5f), fillPaint)
        if (ratio > 0f) {
            fillPaint.color = cRain
            canvas.drawRoundRect(
                RectF(dp(left), dp(top), dp(left + (right - left) * ratio), dp(top + 10f)),
                dp(5f), dp(5f), fillPaint
            )
        }
    }

    private fun drawTurbine(canvas: Canvas, x: Float, y: Float, wind: Float) {
        strokePaint.color = cWind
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
        fillPaint.color = cWind
        canvas.drawCircle(dp(x), dp(y), dp(7f), fillPaint)
    }

    private fun drawCompass(canvas: Canvas, x: Float, y: Float, direction: Float) {
        strokePaint.color = cWind
        strokePaint.strokeWidth = dp(2f)
        canvas.drawCircle(dp(x), dp(y), dp(48f), strokePaint)
        text(canvas, "N", x, y - 54f, 10f, cMuted, Paint.Align.CENTER)
        text(canvas, "S", x, y + 64f, 10f, cMuted, Paint.Align.CENTER)
        text(canvas, "O", x - 58f, y + 4f, 10f, cMuted, Paint.Align.CENTER)
        text(canvas, "E", x + 58f, y + 4f, 10f, cMuted, Paint.Align.CENTER)
        canvas.save()
        canvas.rotate(direction, dp(x), dp(y))
        val path = Path()
        path.moveTo(dp(x), dp(y - 38f))
        path.lineTo(dp(x + 8f), dp(y))
        path.lineTo(dp(x), dp(y - 7f))
        path.lineTo(dp(x - 8f), dp(y))
        path.close()
        fillPaint.color = cWind
        canvas.drawPath(path, fillPaint)
        canvas.restore()
    }

    private fun drawMoon(canvas: Canvas, x: Float, y: Float) {
        val moon = Path()
        moon.addCircle(dp(x), dp(y), dp(30f), Path.Direction.CW)
        val cutout = Path()
        cutout.addCircle(dp(x + 14f), dp(y - 9f), dp(27f), Path.Direction.CW)
        moon.op(cutout, Path.Op.DIFFERENCE)
        fillPaint.color = withAlpha(cRain, 190)
        canvas.drawPath(moon, fillPaint)

        fillPaint.color = withAlpha(cSun, 180)
        canvas.drawCircle(dp(x - 45f), dp(y - 28f), dp(2f), fillPaint)
        canvas.drawCircle(dp(x + 38f), dp(y - 35f), dp(2.5f), fillPaint)
        canvas.drawCircle(dp(x + 48f), dp(y + 18f), dp(2f), fillPaint)
    }

    private fun drawSun(canvas: Canvas, x: Float, y: Float, uv: Float) {
        val intensity = Formatters.clamp(uv / 11f, 0.15f, 1f)
        fillPaint.color = withAlpha(cSun, (45 + 150 * intensity).toInt())
        canvas.drawCircle(dp(x), dp(y), dp(31f), fillPaint)
        fillPaint.color = withAlpha(cSun, 220)
        canvas.drawCircle(dp(x), dp(y), dp(19f), fillPaint)
        canvas.save()
        canvas.rotate(phase * 360f, dp(x), dp(y))
        strokePaint.color = cSun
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

    private fun stats(): StatsJour? = state?.data?.stats

    private fun statsValue(valeur: Double?, decimals: Int, unit: String): String {
        if (valeur == null) return context.getString(R.string.indisponible)
        return Formatters.format(valeur.toFloat(), decimals, unit)
    }

    private fun minMaxText(min: Double?, max: Double?, decimals: Int, unit: String): String {
        if (min == null && max == null) return context.getString(R.string.indisponible)
        val left = min?.let { Formatters.format(it.toFloat(), decimals, "") } ?: "—"
        val right = max?.let { Formatters.format(it.toFloat(), decimals, "") } ?: "—"
        return left + " / " + right + if (unit.isEmpty()) "" else " " + unit
    }

    private fun dominantText(): String {
        val dominant = stats()?.ventDominant ?: return context.getString(R.string.indisponible)
        return dominant.direction + " · " + Formatters.format(dominant.pct.toFloat(), 1, "%")
    }

    private fun maxGustTime(): String {
        val capteur = state?.data?.capteurs?.get("maxgust") ?: return context.getString(R.string.indisponible)
        return Formatters.heureCourte(capteur.heure ?: capteur.horodatage) ?: "indisponible"
    }

    private fun statsCard(canvas: Canvas, top: Float, title: String, rows: List<Pair<String, String>>) {
        val bottom = top + 42f + rows.size * 24f
        card(canvas, 16f, top, 344f, bottom)
        text(canvas, title, 32f, top + 26f, 12f, cMuted, bold = true)
        rows.forEachIndexed { index, row ->
            val y = top + 52f + index * 24f
            text(canvas, row.first, 32f, y, 11f, cMuted)
            text(canvas, row.second, 328f, y, 11f, cText, Paint.Align.RIGHT, true)
        }
    }

    private fun compactSmallCard(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, label: String, valueText: String, color: Int) {
        card(canvas, left, top, right, bottom)
        val center = (left + right) / 2f
        text(canvas, label, center, top + 18f, 10f, cMuted, Paint.Align.CENTER)
        val size = if (valueText.length > 12) 12f else 16f
        text(canvas, valueText, center, top + 42f, size, color, Paint.Align.CENTER, true)
    }

    private fun smallCard(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, label: String, valueText: String, color: Int) {
        card(canvas, left, top, right, bottom)
        val center = (left + right) / 2f
        text(canvas, label, center, top + 26f, 11f, cMuted, Paint.Align.CENTER)
        val size = if (valueText.length > 12) 13f else 19f
        text(canvas, valueText, center, top + 60f, size, color, Paint.Align.CENTER, true)
    }

    private fun gridCard(canvas: Canvas, index: Int, label: String, valueText: String, color: Int) {
        val column = index % 3
        val row = index / 3
        val left = 16f + column * 110f
        val top = 336f + row * 76f
        smallCard(canvas, left, top, left + 104f, top + 70f, label, valueText, color)
    }

    private fun card(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        val rect = RectF(dp(left), dp(top), dp(right), dp(bottom))
        fillPaint.color = cSurface
        canvas.drawRoundRect(rect, dp(20f), dp(20f), fillPaint)
        strokePaint.color = cBorder
        strokePaint.strokeWidth = dp(1f)
        canvas.drawRoundRect(rect, dp(20f), dp(20f), strokePaint)
    }

    private fun timestamp(canvas: Canvas, y: Float) {
        val data = state?.data
        val prefix = when {
            state?.stale == true -> "Périmé · "
            state?.fromCache == true -> "Cache · "
            else -> "Mis à jour · "
        }
        text(canvas, prefix + (data?.maj ?: "en attente"), 180f, y, 12f, cMuted, Paint.Align.CENTER)
    }

    private fun valueUnit(canvas: Canvas, cle: String, shown: Float, decimals: Int, unit: String, x: Float, y: Float, size: Float, color: Int) {
        val data = state?.data
        val present = data?.capteurs?.get(cle)?.valeur != null
        if (!present) {
            text(canvas, data?.let { context.getString(R.string.indisponible) } ?: "—", x, y, 18f, cMuted, bold = true)
            return
        }
        val valueText = Formatters.format(shown, decimals, "")
        text(canvas, valueText, x, y, size, color, bold = true)
        if (unit.isNotEmpty()) {
            val widthDp = textPaint.measureText(valueText) / (density * fontScale)
            text(canvas, unit, x + widthDp + 6f, y, size * 0.45f, cMuted)
        }
    }

    private fun mainValue(cle: String, shown: Float, decimals: Int, unit: String): String {
        val data = state?.data ?: return "—"
        val v = data.capteurs[cle]?.valeur ?: return context.getString(R.string.indisponible)
        return Formatters.format(shown, decimals, unit)
    }

    private fun directionText(cle: String, shown: Float): String {
        val data = state?.data ?: return "—"
        val v = data.capteurs[cle]?.valeur ?: return context.getString(R.string.indisponible)
        return Formatters.cardinal(shown)
    }

    private fun value(cle: String, decimals: Int, unit: String): String {
        val data = state?.data ?: return "—"
        val capteur = data.capteurs[cle] ?: return context.getString(R.string.indisponible)
        val v = capteur.valeur ?: return context.getString(R.string.indisponible)
        return Formatters.format(v.toFloat(), decimals, unit)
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
        textPaint.textSize = size * density * fontScale
        textPaint.textAlign = align
        textPaint.isFakeBoldText = bold
        canvas.drawText(valueText, dp(x), dp(y), textPaint)
    }

    private fun withAlpha(color: Int, alpha: Int): Int = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    private fun dp(value: Float): Float = value * density
}
