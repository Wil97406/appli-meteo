package re.willy.meteo

object Fusion {

    const val CACHE_MAX_MS = 30 * 60 * 1000L

    fun estPerime(timestamp: Long, maintenant: Long, maxMs: Long = CACHE_MAX_MS): Boolean =
        timestamp <= 0L || maintenant - timestamp > maxMs

    fun fusionner(actuel: MeteoData?, nouveau: MeteoData): MeteoData {
        val capteurs = LinkedHashMap<String, Capteur>()
        actuel?.capteurs?.let { capteurs.putAll(it) }
        capteurs.putAll(nouveau.capteurs)
        val manquants = (actuel?.manquants.orEmpty() + nouveau.manquants)
            .distinct()
            .filterNot { capteurs.containsKey(it) }
        return nouveau.copy(
            capteurs = capteurs,
            manquants = manquants,
            stats = nouveau.stats ?: actuel?.stats
        )
    }
}
