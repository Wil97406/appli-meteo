package re.willy.meteo

import org.json.JSONArray
import org.json.JSONObject

data class Capteur(
    val valeur: Double?,
    val horodatage: String?,
    val heure: String? = null
)

data class VentDominant(
    val direction: String,
    val pct: Double
) {
    fun toJson(): JSONObject = JSONObject()
        .put("direction", direction)
        .put("pct", pct)
}

data class StatsJour(
    val date: String? = null,
    val tempMin: Double? = null,
    val tempMax: Double? = null,
    val humMin: Double? = null,
    val humMax: Double? = null,
    val prelMin: Double? = null,
    val prelMax: Double? = null,
    val pabsMin: Double? = null,
    val pabsMax: Double? = null,
    val uvMax: Double? = null,
    val radMax: Double? = null,
    val luxMax: Double? = null,
    val ventDominant: VentDominant? = null
) {
    fun toJson(): JSONObject = JSONObject()
        .put("date", date ?: JSONObject.NULL)
        .put("temp_min", tempMin ?: JSONObject.NULL)
        .put("temp_max", tempMax ?: JSONObject.NULL)
        .put("hum_min", humMin ?: JSONObject.NULL)
        .put("hum_max", humMax ?: JSONObject.NULL)
        .put("prel_min", prelMin ?: JSONObject.NULL)
        .put("prel_max", prelMax ?: JSONObject.NULL)
        .put("pabs_min", pabsMin ?: JSONObject.NULL)
        .put("pabs_max", pabsMax ?: JSONObject.NULL)
        .put("uv_max", uvMax ?: JSONObject.NULL)
        .put("rad_max", radMax ?: JSONObject.NULL)
        .put("lux_max", luxMax ?: JSONObject.NULL)
        .put("vent_dominant", ventDominant?.toJson() ?: JSONObject.NULL)

    companion object {
        fun fromJson(obj: JSONObject): StatsJour {
            val dominantObj = obj.optJSONObject("vent_dominant")
            val dominant = dominantObj?.let { item ->
                val direction = MeteoParser.texte(item, "direction")
                val pct = MeteoParser.nombre(item, "pct")
                if (direction == null || pct == null) null else VentDominant(direction, pct)
            }
            return StatsJour(
                date = MeteoParser.texte(obj, "date"),
                tempMin = MeteoParser.nombre(obj, "temp_min"),
                tempMax = MeteoParser.nombre(obj, "temp_max"),
                humMin = MeteoParser.nombre(obj, "hum_min"),
                humMax = MeteoParser.nombre(obj, "hum_max"),
                prelMin = MeteoParser.nombre(obj, "prel_min"),
                prelMax = MeteoParser.nombre(obj, "prel_max"),
                pabsMin = MeteoParser.nombre(obj, "pabs_min"),
                pabsMax = MeteoParser.nombre(obj, "pabs_max"),
                uvMax = MeteoParser.nombre(obj, "uv_max"),
                radMax = MeteoParser.nombre(obj, "rad_max"),
                luxMax = MeteoParser.nombre(obj, "lux_max"),
                ventDominant = dominant
            )
        }
    }
}

data class MeteoData(
    val ok: Boolean,
    val maj: String?,
    val capteurs: Map<String, Capteur>,
    val manquants: List<String>,
    val stats: StatsJour? = null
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
        return root
            .put("capteurs", capsules)
            .put("manquants", absents)
            .put("stats", stats?.toJson() ?: JSONObject.NULL)
            .toString()
    }
}

data class ApiResponse(
    val data: MeteoData,
    val raw: String
)

object MeteoParser {
    internal fun texte(obj: JSONObject, cle: String): String? {
        if (!obj.has(cle) || obj.isNull(cle)) return null
        return obj.optString(cle).ifBlank { null }
    }

    internal fun nombre(obj: JSONObject, cle: String): Double? {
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
            manquants = manquants,
            stats = json.optJSONObject("stats")?.let { StatsJour.fromJson(it) }
        )
    }
}
