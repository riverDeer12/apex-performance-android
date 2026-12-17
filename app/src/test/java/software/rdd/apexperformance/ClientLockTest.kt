package software.rdd.apexperformance

import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.ui.home.ClientLockStatus

// isLocked from current-client: only true locks the client.
class ClientLockTest {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private fun status(body: String) = json.decodeFromString<ClientLockStatus>(body)

    @Test
    fun usedUpPackageLocksTheClient() {
        assertTrue(status("""{"credits":0,"plan":"PrivateCoaching","isLocked":true}""").locks)
    }

    @Test
    fun clientWithAPackageOrAnOlderApiStaysOpen() {
        assertFalse(status("""{"credits":0,"plan":"PrivateCoaching","isLocked":false}""").locks)
        // An API without the field.
        assertFalse(status("""{"credits":0,"plan":"PrivateCoaching"}""").locks)
    }
}
