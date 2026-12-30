package re.willy.meteo

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONObject

object Prefs {
    private const val FICHIER = "meteo_prefs"
    private const val CLE_ID = "id"
    private const val CLE_MDP = "mdp"
    private const val CLE_THEME = "theme"
    private const val CLE_ANIMATIONS = "animations"
    private const val CLE_CACHE = "cache"
    private const val CLE_CACHE_TIME = "cache_time"
    private const val CACHE_MAX_MS = 30 * 60 * 1000L

    private fun prefs(context: Context): SharedPreferences {
        val cle = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            FICHIER,
            cle,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun hasCredentials(context: Context): Boolean = credentials(context) != null

    fun credentials(context: Context): Pair<String, String>? {
        val p = prefs(context)
        val id = p.getString(CLE_ID, "").orEmpty()
        val mdp = p.getString(CLE_MDP, "").orEmpty()
        return if (id.isBlank() || mdp.isBlank()) null else Pair(id, mdp)
    }

    fun saveCredentials(context: Context, id: String, mdp: String) {
        prefs(context).edit().putString(CLE_ID, id).putString(CLE_MDP, mdp).apply()
    }

    fun clearCredentials(context: Context) {
        prefs(context).edit()
            .remove(CLE_ID)
            .remove(CLE_MDP)
            .remove(CLE_CACHE)
            .remove(CLE_CACHE_TIME)
            .apply()
    }

    fun themeMode(context: Context): Int = prefs(context).getInt(
        CLE_THEME,
        AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    )

    fun setThemeMode(context: Context, mode: Int) {
        prefs(context).edit().putInt(CLE_THEME, mode).apply()
    }

    fun animationsEnabled(context: Context): Boolean = prefs(context).getBoolean(CLE_ANIMATIONS, true)

    fun setAnimationsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(CLE_ANIMATIONS, enabled).apply()
    }

    fun saveCache(context: Context, raw: String) {
        prefs(context).edit()
            .putString(CLE_CACHE, raw)
            .putLong(CLE_CACHE_TIME, System.currentTimeMillis())
            .apply()
    }

    fun readCache(context: Context): Pair<MeteoData, Long>? {
        val p = prefs(context)
        val raw = p.getString(CLE_CACHE, null) ?: return null
        val timestamp = p.getLong(CLE_CACHE_TIME, 0L)
        if (timestamp <= 0L || System.currentTimeMillis() - timestamp > CACHE_MAX_MS) return null
        return try {
            Pair(MeteoParser.parse(JSONObject(raw)), timestamp)
        } catch (_: Exception) {
            null
        }
    }
}
