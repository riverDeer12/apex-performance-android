package software.rdd.apexperformance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.model.SaveTrainingTemplateRequest
import software.rdd.apexperformance.model.SupersetLabels
import software.rdd.apexperformance.model.Training
import software.rdd.apexperformance.model.mainSetCount
import software.rdd.apexperformance.model.setDuration
import software.rdd.apexperformance.model.setNumbers
import java.time.Instant

// Set numbering, superset labels and the bodies sent when a training is saved.
class TrainingRulesTest {

    private val date = Instant.parse("2026-11-20T17:00:00Z")

    private fun set(id: String, order: Int, isDropSet: Boolean = false) =
        Training.ExerciseSet(id = id, order = order, reps = "8", weight = 60.0, isDropSet = isDropSet)

    private fun training() = Training(
        id = "training-1",
        name = "Snaga A",
        date = date,
        note = "Bez skokova",
        isCompleted = true,
        client = Training.Person(id = "client-1", firstName = "Demo", lastName = "Klijent"),
        exercises = listOf(
            Training.Exercise(
                id = "e2", workoutId = "deadlift", order = 2, isSupersetWithPrevious = true,
                sets = listOf(set("s3", order = 1), set("s2", order = 0))
            ),
            Training.Exercise(id = "e1", workoutId = "squat", order = 1, note = "Sporo dolje", sets = listOf(set("s1", 0)))
        )
    )

    @Test
    fun dropSetsHaveNoNumberOfTheirOwn() {
        assertEquals(listOf(1, null, null, 2), setNumbers(listOf(false, true, true, false)))
        // A drop set can't be first: it counts as a set then.
        assertEquals(listOf(1, 2), setNumbers(listOf(true, false)))
        assertEquals(emptyList<Int?>(), setNumbers(emptyList()))

        val sets = listOf(set("a", 0), set("b", 1, isDropSet = true), set("c", 2))
        assertEquals(2, sets.mainSetCount)
    }

    @Test
    fun setDurationShowsHoursOnlyWhenNeeded() {
        assertEquals("0:05", setDuration(5))
        assertEquals("1:30", setDuration(90))
        assertEquals("59:59", setDuration(3599))
        assertEquals("1:02:30", setDuration(3750))
    }

    @Test
    fun supersetExercisesShareANumberWithLetters() {
        assertEquals(listOf("1.", "2a", "2b", "3."), SupersetLabels.labels(listOf(false, false, true, false)))
        assertEquals(listOf("1a", "1b", "1c"), SupersetLabels.labels(listOf(false, true, true)))
        // The first exercise can't be in a superset with a previous one.
        assertEquals(listOf("1.", "2."), SupersetLabels.labels(listOf(true, false)))
        assertEquals(emptyList<String>(), SupersetLabels.labels(emptyList()))
    }

    @Test
    fun inProgressMeansStartedAndNotCompleted() {
        val planned = training().copy(isCompleted = false)

        assertFalse(planned.isInProgress)
        assertTrue(planned.copy(startedAt = date).isInProgress)
        assertFalse(planned.copy(startedAt = date, isCompleted = true).isInProgress)
    }

    @Test
    fun saveRequestKeepsTheOrderAndDoesNotNotifyTheClient() {
        val request = training().saveRequest(sessionId = "")

        assertEquals("client-1", request.client)
        assertEquals("2026-11-20T17:00:00Z", request.date)
        assertEquals(listOf("squat", "deadlift"), request.exercises.map { it.workout })
        assertEquals(listOf(false, true), request.exercises.map { it.isSupersetWithPrevious })
        assertEquals("Sporo dolje", request.exercises.first().note)
        assertEquals(2, request.exercises.last().sets.size)
        assertEquals(false, request.notifyClient)
        assertEquals("", request.sessionId)
        assertTrue(request.isCompleted)
    }

    @Test
    fun templateFromATrainingTakesItsExercisesInOrder() {
        val template = SaveTrainingTemplateRequest.from("Predložak A", training())

        assertEquals("Predložak A", template.name)
        assertEquals("Bez skokova", template.note)
        assertEquals(listOf("squat", "deadlift"), template.exercises.map { it.workout })
        assertEquals(listOf(60.0, 60.0), template.exercises.last().sets.map { it.weight })
    }
}
