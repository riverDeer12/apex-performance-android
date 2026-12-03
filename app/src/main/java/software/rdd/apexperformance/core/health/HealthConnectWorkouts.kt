package software.rdd.apexperformance.core.health

import android.content.Context
import android.content.pm.PackageManager
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import software.rdd.apexperformance.ApexApp
import software.rdd.apexperformance.core.auth.AuthManager
import software.rdd.apexperformance.core.network.ApiClient
import software.rdd.apexperformance.core.network.HttpMethod
import software.rdd.apexperformance.core.util.Roles
import software.rdd.apexperformance.model.ExternalActivity
import software.rdd.apexperformance.model.ExternalActivityType
import software.rdd.apexperformance.model.SaveExternalActivitiesRequest
import software.rdd.apexperformance.model.SaveExternalActivitiesResponse
import software.rdd.apexperformance.model.Training
import java.time.Duration
import java.time.Instant

// Workouts other apps write into Health Connect (Garmin Connect, Mi Fitness,
// Samsung Health, Strava, Fitbit...): read on the client's phone and sent to the
// server, so the client and their coach see them next to the Apex trainings.
// Only new ones since the last sync are sent (Health Connect changes token),
// from the last 30 days. As Apple Health on the iPhone (AppleHealthWorkouts.swift).
// Only read while the app is open.
object HealthConnectWorkouts {
    val exercisePermission = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    private val distancePermission = HealthPermission.getReadPermission(DistanceRecord::class)
    private val activeEnergyPermission = HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)

    // Workouts with their distance, energy and heart rate (the manifest declares the same).
    val permissions: Set<String> = setOf(
        exercisePermission, distancePermission, activeEnergyPermission, HealthConnect.heartRatePermission
    )

    private const val PREFERENCES = "health_connect_workouts"
    private const val TOKEN_KEY = "changesToken"
    private const val BATCH = 100

    private val scope = MainScope()
    private val mutex = Mutex()

    private val client: HealthConnectClient get() = HealthConnectClient.getOrCreate(ApexApp.appContext)

    private val preferences
        get() = ApexApp.appContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    // Reading workouts is allowed.
    suspend fun isConnected(): Boolean = exercisePermission in HealthConnect.grantedPermissions()

    // The "connect activities" button: Health Connect is there but workouts aren't allowed yet.
    suspend fun needsPermission(): Boolean = HealthConnect.isAvailable && !isConnected()

    fun syncLater() {
        scope.launch { sync() }
    }

    // Sends the client's workouts that are new since the last sync. Workouts
    // Apex itself wrote and the ones covering more than half of an Apex training
    // (the training recorded on the watch) are left out. The trainings are
    // loaded only when there is something to send and none were given.
    suspend fun sync(trainings: List<Training>? = null) {
        if (!AuthManager.isAuthenticated || !AuthManager.hasRole(Roles.CLIENT)) return
        val userId = AuthManager.userId ?: return
        if (!HealthConnect.isAvailable || !isConnected()) return
        if (mutex.isLocked) return
        mutex.withLock {
            try {
                syncLocked(userId, trainings)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Not allowed any more, Health Connect failing or no connection: next time.
            }
        }
    }

    private suspend fun syncLocked(userId: String, trainings: List<Training>?) {
        // Per user: another client logging in on this phone starts from the beginning.
        val key = "$TOKEN_KEY.$userId"
        val since = Instant.now().minus(Duration.ofDays(HealthMath.SYNCED_DAYS))
        val (sessions, nextToken) = changedSessions(preferences.getString(key, null), since)

        val own = ApexApp.appContext.packageName
        val workouts = sessions.filter { it.metadata.dataOrigin.packageName != own && it.startTime >= since }

        if (workouts.isNotEmpty()) {
            val known = trainings ?: runCatching { Training.loadStartedOrCompleted() }.getOrNull().orEmpty()
            val windows = known.mapNotNull { training ->
                val start = training.startedAt ?: return@mapNotNull null
                val end = training.endedAt ?: return@mapNotNull null
                start to end
            }
            val items = workouts
                .filter { session ->
                    windows.none { (start, end) ->
                        ExternalActivity.overlapsTraining(session.startTime, session.endTime, start, end)
                    }
                }
                .map { item(it) }

            // On a failure the token stays: everything is read and sent again next time (saved by its id).
            for (chunk in items.chunked(BATCH)) {
                ApiClient.request<SaveExternalActivitiesRequest, SaveExternalActivitiesResponse>(
                    "external-activities", HttpMethod.PUT, SaveExternalActivitiesRequest(chunk)
                )
            }
        }

        preferences.edit().putString(key, nextToken).apply()
    }

    // Sessions added or changed since the token, with the token for next time.
    // Without a token (first sync) or with an expired one: all of the last 30 days.
    private suspend fun changedSessions(token: String?, since: Instant): Pair<List<ExerciseSessionRecord>, String> {
        if (token != null) {
            val sessions = mutableListOf<ExerciseSessionRecord>()
            var next: String = token
            while (true) {
                val response = client.getChanges(next)
                if (response.changesTokenExpired) return changedSessions(null, since)
                sessions += response.changes
                    .filterIsInstance<UpsertionChange>()
                    .mapNotNull { it.record as? ExerciseSessionRecord }
                next = response.nextChangesToken
                if (!response.hasMore) break
            }
            return sessions to next
        }

        // The token first: a workout written while reading comes next time.
        val newToken = client.getChangesToken(ChangesTokenRequest(setOf(ExerciseSessionRecord::class)))
        val sessions = mutableListOf<ExerciseSessionRecord>()
        var pageToken: String? = null
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    ExerciseSessionRecord::class,
                    TimeRangeFilter.after(since),
                    pageToken = pageToken
                )
            )
            sessions += response.records
            pageToken = response.pageToken
        } while (pageToken != null)
        return sessions to newToken
    }

    // The session with distance, energy and heart rate from the app that recorded it.
    private suspend fun item(session: ExerciseSessionRecord): SaveExternalActivitiesRequest.Item {
        val range = TimeRangeFilter.between(session.startTime, session.endTime)
        val origin = session.metadata.dataOrigin
        val fromApp = setOf(origin)

        val distance = orNull {
            client.aggregate(AggregateRequest(setOf(DistanceRecord.DISTANCE_TOTAL), range, fromApp))[DistanceRecord.DISTANCE_TOTAL]?.inMeters
        }
        val energy = orNull {
            client.aggregate(AggregateRequest(setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL), range, fromApp))[
                ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL
            ]?.inKilocalories
        }
        val heartMetrics = setOf(HeartRateRecord.BPM_AVG, HeartRateRecord.BPM_MAX)
        // Some apps write heart rate under another app (the watch's own): then any of them.
        val heart = orNull {
            client.aggregate(AggregateRequest(heartMetrics, range, fromApp))
                .takeIf { it[HeartRateRecord.BPM_AVG] != null }
                ?: client.aggregate(AggregateRequest(heartMetrics, range))
        }

        return SaveExternalActivitiesRequest.Item(
            source = HealthMath.SOURCE,
            sourceApp = appName(origin),
            externalId = session.metadata.id,
            activityType = activityType(session.exerciseType).value,
            startedAt = session.startTime,
            endedAt = session.endTime,
            durationSeconds = Duration.between(session.startTime, session.endTime).seconds.toInt(),
            distanceMeters = distance?.takeIf { it > 0 },
            activeEnergyKcal = energy?.takeIf { it > 0 },
            avgHeartRate = heart?.get(HeartRateRecord.BPM_AVG)?.toInt()?.takeIf { it in 25..250 },
            maxHeartRate = heart?.get(HeartRateRecord.BPM_MAX)?.toInt()?.takeIf { it in 25..250 }
        )
    }

    // Known apps by name, others by their label on the phone (or the package).
    private fun appName(origin: DataOrigin): String {
        val packageName = origin.packageName
        knownAppName(packageName)?.let { return it }
        return try {
            val packageManager = ApexApp.appContext.packageManager
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    fun knownAppName(packageName: String): String? = when (packageName) {
        "com.garmin.android.apps.connectmobile" -> "Garmin Connect"
        "com.xiaomi.wearable" -> "Mi Fitness"
        "com.xiaomi.hm.health" -> "Zepp Life"
        "com.huami.watch.hmwatchmanager" -> "Zepp"
        "com.samsung.android.app.shealth", "com.sec.android.app.shealth" -> "Samsung Health"
        "com.google.android.apps.fitness" -> "Google Fit"
        "com.fitbit.FitbitMobile" -> "Fitbit"
        "com.strava" -> "Strava"
        "fi.polar.polarflow" -> "Polar Flow"
        "com.huawei.health" -> "Huawei Health"
        "com.withings.wiscale2" -> "Withings"
        "com.ouraring.oura" -> "Oura"
        "com.google.android.apps.healthdata" -> "Health Connect"
        else -> null
    }

    fun activityType(exerciseType: Int): ExternalActivityType = when (exerciseType) {
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> ExternalActivityType.RUNNING
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> ExternalActivityType.WALKING
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> ExternalActivityType.HIKING
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> ExternalActivityType.CYCLING
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
        ExerciseSessionRecord.EXERCISE_TYPE_WATER_POLO -> ExternalActivityType.SWIMMING
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING,
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE,
        ExerciseSessionRecord.EXERCISE_TYPE_PADDLING -> ExternalActivityType.ROWING
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> ExternalActivityType.ELLIPTICAL
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING,
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE -> ExternalActivityType.STAIR_CLIMBING
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> ExternalActivityType.STRENGTH
        ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS,
        ExerciseSessionRecord.EXERCISE_TYPE_BOOT_CAMP,
        ExerciseSessionRecord.EXERCISE_TYPE_EXERCISE_CLASS -> ExternalActivityType.FUNCTIONAL
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> ExternalActivityType.HIIT
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> ExternalActivityType.YOGA
        ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> ExternalActivityType.PILATES
        ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> ExternalActivityType.MOBILITY
        ExerciseSessionRecord.EXERCISE_TYPE_DANCING -> ExternalActivityType.DANCE
        ExerciseSessionRecord.EXERCISE_TYPE_BOXING,
        ExerciseSessionRecord.EXERCISE_TYPE_MARTIAL_ARTS -> ExternalActivityType.MARTIAL_ARTS
        ExerciseSessionRecord.EXERCISE_TYPE_TENNIS,
        ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON,
        ExerciseSessionRecord.EXERCISE_TYPE_SQUASH,
        ExerciseSessionRecord.EXERCISE_TYPE_TABLE_TENNIS,
        ExerciseSessionRecord.EXERCISE_TYPE_RACQUETBALL -> ExternalActivityType.RACKET
        ExerciseSessionRecord.EXERCISE_TYPE_SOCCER,
        ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL,
        ExerciseSessionRecord.EXERCISE_TYPE_VOLLEYBALL,
        ExerciseSessionRecord.EXERCISE_TYPE_HANDBALL,
        ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AMERICAN,
        ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AUSTRALIAN,
        ExerciseSessionRecord.EXERCISE_TYPE_RUGBY,
        ExerciseSessionRecord.EXERCISE_TYPE_ICE_HOCKEY,
        ExerciseSessionRecord.EXERCISE_TYPE_ROLLER_HOCKEY,
        ExerciseSessionRecord.EXERCISE_TYPE_BASEBALL,
        ExerciseSessionRecord.EXERCISE_TYPE_SOFTBALL,
        ExerciseSessionRecord.EXERCISE_TYPE_CRICKET -> ExternalActivityType.TEAM_SPORT
        ExerciseSessionRecord.EXERCISE_TYPE_SKIING,
        ExerciseSessionRecord.EXERCISE_TYPE_SNOWBOARDING,
        ExerciseSessionRecord.EXERCISE_TYPE_SNOWSHOEING,
        ExerciseSessionRecord.EXERCISE_TYPE_ICE_SKATING -> ExternalActivityType.WINTER_SPORT
        else -> ExternalActivityType.OTHER
    }

    private suspend fun <T> orNull(block: suspend () -> T?): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Not allowed (SecurityException) or Health Connect failing: no value.
            null
        }
}
