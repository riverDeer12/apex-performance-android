package software.rdd.apexperformance

import androidx.health.connect.client.records.ExerciseSessionRecord
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import software.rdd.apexperformance.core.health.HealthConnectWorkouts
import software.rdd.apexperformance.model.ExternalActivity
import software.rdd.apexperformance.model.ExternalActivityType
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

// Workouts from other apps: which are the Apex training itself, how they are
// named and summed for the month.
class ExternalActivityTest {

    // Distances use the app's language (the default locale); these expect Croatian.
    private val defaultLocale = Locale.getDefault()

    @Before
    fun croatian() = Locale.setDefault(Locale.forLanguageTag("hr-HR"))

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        encodeDefaults = true
    }

    private val nine = Instant.parse("2026-12-01T09:00:00Z")
    private fun minutes(value: Long) = nine.plusSeconds(value * 60)

    @Test
    fun workoutCoveringMoreThanHalfOfATrainingIsTheTraining() {
        val end = minutes(60)
        assertTrue(ExternalActivity.overlapsTraining(nine, end, nine, end))
        assertTrue(ExternalActivity.overlapsTraining(minutes(10), minutes(50), nine, end))
        // A run before the training, a walk over its first 20 minutes, exactly half.
        assertFalse(ExternalActivity.overlapsTraining(minutes(-45), nine, nine, end))
        assertFalse(ExternalActivity.overlapsTraining(minutes(-30), minutes(20), nine, end))
        assertFalse(ExternalActivity.overlapsTraining(minutes(30), minutes(90), nine, end))
    }

    @Test
    fun healthConnectTypesAreNormalized() {
        assertEquals(ExternalActivityType.RUNNING, HealthConnectWorkouts.activityType(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL))
        assertEquals(ExternalActivityType.STRENGTH, HealthConnectWorkouts.activityType(ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING))
        assertEquals(ExternalActivityType.OTHER, HealthConnectWorkouts.activityType(ExerciseSessionRecord.EXERCISE_TYPE_GOLF))
        assertEquals("stair_climbing", ExternalActivityType.STAIR_CLIMBING.value)
        assertEquals(ExternalActivityType.OTHER, ExternalActivityType.of("kitesurfing"))
    }

    @Test
    fun knownAppsHaveNames() {
        assertEquals("Garmin Connect", HealthConnectWorkouts.knownAppName("com.garmin.android.apps.connectmobile"))
        assertEquals("Mi Fitness", HealthConnectWorkouts.knownAppName("com.xiaomi.wearable"))
        assertEquals("Samsung Health", HealthConnectWorkouts.knownAppName("com.samsung.android.app.shealth"))
        assertEquals("Strava", HealthConnectWorkouts.knownAppName("com.strava"))
        assertNull(HealthConnectWorkouts.knownAppName("com.example.unknown"))
    }

    @Test
    fun durationText() {
        assertEquals("45 min", ExternalActivity.durationText(45 * 60))
        assertEquals("1 h 05 min", ExternalActivity.durationText(65 * 60))
        assertEquals("4 h 20 min", ExternalActivity.durationText(260 * 60))
    }

    @Test
    fun decodesAndSumsTheMonth() {
        val activities = json.decodeFromString<List<ExternalActivity>>(
            """
            [{"id":"a","clientId":"c","source":"health_connect","sourceApp":"Garmin Connect","externalId":"A",
              "activityType":"running","startedAt":"2026-12-02T07:00:00+00:00","endedAt":"2026-12-02T07:45:00+00:00",
              "durationSeconds":2700,"distanceMeters":8200,"activeEnergyKcal":512,"avgHeartRate":150,"maxHeartRate":171,
              "createdAt":"2026-12-02T08:00:00+00:00"},
             {"id":"b","clientId":"c","source":"apple_health","sourceApp":null,"externalId":"B","activityType":"other",
              "startedAt":"2026-11-20T07:00:00Z","endedAt":"2026-11-20T08:00:00Z","durationSeconds":3600}]
            """.trimIndent()
        )
        val (count, seconds) = ExternalActivity.monthTotals(activities, Instant.parse("2026-12-03T10:00:00Z"), ZoneOffset.UTC)
        assertEquals(1, count)
        assertEquals(2700, seconds)
        assertEquals("Apple Health", activities[1].sourceName)
        assertEquals("45 min · 8,2 km · 512 kcal · ♥ 150", activities[0].summary)
    }
}
