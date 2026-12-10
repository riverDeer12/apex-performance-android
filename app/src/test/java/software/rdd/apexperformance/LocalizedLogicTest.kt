package software.rdd.apexperformance

import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.core.network.ApiException
import software.rdd.apexperformance.core.network.UnauthorizedException
import software.rdd.apexperformance.core.network.loginErrorMessage
import software.rdd.apexperformance.core.network.mapError
import software.rdd.apexperformance.core.util.Roles
import software.rdd.apexperformance.core.util.StringProvider
import software.rdd.apexperformance.model.ApiErrorResponse
import software.rdd.apexperformance.model.ExerciseRecords
import software.rdd.apexperformance.model.LocalizedText
import software.rdd.apexperformance.model.PersonalRecord
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.Instant

// Logic that shows text, with its strings and language passed in instead of
// the app's Context: API names, error messages, records and roles.
class LocalizedLogicTest {

    // Resources come back as "#<id>", API keys as "key:<key>".
    private class FakeStrings(override val languageCode: String = "en") : StringProvider {
        override fun string(id: Int, vararg args: Any): String = "#$id"
        override fun forKey(key: String): String = "key:$key"
    }

    private val strings = FakeStrings()

    private fun res(id: Int) = "#$id"

    private fun validation(errors: Map<String, List<String>>?, message: String = "One or more errors occurred!") =
        ApiException.Validation(ApiErrorResponse(statusCode = 400, message = message, errors = errors))

    // LocalizedText

    private val names = LocalizedText(mapOf("HR" to "Čučanj", "EN" to "Squat", "IT" to ""))

    @Test
    fun localizedTextUsesTheAppLanguage() {
        assertEquals("Čučanj", names.localized("hr"))
        assertEquals("Squat", names.localized("en"))
    }

    @Test
    fun localizedTextFallsBackToEnglishThenCroatian() {
        // Italian is empty and German missing: English.
        assertEquals("Squat", names.localized("it"))
        assertEquals("Squat", names.localized("de"))
        assertEquals("Čučanj", LocalizedText(mapOf("HR" to "Čučanj")).localized("de"))
        assertEquals("Kniebeuge", LocalizedText(mapOf("DE" to "Kniebeuge")).localized("de"))
        // Croatian prefers Croatian, else anything there is.
        assertEquals("Squat", LocalizedText(mapOf("EN" to "Squat")).localized("hr"))
        assertEquals("Accosciata", LocalizedText(mapOf("IT" to "Accosciata")).localized("hr"))
        assertEquals("", LocalizedText().localized("en"))
    }

    // ExerciseRecords.group

    private fun record(id: String, workoutId: String, type: String, day: Int, name: LocalizedText = names) =
        PersonalRecord(
            id = id, clientId = "c", workoutId = workoutId, workoutName = name, trainingId = "t$id",
            type = type, value = 100.0, achievedAt = Instant.parse("2026-11-%02dT10:00:00Z".format(day))
        )

    @Test
    fun recordsAreGroupedByExerciseWithNamesInTheGivenLanguage() {
        val bench = LocalizedText(mapOf("HR" to "Potisak s klupe", "EN" to "Bench press"))
        val records = listOf(
            record("1", "squat", "MaxWeight", 1),
            record("2", "squat", "MaxWeight", 5),
            record("3", "squat", "EstimatedOneRepMax", 3),
            record("4", "bench", "MaxWeight", 10, bench)
        )

        val croatian = ExerciseRecords.group(records, language = "hr")
        // The exercise with the latest record first.
        assertEquals(listOf("bench", "squat"), croatian.map { it.workoutId })
        assertEquals(listOf("Potisak s klupe", "Čučanj"), croatian.map { it.name })
        assertEquals(listOf("Bench press", "Squat"), ExerciseRecords.group(records, language = "en").map { it.name })

        val squat = croatian[1]
        // The newest record of a type is the current one; history newest first.
        assertEquals("2", squat.maxWeight?.id)
        assertEquals("3", squat.oneRepMax?.id)
        assertEquals(listOf("2", "3", "1"), squat.history.map { it.id })
        assertEquals(null, squat.longestDistance)
    }

    // mapError

