package re.willy.meteo

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class StatsJourTest {

    @Test
    fun parseLesStatistiquesDeLapiMobile() {
        val json = JSONObject(
            """{"ok":true,"maj":"2027-01-01 19:00:00","stats":{"date":"2027-01-01","temp_min":7.4,"temp_max":12.6,"hum_min":23,"hum_max":85,"prel_min":1004.1,"prel_max":1010.3,"pabs_min":972.7,"pabs_max":978.9,"uv_max":3,"rad_max":310.6,"lux_max":39317.7,"vent_dominant":{"direction":"NO","pct":24.9}}}"""
        )
        val data = MeteoParser.parse(json)
        assertNotNull(data.stats)
        val stats = data.stats!!
        assertEquals("2027-01-01", stats.date)
        assertEquals(7.4, stats.tempMin!!, 0.0001)
        assertEquals(12.6, stats.tempMax!!, 0.0001)
        assertEquals(23.0, stats.humMin!!, 0.0001)
        assertEquals(85.0, stats.humMax!!, 0.0001)
        assertEquals(1004.1, stats.prelMin!!, 0.0001)
        assertEquals(1010.3, stats.prelMax!!, 0.0001)
        assertEquals(3.0, stats.uvMax!!, 0.0001)
        assertEquals(310.6, stats.radMax!!, 0.0001)
        assertEquals(39317.7, stats.luxMax!!, 0.0001)
        assertEquals("NO", stats.ventDominant?.direction)
        assertEquals(24.9, stats.ventDominant?.pct!!, 0.0001)
    }

    @Test
    fun allerRetourCacheConserveLesStatistiques() {
        val original = MeteoData(
            ok = true,
            maj = "2027-01-01 19:00:00",
            capteurs = mapOf("temp" to Capteur(12.4, "2027-01-01 18:59:00", null)),
            manquants = emptyList(),
            stats = StatsJour(
                date = "2027-01-01",
                tempMin = 7.4,
                tempMax = 12.6,
                ventDominant = VentDominant("NO", 24.9)
            )
        )
        val relu = MeteoParser.parse(JSONObject(original.toJson()))
        assertEquals(original.stats, relu.stats)
        assertEquals(original.capteurs, relu.capteurs)
    }

    @Test
    fun statsAbsentesRestentNull() {
        assertNull(MeteoParser.parse(JSONObject("{}")).stats)
    }
}
