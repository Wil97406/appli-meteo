package re.willy.meteo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FusionTest {

    @Test
    fun fusionConserveLesCapteursDesDeuxGroupes() {
        val actuel = MeteoData(true, null, mapOf("temp" to Capteur(12.0, null)), emptyList())
        val nouveau = MeteoData(true, null, mapOf("wind" to Capteur(14.5, null)), emptyList())
        val fusion = Fusion.fusionner(actuel, nouveau)
        assertEquals(12.0, fusion.valeur("temp")!!, 0.0001)
        assertEquals(14.5, fusion.valeur("wind")!!, 0.0001)
    }

    @Test
    fun fusionMetAJourUneValeurExistante() {
        val actuel = MeteoData(true, null, mapOf("temp" to Capteur(12.0, null)), emptyList())
        val nouveau = MeteoData(true, null, mapOf("temp" to Capteur(13.1, null)), emptyList())
        val fusion = Fusion.fusionner(actuel, nouveau)
        assertEquals(13.1, fusion.valeur("temp")!!, 0.0001)
    }

    @Test
    fun capteurRevenuEstRetireDesManquants() {
        val actuel = MeteoData(true, null, emptyMap(), listOf("vpd"))
        val nouveau = MeteoData(true, null, mapOf("vpd" to Capteur(8.2, null)), emptyList())
        val fusion = Fusion.fusionner(actuel, nouveau)
        assertTrue(fusion.manquants.isEmpty())
    }

    @Test
    fun manquantToujoursAbsentEstConserve() {
        val actuel = MeteoData(true, null, emptyMap(), listOf("vpd"))
        val nouveau = MeteoData(true, null, mapOf("temp" to Capteur(12.0, null)), emptyList())
        assertEquals(listOf("vpd"), Fusion.fusionner(actuel, nouveau).manquants)
    }

    @Test
    fun peremptionApresTrenteMinutes() {
        val maintenant = 1_000_000_000L
        assertFalse(Fusion.estPerime(maintenant - 29 * 60 * 1000L, maintenant))
        assertTrue(Fusion.estPerime(maintenant - 31 * 60 * 1000L, maintenant))
        assertTrue(Fusion.estPerime(0L, maintenant))
    }
}
