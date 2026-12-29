package software.rdd.apexperformance.model

import kotlinx.serialization.Serializable
import software.rdd.apexperformance.core.network.ApiClient
import software.rdd.apexperformance.core.network.HttpMethod
import software.rdd.apexperformance.core.util.AppNumber
import java.util.Locale

// Training a coach prepared for a client (GET trainings). Clients get
// their own trainings, coaches the trainings of their clients.
@Serializable
data class Training(
    val id: String,
    val name: String = "",
    val date: IsoInstant,
    val note: String? = null,
    val isCompleted: Boolean = false,
    val completedAt: IsoInstant? = null,
    val client: Person,
    val exercises: List<Exercise> = emptyList(),
    // When the training really started and ended, marked by the coach.
    val startedAt: IsoInstant? = null,
    val endedAt: IsoInstant? = null,
    // Client's heart rate in between, from the client's phone:
    // Apple Health on an iPhone, Health Connect on Android.
    val heartRate: HeartRate? = null,
    // Shared by the trainings of clients training at the same time with the
    // coach (one session, one time); null on its own or from an older API.
    val sessionId: String? = null,
    // Who created, started, ended and completed it (API since 23.12.2026, in the lists of trainings).
    val signature: Signature? = null,
    // What creating it did to the client's credits (API since 29.12.2026, only in the answer of POST trainings).
    val credit: Credit? = null
) {
    @Serializable
    data class Signature(
        val createdBy: SignaturePerson? = null,
        val startedBy: SignaturePerson? = null,
        val endedBy: SignaturePerson? = null,
        val completedBy: SignaturePerson? = null
    )

    // Role: "Coach", "Administrator", "Client" or "Staff". Name null: studio staff shown to a client.
    // Outcome: "Taken", "AppointmentCharged", "AlreadyTakenToday", "NoCredits" or "NotUsed" (docs/TRAININGS_API.md).
    @Serializable
    data class Credit(val outcome: String, val creditsLeft: Int? = null)

    @Serializable
    data class SignaturePerson(val name: String? = null, val role: String = "Staff")

    // Saved by an administrator or the superadmin, not by a coach or the client: to be checked.
    val savedByStaff: Boolean
        get() = signature?.createdBy?.role.let { it == "Administrator" || it == "Staff" }

    // Started by the coach, not completed yet; clients see it then.
    val isInProgress: Boolean get() = !isCompleted && startedAt != null

    // Beats per minute. Source: where the client's phone read it
    // ("apple_health" or "health_connect"), shown with the values.
    @Serializable
    data class HeartRate(val min: Int, val max: Int, val average: Int, val source: String? = null)

    // Sends the heart rate read from Health Connect for this training
    // (PUT trainings/{id}/heart-rate, clients only); returns the saved one.
    suspend fun sendingHeartRate(heartRate: HeartRate): Training {
        val saved: HeartRate = ApiClient.request("trainings/$id/heart-rate", HttpMethod.PUT, heartRate)
        return copy(heartRate = saved)
    }

    @Serializable
    data class TimesRequest(
        val startedAt: String?,
        val endedAt: String?,
        // Only if the training still runs with this start (the end reminder's
        // button tapped after it was ended or restarted elsewhere).
        val onlyIfRunning: Boolean? = null
    )

    @Serializable
    data class TimesResponse(
        val startedAt: IsoInstant? = null,
        val endedAt: IsoInstant? = null,
        val heartRate: HeartRate? = null,
        // Ending a training also completes it.
        val isCompleted: Boolean = false,
        val completedAt: IsoInstant? = null
    )

    @Serializable
    data class Person(
        val id: String,
        val firstName: String? = null,
        val lastName: String? = null,
        // Profile picture link ("users/{id}/picture?v=..."), null when there is none.
        val pictureUrl: String? = null
    ) {
        val fullName: String get() = "${firstName.orEmpty()} ${lastName.orEmpty()}".trim()
    }

    @Serializable
    data class Exercise(
        val id: String,
        val workoutId: String,
        // Persisted JSON with the workout name translations.
        val workoutName: LocalizedText = LocalizedText(),
        val order: Int = 0,
        val note: String? = null,
        val sets: List<ExerciseSet> = emptyList(),
        // Done right after the previous exercise without rest (superset).
        val isSupersetWithPrevious: Boolean = false,
        // Workout's PaceType value: its sets record a distance and show a pace.
        val paceType: String? = null
    )

    @Serializable
    data class ExerciseSet(
        val id: String,
        val order: Int = 0,
        val reps: String? = null,
        val weight: Double? = null,
        // Done right after the previous set with less weight (drop set).
        val isDropSet: Boolean = false,
        // How long the set lasted, for workouts done for a time (e.g. plank).
        val durationSeconds: Int? = null,
        // Distance of the set, for workouts with a pace type (e.g. rowing).
        val distanceMeters: Int? = null
    )

    // Marks the training as completed or planned (staff only).
    // Returns the training with the new state.
    // The training as it is saved, e.g. to take it out of its session.
    fun saveRequest(sessionId: String?): SaveTrainingRequest = SaveTrainingRequest(
        client = client.id,
        name = name,
        date = date.toString(),
        note = note,
        isCompleted = isCompleted,
        exercises = exercises.sortedBy { it.order }.map { exercise ->
            SaveTrainingRequest.Exercise(
                workout = exercise.workoutId,
                note = exercise.note,
                sets = exercise.sets.sortedBy { it.order }.map {
                    SaveTrainingRequest.ExerciseSet(it.reps, it.weight, it.isDropSet, it.durationSeconds, it.distanceMeters)
                },
                isSupersetWithPrevious = exercise.isSupersetWithPrevious
            )
        },
        notifyClient = false,
        sessionId = sessionId
    )

    // Marks when the training started and ended (PUT trainings/{id}/times, staff only).
    suspend fun settingTimes(startedAt: java.time.Instant?, endedAt: java.time.Instant?): Training {
        val response: TimesResponse =
            ApiClient.request("trainings/$id/times", HttpMethod.PUT, TimesRequest(startedAt?.toString(), endedAt?.toString()))
        return copy(
            startedAt = response.startedAt,
            endedAt = response.endedAt,
            heartRate = response.heartRate,
            isCompleted = response.isCompleted,
            completedAt = response.completedAt
        )
    }

    suspend fun settingCompletion(isCompleted: Boolean): Training {
        val response: CompletionResponse =
            ApiClient.request("trainings/$id/completion", HttpMethod.PUT, CompletionRequest(isCompleted))
        return copy(isCompleted = response.isCompleted, completedAt = response.completedAt)
    }

    @Serializable
    internal data class CompletionRequest(val isCompleted: Boolean)

    @Serializable
    private data class CompletionResponse(val isCompleted: Boolean, val completedAt: IsoInstant? = null)

    companion object {
        // "End training" of the reminder that a training still runs an hour after its start.
        suspend fun endFromReminder(id: String, startedAt: java.time.Instant) {
            ApiClient.request<TimesRequest, TimesResponse>(
                "trainings/$id/times", HttpMethod.PUT,
                TimesRequest(startedAt.toString(), java.time.Instant.now().toString(), onlyIfRunning = true)
            )
        }

        // "Undo" of an end from the reminder: running again from its start, not completed.
        suspend fun undoEndFromReminder(id: String, startedAt: java.time.Instant) {
            ApiClient.request<TimesRequest, TimesResponse>(
                "trainings/$id/times", HttpMethod.PUT, TimesRequest(startedAt.toString(), null)
            )
            ApiClient.request<CompletionRequest, CompletionResponse>(
                "trainings/$id/completion", HttpMethod.PUT, CompletionRequest(false)
            )
        }

        // All trainings the logged user can see, newest first.
        suspend fun loadAll(): List<Training> =
            ApiClient.get<List<Training>>("trainings").sortedByDescending { it.date }

        // Completed trainings the logged user can see, newest first.
        suspend fun loadCompleted(): List<Training> = loadAll().filter { it.isCompleted }

        // Client's trainings: in progress (started by the coach) and completed.
        suspend fun loadStartedOrCompleted(): List<Training> = loadAll().filter { it.isCompleted || it.isInProgress }

        // Creates a training, or updates it when an id is given (staff only).
        suspend fun save(request: SaveTrainingRequest, id: String? = null): Training =
            if (id == null) ApiClient.request("trainings", HttpMethod.POST, request)
            else ApiClient.request("trainings/$id", HttpMethod.PUT, request)

        // The trainings of the session the training belongs to, itself included
        // (GET trainings/{id}/session). Throws with an API that doesn't have it.
        suspend fun loadSession(id: String): List<Training> = ApiClient.get("trainings/$id/session")

        // Sent as the session id to take a training out of its session.
        const val NO_SESSION = "00000000-0000-0000-0000-000000000000"

        // Deletes the training (soft delete on the API, staff only). True when the
        // credit it took was given back to the client (API since 29.12.2026).
        suspend fun delete(id: String): Boolean {
            val data = ApiClient.requestData("trainings/$id", HttpMethod.DELETE)
            return runCatching {
                ApiClient.json.decodeFromString<DeleteResponse>(data.decodeToString()).creditReturned
            }.getOrDefault(false)
        }

        @Serializable
        private data class DeleteResponse(val creditReturned: Boolean = false)
    }
}

