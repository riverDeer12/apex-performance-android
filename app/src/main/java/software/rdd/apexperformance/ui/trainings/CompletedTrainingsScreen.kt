package software.rdd.apexperformance.ui.trainings

import androidx.compose.foundation.layout.heightIn
import software.rdd.apexperformance.ui.components.EmptyStateView
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import software.rdd.apexperformance.R
import software.rdd.apexperformance.core.util.NotificationRouter
import software.rdd.apexperformance.core.util.ToastManager
import software.rdd.apexperformance.core.util.ToastType
import software.rdd.apexperformance.core.navigation.LocalNavigator
import software.rdd.apexperformance.core.navigation.Screen
import software.rdd.apexperformance.core.navigation.showError
import software.rdd.apexperformance.core.network.ApiClient
import software.rdd.apexperformance.core.util.DateFormats
import software.rdd.apexperformance.model.Training
import software.rdd.apexperformance.model.Workout
import software.rdd.apexperformance.core.auth.AuthManager
import software.rdd.apexperformance.core.health.HealthConnect
import software.rdd.apexperformance.core.util.Roles
import software.rdd.apexperformance.ui.components.ApexLabel
import software.rdd.apexperformance.ui.components.ApexPrimaryButton
import software.rdd.apexperformance.ui.components.ApexPictureBackground
import software.rdd.apexperformance.ui.components.ApexScreenHeader
import software.rdd.apexperformance.ui.components.CardView
import software.rdd.apexperformance.ui.components.EmptyText
import software.rdd.apexperformance.ui.components.PlainTextField
import software.rdd.apexperformance.ui.components.ScrollScreen
import software.rdd.apexperformance.ui.components.apexCard
import software.rdd.apexperformance.ui.theme.ApexColors
import software.rdd.apexperformance.ui.theme.ApexText
import software.rdd.apexperformance.core.navigation.Navigator
import software.rdd.apexperformance.ui.components.ShowMoreItems
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import software.rdd.apexperformance.core.health.HealthConnectWorkouts
import software.rdd.apexperformance.model.ExternalActivity
import software.rdd.apexperformance.model.Profile
import androidx.compose.material.icons.outlined.FileUpload
import java.time.LocalDate

// Client's tab with the trainings their coach marked as completed.
class CompletedTrainingsScreen : Screen() {

    private var trainings by mutableStateOf<List<Training>>(emptyList())
    // Used for the exercise pictures.
    private var workouts by mutableStateOf<Map<String, Workout>>(emptyMap())
    private var searchText by mutableStateOf("")
    private var isLoading by mutableStateOf(false)
    // Workouts from other devices (Garmin Connect, Mi Fitness...) via Health Connect.
    private var activities by mutableStateOf<List<ExternalActivity>>(emptyList())
    private var filter by mutableStateOf(Filter.ALL)
    private var selectedActivity by mutableStateOf<ExternalActivity?>(null)
    // A coach in their own client profile also sees planned trainings, the calendar and the import.
    private var isCoachInClientProfile by mutableStateOf(false)
    private var selectedDay by mutableStateOf(LocalDate.now(DateFormats.zone))
    private var showsImport by mutableStateOf(false)
    private var hasChosenFilter = false

    private enum class Filter(val title: Int?) {
        ALL(R.string.trainings_filter_all), APEX(null), OTHER(R.string.trainings_filter_other), CALENDAR(R.string.trainings_filter_calendar)
    }

    private val filters: List<Filter>
        get() = if (isCoachInClientProfile) Filter.entries else Filter.entries - Filter.CALENDAR

    private fun planned(trainings: List<Training>) = trainings.filter { !it.isCompleted && !it.isInProgress }.sortedBy { it.date }

    // A training or an activity from another device, mixed by date in "All".
    private sealed class Entry(val date: java.time.Instant) {
        class TrainingEntry(val training: Training) : Entry(training.date)
        class ActivityEntry(val activity: ExternalActivity) : Entry(activity.startedAt)
    }

    // The filter is there when Health Connect is or once there are activities.
    private val showsFilter: Boolean
        get() = isCoachInClientProfile || HealthConnect.availability() != HealthConnect.Availability.UNAVAILABLE || activities.isNotEmpty()