    @Test
    fun connectionErrorsHaveTheirOwnMessages() {
        assertEquals(res(R.string.error_no_internet), mapError(UnknownHostException(), strings))
        assertEquals(res(R.string.error_timed_out), mapError(SocketTimeoutException(), strings))
        assertEquals(res(R.string.error_network), mapError(IOException(), strings))
        assertEquals(res(R.string.session_expired), mapError(UnauthorizedException(), strings))
        assertEquals(res(R.string.error_unknown_server), mapError(ApiException.Server("", 500), strings))
        assertEquals(res(R.string.error_unexpected_response), mapError(SerializationException(), strings))
        assertEquals(res(R.string.error_generic), mapError(IllegalStateException(), strings))
    }

    @Test
    fun apiErrorCodesAreTranslatedGeneralErrorsWithoutTheField() {
        assertEquals("key:1102", mapError(validation(mapOf("generalErrors" to listOf("1102"))), strings))
        assertEquals("Password: key:1000", mapError(validation(mapOf("password" to listOf("1000"))), strings))
        assertEquals(
            "key:1100\nEmail: key:1001",
            mapError(validation(linkedMapOf("GeneralErrors" to listOf("1100"), "email" to listOf("1001"))), strings)
        )
        // Without codes: the message.
        assertEquals("key:Saving failed", mapError(validation(null, "Saving failed"), strings))
    }

    @Test
    fun tooManyRequestsWithoutTheApisBodySaysToWait() {
        assertEquals("key:1500", mapError(ApiException.Server("", 429), strings))
        assertEquals("key:1500", mapError(validation(mapOf("generalErrors" to listOf("1500"))), strings))
    }

    // Login

    @Test
    fun wrongPasswordOnLoginIsNotANetworkError() {
        assertEquals("key:1102", loginErrorMessage(validation(mapOf("generalErrors" to listOf("1102"))), strings))
    }

    @Test
    fun unknownUsernameSaysTheSameAsAWrongPassword() {
        assertEquals("key:1102", loginErrorMessage(validation(mapOf("generalErrors" to listOf("1202"))), strings))
    }

    @Test
    fun unauthorizedOnLoginIsWrongCredentialsNotAnExpiredSession() {
        assertEquals("key:1102", loginErrorMessage(UnauthorizedException(), strings))
    }

    @Test
    fun otherLoginErrorsAreShownAsEverywhere() {
        assertEquals("key:1500", loginErrorMessage(ApiException.Server("", 429), strings))
        assertEquals(res(R.string.error_no_internet), loginErrorMessage(UnknownHostException(), strings))
        assertEquals(res(R.string.error_unknown_server), loginErrorMessage(ApiException.Server("", 503), strings))
        assertEquals("Password: key:1000", loginErrorMessage(validation(mapOf("password" to listOf("1000"))), strings))
    }

    // Roles

    @Test
    fun staffAreCoachesAndAdministrators() {
        assertTrue(Roles.isStaff(Roles.COACH))
        assertTrue(Roles.isStaff(Roles.ADMINISTRATOR))
        assertFalse(Roles.isStaff(Roles.CLIENT))
        // A role the app doesn't know yet (or no role) doesn't get the staff screens.
        assertFalse(Roles.isStaff("ReadOnly"))
        assertFalse(Roles.isStaff(""))
    }

    @Test
    fun adminOnlyDecisions() {
        assertTrue(Roles.isAdministrator(Roles.ADMINISTRATOR))
        assertTrue(Roles.isAdministrator(Roles.SUPER_ADMIN))
        assertTrue(Roles.isStaff(Roles.SUPER_ADMIN))
        assertFalse(Roles.isAdministrator(Roles.COACH))
        assertTrue(Roles.canSelectCoachesOfNewClient(Roles.ADMINISTRATOR))
        assertFalse(Roles.canSelectCoachesOfNewClient(Roles.COACH))
        assertTrue(Roles.canApproveAppointments(Roles.COACH))
        assertTrue(Roles.canApproveAppointments(Roles.ADMINISTRATOR))
        assertFalse(Roles.canApproveAppointments(Roles.CLIENT))
        assertFalse(Roles.canApproveAppointments("ReadOnly"))
    }
}