// Numbers of sets in order: 1, 2... for sets and null for their drop
// sets, which belong to the set before them.
val List<Training.ExerciseSet>.setNumbers: List<Int?>
    get() = setNumbers(map { it.isDropSet })

fun setNumbers(isDropSet: List<Boolean>): List<Int?> {
    var number = 0
    return isDropSet.map { isDrop ->
        if (isDrop && number > 0) {
            null
        } else {
            number += 1
            number
        }
    }
}

// Sets without their drop sets.
val List<Training.ExerciseSet>.mainSetCount: Int
    get() = setNumbers.count { it != null }

// Duration of a set as minutes and seconds, e.g. "1:30" or "1:02:30".
fun setDuration(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val rest = seconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, rest) else "%d:%02d".format(minutes, rest)
}

// Pace types of workouts done over a distance (Workout.paceType).
object PaceType {
    // Pace in min/km, e.g. walking or running.
    const val PER_KM = "PerKm"
    // Pace in min/500 m, e.g. row erg or ski erg.
    const val PER_500M = "Per500m"
    // Speed in km/h, e.g. bike or air bike.
    const val KMH = "Kmh"
}

// Distance as metres below a kilometre, otherwise kilometres, with the decimal
// separator of the app's language: "800 m", "2 km", "5,25 km" ("5.25 km" in English).
fun formatDistance(meters: Int?, locale: Locale = Locale.getDefault()): String {
    if (meters == null || meters == 0) return ""
    return if (meters < 1000) "$meters m" else "${AppNumber.text(meters / 1000.0, 2, locale = locale)} km"
}

