package software.rdd.apexperformance

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.model.LoginRequest
import software.rdd.apexperformance.model.LoginResponse

// A coach chooses at login: as a coach or as a client (own trainings).
class LoginProfileTest {

    // Same settings as ApiClient.json.
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        encodeDefaults = true
    }

    private fun request(r: LoginRequest) =
        json.parseToJsonElement(json.encodeToString(LoginRequest.serializer(), r)).jsonObject

    private fun response(text: String) = json.decodeFromString(LoginResponse.serializer(), text)

    @Test
    fun profileIsLeftOutWhenNotChosen() {
        assertNull(request(LoginRequest("milan", "x"))["profile"])
    }

    @Test
    fun chosenProfileIsSent() {
        assertEquals("Client", request(LoginRequest("milan", "x", LoginResponse.CLIENT_PROFILE))["profile"]?.jsonPrimitive?.content)
    }

    @Test
    fun coachChoosesHowToLogIn() {
        val coach = response("""{"token":"t","profile":"Coach","profiles":["Coach","Client"]}""")
        assertTrue(coach.needsProfileChoice)
        assertEquals(LoginResponse.COACH_PROFILE, coach.profile)
    }

    @Test
    fun clientAndOlderApiLogInWithoutAChoice() {
        assertFalse(response("""{"token":"t","profile":"Client","profiles":[]}""").needsProfileChoice)
        assertFalse(response("""{"token":"t"}""").needsProfileChoice)
    }
}
