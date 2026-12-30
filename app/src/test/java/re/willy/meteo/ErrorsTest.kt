package re.willy.meteo

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.UnknownHostException

class ErrorsTest {

    @Test
    fun messagesErreurHttp() {
        assertEquals("Identifiants refusés", Errors.messageErreur(ApiException(401, "HTTP 401")))
        assertEquals("Trop de tentatives, réessayez plus tard", Errors.messageErreur(ApiException(429, "HTTP 429")))
        assertEquals("Serveur indisponible (500)", Errors.messageErreur(ApiException(500, "HTTP 500")))
    }

    @Test
    fun messageErreurReseau() {
        assertEquals("Réseau indisponible", Errors.messageErreur(UnknownHostException("hote")))
    }
}