    private val filteredActivities: List<ExternalActivity>
        get() {
            val query = searchText.trim()
            if (query.isEmpty()) return activities
            val context = software.rdd.apexperformance.ApexApp.appContext
            return activities.filter {
                context.getString(it.type.title).contains(query, ignoreCase = true) ||
                    it.sourceName.contains(query, ignoreCase = true)
            }
        }

    private val filteredTrainings: List<Training>
        get() {
            val query = searchText.trim()
            if (query.isEmpty()) return trainings
            return trainings.filter { training ->
                training.name.contains(query, ignoreCase = true) ||
                    training.exercises.any { exercise ->
                        exercise.workoutName.allValues.any { it.contains(query, ignoreCase = true) }
                    }
            }
        }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.current

        // Fresh data every time the screen is shown, not only after pulling to refresh.
        LaunchedEffect(loadRequest) {
            load()
        }

        // Training of a tapped push. Clients only see trainings their
        // coach marked as completed, a planned one shows a message.
        val pendingTrainingId = NotificationRouter.pendingTrainingId
        LaunchedEffect(pendingTrainingId) {
            val id = pendingTrainingId ?: return@LaunchedEffect
            NotificationRouter.pendingTrainingId = null
            if (trainings.none { it.id.equals(id, ignoreCase = true) }) load()
            val training = trainings.firstOrNull { it.id.equals(id, ignoreCase = true) }
            if (training != null) {
                navigator.push(TrainingDetailScreen(training, heroImageUrl = imageUrl(training), history = trainings))
            } else {
                ToastManager.show(R.string.training_not_completed_yet, ToastType.INFO)
            }
        }

        ScrollScreen(
            showLoading = isLoading && trainings.isEmpty(),
            onRefresh = { load() }
        ) {
            ApexScreenHeader(stringResource(R.string.my_trainings))

            SearchField()

            if (showsFilter) FilterPicker()

            val filtered = filteredTrainings
            val otherActivities = filteredActivities
            when (filter) {
                Filter.ALL -> if (filtered.isEmpty() && otherActivities.isEmpty() && !isLoading) {
                    EmptyTrainings()
                } else {
                    TrainingsSection(stringResource(R.string.trainings_in_progress), filtered.filter { it.isInProgress }, navigator)
                    TrainingsSection(stringResource(R.string.planned_trainings), planned(filtered), navigator)
                    val entries = (filtered.filter { it.isCompleted }.map { Entry.TrainingEntry(it) } +
                        otherActivities.map { Entry.ActivityEntry(it) })
                        .sortedByDescending { it.date }
                    EntriesSection(stringResource(R.string.completed_trainings), entries, navigator)
                }
                Filter.APEX -> if (filtered.isEmpty() && !isLoading) {
                    EmptyTrainings()
                } else {
                    // Planned trainings are for the coach; started ones are in progress.
                    TrainingsSection(stringResource(R.string.trainings_in_progress), filtered.filter { it.isInProgress }, navigator)
                    TrainingsSection(stringResource(R.string.planned_trainings), planned(filtered), navigator)
                    TrainingsSection(stringResource(R.string.completed_trainings), filtered.filter { it.isCompleted }, navigator)
                }
                Filter.CALENDAR -> CalendarContent(filtered, otherActivities, navigator)
                Filter.OTHER -> {
                    ConnectActivitiesCard(modifier = Modifier.padding(horizontal = 20.dp)) { launchLoad() }
                    if (otherActivities.isEmpty() && !isLoading) {
                        CardView(modifier = Modifier.padding(horizontal = 20.dp)) {
                            EmptyStateView(
                                if (searchText.isEmpty()) Icons.Outlined.Watch else Icons.Outlined.SearchOff,
                                stringResource(if (searchText.isEmpty()) R.string.external_activities_empty else R.string.no_trainings_found)
                            )
                        }
                    } else {
                        if (searchText.isEmpty()) {
                            ExternalActivitiesMonthCard(activities, modifier = Modifier.padding(horizontal = 20.dp))
                        }
                        EntriesSection(
                            stringResource(R.string.external_activities_title),
                            otherActivities.map { Entry.ActivityEntry(it) },
                            navigator
                        )
                    }
                }
            }
        }

