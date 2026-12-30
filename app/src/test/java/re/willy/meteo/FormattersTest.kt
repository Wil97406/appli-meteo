package re.willy.meteo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormattersTest {

    @Test
    fun formatAvecVirguleFrancaise() {
        assertEquals("12,4 °C", Formatters.format(12.44f, 1, "°C"))
        assertEquals("68 %", Formatters.format(68f, 0, "%"))
        assertEquals("2,3", Formatters.format(2.3f, 1, ""))
    }

    @Test
    fun cardinalPointsEtDegres() {
        assertEquals("N · 0°", Formatters.cardinal(0f))
        assertEquals("E · 90°", Formatters.cardinal(90f))
        assertEquals("NO · 315°", Formatters.cardinal(315f))
        assertEquals("NO · 315°", Formatters.cardinal(-45f))
    }

    @Test
    fun uvLabelSeuilsOMS() {
        assertEquals("Faible", Formatters.uvLabel(2f))
        assertEquals("Modéré", Formatters.uvLabel(3f))
        assertEquals("Élevé", Formatters.uvLabel(6f))
        assertEquals("Très élevé", Formatters.uvLabel(8f))
        assertEquals("Extrême", Formatters.uvLabel(11f))
    }

    @Test
    fun clampEtLerp() {
        assertEquals(0f, Formatters.clamp(-5f, 0f, 1f), 0.0001f)
        assertEquals(1f, Formatters.clamp(5f, 0f, 1f), 0.0001f)
        assertEquals(15f, Formatters.lerp(10f, 20f, 0.5f), 0.0001f)
        assertTrue(Formatters.uvLabel(0f) == "Faible")
    }
}
