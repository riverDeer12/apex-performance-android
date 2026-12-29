package software.rdd.apexperformance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.core.network.ApiClient
import software.rdd.apexperformance.core.network.TrainingCreditNotices
import software.rdd.apexperformance.model.Training

// What a new training did to the client's credits (API since 29.12.2026).
class TrainingCreditNoticesTest {

    private fun credit(outcome: String, left: Int? = null) = Training.Credit(outcome, left)
    private val words: (Training.Credit) -> String? = { c ->
        TrainingCreditNotices.sentenceRes(c)?.let { "${c.outcome} ${c.creditsLeft}" }
    }

    @Test
    fun creditOfANewTrainingIsReadAndMissingFromAnOlderApi() {
        val json = """{"id":"1","date":"2026-12-29T10:00:00Z","client":{"id":"c"},"credit":{"outcome":"Taken","creditsLeft":4}}"""
        assertEquals(credit("Taken", 4), ApiClient.json.decodeFromString<Training>(json).credit)
        val older = """{"id":"1","date":"2026-12-29T10:00:00Z","client":{"id":"c"}}"""
        assertNull(ApiClient.json.decodeFromString<Training>(older).credit)
    }

    @Test
    fun sentenceOnlyWhenCreditsAreUsed() {
        for (outcome in listOf("Taken", "AppointmentCharged", "AlreadyTakenToday", "NoCredits")) {
            assertNotNull(outcome, TrainingCreditNotices.sentenceRes(credit(outcome, 3)))
        }
        assertNull(TrainingCreditNotices.sentenceRes(credit("NotUsed")))
        assertNull(TrainingCreditNotices.sentenceRes(credit("Unknown")))
    }

    @Test
    fun sessionGetsOneNoticeWithALinePerClient() {
        val one = TrainingCreditNotices.notice(listOf("Ana Horvat" to credit("Taken", 4)), words)!!
        assertEquals("Taken 4", one.text)
        assertFalse(one.isWarning)

        val session = TrainingCreditNotices.notice(
            listOf(
                "Ana Horvat" to credit("Taken", 4),
                "Marko Kos" to credit("NoCredits", 0),
                "Iva Jurić" to credit("NotUsed")
            ),
            words
        )!!
        assertEquals("Ana Horvat: Taken 4\nMarko Kos: NoCredits 0", session.text)
        assertTrue(session.isWarning)

        assertNull(TrainingCreditNotices.notice(listOf("Iva Jurić" to credit("NotUsed")), words))
    }
}