        if (showsImport) {
            TrainingImportSheet(onDismiss = { showsImport = false }, onImported = { launchLoad() })
        }

        selectedActivity?.let { activity ->
            ExternalActivitySheet(
                activity,
                canDelete = true,
                onDismiss = { selectedActivity = null },
                onDeleted = { id -> activities = activities.filterNot { it.id == id } }
            )
        }
    }

    private var loadRequest by mutableStateOf(0)

    // Loads again after workouts were allowed (from a non-suspending callback).
    private fun launchLoad() {
        loadRequest++
    }

    @Composable
    private fun EmptyTrainings() {
        CardView(modifier = Modifier.padding(horizontal = 20.dp)) {
            EmptyStateView(
                if (searchText.isEmpty()) Icons.Outlined.FitnessCenter else Icons.Outlined.SearchOff,
                stringResource(if (searchText.isEmpty()) R.string.no_client_trainings else R.string.no_trainings_found)
            )
        }
    }

    // Segmented control "All | Apex | Other activities", like the iOS picker.
    @Composable
    private fun FilterPicker() {
        Row(
            modifier = Modifier
                .testTag("trainings-filter")
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .heightIn(min = 34.dp)
                .height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(9.dp))
                .background(ApexColors.systemGray5)
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            filters.forEach { option ->
                val isSelected = option == filter
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .heightIn(min = 30.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isSelected) ApexColors.card else ApexColors.systemGray5)
                        .clickable { filter = option },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        option.title?.let { stringResource(it) } ?: "Apex",
                        style = ApexText.footnote.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium),
                        color = ApexColors.label,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }

    // Month calendar with the selected day's trainings and the import (coach in their client profile).
    @Composable
    private fun CalendarContent(trainings: List<Training>, activities: List<ExternalActivity>, navigator: Navigator) {
        val entries = trainings.map { CalendarEntry.TrainingEntry(it) } + activities.map { CalendarEntry.ActivityEntry(it) }
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ApexPrimaryButton(
                stringResource(R.string.training_import_title),
                modifier = Modifier.testTag("import-trainings"),
                icon = Icons.Outlined.FileUpload
            ) { showsImport = true }

            TrainingsMonthCalendar(entries, selectedDay, onSelectDay = { selectedDay = it })

            ApexLabel(DateFormats.date(selectedDay.atStartOfDay(DateFormats.zone).toInstant()))
            val dayEntries = entries
                .filter { it.date.atZone(DateFormats.zone).toLocalDate() == selectedDay }
                .sortedBy { it.date }
            if (dayEntries.isEmpty()) {
                Text(stringResource(R.string.calendar_day_empty), style = ApexText.subheadline, color = ApexColors.secondaryLabel)
            }
            dayEntries.forEach { entry ->
                when (entry) {
                    is CalendarEntry.TrainingEntry -> {
                        val training = entry.training
                        val imageUrl = imageUrl(training)
                        TrainingCard(training, imageUrl) {
                            navigator.push(TrainingDetailScreen(training, heroImageUrl = imageUrl, history = this@CompletedTrainingsScreen.trainings))
                        }
                    }
                    is CalendarEntry.ActivityEntry -> ExternalActivityCard(entry.activity) { selectedActivity = entry.activity }
                }
            }
        }
    }

    @Composable
    private fun EntriesSection(title: String, entries: List<Entry>, navigator: Navigator) {
        if (entries.isEmpty()) return
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ApexLabel(title)

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ShowMoreItems(entries) { entry ->
                    when (entry) {
                        is Entry.TrainingEntry -> {
                            val training = entry.training
                            val imageUrl = imageUrl(training)
                            TrainingCard(training, imageUrl) {
                                navigator.push(TrainingDetailScreen(training, heroImageUrl = imageUrl, history = this@CompletedTrainingsScreen.trainings))
                            }
                        }
                        is Entry.ActivityEntry -> ExternalActivityCard(entry.activity) { selectedActivity = entry.activity }
                    }
                }
            }
        }
    }

    @Composable
    private fun TrainingsSection(title: String, trainings: List<Training>, navigator: Navigator) {
        if (trainings.isEmpty()) return
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ApexLabel(title)

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ShowMoreItems(trainings) { training ->
                    val imageUrl = imageUrl(training)
                    TrainingCard(training, imageUrl) {
                        navigator.push(TrainingDetailScreen(training, heroImageUrl = imageUrl, history = this@CompletedTrainingsScreen.trainings))
                    }
                }
            }
        }
    }

    @Composable
    private fun SearchField() {
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .apexCard(cornerRadius = 10.dp)
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = ApexColors.secondaryLabel, modifier = Modifier.size(18.dp))
            PlainTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = stringResource(R.string.search_trainings),
                textStyle = ApexText.subheadline,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                modifier = Modifier.weight(1f)
            )
            if (searchText.isNotEmpty()) {
                Icon(
                    Icons.Filled.Cancel,
                    contentDescription = stringResource(R.string.clear),
                    tint = ApexColors.secondaryLabel,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { searchText = "" }
                )
            }
        }
    }

    // Picture of the training's first exercise, when the workout has one.
    private fun imageUrl(training: Training): String? =
        training.exercises
            .sortedBy { it.order }
            .firstNotNullOfOrNull { exercise -> workouts[exercise.workoutId]?.thumbnailUrl?.takeIf { it.isNotBlank() } }

    private suspend fun load() {
        isLoading = true
        try {
            if (AuthManager.hasRole(Roles.CLIENT)) {
                runCatching { ApiClient.get<Profile>("profile") }.getOrNull()?.let { profile ->
                    isCoachInClientProfile = profile.isCoachInClientProfile
                }
            }
            // The coach's own planned trainings too; the API returns them only to them.
            trainings = if (isCoachInClientProfile) Training.loadAll() else Training.loadStartedOrCompleted()
            if (isCoachInClientProfile && !hasChosenFilter) {
                hasChosenFilter = true
                filter = Filter.CALENDAR
            }
            // Heart rate of trainings the coach marked, once the client allowed Health Connect.
            if (AuthManager.hasRole(Roles.CLIENT)) {
                trainings = HealthConnect.sendMissing(trainings)
                // New workouts from other apps, then the client's activities with them.
                HealthConnectWorkouts.sync(trainings)
                runCatching { ExternalActivity.load() }.getOrNull()?.let { activities = it }
            }
        } catch (e: Exception) {
            showError(e)
        } finally {
            isLoading = false
        }

        // Only pictures, the list works without them.
        if (workouts.isEmpty()) {
            runCatching { ApiClient.get<List<Workout>>("workouts") }.getOrNull()?.let { loaded ->
                workouts = loaded.distinctBy { it.id }.associateBy { it.id }
            }
        }
    }
}

