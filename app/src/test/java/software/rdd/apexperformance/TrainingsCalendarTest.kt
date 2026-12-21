package software.rdd.apexperformance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.core.network.ApiClient
import software.rdd.apexperformance.model.Profile
import software.rdd.apexperformance.ui.trainings.TrainingCalendar
import software.rdd.apexperformance.ui.trainings.TrainingImportFiles
import software.rdd.apexperformance.ui.trainings.TrainingImportResult
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

// Month calendar and the trainings import of a coach in their own client profile.
class TrainingsCalendarTest {

    @Test
    fun december2026StartsOnTuesdayAndHasFiveWeeks() {
        val weeks = TrainingCalendar.weeks(YearMonth.of(2026, 12))
        assertEquals(5, weeks.size)
        assertTrue(weeks.all { it.size == 7 })
        assertNull(weeks[0][0])
        assertEquals(LocalDate.of(2026, 12, 1), weeks[0][1])
        assertEquals(LocalDate.of(2026, 12, 31), weeks[4][3])
        assertNull(weeks[4][6])
        assertEquals(31, weeks.flatten().filterNotNull().size)
    }

    @Test
    fun june2026StartsOnMonday() {
        val weeks = TrainingCalendar.weeks(YearMonth.of(2026, 6))
        assertEquals(LocalDate.of(2026, 6, 1), weeks[0][0])
        assertEquals(5, weeks.size)
    }

    @Test
    fun weekStartsOnMonday() {
        val symbols = TrainingCalendar.weekdaySymbols(Locale.ENGLISH)
        assertEquals(7, symbols.size)
        assertEquals("Mon", symbols.first())
        assertEquals("Sun", symbols.last())
    }

    @Test
    fun monthTitleIsCapitalized() {
        assertEquals("December 2026", TrainingCalendar.monthTitle(YearMonth.of(2026, 12), Locale.ENGLISH))
    }

    @Test
    fun itemsAreGroupedByLocalDay() {
        val zone = ZoneId.of("Europe/Zagreb")
        // 23:30 UTC is already the next day in Zagreb.
        val items = listOf(Instant.parse("2026-12-20T23:30:00Z"), Instant.parse("2026-12-21T10:00:00Z"), Instant.parse("2026-12-20T10:00:00Z"))
        val byDay = TrainingCalendar.byDay(items, zone) { it }
        assertEquals(2, byDay[LocalDate.of(2026, 12, 21)]?.size)
        assertEquals(1, byDay[LocalDate.of(2026, 12, 20)]?.size)
    }

    @Test
    fun fileKinds() {
        assertEquals(TrainingImportFiles.Kind.XLSX, TrainingImportFiles.kind("Treninzi.XLSX"))
        assertEquals(TrainingImportFiles.Kind.CSV, TrainingImportFiles.kind("treninzi.csv"))
        assertEquals(TrainingImportFiles.Kind.NUMBERS, TrainingImportFiles.kind("Treninzi.numbers"))
        assertNull(TrainingImportFiles.kind("treninzi.xls"))
        assertNull(TrainingImportFiles.kind("treninzi"))
    }

    @Test
    fun errorMessageWithoutCode() {
        assertEquals("Nedostaju stupci: Datum", TrainingImportFiles.message("1001 Nedostaju stupci: Datum"))
        assertEquals("Bez koda", TrainingImportFiles.message("Bez koda"))
    }

    @Test
    fun importResultIsDecoded() {
        val json = """{"createdTrainingsCount":3,"skippedTrainingsCount":1,
            "issues":[{"rowNumber":7,"training":"Snaga A","exercise":"Čučanj","reason":"Nepoznata vježba."}]}"""
        val result = ApiClient.json.decodeFromString<TrainingImportResult>(json)
        assertEquals(3, result.createdTrainingsCount)
        assertEquals(1, result.skippedTrainingsCount)
        assertEquals(7, result.issues.single().rowNumber)
        assertEquals("Čučanj", result.issues.single().exercise)
    }

    @Test
    fun profileFlagIsOptional() {
        val old = ApiClient.json.decodeFromString<Profile>("""{"userId":"1","username":"a"}""")
        assertFalse(old.isCoachInClientProfile)
        val coach = ApiClient.json.decodeFromString<Profile>("""{"userId":"1","username":"a","isCoachInClientProfile":true}""")
        assertTrue(coach.isCoachInClientProfile)
    }
}
