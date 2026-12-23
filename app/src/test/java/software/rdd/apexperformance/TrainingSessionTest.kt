package software.rdd.apexperformance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.model.TrainingSession
import software.rdd.apexperformance.model.TrainingSession.SaveAllResult
import software.rdd.apexperformance.model.TrainingSession.SaveOutcome
import java.time.Instant

// Trainings of clients training at the same time: switching between them,
// the shared time and saving all of them.
class TrainingSessionTest {

    private val ana = TrainingSession.Participant("ana", "Ana", "Anić", id = "p-ana")
    private val marko = TrainingSession.Participant("marko", "Marko", "Marić", id = "p-marko")
    private val ivan = TrainingSession.Participant("ivan", " Ivan ", "Ivić", id = "p-ivan")

    private fun session(vararg participants: TrainingSession.Participant): TrainingSession =
        participants.drop(1).fold(TrainingSession(listOf(participants.first()))) { session, p -> session.adding(p)!! }

    @Test
    fun oneClientIsNotShared() {
        val session = session(ana)
        assertFalse(session.isShared)
        assertEquals("p-ana", session.active.id)
        assertFalse(session.canRemove("p-ana"))
        assertNull(session.removing("p-ana"))
    }

    @Test
    fun addedClientIsShown() {
        val session = session(ana, marko)
        assertTrue(session.isShared)
        assertEquals("p-marko", session.activeId)
        assertEquals("Ana · Marko", session.headerNames)
        assertEquals("p-ana", session.leader.id)
        assertEquals(listOf("p-ana"), session.others.map { it.id })
    }

    @Test
    fun sameClientIsNotAddedTwice() {
        val session = session(ana, marko)
        assertNull(session.adding(TrainingSession.Participant("ana", "Ana", "Anić")))
    }

    @Test
    fun switchingBetweenClients() {
        var session = session(ana, marko, ivan)
        session = session.selecting("p-ana")
        assertEquals("p-ana", session.active.id)
        assertEquals(listOf("p-marko", "p-ivan"), session.others.map { it.id })
        // Unknown ids change nothing.
        assertEquals("p-ana", session.selecting("nobody").activeId)
    }

    @Test
    fun segmentLabels() {
        val session = session(ana, ivan)
        assertEquals("Ana", session.segmentLabel(ana, " "))
        assertEquals("Ana · Gornji dio", session.segmentLabel(ana, " Gornji dio "))
        assertEquals("Ivan", session.segmentLabel(ivan, ""))
        assertEquals("Horvat", TrainingSession.Participant("x", null, "Horvat").shortName)
    }

    @Test
    fun removingAClientShowsTheOneInItsPlace() {
        var session = session(ana, marko, ivan).selecting("p-marko")
        session = session.removing("p-marko")!!
        assertEquals("p-ivan", session.activeId)
        session = session.removing("p-ivan")!!
        assertEquals("p-ana", session.activeId)
        // The last client stays.
        assertNull(session.removing("p-ana"))
    }

    @Test
    fun removalIsConfirmedWhenSomethingWouldBeLost() {
        assertFalse(TrainingSession.needsConfirmationToRemove(enteredSets = 0, isPersisted = false))
        assertTrue(TrainingSession.needsConfirmationToRemove(enteredSets = 2, isPersisted = false))
        assertTrue(TrainingSession.needsConfirmationToRemove(enteredSets = 0, isPersisted = true))
    }

    @Test
    fun firstNameStartsTheSharedTime() {
        val start = Instant.parse("2026-11-19T17:00:00Z")
        var session = session(ana).starting(start)
        // Later names and clients keep it.
        session = session.starting(start.plusSeconds(120)).adding(marko)!!
        assertEquals(start, session.startedAt)
    }

    @Test
    fun saveNeedsEveryTrainingComplete() {
        assertTrue(TrainingSession.canSave(listOf(true, true), isSaving = false))
        assertFalse(TrainingSession.canSave(listOf(true, false), isSaving = false))
        assertFalse(TrainingSession.canSave(listOf(true, true), isSaving = true))
        assertFalse(TrainingSession.canSave(emptyList(), isSaving = false))
    }

    @Test
    fun allSavedOrQueued() {
        val session = session(ana, marko, ivan)
        assertEquals(
            SaveAllResult.Saved(anyQueued = false),
            session.result(mapOf("p-ana" to SaveOutcome.Saved, "p-marko" to SaveOutcome.Saved, "p-ivan" to SaveOutcome.Saved))
        )
        assertEquals(
            SaveAllResult.Saved(anyQueued = true),
            session.result(mapOf("p-ana" to SaveOutcome.Saved, "p-marko" to SaveOutcome.Queued, "p-ivan" to SaveOutcome.Saved))
        )
    }

    @Test
    fun failedOnesInTheSessionsOrder() {
        val session = session(ana, marko, ivan)
        val result = session.result(
            mapOf(
                "p-ivan" to SaveOutcome.Failed("Server error"),
                "p-ana" to SaveOutcome.Saved,
                "p-marko" to SaveOutcome.Failed("No access")
            )
        )
        assertEquals(SaveAllResult.Failed(listOf("p-marko", "p-ivan")), result)
    }

