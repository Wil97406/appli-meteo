package re.willy.meteo

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeteoParserTest {

    @Test
    fun parseCapteursValides() {
        val json = JSONObject(
            """{"ok":true,"maj":"30/12/2026 18:32:05","capteurs":{"temp":{"valeur":12.4,"horodatage":"18:32:00"},"hum":{"valeur":"68"}},"manquants":["vpd"]}"""
        )
        val data = MeteoParser.parse(json)
        assertTrue(data.ok)
        assertEquals("30/12/2026 18:32:05", data.maj)
        assertEquals(12.4, data.valeur("temp")!!, 0.0001)
        assertEquals(68.0, data.valeur("hum")!!, 0.0001)
        assertEquals(listOf("vpd"), data.manquants)
        assertNull(data.valeur("inconnu"))
    }

    @Test
    fun parseValeursNullesEtAbsentes() {
        val json = JSONObject("""{"ok":true,"capteurs":{"temp":{"valeur":null}},"manquants":[]}""")
        val data = MeteoParser.parse(json)
        assertNull(data.valeur("temp"))
        assertTrue(data.manquants.isEmpty())
    }

    @Test
    fun parseReponseInvalide() {
        val data = MeteoParser.parse(JSONObject("{}"))
        assertFalse(data.ok)
        assertTrue(data.capteurs.isEmpty())
    }

    @Test
    fun allerRetourToJsonParse() {
        val original = MeteoData(
            ok = true,
            maj = "18:32",
            capteurs = mapOf("temp" to Capteur(12.4, "18:32:00", "18:32")),
            manquants = listOf("vpd")
        )
        val relu = MeteoParser.parse(JSONObject(original.toJson()))
        assertEquals(original.capteurs["temp"]?.valeur, relu.capteurs["temp"]?.valeur)
        assertEquals(original.capteurs["temp"]?.horodatage, relu.capteurs["temp"]?.horodatage)
        assertEquals(original.manquants, relu.manquants)
        assertEquals(original.maj, relu.maj)
    }
}
