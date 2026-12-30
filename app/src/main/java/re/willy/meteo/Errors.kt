package re.willy.meteo

object Errors {

    fun messageErreur(e: Exception): String = when (e) {
        is ApiException -> when (e.code) {
            401 -> "Identifiants refusés"
            429 -> "Trop de tentatives, réessayez plus tard"
            else -> "Serveur indisponible (${e.code})"
        }
        else -> "Réseau indisponible"
    }
}