    @Test
    fun lastSetSummary() {
        val now = Instant.now()
        assertEquals("Čučanj 3/4", TrainingSession.SetActivity(now, "Čučanj", 3, 4).summary)
        assertEquals("1/2", TrainingSession.SetActivity(now, "", 1, 2).summary)
        assertNotNull(now)
    }
    @Test
    fun onlyStaffEditSessionsOfMoreTrainings() {
        assertTrue(TrainingSession.opensAsSession(2, isStaff = true))
        assertFalse(TrainingSession.opensAsSession(2, isStaff = false))
        assertFalse(TrainingSession.opensAsSession(1, isStaff = true))
    }

    @Test
    fun sessionIsAskedForOnlyWhenThereCanBeOne() {
        assertFalse(TrainingSession.mayHaveSession(null, null))
        assertTrue(TrainingSession.mayHaveSession("s", null))
        assertTrue(TrainingSession.mayHaveSession(null, Instant.now()))
    }

    @Test
    fun editedSessionShowsTheTappedClient() {
        val start = Instant.parse("2026-11-19T17:00:00Z")
        val session = TrainingSession(listOf(ana, marko), activeId = "p-marko", startedAt = start)
        assertEquals("p-marko", session.active.id)
        assertEquals(start, session.startedAt)
        // An unknown active id falls back to the first client.
        assertEquals("p-ana", TrainingSession(listOf(ana, marko), activeId = "x").active.id)
    }

    // MARK: - Copying exercises

    private val squat = "w-squat"
    private val bench = "w-bench"
    private val row = "w-row"

    private fun exercise(workoutId: String, weight: String = "60", superset: Boolean = false) =
        TrainingSession.SessionExercise(
            workoutId = workoutId,
            isSupersetWithPrevious = superset,
            sets = listOf(
                TrainingSession.SessionExercise.ExerciseSet(reps = "10", weight = weight),
                TrainingSession.SessionExercise.ExerciseSet(reps = "8", weight = weight)
            )
        )

    private fun TrainingSession.copyInto(
        participant: TrainingSession.Participant,
        isNew: Boolean = true,
        names: Map<String, String> = emptyMap()
    ) = takingExercisesToCopy(participant.id, isNew, names)

    @Test
    fun otherClientGetsTheExercisesWithTheirSets() {
        val session = session(ana, marko).notingExercises(listOf(exercise(squat), exercise(bench, weight = "40")), ana.id)
        val copy = session.copyInto(marko).second!!
        assertEquals("Ana", copy.fromName)
        assertEquals(listOf(squat, bench), copy.exercises.map { it.workoutId })
        assertEquals(listOf("40", "40"), copy.exercises[1].sets.map { it.weight })
        assertEquals(listOf("10", "8"), copy.exercises[0].sets.map { it.reps })
    }

    @Test
    fun exercisesAreCopiedOnce() {
        var session = session(ana, marko).notingExercises(listOf(exercise(squat)), ana.id)
        val (afterFirst, first) = session.copyInto(marko)
        assertNotNull(first)
        // The coach removed it for Marko: it doesn't come back.
        session = afterFirst.notingExercises(emptyList(), marko.id)
        val (afterSecond, second) = session.copyInto(marko)
        assertNull(second)
        // A new one of Ana's comes, alone.
        session = afterSecond.notingExercises(listOf(exercise(squat), exercise(bench)), ana.id)
        assertEquals(listOf(bench), session.copyInto(marko).second?.exercises?.map { it.workoutId })
    }

    @Test
    fun anExerciseTheClientHasIsNotCopied() {
        val session = session(ana, marko)
            .notingExercises(listOf(exercise(squat)), ana.id)
            .notingExercises(listOf(exercise(squat, weight = "50")), marko.id)
        assertNull(session.copyInto(marko).second)
    }

    @Test
    fun copiesComeFromTheClientTheExerciseWasEnteredForFirst() {
        val session = session(ana, marko, ivan)
            .notingExercises(listOf(exercise(squat, weight = "50")), marko.id)
            .notingExercises(listOf(exercise(squat, weight = "70"), exercise(bench)), ana.id)
        val copy = session.copyInto(ivan).second!!
        assertEquals(listOf(bench, squat), copy.exercises.map { it.workoutId })
        assertEquals("50", copy.exercises.first { it.workoutId == squat }.sets.first().weight)
        assertEquals("Ana, Marko", copy.fromName)
    }

    @Test
    fun exercisesGoBothWays() {
        val session = session(ana, marko).notingExercises(listOf(exercise(squat)), ana.id)
            .copyInto(marko).first
            .notingExercises(listOf(exercise(squat), exercise(bench)), marko.id)
        assertEquals(listOf(bench), session.copyInto(ana).second?.exercises?.map { it.workoutId })
    }