// Training card with a picture, date and its exercises.
@Composable
internal fun TrainingCard(training: Training, imageUrl: String? = null, onClick: () -> Unit) {
    val exerciseNames = training.exercises.sortedBy { it.order }.map { it.workoutName.localized }

    Row(
        modifier = Modifier
            .testTag("training-row")
            .fillMaxWidth()
            .apexCard()
            .clickable(onClick = onClick)
            .padding(10.dp)
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ApexPictureBackground(
            imageUrl = imageUrl,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(width = 96.dp, height = 112.dp)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    DateFormats.date(training.date),
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold)
                )

                if (!training.isCompleted) {
                    val tint = if (training.isInProgress) ApexColors.blue else ApexColors.orange
                    Text(
                        stringResource(if (training.isInProgress) R.string.in_progress else R.string.planned),
                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = tint,
                        modifier = Modifier
                            .background(tint.copy(alpha = 0.15f), CircleShape)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                training.name,
                style = ApexText.subheadline.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
                exerciseNames.take(3).forEach { name ->
                    Text(
                        name,
                        style = style,
                        color = ApexColors.secondaryLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (exerciseNames.size > 3) {
                    Text("+${exerciseNames.size - 3}", style = style, color = ApexColors.secondaryLabel)
                }
            }

            Spacer(Modifier.weight(1f))

            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = ApexColors.accent,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
