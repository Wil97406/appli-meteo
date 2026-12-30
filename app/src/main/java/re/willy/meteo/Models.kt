package re.willy.meteo

import org.json.JSONArray
import org.json.JSONObject

data class Capteur(
    val valeur: Double?,
    val horodatage: String?,
    val heure: String? = null
)

data class MeteoData(
    val ok: Boolean,
    val maj: String?,
    val capteurs: Map<String, Capteur>,
    val manquants: List<String>
) {
    fun valeur(cle: String): Double? = capteurs[cle]?.valeur

    fun horodatage(cle: String): String? = capteurs[cle]?.horodatage

    fun toJson(): String {
        val root = JSONObject()
            .put("ok", ok)
            .put("maj", maj ?: JSONObject.NULL)
        val capsules = JSONObject()
        capteurs.forEach { (cle, capteur) ->
            capsules.put(
                cle,
                JSONObject()
                    .put("valeur", capteur.valeur ?: JSONObject.NULL)
                    .put("horodatage", capteur.horodatage ?: JSONObject.NULL)
                    .put("heure", capteur.heure ?: JSONObject.NULL)
            )
        }
        val absents = JSONArray()
        manquants.forEach { absents.put(it) }
        return root.put("capteurs", capsules).put("manquants", absents).toString()
    }
}

data class ApiResponse(
    val data: MeteoData,
    val raw: String
)

object MeteoParser {
    private fun texte(obj: JSONObject, cle: String): String? {
        if (!obj.has(cle) || obj.isNull(cle)) return null
        return obj.optString(cle).ifBlank { null }
    }

    private fun nombre(obj: JSONObject, cle: String): Double? {
        if (!obj.has(cle) || obj.isNull(cle)) return null
        return when (val valeur = obj.opt(cle)) {
            is Number -> valeur.toDouble()
            is String -> valeur.toDoubleOrNull()
            else -> null
        }
    }

    fun parse(json: JSONObject): MeteoData {
        val capteurs = mutableMapOf<String, Capteur>()
        val objets = json.optJSONObject("capteurs")
        if (objets != null) {
            val cles = objets.keys()
            while (cles.hasNext()) {
                val cle = cles.next()
                val item = objets.optJSONObject(cle) ?: continue
                capteurs[cle] = Capteur(
                    valeur = nombre(item, "valeur"),
                    horodatage = texte(item, "horodatage"),
                    heure = texte(item, "heure")
                )
            }
        }

        val manquants = mutableListOf<String>()
        val absents = json.optJSONArray("manquants")
        if (absents != null) {
            for (i in 0 until absents.length()) {
                absents.optString(i).takeIf { it.isNotBlank() }?.let { manquants.add(it) }
            }
        }

        return MeteoData(
            ok = json.optBoolean("ok", false),
            maj = texte(json, "maj"),
            capteurs = capteurs,
            manquants = manquants
        )
    }
}
