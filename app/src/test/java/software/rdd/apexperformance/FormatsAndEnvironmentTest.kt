package software.rdd.apexperformance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.core.AppEnvironment
import software.rdd.apexperformance.core.util.AppNumber
import software.rdd.apexperformance.core.util.DateFormats
import software.rdd.apexperformance.core.util.formatNumber
import software.rdd.apexperformance.core.util.resourceName
import java.time.LocalDate
import java.util.Locale

// Number and date formats, string resource names for API values and the API address.
class FormatsAndEnvironmentTest {

    @Test
    fun measurementsHaveAtMostOneDecimal() {
        assertEquals("80.4", formatNumber(80.44, Locale.ENGLISH))
        assertEquals("81", formatNumber(81.0, Locale.ENGLISH))
        assertEquals("81", formatNumber(80.96, Locale.ENGLISH))
        assertEquals("0.1", formatNumber(0.05, Locale.ENGLISH))
        assertEquals("0", formatNumber(0.0, Locale.ENGLISH))
        assertEquals("-1.5", formatNumber(-1.5, Locale.ENGLISH))
    }

    @Test
    fun measurementsUseTheDecimalSeparatorOfTheAppLanguage() {
        assertEquals("80,4", formatNumber(80.44, Locale.forLanguageTag("hr-HR")))
        assertEquals("80,4", formatNumber(80.44, Locale.ITALIAN))
        assertEquals("80,4", formatNumber(80.44, Locale.GERMAN))
        assertEquals("1200,5", formatNumber(1200.5, Locale.GERMAN))
        assertEquals("72,5", AppNumber.text(72.5, maxFractionDigits = 2, locale = Locale.forLanguageTag("hr")))
        assertEquals("72.50", AppNumber.text(72.5, maxFractionDigits = 2, minFractionDigits = 2, locale = Locale.ENGLISH))
    }

    @Test
    fun apiValuesMapToResourceNames() {
        // Error codes from the API.
        assertEquals("err_1102", resourceName("1102"))
        // Appointment and request types.
        assertEquals("newappointment", resourceName("NewAppointment"))
        assertEquals("body_measurements", resourceName("Body measurements"))
        assertEquals("appointment_request", resourceName("appointment-request"))
        assertEquals("hello_world", resourceName("  Hello!! world "))
    }

    @Test
    fun datesUseDotsAndTheApiFormat() {
        val day = LocalDate.of(2026, 3, 7)

        assertEquals("07.03.2026", DateFormats.date(day))
        assertEquals("2026-03-07", DateFormats.apiDate(day))
    }

    @Test
    fun timeSlotTimeIsCombinedWithTheDay() {
        val day = LocalDate.of(2026, 3, 7)
        val start = DateFormats.dateTime(day, "18:05:00")

        assertEquals(day, start?.let { DateFormats.localDate(it) })
        assertEquals("18:05", start?.let { DateFormats.time(it) })
        assertNull(DateFormats.dateTime(day, "6 pm"))
    }

    @Test
    fun apiPathsAreJoinedToTheBuildsApiAddress() {
        assertEquals("${AppEnvironment.API_URL}/appointments", AppEnvironment.apiUrl("appointments"))
        assertEquals("${AppEnvironment.API_URL}/trainings/1", AppEnvironment.apiUrl("/trainings/1"))
        assertTrue(AppEnvironment.API_URL.startsWith("http"))
        // The web app is on the same host, without /api.
        assertFalse(AppEnvironment.webUrl.endsWith("/api"))
        assertTrue(AppEnvironment.API_URL.startsWith(AppEnvironment.webUrl))
    }
}
