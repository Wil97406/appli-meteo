package re.willy.meteo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class UiState(
    val data: MeteoData? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val fromCache: Boolean = false,
    val cacheTime: Long? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var ventJob: Job? = null
    private var autresJob: Job? = null
    private val ventMutex = Mutex()
    private val autresMutex = Mutex()

    init {
        Prefs.readCache(getApplication())?.let { (data, timestamp) ->
            _state.value = UiState(data = data, fromCache = true, cacheTime = timestamp)
        }
    }

    fun startRefresh() {
        if (ventJob?.isActive != true) {
            ventJob = viewModelScope.launch {
                while (isActive) {
                    refreshGroup("vent")
                    delay(5_000)
                }
            }
        }
        if (autresJob?.isActive != true) {
            autresJob = viewModelScope.launch {
                while (isActive) {
                    refreshGroup("autres")
                    delay(30_000)
                }
            }
        }
    }

    fun stopRefresh() {
        ventJob?.cancel()
        autresJob?.cancel()
        ventJob = null
        autresJob = null
    }

    fun refreshManual() {
        viewModelScope.launch {
            coroutineScope {
                listOf(
                    async { refreshGroup("vent", manual = true) },
                    async { refreshGroup("autres", manual = true) }
                ).awaitAll()
            }
        }
    }

    private suspend fun refreshGroup(groupe: String, manual: Boolean = false) {
        val mutex = if (groupe == "vent") ventMutex else autresMutex
        if (mutex.isLocked) return

        mutex.withLock {
            val credentials = Prefs.credentials(getApplication())
            if (credentials == null) {
                _state.update { it.copy(loading = false, error = "Identifiants absents") }
                return@withLock
            }
            if (manual) _state.update { it.copy(loading = true, error = null) }

            try {
                val response = withContext(Dispatchers.IO) {
                    Api.fetch(groupe, credentials.first, credentials.second)
                }
                fusionner(response)
            } catch (e: Exception) {
                _state.update {
                    it.copy(loading = false, error = messageErreur(e))
                }
            }
        }
    }

    private fun fusionner(response: ApiResponse) {
        val actuel = _state.value.data
        val fusion = response.data.copy(
            capteurs = actuel?.capteurs.orEmpty() + response.data.capteurs,
            manquants = (actuel?.manquants.orEmpty() + response.data.manquants).distinct()
        )
        Prefs.saveCache(getApplication(), fusion.toJson())
        _state.value = UiState(
            data = fusion,
            loading = false,
            error = null,
            fromCache = false,
            cacheTime = System.currentTimeMillis()
        )
    }

    private fun messageErreur(e: Exception): String = when (e) {
        is ApiException -> when (e.code) {
            401 -> "Identifiants refusés"
            429 -> "Trop de tentatives, réessayez plus tard"
            else -> "Serveur indisponible (${e.code})"
        }
        else -> "Réseau indisponible"
    }
}
