package re.willy.meteo

import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object Formatters {

    private val REGEX_HEURE = Regex("(\\d{2}):(\\d{2})")

    fun format(valeur: Float, decimals: Int, unit: String): String {
        val nombre = String.format(Locale.FRANCE, "%." + decimals + "f", valeur)
        return if (unit.isEmpty()) nombre else nombre + " " + unit
    }

    fun cardinal(degrees: Float): String {
        val points = arrayOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSO", "SO", "OSO", "O", "ONO", "NO", "NNO")
        val normalized = ((degrees % 360f) + 360f) % 360f
        return points[(normalized / 22.5f).roundToInt() % 16] + " · " + normalized.roundToInt() + "°"
    }

    fun uvLabel(uv: Float): String = when {
        uv <= 2f -> "Faible"
        uv <= 5f -> "Modéré"
        uv <= 7f -> "Élevé"
        uv <= 10f -> "Très élevé"
        else -> "Extrême"
    }

    fun heureCourte(valeur: String?): String? {
        if (valeur.isNullOrBlank()) return null
        val match = REGEX_HEURE.find(valeur) ?: return null
        return match.groupValues[1] + " h " + match.groupValues[2]
    }

    fun clamp(value: Float, minValue: Float, maxValue: Float): Float = max(minValue, min(maxValue, value))

    fun lerp(start: Float, end: Float, fraction: Float): Float = start + (end - start) * fraction
}
