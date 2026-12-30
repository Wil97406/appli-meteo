package re.willy.meteo

import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

class ApiException(val code: Int, message: String) : Exception(message)

object Api {
    const val URL_API = "https://meteomaison.willy.re/home_assistant/meteo/api_mobile.php"

    fun fetch(groupe: String, identifiant: String, motDePasse: String): ApiResponse {
        require(groupe in setOf("tout", "vent", "autres")) { "Groupe API invalide" }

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

            val corps = JSONObject().put("groupe", groupe).toString()
            connexion.outputStream.use { it.write(corps.toByteArray(StandardCharsets.UTF_8)) }

            val code = connexion.responseCode
            val flux = if (code in 200..299) connexion.inputStream else connexion.errorStream
            val texte = flux?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw ApiException(code, "HTTP $code")

            val data = MeteoParser.parse(JSONObject(texte))
            if (!data.ok) throw ApiException(code, "Réponse métier invalide")
            return ApiResponse(data = data, raw = texte)
        } finally {
            connexion.disconnect()
        }
    }
}