    @Test
    fun supersetIsKeptOnlyAfterTheSameExercise() {
        val session = session(ana, marko)
            .notingExercises(listOf(exercise(squat), exercise(bench, superset = true), exercise(row, superset = true)), ana.id)
            // Marko does the squat already: the superset goes on after it.
            .notingExercises(listOf(exercise(squat)), marko.id)
        assertEquals(listOf(true, true), session.copyInto(marko).second!!.exercises.map { it.isSupersetWithPrevious })

        val other = this.session(ana, ivan)
            .notingExercises(listOf(exercise(squat), exercise(bench, superset = true)), ana.id)
            .notingExercises(listOf(exercise(row)), ivan.id)
        // Ivan's last exercise is the row: the squat starts a new one, the bench follows it.
        assertEquals(listOf(false, true), other.copyInto(ivan).second!!.exercises.map { it.isSupersetWithPrevious })
    }

    @Test
    fun onlyNewTrainingsOfASessionGetCopies() {
        val alone = session(ana).notingExercises(listOf(exercise(squat)), ana.id)
        assertNull(alone.copyInto(ana).second)

        val edited = session(ana, marko).notingExercises(listOf(exercise(squat)), ana.id)
        // Marko's saved training opened to edit gets nothing.
        assertNull(edited.copyInto(marko, isNew = false).second)
        // A client added to the saved session gets them.
        val added = edited.adding(ivan)!!
        assertEquals(listOf(squat), added.copyInto(ivan).second?.exercises?.map { it.workoutId })
    }

    @Test
    fun removedClientsExercisesAreNotCopied() {
        val session = session(ana, marko, ivan)
            .notingExercises(listOf(exercise(squat)), marko.id)
            .removing(marko.id)!!
        assertNull(session.copyInto(ivan).second)
    }

    @Test
    fun trainingWithoutANameGetsTheOthersName() {
        var session = session(ana, marko).notingExercises(listOf(exercise(squat)), ana.id)
        val (after, copy) = session.copyInto(marko, names = mapOf(ana.id to "Noge", marko.id to ""))
        assertEquals("Noge", copy!!.trainingName)

        // Its own name is kept.
        session = after.notingExercises(listOf(exercise(squat), exercise(bench)), ana.id)
        assertNull(session.copyInto(marko, names = mapOf(ana.id to "Noge", marko.id to "Leđa")).second?.trainingName)

        // Only the name, when there are no exercises to copy.
        val nameOnly = this.session(ana, ivan).copyInto(ivan, names = mapOf(ana.id to " Noge ")).second!!
        assertTrue(nameOnly.exercises.isEmpty())
        assertEquals("Noge", nameOnly.trainingName)
    }

    // MARK: - What keeps Save from saving

    @Test
    fun saveShowsTheFirstIncompleteTraining() {
        var session = session(ana, marko, ivan)
        val problems = mapOf(
            ana.id to null,
            marko.id to TrainingSession.TrainingProblem.EXERCISE_NOT_PICKED,
            ivan.id to TrainingSession.TrainingProblem.MISSING_NAME
        )
        // Ivan is shown (added last): his training is told first.
        assertEquals(ivan.id to TrainingSession.TrainingProblem.MISSING_NAME, session.firstIncomplete(problems)?.let { it.first.id to it.second })

        session = session.selecting(ana.id)
        assertEquals(marko.id to TrainingSession.TrainingProblem.EXERCISE_NOT_PICKED, session.firstIncomplete(problems)?.let { it.first.id to it.second })

        assertNull(session.firstIncomplete(mapOf(ana.id to null, marko.id to null, ivan.id to null)))
    }

    @Test
    fun saveOfASessionWithNewTrainingsAsksFirst() {
        // A new session of two clients (21.12.2026: saved for the wrong clients).
        assertTrue(TrainingSession.needsSaveConfirmation(isShared = true, newTrainings = 2))
        // A client added to a saved session.
        assertTrue(TrainingSession.needsSaveConfirmation(isShared = true, newTrainings = 1))
        // Saved trainings only edited, or a training on its own: saved without asking.
        assertFalse(TrainingSession.needsSaveConfirmation(isShared = true, newTrainings = 0))
        assertFalse(TrainingSession.needsSaveConfirmation(isShared = false, newTrainings = 1))
    }

    @Test
    fun theConfirmationSaysWhatHappensToEachTraining() {
        assertEquals(TrainingSession.SaveKind.STARTS,
            TrainingSession.saveKind(completes = false, starts = true, sessionEnded = false))
        assertEquals(TrainingSession.SaveKind.COMPLETED,
            TrainingSession.saveKind(completes = true, starts = false, sessionEnded = false))
        assertEquals(TrainingSession.SaveKind.PLANNED,
            TrainingSession.saveKind(completes = false, starts = false, sessionEnded = false))
        // Added to an ended session: it gets the session's time, whatever the form says.
        assertEquals(TrainingSession.SaveKind.SESSION_TIMES,
            TrainingSession.saveKind(completes = true, starts = false, sessionEnded = true))
        assertEquals(TrainingSession.SaveKind.SESSION_TIMES,
            TrainingSession.saveKind(completes = false, starts = true, sessionEnded = true))
    }
}
