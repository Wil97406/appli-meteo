package re.willy.meteo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class HistoireUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val historique: HistoriqueData? = null,
    val archives: ArchivesData? = null,
    val synthese: SyntheseData? = null
)

class HistoireViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(HistoireUiState())
    val state: StateFlow<HistoireUiState> = _state.asStateFlow()
    private var job: Job? = null

    fun chargerHistorique(capteur: String, periode: String, date: String) {
        lancer("historique", mapOf("capteur" to capteur, "periode" to periode, "date" to date)) { json ->
            _state.update { it.copy(historique = HistoireParser.parseHistorique(json)) }
        }
    }

    fun chargerArchives(mois: String, periode: String) {
        lancer("archives", mapOf("mois" to mois, "periode" to periode)) { json ->
            _state.update { it.copy(archives = HistoireParser.parseArchives(json)) }
        }
    }

    fun chargerSynthese(vue: String, cle: String?) {
        job?.cancel()
        job = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val credentials = Prefs.credentials(getApplication())
                    ?: throw ApiException(401, "Identifiants absents")
                val params = mutableMapOf("vue" to vue)
                if (cle != null) params["s"] = cle
                val json = withContext(Dispatchers.IO) {
                    Api.fetchRaw("synthese", credentials.first, credentials.second, params)
                }
                var precedente: JSONObject? = null
                val liste = json.optJSONArray("liste")
                val cleCourante = json.optString("cle").ifBlank { null }
                if (liste != null && cleCourante != null) {
                    for (i in 0 until liste.length()) {
                        val o = liste.optJSONObject(i) ?: continue
                        if (o.optString("debut") == cleCourante && i + 1 < liste.length()) {
                            val prec = liste.optJSONObject(i + 1)?.optString("debut")?.ifBlank { null }
                            if (prec != null) {
                                val paramsPrec = mutableMapOf("vue" to vue, "s" to prec)
                                precedente = withContext(Dispatchers.IO) {
                                    try {
                                        Api.fetchRaw("synthese", credentials.first, credentials.second, paramsPrec).optJSONObject("ligne")
                                    } catch (_: Exception) {
                                        null
                                    }
                                }
                            }
                            break
                        }
                    }
                }
                _state.update {
                    it.copy(loading = false, synthese = HistoireParser.parseSynthese(json, precedente))
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = Errors.messageErreur(e)) }
            }
        }
    }

    private fun lancer(groupe: String, params: Map<String, String>, miseAJour: (JSONObject) -> Unit) {
        job?.cancel()
        job = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val credentials = Prefs.credentials(getApplication())
                    ?: throw ApiException(401, "Identifiants absents")
                val json = withContext(Dispatchers.IO) {
                    Api.fetchRaw(groupe, credentials.first, credentials.second, params)
                }
                miseAJour(json)
                _state.update { it.copy(loading = false) }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = Errors.messageErreur(e)) }
            }
        }
    }
}
