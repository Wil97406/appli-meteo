package re.willy.meteo

import org.json.JSONObject

data class HistPoint(
    val nul: Boolean = false,
    val mn: Double? = null,
    val av: Double? = null,
    val mx: Double? = null,
    val sum: Double? = null,
    val pk: Double? = null,
    val m: Int? = null,
    val d: Int? = null
)

data class HistoriqueData(
    val items: List<HistPoint>,
    val debut: String?,
    val today: String?,
    val erreur: String?
)

data class ArchiveJour(
    val j: Int,
    val tempMin: Double?,
    val tempMax: Double?,
    val tempMoy: Double?,
    val pluieCumul: Double?,
    val rafaleMax: Double?,
    val ventMoy: Double?,
    val uvMax: Double?,
    val lever: String?,
    val coucher: String?,
    val tempMinHeure: String?,
    val tempMaxHeure: String?,
    val rafaleMaxHeure: String?
)

data class ArchivesData(
    val mois: String?,
    val dispo: List<String>,
    val jours: List<ArchiveJour>
)

data class SynthesePeriode(val debut: String, val fin: String?)

data class SyntheseData(
    val vue: String,
    val liste: List<SynthesePeriode>,
    val cle: String?,
    val ligne: JSONObject?,
    val lignePrecedente: JSONObject?
)

object HistoireParser {

    fun doubleOrNull(obj: JSONObject, cle: String): Double? {
        if (!obj.has(cle) || obj.isNull(cle)) return null
        return when (val v = obj.opt(cle)) {
            is Number -> v.toDouble()
            is String -> v.toDoubleOrNull()
            else -> null
        }
    }

    fun texteOrNull(obj: JSONObject, cle: String): String? {
        if (!obj.has(cle) || obj.isNull(cle)) return null
        return obj.optString(cle).ifBlank { null }
    }

    fun parseHistorique(json: JSONObject): HistoriqueData {
        val items = mutableListOf<HistPoint>()
        val tableau = json.optJSONArray("items")
        if (tableau != null) {
            for (i in 0 until tableau.length()) {
                val o = tableau.optJSONObject(i) ?: continue
                items.add(HistPoint(
                    nul = o.optBoolean("nul", false),
                    mn = doubleOrNull(o, "mn"),
                    av = doubleOrNull(o, "av"),
                    mx = doubleOrNull(o, "mx"),
                    sum = doubleOrNull(o, "sum"),
                    pk = doubleOrNull(o, "pk"),
                    m = if (o.has("m")) o.optInt("m") else null,
                    d = if (o.has("d")) o.optInt("d") else null
                ))
            }
        }
        return HistoriqueData(
            items = items,
            debut = texteOrNull(json, "debut"),
            today = texteOrNull(json, "today"),
            erreur = texteOrNull(json, "erreur")
        )
    }

    fun parseArchives(json: JSONObject): ArchivesData {
        val dispo = mutableListOf<String>()
        val tableauDispo = json.optJSONArray("dispo")
        if (tableauDispo != null) {
            for (i in 0 until tableauDispo.length()) {
                tableauDispo.optString(i).takeIf { it.isNotBlank() }?.let { dispo.add(it) }
            }
        }
        val jours = mutableListOf<ArchiveJour>()
        val tableauJours = json.optJSONArray("jours")
        if (tableauJours != null) {
            for (i in 0 until tableauJours.length()) {
                val o = tableauJours.optJSONObject(i) ?: continue
                jours.add(ArchiveJour(
                    j = o.optInt("j"),
                    tempMin = doubleOrNull(o, "temp_min"),
                    tempMax = doubleOrNull(o, "temp_max"),
                    tempMoy = doubleOrNull(o, "temp_moy"),
                    pluieCumul = doubleOrNull(o, "pluie_cumul"),
                    rafaleMax = doubleOrNull(o, "rafale_max"),
                    ventMoy = doubleOrNull(o, "vent_moy"),
                    uvMax = doubleOrNull(o, "uv_max"),
                    lever = texteOrNull(o, "lever_h"),
                    coucher = texteOrNull(o, "coucher_h"),
                    tempMinHeure = texteOrNull(o, "temp_min_heure"),
                    tempMaxHeure = texteOrNull(o, "temp_max_heure"),
                    rafaleMaxHeure = texteOrNull(o, "rafale_max_heure")
                ))
            }
        }
        return ArchivesData(mois = texteOrNull(json, "mois"), dispo = dispo, jours = jours)
    }

    fun parseSynthese(json: JSONObject, lignePrecedente: JSONObject?): SyntheseData {
        val liste = mutableListOf<SynthesePeriode>()
        val tableau = json.optJSONArray("liste")
        if (tableau != null) {
            for (i in 0 until tableau.length()) {
                val o = tableau.optJSONObject(i) ?: continue
                val debut = texteOrNull(o, "debut") ?: continue
                liste.add(SynthesePeriode(debut = debut, fin = texteOrNull(o, "fin")))
            }
        }
        return SyntheseData(
            vue = texteOrNull(json, "vue") ?: "semaine",
            liste = liste,
            cle = texteOrNull(json, "cle"),
            ligne = json.optJSONObject("ligne"),
            lignePrecedente = lignePrecedente
        )
    }
}
