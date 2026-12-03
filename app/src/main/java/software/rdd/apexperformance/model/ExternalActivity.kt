package software.rdd.apexperformance.model

import androidx.annotation.StringRes
import kotlinx.serialization.Serializable
import software.rdd.apexperformance.R
import software.rdd.apexperformance.core.network.ApiClient
import software.rdd.apexperformance.core.network.HttpMethod
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

// A workout the client did outside Apex (Garmin Connect, Mi Fitness, Strava,
// Samsung Health...), read from Health Connect on the client's phone (or Apple
// Health on an iPhone) and kept on the server, so the client and their coach
// see it next to the Apex trainings.
@Serializable
data class ExternalActivity(
    val id: String,
    val clientId: String = "",
    // "apple_health" or "health_connect".
    val source: String = "",
    // App that wrote it, e.g. "Garmin Connect".
    val sourceApp: String? = null,
    val externalId: String = "",
    // running, cycling, walking, swimming, strength, hiit, yoga... or other.
    val activityType: String = ExternalActivityType.OTHER.value,
    val startedAt: IsoInstant,
    val endedAt: IsoInstant,
    val durationSeconds: Int = 0,
    val distanceMeters: Double? = null,
    val activeEnergyKcal: Double? = null,
    val avgHeartRate: Int? = null,
    val maxHeartRate: Int? = null
) {
    val type: ExternalActivityType get() = ExternalActivityType.of(activityType)

    // The app that recorded it, or where the phone read it.
    val sourceName: String
        get() = sourceApp?.takeIf { it.isNotBlank() }
            ?: if (source == "apple_health") "Apple Health" else "Health Connect"

    val distanceText: String?
        get() = distanceMeters?.takeIf { it >= 1 }?.let { formatDistance(it.roundToInt()) }

    // "45 min · 8,2 km · 512 kcal · ♥ 142", what is known.
    val summary: String
        get() = listOfNotNull(
            durationText(durationSeconds),
            distanceText,
            activeEnergyKcal?.let { "${it.roundToInt()} kcal" },
            avgHeartRate?.let { "♥ $it" }
        ).filter { it.isNotEmpty() }.joinToString(" · ")

    companion object {
        // The client's own activities (clientId null) or a client's, for their coach.
        suspend fun load(clientId: String? = null): List<ExternalActivity> =
            ApiClient.get<List<ExternalActivity>>(
                if (clientId == null) "external-activities" else "external-activities?clientId=$clientId"
            ).sortedByDescending { it.startedAt }

        // Removes the client's own activity from Apex; it stays in Health Connect.
        suspend fun delete(id: String) {
            ApiClient.requestData("external-activities/$id", HttpMethod.DELETE)
        }

        // "45 min", "1 h 05 min".
        fun durationText(seconds: Int): String {
            val minutes = maxOf(0, (seconds + 30) / 60)
            val hours = minutes / 60
            return if (hours > 0) "$hours h ${(minutes % 60).toString().padStart(2, '0')} min" else "$minutes min"
        }

        // A workout that covers more than half of an Apex training's marked time
        // is that training itself (the watch recorded it), not another activity.
        fun overlapsTraining(start: Instant, end: Instant, trainingStart: Instant, trainingEnd: Instant): Boolean {
            val shorter = minOf(end.epochSecond - start.epochSecond, trainingEnd.epochSecond - trainingStart.epochSecond)
            if (shorter <= 0) return false
            val overlap = minOf(end, trainingEnd).epochSecond - maxOf(start, trainingStart).epochSecond
            return overlap * 2 > shorter
        }

        // Activities in the month of the date: count and total seconds.
        fun monthTotals(
            activities: List<ExternalActivity>,
            now: Instant = Instant.now(),
            zone: ZoneId = ZoneId.systemDefault()
        ): Pair<Int, Int> {
            val month = YearMonth.from(now.atZone(zone))
            val inMonth = activities.filter { YearMonth.from(it.startedAt.atZone(zone)) == month }
            return inMonth.size to inMonth.sumOf { it.durationSeconds }
        }
    }
}

// What the phone sends: PUT external-activities with { activities: [...] }.
@Serializable
data class SaveExternalActivitiesRequest(val activities: List<Item>) {
    @Serializable
    data class Item(
        val source: String,
        val sourceApp: String?,
        val externalId: String,
        val activityType: String,
        val startedAt: IsoInstant,
        val endedAt: IsoInstant,
        val durationSeconds: Int,
        val distanceMeters: Double?,
        val activeEnergyKcal: Double?,
        val avgHeartRate: Int?,
        val maxHeartRate: Int?
    )
}

@Serializable
data class SaveExternalActivitiesResponse(val created: Int = 0, val updated: Int = 0)

// Kinds the server knows; Health Connect exercise types are mapped to these.
enum class ExternalActivityType(val value: String, @StringRes val title: Int) {
    RUNNING("running", R.string.external_type_running),
    WALKING("walking", R.string.external_type_walking),
    HIKING("hiking", R.string.external_type_hiking),
    CYCLING("cycling", R.string.external_type_cycling),
    SWIMMING("swimming", R.string.external_type_swimming),
    ROWING("rowing", R.string.external_type_rowing),
    ELLIPTICAL("elliptical", R.string.external_type_elliptical),
    STAIR_CLIMBING("stair_climbing", R.string.external_type_stair_climbing),
    STRENGTH("strength", R.string.external_type_strength),
    FUNCTIONAL("functional", R.string.external_type_functional),
    HIIT("hiit", R.string.external_type_hiit),
    YOGA("yoga", R.string.external_type_yoga),
    PILATES("pilates", R.string.external_type_pilates),
    MOBILITY("mobility", R.string.external_type_mobility),
    DANCE("dance", R.string.external_type_dance),
    MARTIAL_ARTS("martial_arts", R.string.external_type_martial_arts),
    RACKET("racket", R.string.external_type_racket),
    TEAM_SPORT("team_sport", R.string.external_type_team_sport),
    WINTER_SPORT("winter_sport", R.string.external_type_winter_sport),
    OTHER("other", R.string.external_type_other);

    companion object {
        fun of(value: String?): ExternalActivityType = entries.firstOrNull { it.value == value } ?: OTHER
    }
}