// Pace of a set from its distance and duration: "5:30 /km", "1:52 /500 m" or "24,5 km/h".
fun formatPace(paceType: String?, meters: Int?, seconds: Int?, locale: Locale = Locale.getDefault()): String {
    if (meters == null || seconds == null || meters <= 0 || seconds <= 0) return ""
    return formatSpeed(paceType, meters * 60.0 / seconds, locale)
}

// Pace from a speed in metres per minute, as the fastest pace record is kept.
fun formatSpeed(paceType: String?, metersPerMinute: Double, locale: Locale = Locale.getDefault()): String {
    if (metersPerMinute <= 0 || metersPerMinute.isNaN() || metersPerMinute.isInfinite()) return ""

    if (paceType == PaceType.KMH) return "${AppNumber.text(metersPerMinute * 60 / 1000, 1, locale = locale)} km/h"

    val per = if (paceType == PaceType.PER_500M) 500 else 1000
    val seconds = Math.round(per / metersPerMinute * 60).toInt()
    return "${setDuration(seconds)} /${if (paceType == PaceType.PER_500M) "500 m" else "km"}"
}

// Parts of a set over a distance without its weight, e.g.
// ["2 km", "7:30", "1:52 /500 m"]; empty when the set has no distance.
fun distanceSetParts(set: Training.ExerciseSet, paceType: String?): List<String> {
    val meters = set.distanceMeters?.takeIf { it > 0 } ?: return emptyList()
    return listOf(
        formatDistance(meters),
        set.durationSeconds?.takeIf { it > 0 }?.let { setDuration(it) }.orEmpty(),
        formatPace(paceType, meters, set.durationSeconds),
        set.reps?.trim().orEmpty()
    ).filter { it.isNotEmpty() }
}

object SupersetLabels {
    // Labels of exercises in order: "1.", "2." for single exercises and
    // "3a", "3b" for exercises done together in a superset, like the web.
    // `linked` tells for each exercise if it is in a superset with the previous one.
    fun labels(linked: List<Boolean>): List<String> {
        val isLinked = linked.indices.map { it > 0 && linked[it] }

        val numbers = mutableListOf<Int>()
        var number = 0
        for (index in linked.indices) {
            if (!isLinked[index]) number += 1
            numbers.add(number)
        }

        return linked.indices.map { index ->
            val startsSuperset = index + 1 < linked.size && isLinked[index + 1]
            if (!isLinked[index] && !startsSuperset) return@map "${numbers[index]}."

            // Letter by position in the superset: a, b, c...
            var first = index
            while (isLinked[first]) first -= 1
            val letter = 'a' + minOf(index - first, 25)
            "${numbers[index]}$letter"
        }
    }
}

// Body of POST trainings and PUT trainings/{id}.
@Serializable
data class SaveTrainingRequest(
    val client: String,
    val name: String,
    // ISO 8601, as the API expects a DateTimeOffset.
    val date: String,
    val note: String?,
    val isCompleted: Boolean,
    val exercises: List<Exercise>,
    // Push notification to the client. The API sends it for a new
    // training and not for an edited one when this is null.
    val notifyClient: Boolean? = null,
    // The session of clients training at the same time (the form's id for
    // it); null keeps the training's session, an empty id takes it out.
    val sessionId: String? = null
) {
    @Serializable
    data class Exercise(
        val workout: String,
        val note: String?,
        val sets: List<ExerciseSet>,
        val isSupersetWithPrevious: Boolean
    )

    @Serializable
    data class ExerciseSet(
        val reps: String?,
        val weight: Double?,
        val isDropSet: Boolean = false,
        val durationSeconds: Int? = null,
        val distanceMeters: Int? = null
    )
}
