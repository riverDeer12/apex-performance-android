package software.rdd.apexperformance

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.model.ApiErrorResponse
import software.rdd.apexperformance.model.InstantSerializer
import software.rdd.apexperformance.model.LocalizedText
import java.time.Instant

// Dates and translated names in the shapes the API sends them.
class SerializersTest {

    // Same settings as ApiClient.json.
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        encodeDefaults = true
    }

    private fun localized(text: String): LocalizedText = json.decodeFromString(LocalizedText.serializer(), text)

    @Test
    fun datesWithAnOffsetFractionsOrNoOffsetAreRead() {
        val nine = Instant.parse("2025-12-18T09:00:00Z")

        assertEquals(nine, InstantSerializer.parse("2025-12-18T10:00:00+01:00"))
        assertEquals(nine, InstantSerializer.parse("2025-12-18T09:00:00Z"))
        // .NET sends seven fraction digits.
        assertEquals(nine.plusNanos(123_456_700), InstantSerializer.parse("2025-12-18T10:00:00.1234567+01:00"))
        // Without an offset the API means UTC.
        assertEquals(nine, InstantSerializer.parse("2025-12-18T09:00:00"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun anInvalidDateIsAnError() {
        InstantSerializer.parse("18.12.2025.")
    }

    @Test
    fun translationsComeAsAnObject() {
        val text = localized("""{"translations":{"HR":"Čučanj","EN":"Squat","IT":null}}""")

        assertEquals(mapOf("HR" to "Čučanj", "EN" to "Squat"), text.translations)
    }

    @Test
    fun workoutNamesInsideTrainingsComeAsAJsonString() {
        val text = localized("\"{\\\"HR\\\":\\\"Čučanj\\\",\\\"EN\\\":\\\"Squat\\\"}\"")

        assertEquals(mapOf("HR" to "Čučanj", "EN" to "Squat"), text.translations)
    }

    @Test
    fun plainTextIsTakenAsCroatian() {
        assertEquals(mapOf("HR" to "Čučanj"), localized("\"Čučanj\"").translations)
        assertTrue(localized("{}").translations.isEmpty())
    }

    @Test
    fun translationsAreSentBackInTheApiShape() {
        val text = LocalizedText(mapOf("HR" to "Plank", "EN" to "Plank hold"))
        val encoded = json.encodeToString(LocalizedText.serializer(), text)

        assertTrue(json.parseToJsonElement(encoded).jsonObject.containsKey("translations"))
        assertEquals(text, localized(encoded))
    }

    @Test
    fun valueIgnoresCaseAndEmptyTranslations() {
        val text = LocalizedText(mapOf("HR" to "Čučanj", "EN" to ""))

        assertEquals("Čučanj", text.value("hr"))
        assertNull(text.value("en"))
        assertNull(text.value("de"))
    }

    @Test
    fun apiErrorsDecodeWithCodesPerField() {
        val error = json.decodeFromString(
            ApiErrorResponse.serializer(),
            """{"statusCode":400,"message":"Validation failed","errors":{"generalErrors":["1102"]},"extra":1}"""
        )

        assertEquals(400, error.statusCode)
        assertEquals(listOf("1102"), error.errors?.get("generalErrors"))
        assertNull(json.decodeFromString(ApiErrorResponse.serializer(), "{}").errors)
    }
}
