package re.willy.meteo

import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

class ApiException(val code: Int, message: String) : Exception(message)

object Api {
    const val URL_API = "https://meteomaison.willy.re/home_assistant/meteo/api_mobile.php"
    private val GROUPES = setOf("tout", "vent", "autres", "stats", "historique", "archives", "synthese")

    fun fetchRaw(groupe: String, identifiant: String, motDePasse: String, params: Map<String, String> = emptyMap()): JSONObject {
        require(groupe in GROUPES) { "Groupe API invalide" }

        val connexion = URL(URL_API).openConnection() as HttpURLConnection
        try {
            connexion.requestMethod = "POST"
            connexion.doOutput = true
            connexion.connectTimeout = 10_000
            connexion.readTimeout = 15_000
            connexion.setRequestProperty("Accept", "application/json")
            connexion.setRequestProperty("Content-Type", "application/json; charset=utf-8")

            val auth = Base64.encodeToString(
                "$identifiant:$motDePasse".toByteArray(StandardCharsets.UTF_8),
                Base64.NO_WRAP
            )
            connexion.setRequestProperty("Authorization", "Basic $auth")
            connexion.setRequestProperty("X-Auth-Mobile", "Basic $auth")

            val corps = JSONObject().put("groupe", groupe)
            params.forEach { (cle, valeur) -> corps.put(cle, valeur) }
            connexion.outputStream.use { it.write(corps.toString().toByteArray(StandardCharsets.UTF_8)) }

            val code = connexion.responseCode
            val flux = if (code in 200..299) connexion.inputStream else connexion.errorStream
            val texte = flux?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw ApiException(code, "HTTP $code")

            val json = JSONObject(texte)
            if (!json.optBoolean("ok", false)) throw ApiException(code, "Réponse métier invalide")
            return json
        } finally {
            connexion.disconnect()
        }
    }

    fun fetch(groupe: String, identifiant: String, motDePasse: String): ApiResponse {
        val json = fetchRaw(groupe, identifiant, motDePasse)
        val data = MeteoParser.parse(json)
        return ApiResponse(data = data, raw = json.toString())
    }
}
