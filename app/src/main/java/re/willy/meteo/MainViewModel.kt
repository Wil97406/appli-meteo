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
    val errorVent: String? = null,
    val errorAutres: String? = null,
    val errorStats: String? = null,
    val fromCache: Boolean = false,
    val cacheTime: Long? = null,
    val stale: Boolean = false
) {
    val error: String?
        get() = listOfNotNull(errorVent, errorAutres, errorStats).joinToString(" · ").ifBlank { null }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var ventJob: Job? = null
    private var autresJob: Job? = null
    private var statsJob: Job? = null
    private var surveillanceJob: Job? = null
    private val ventMutex = Mutex()
    private val autresMutex = Mutex()
    private val statsMutex = Mutex()

    init {
        Prefs.readCache(getApplication())?.let { (data, timestamp) ->
            _state.value = UiState(
                data = data,
                fromCache = true,
                cacheTime = timestamp,
                stale = Fusion.estPerime(timestamp, System.currentTimeMillis())
            )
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
        if (statsJob?.isActive != true) {
            statsJob = viewModelScope.launch {
                while (isActive) {
                    refreshGroup("stats")
                    delay(300_000)
                }
            }
        }
        if (surveillanceJob?.isActive != true) {
            surveillanceJob = viewModelScope.launch {
                while (isActive) {
                    delay(30_000)
                    verifierPeremption()
                }
            }
        }
    }

    fun stopRefresh() {
        ventJob?.cancel()
        ventJob = null
        autresJob?.cancel()
        autresJob = null
        statsJob?.cancel()
        statsJob = null
        surveillanceJob?.cancel()
        surveillanceJob = null
    }

    fun refreshManual() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, errorVent = null, errorAutres = null, errorStats = null) }
            coroutineScope {
                listOf(
                    async { refreshGroup("vent") },
                    async { refreshGroup("autres") },
                    async { refreshGroup("stats") }
                ).awaitAll()
            }
            _state.update { it.copy(loading = false) }
        }
    }

    private fun verifierPeremption() {
        _state.update {
            val perime = it.cacheTime?.let { t -> Fusion.estPerime(t, System.currentTimeMillis()) } == true
            if (perime != it.stale) it.copy(stale = perime) else it
        }
    }

    private suspend fun refreshGroup(groupe: String) {
        val mutex = when (groupe) {
            "vent" -> ventMutex
            "stats" -> statsMutex
            else -> autresMutex
        }
        if (mutex.isLocked) return

        mutex.withLock {
            val credentials = Prefs.credentials(getApplication())
            if (credentials == null) {
                _state.update {
                    it.copy(
                        loading = false,
                        errorVent = "Identifiants absents",
                        errorAutres = "Identifiants absents",
                        errorStats = "Identifiants absents"
                    )
                }
                return@withLock
            }
            try {
                val response = withContext(Dispatchers.IO) {
                    Api.fetch(groupe, credentials.first, credentials.second)
                }
                fusionner(response, groupe)
            } catch (e: Exception) {
                val message = Errors.messageErreur(e)
                _state.update {
                    when (groupe) {
                        "vent" -> it.copy(loading = false, errorVent = message)
                        "stats" -> it.copy(loading = false, errorStats = message)
                        else -> it.copy(loading = false, errorAutres = message)
                    }
                }
            }
        }
    }

    private fun fusionner(response: ApiResponse, groupe: String) {
        val fusion = Fusion.fusionner(_state.value.data, response.data)
        val maintenant = System.currentTimeMillis()
        Prefs.saveCache(getApplication(), fusion.toJson())
        _state.update {
            it.copy(
                data = fusion,
                loading = false,
                fromCache = false,
                cacheTime = maintenant,
                stale = false,
                errorVent = if (groupe == "vent") null else it.errorVent,
                errorAutres = if (groupe == "autres") null else it.errorAutres,
                errorStats = if (groupe == "stats") null else it.errorStats
            )
        }
    }
}
