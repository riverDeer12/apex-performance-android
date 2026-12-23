package software.rdd.apexperformance.model

import java.time.Instant
import java.util.UUID

// Trainings of clients who train at the same time with the coach ("Separate
// trainings, one time"): every client has their own training (name,
// exercises, sets, notes), all of them share one time. Each training is saved
// as a normal training of its client, so history, progress, records and
// packages work as before. The state of the session form
// (TrainingSessionScreen) without Compose, so it is unit tested.
data class TrainingSession(
    val participants: List<Participant>,
    val activeId: String = participants.first().id,
    // The shared start: when the first training's name was written.
    val startedAt: Instant? = null,
    // Exercises with a workout picked of every client's training (form id →
    // exercises in the training's order), copied into the others' trainings.
    val exercises: Map<String, List<SessionExercise>> = emptyMap(),
    // The client each workout was entered for first (workout id → form id).
    private val exerciseOwners: Map<String, String> = emptyMap(),
    // Workouts already copied into a client's training, not copied again
    // (also when the coach removed them there).
    private val copied: Map<String, Set<String>> = emptyMap()
) {

    // An exercise of a client's training as it is in the form, so it can be
    // copied into the other clients' trainings.
    data class SessionExercise(
        val workoutId: String,
        val isSupersetWithPrevious: Boolean = false,
        val paceType: String? = null,
        val sets: List<ExerciseSet> = emptyList()
    ) {
        data class ExerciseSet(
            val reps: String = "",
            val weight: String = "",
            val isDropSet: Boolean = false,
            val durationSeconds: Int? = null,
            val distance: String = ""
        )
    }

    // Exercises copied into a client's training.
    data class ExerciseCopy(
        // The clients they were entered for first: "Copied from Ana".
        val fromName: String,
        val exercises: List<SessionExercise>,
        // The others' training name, for a training without one yet.
        val trainingName: String? = null
    )

    // Why a client's training can't be saved yet, told when Save is tapped.
    enum class TrainingProblem {
        MISSING_NAME,
        // An exercise without a workout picked.
        EXERCISE_NOT_PICKED,
        // A value out of its limits (reps, weight, distance, note, sets).
        INVALID_VALUES
    }

    // One client of the session.
    data class Participant(
        val clientId: String,
        private val first: String?,
        private val last: String?,
        val pictureUrl: String? = null,
        // The form's own id, not the client's.
        val id: String = UUID.randomUUID().toString()
    ) {
        val firstName: String get() = first?.trim().orEmpty()
        val lastName: String get() = last?.trim().orEmpty()
        val fullName: String get() = listOf(firstName, lastName).filter { it.isNotEmpty() }.joinToString(" ")
        // "Ana"; the last name when there is no first name.
        val shortName: String get() = firstName.ifEmpty { fullName }
    }

    // The set entered last in a training, for the line about the other client:
    // "Marko: last set 2 min ago (Squat 3/4)".
    data class SetActivity(
        val at: Instant,
        val exerciseName: String,
        // Sets of the exercise with something entered, and all its sets.
        val enteredSets: Int,
        val setCount: Int
    ) {
        // "Squat 3/4", "3/4" without the exercise's name.
        val summary: String
            get() = if (exerciseName.isBlank()) "$enteredSets/$setCount" else "$exerciseName $enteredSets/$setCount"
    }

    sealed interface SaveOutcome {
        data object Saved : SaveOutcome
        // No connection: saved later from the queue.
        data object Queued : SaveOutcome
        data class Failed(val message: String) : SaveOutcome
    }

    // What one Save of all trainings ended with.
    sealed interface SaveAllResult {
        // Every training is saved or kept on the device.
        data class Saved(val anyQueued: Boolean) : SaveAllResult
        // These trainings were not saved (in the session's order); the others were.
        data class Failed(val ids: List<String>) : SaveAllResult
    }

    val active: Participant get() = participants.firstOrNull { it.id == activeId } ?: participants.first()

    // More than one client: the form shows the shared time and the switcher.
    val isShared: Boolean get() = participants.size > 1

    // Its training has the coach's notes on the clients: the first one.
    val leader: Participant get() = participants.first()

    // Clients other than the shown one, for the lines under its exercises.
    val others: List<Participant> get() = participants.filter { it.id != activeId }

    fun contains(clientId: String): Boolean = participants.any { it.clientId == clientId }

    fun participant(id: String): Participant? = participants.firstOrNull { it.id == id }

    // MARK: - Clients

    // Adds a client's training and shows it; null when the client is in already.
    fun adding(participant: Participant): TrainingSession? {
        if (contains(participant.clientId)) return null
        return copy(participants = participants + participant, activeId = participant.id)
    }

    // Only with another client left.
    fun canRemove(id: String): Boolean = isShared && participant(id) != null

    // Removes a client's training; the one next to it is shown if it was.
    fun removing(id: String): TrainingSession? {
        val index = participants.indexOfFirst { it.id == id }
        if (!canRemove(id) || index < 0) return null
        val left = participants.filter { it.id != id }
        val active = if (activeId == id) left[minOf(index, left.lastIndex)].id else activeId
        return copy(participants = left, activeId = active, exercises = exercises - id, copied = copied - id)
    }

    fun selecting(id: String): TrainingSession =
        if (participant(id) == null) this else copy(activeId = id)

    // MARK: - Copying exercises

    // A client's form told its exercises: the workouts new in the session
    // are remembered as entered for this client.
    fun notingExercises(list: List<SessionExercise>, of: String): TrainingSession {
        if (participant(of) == null) return this
        val owners = exerciseOwners.toMutableMap()
        for (exercise in list) {
            val owner = owners[exercise.workoutId]
            if (owner != null && participant(owner) != null) continue
            owners[exercise.workoutId] = of
        }
        return copy(exercises = exercises + (of to list), exerciseOwners = owners)
    }

    // Clients training together mostly do the same exercises: the exercises
    // entered for the other clients that this client's new training doesn't
    // have yet, each from the client it was entered for first, with its sets
    // (the coach changes the reps or weights that differ). Each workout is
    // copied once, so one the coach removed doesn't come back. A saved
    // training opened to edit (isNew false) gets nothing. A training without
    // a name gets the others' name too (trainingNames: form id → name).
    // The copy is null when there is nothing to copy.
    fun takingExercisesToCopy(
        into: String,
        isNew: Boolean,
        trainingNames: Map<String, String>
    ): Pair<TrainingSession, ExerciseCopy?> {
        if (!isShared || !isNew || participant(into) == null) return this to null
        val own = exercises[into].orEmpty()
        val done = copied[into].orEmpty().toMutableSet()
        val have = own.map { it.workoutId }.toMutableSet()
        done.addAll(have)
        val result = mutableListOf<SessionExercise>()
        val sources = mutableListOf<Participant>()
        // The last workout of the training as it will be, for supersets.
        var lastWorkout = own.lastOrNull()?.workoutId

        for (source in participants.filter { it.id != into }) {
            val list = exercises[source.id].orEmpty()
            list.forEachIndexed { index, exercise ->
                val workoutId = exercise.workoutId
                if (workoutId in done || workoutId in have || owner(workoutId)?.id != source.id) return@forEachIndexed
                // Still in a superset only when it follows the same exercise here too.
                val previous = if (index > 0) list[index - 1].workoutId else null
                result += exercise.copy(
                    isSupersetWithPrevious = exercise.isSupersetWithPrevious && previous != null && previous == lastWorkout
                )
                have += workoutId
                done += workoutId
                lastWorkout = workoutId
                if (sources.none { it.id == source.id }) sources += source
            }
        }
        val updated = copy(copied = copied + (into to done))

        // Trainings done together are usually called the same.
        var trainingName: String? = null
        if (trainingNames[into].orEmpty().isBlank()) {
            trainingName = (sources + participants.filter { it.id != into })
                .firstNotNullOfOrNull { trainingNames[it.id]?.trim()?.takeIf { name -> name.isNotEmpty() } }
        }
        if (result.isEmpty() && trainingName == null) return updated to null
        return updated to ExerciseCopy(sources.joinToString(", ") { it.shortName }, result, trainingName)
    }

    // The client the workout was entered for first, or the first one who has it.
    private fun owner(workoutId: String): Participant? {
        val owner = exerciseOwners[workoutId]?.let { participant(it) }
        if (owner != null && exercises[owner.id].orEmpty().any { it.workoutId == workoutId }) return owner
        return participants.firstOrNull { participant -> exercises[participant.id].orEmpty().any { it.workoutId == workoutId } }
    }

    // The first training that can't be saved yet, the shown one first, and
    // why (problems: form id → problem, none when it can be saved): Save
    // shows it and tells what is missing.
    fun firstIncomplete(problems: Map<String, TrainingProblem?>): Pair<Participant, TrainingProblem>? {
        for (participant in listOf(active) + others) {
            val problem = problems[participant.id] ?: continue
            return participant to problem
        }
        return null
    }

    // MARK: - Shared time

    // The first name written starts the time of all trainings; later ones
    // (and clients added later) keep it.
    fun starting(at: Instant): TrainingSession = if (startedAt != null) this else copy(startedAt = at)

    // MARK: - Texts

    // Segment of the switcher: "Ana · Upper body", "Ana" before the name is written.
    fun segmentLabel(participant: Participant, trainingName: String): String {
        val name = trainingName.trim()
        return if (name.isEmpty()) participant.shortName else "${participant.shortName} · $name"
    }

    // "Ana · Marko" in the header.
    val headerNames: String get() = participants.joinToString(" · ") { it.shortName }

    // MARK: - Save all

    // Every training was answered: all saved (or kept on the device), or
    // the ones that weren't, in the session's order.
    fun result(outcomes: Map<String, SaveOutcome>): SaveAllResult {
        val failed = participants.map { it.id }.filter { outcomes[it] is SaveOutcome.Failed }
        if (failed.isNotEmpty()) return SaveAllResult.Failed(failed)
        return SaveAllResult.Saved(anyQueued = outcomes.values.any { it == SaveOutcome.Queued })
    }

    companion object {
        // Whether a saved training's edit opens as a session: only staff, and
        // only when the API returned more than the training itself.
        fun opensAsSession(sessionSize: Int, isStaff: Boolean): Boolean = isStaff && sessionSize > 1

        // Worth asking the API for the training's session: it has a session id,
        // or it was started (older sessions are grouped by their start).
        fun mayHaveSession(sessionId: String?, startedAt: Instant?): Boolean = sessionId != null || startedAt != null

        // Asked first when something of the training would be lost.
        fun needsConfirmationToRemove(enteredSets: Int, isPersisted: Boolean): Boolean =
            enteredSets > 0 || isPersisted

        // Every training complete (name, exercises): the session can be saved.
        fun canSave(valid: List<Boolean>, isSaving: Boolean): Boolean = !isSaving && valid.isNotEmpty() && valid.all { it }

        // Save of a session of several clients with new trainings asks first, listing what
        // happens to each new one: a wrong client picked or a training wrongly marked
        // completed is caught before it is saved (21.12.2026, a session of two clients
        // saved by mistake, one started and one completed). Saved trainings only edited
        // and a training on its own save without asking.
        fun needsSaveConfirmation(isShared: Boolean, newTrainings: Int): Boolean = isShared && newTrainings > 0

        // What saving does to a new training of the session.
        fun saveKind(completes: Boolean, starts: Boolean, sessionEnded: Boolean): SaveKind = when {
            // Added to an ended session: it gets the session's start and end.
            sessionEnded -> SaveKind.SESSION_TIMES
            completes -> SaveKind.COMPLETED
            starts -> SaveKind.STARTS
            else -> SaveKind.PLANNED
        }
    }

    enum class SaveKind { STARTS, COMPLETED, PLANNED, SESSION_TIMES }
}
