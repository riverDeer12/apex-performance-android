package software.rdd.apexperformance.ui.trainings

import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.widthIn
import software.rdd.apexperformance.model.TrainingHistory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import software.rdd.apexperformance.R
import software.rdd.apexperformance.core.navigation.LocalNavigator
import software.rdd.apexperformance.core.navigation.Navigator
import software.rdd.apexperformance.core.navigation.Screen
import software.rdd.apexperformance.core.navigation.launch
import software.rdd.apexperformance.core.navigation.showError
import software.rdd.apexperformance.core.util.DateFormats
import software.rdd.apexperformance.core.util.ToastManager
import software.rdd.apexperformance.core.util.ToastType
import software.rdd.apexperformance.model.SaveTrainingTemplateRequest
import software.rdd.apexperformance.model.SupersetLabels
import software.rdd.apexperformance.model.Training
import software.rdd.apexperformance.model.loadWorkout
import software.rdd.apexperformance.model.distanceSetParts
import software.rdd.apexperformance.model.setDuration
import software.rdd.apexperformance.model.setNumbers
import software.rdd.apexperformance.ui.workouts.WorkoutDetailScreen
import software.rdd.apexperformance.model.TrainingTemplate
import software.rdd.apexperformance.ui.components.ExpandableText
import software.rdd.apexperformance.ui.components.ApexPictureBackground
import software.rdd.apexperformance.ui.components.ApexTitle
import software.rdd.apexperformance.ui.components.CardView
import software.rdd.apexperformance.ui.components.ConfirmDialog
import software.rdd.apexperformance.ui.components.EmptyText
import software.rdd.apexperformance.ui.components.PlainTextField
import software.rdd.apexperformance.ui.components.ScrollScreen
import software.rdd.apexperformance.ui.components.SmallProgress
import software.rdd.apexperformance.ui.components.ToolbarIcon
import software.rdd.apexperformance.ui.components.TopBar
import software.rdd.apexperformance.ui.theme.ApexColors
import software.rdd.apexperformance.ui.theme.ApexText
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import software.rdd.apexperformance.core.auth.AuthManager
import software.rdd.apexperformance.core.util.Roles
import software.rdd.apexperformance.core.network.ApiClient
import software.rdd.apexperformance.core.network.HttpMethod
import software.rdd.apexperformance.ui.components.ApexPrimaryButton
import software.rdd.apexperformance.core.health.HealthConnect
import software.rdd.apexperformance.core.health.HealthConnectWorkouts
import java.time.Instant
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Info

// Exercises and sets of one training. Staff can edit it.
class TrainingDetailScreen(
    training: Training,
    private val heroImageUrl: String? = null,
    // Client's trainings, for the "last time" sets while editing.
    private val history: List<Training> = emptyList(),
    private val onSaved: ((Training) -> Unit)? = null,
    private val onDeleted: ((String) -> Unit)? = null
) : Screen() {

    private var training by mutableStateOf(training)
    private var showMenu by mutableStateOf(false)
    private var showDeleteDialog by mutableStateOf(false)
    private var isUpdating by mutableStateOf(false)
    // "Save as template" asks for the template's name.
    private var showSaveAsTemplate by mutableStateOf(false)
    private var templateName by mutableStateOf("")
    private var isSavingTimes by mutableStateOf(false)

    // Start, End or Clear of a training of a session changes every training of the session:
    // asked first, naming the clients (since 23.12.2026). Null while nothing is asked.
    private var pendingTimes by mutableStateOf<PendingTimes?>(null)

    private class PendingTimes(
        val startedAt: Instant?,
        val endedAt: Instant?,
        // The session's trainings that change, this one first.
        val trainings: List<Training>
    ) {
        val clears: Boolean get() = startedAt == null
        // Changed times delete the heart rate, which can't be brought back.
        val losesHeartRate: Boolean get() = clears && trainings.any { it.heartRate != null }
        val names: String get() = trainings.joinToString(", ") { it.client.fullName }
    }
    // The client reading the heart rate from Health Connect.
    private var isReadingHealth by mutableStateOf(false)
    private var hasNoMeasurements by mutableStateOf(false)

    // Exercises with a new record (heavier than any earlier set of the
    // client), with the record set: exercise id to set id.
    private val newRecords: Map<String, String>
        get() = TrainingHistory.newRecords(training, history)

    // "Novi rekord: Bench press 72,5 kg", shown to the client once.
    private var celebration by mutableStateOf<String?>(null)

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.current

        val records = newRecords
        val isClient = AuthManager.hasRole(Roles.CLIENT)
        val kg = stringResource(R.string.kg)
        val newRecordTitle = stringResource(R.string.new_record)
        LaunchedEffect(training.id) {
            if (!isClient || records.isEmpty() || RecordCelebrations.isCelebrated(training.id)) return@LaunchedEffect
            val lifts = training.exercises.filter { it.id in records }.mapNotNull { exercise ->
                val set = exercise.sets.firstOrNull { it.id == records[exercise.id] } ?: return@mapNotNull null
                "${exercise.workoutName.localized} ${formatWeight(set.weight ?: 0.0)} $kg"
            }
            if (lifts.isNotEmpty()) celebration = "$newRecordTitle: ${lifts.joinToString(", ")}"
            RecordCelebrations.markCelebrated(training.id)
        }

        ScrollScreen(
            topBar = {
                TopBar(title = training.name) {
                    if (onSaved != null) ActionsMenu(navigator)
                }
            }
        ) {
            ApexPictureBackground(
                imageUrl = heroImageUrl,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .height(170.dp)
            )

            Header()

            celebration?.let { text ->
                RecordCelebrationBanner(text, modifier = Modifier.padding(horizontal = 20.dp))
            }

            // Start and end marked by the coach, heart rate from the client's phone
            // (Apple Health on an iPhone, Health Connect here).
            TimesCard()

            if (training.exercises.isEmpty()) {
                CardView(modifier = Modifier.padding(horizontal = 20.dp)) {
                    EmptyText(stringResource(R.string.no_exercises))
                }
            }

            TrainingExerciseCards(training.exercises, records)

            val note = training.note
            if (!note.isNullOrEmpty()) {
                CardView(modifier = Modifier.padding(horizontal = 20.dp), title = stringResource(R.string.notes)) {
                    ExpandableText(note, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        pendingTimes?.let { TimesDialog(it) }

        if (showDeleteDialog) {
            ConfirmDialog(
                title = stringResource(R.string.delete_training_question),
                message = null,
                confirmText = stringResource(R.string.delete),
                onConfirm = { launch { delete(navigator) } },
                onDismiss = { showDeleteDialog = false }
            )
        }

        if (showSaveAsTemplate) {
            TemplateNameDialog(
                name = templateName,
                onNameChange = { templateName = it },
                onSave = { launch { saveAsTemplate() } },
                onDismiss = { showSaveAsTemplate = false }
            )
        }
    }

    @Composable
    private fun Header() {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                DateFormats.date(training.date),
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold)
            )
            ApexTitle(training.name)

            val completedAt = training.completedAt
            if (completedAt != null) {
                StatusLabel(
                    Icons.Filled.CheckCircle,
                    stringResource(R.string.completed_at, DateFormats.dateAndTime(completedAt)),
                    ApexColors.green
                )
            } else if (training.isInProgress) {
                StatusLabel(Icons.Outlined.Timer, stringResource(R.string.in_progress), ApexColors.blue)
            } else {
                StatusLabel(Icons.Outlined.CalendarMonth, stringResource(R.string.planned), ApexColors.orange)
            }
            SignatureLines()
        }
    }

    // Who created, started, ended and completed the training; staff are warned when it wasn't saved by a coach.
    @Composable
    private fun SignatureLines() {
        val signature = training.signature ?: return
        val steps = listOf(
            R.string.signature_created to signature.createdBy,
            R.string.signature_started to signature.startedBy,
            R.string.signature_ended to signature.endedBy,
            R.string.signature_completed to signature.completedBy
        ).mapNotNull { (label, person) -> person?.let { label to it } }
        if (steps.isNotEmpty()) {
            Text(
                steps.map { (label, person) -> "${stringResource(label)}: ${personLabel(person)}" }.joinToString(" · "),
                style = ApexText.footnote,
                color = ApexColors.secondaryLabel
            )
        }
        if (AuthManager.isStaff && training.savedByStaff) {
            StatusLabel(Icons.Outlined.Info, stringResource(R.string.saved_by_staff_hint), ApexColors.red)
        }
    }

    // "Ivan Horvat (trener)"; studio staff shown to a client as "Studio".
    @Composable
    private fun personLabel(person: Training.SignaturePerson): String {
        val name = person.name ?: return stringResource(R.string.signature_studio)
        val role = when (person.role) {
            "Coach" -> R.string.role_coach
            "Client" -> R.string.role_client
            "Administrator" -> R.string.role_administrator
            else -> R.string.signature_studio
        }
        return "$name (${stringResource(role).lowercase()})"
    }

    @Composable
    private fun TimesCard() {
        val isStaff = AuthManager.isStaff
        val startedAt = training.startedAt
        val endedAt = training.endedAt
        val heartRate = training.heartRate
        // Clients see the card once the coach marked the training.
        if (!isStaff && startedAt == null && heartRate == null) return

        CardView(modifier = Modifier.testTag("training-times").padding(horizontal = 20.dp), title = stringResource(R.string.training_time)) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (startedAt != null) {
                    Row {
                        TimesValue(stringResource(R.string.training_started), DateFormats.time(startedAt))
                        if (endedAt != null) {
                            TimesValue(stringResource(R.string.training_ended), DateFormats.time(endedAt))
                            val minutes = Math.round(java.time.Duration.between(startedAt, endedAt).seconds / 60.0).toInt()
                            TimesValue(stringResource(R.string.training_duration), stringResource(R.string.duration_minutes, minutes))
                        } else {
                            Text(
                                stringResource(R.string.training_in_progress),
                                style = ApexText.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                color = ApexColors.orange,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else if (isStaff) {
                    Text(stringResource(R.string.training_time_hint), style = ApexText.footnote, color = ApexColors.secondaryLabel)
                }

                if (isStaff) {
                    when {
                        startedAt == null -> ApexPrimaryButton(
                            stringResource(R.string.start_training),
                            icon = Icons.Filled.PlayArrow,
                            isLoading = isSavingTimes
                        ) { launch { askTimes(Instant.now(), null) } }
                        endedAt == null -> ApexPrimaryButton(
                            stringResource(R.string.end_training),
                            icon = Icons.Filled.Stop,
                            isLoading = isSavingTimes
                        ) { launch { askTimes(startedAt, Instant.now()) } }
                    }
                    if (startedAt != null) {
                        Text(
                            stringResource(R.string.clear_training_times),
                            style = ApexText.footnote.copy(fontWeight = FontWeight.SemiBold),
                            color = ApexColors.red,
                            modifier = Modifier.clickable(enabled = !isSavingTimes) { launch { askTimes(null, null) } }
                        )
                    }
                }

                if (heartRate != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Favorite, contentDescription = null, tint = ApexColors.red, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.heart_rate), style = ApexText.subheadline.copy(fontWeight = FontWeight.SemiBold), color = ApexColors.red)
                        // Where the client's phone read it.
                        heartRateSourceName(heartRate.source)?.let { source ->
                            Text("· $source", style = ApexText.footnote, color = ApexColors.secondaryLabel)
                        }
                    }
                    Row {
                        val bpm = stringResource(R.string.bpm)
                        TimesValue(stringResource(R.string.heart_rate_min), "${heartRate.min} $bpm")
                        TimesValue(stringResource(R.string.heart_rate_average), "${heartRate.average} $bpm")
                        TimesValue(stringResource(R.string.heart_rate_max), "${heartRate.max} $bpm")
                    }
                } else if (endedAt != null && isStaff) {
                    Text(stringResource(R.string.heart_rate_from_client_hint), style = ApexText.footnote, color = ApexColors.secondaryLabel)
                } else if (endedAt != null && HealthConnect.isAvailable) {
                    ReadHeartRate()
                }
            }
        }
    }

    // The client reads the training's heart rate from Health Connect (asked once).
    @Composable
    private fun ReadHeartRate() {
        val permissions = rememberLauncherForActivityResult(HealthConnect.permissionContract()) { granted ->
            if (HealthConnect.heartRatePermission in granted) {
                launch { readHealth() }
            } else {
                isReadingHealth = false
                ToastManager.show(R.string.health_not_allowed, ToastType.ERROR)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (hasNoMeasurements) {
                Text(stringResource(R.string.no_heart_rate_measurements), style = ApexText.footnote, color = ApexColors.orange)
            }
            ApexPrimaryButton(
                stringResource(R.string.read_heart_rate_health_connect),
                modifier = Modifier.testTag("read-heart-rate-button"),
                icon = Icons.Filled.Favorite,
                isLoading = isReadingHealth
            ) {
                isReadingHealth = true
                launch {
                    if (HealthConnect.isConnected()) readHealth()
                    else permissions.launch(setOf(HealthConnect.heartRatePermission) + HealthConnectWorkouts.permissions)
                }
            }
            Text(stringResource(R.string.health_connect_hint), style = ApexText.footnote, color = ApexColors.secondaryLabel)
        }
    }

    private suspend fun readHealth() {
        isReadingHealth = true
        try {
            val updated = HealthConnect.send(training)
            if (updated != null) {
                training = updated
                hasNoMeasurements = false
                onSaved?.invoke(training)
            } else {
                hasNoMeasurements = true
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            showError(e)
        } finally {
            isReadingHealth = false
        }
    }

    @Composable
    private fun heartRateSourceName(source: String?): String? = when (source) {
        "apple_health" -> stringResource(R.string.heart_rate_source_apple_health)
        "health_connect" -> "Health Connect"
        else -> null
    }

    @Composable
    private fun RowScope.TimesValue(title: String, value: String) {
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = ApexText.caption, color = ApexColors.secondaryLabel)
            Text(value, style = ApexText.headline)
        }
    }

    // Start and End of a training on its own happen at once (with Undo); of a session, and
    // Clear always, they are asked first with every client named.
    private suspend fun askTimes(startedAt: Instant?, endedAt: Instant?) {
        val others = if (training.sessionId == null) emptyList() else try {
            Training.loadSession(training.id).filter { it.id != training.id }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            emptyList()
        }
        val pending = PendingTimes(startedAt, endedAt, listOf(training) + others)
        if (others.isEmpty() && !pending.clears) saveTimes(pending) else pendingTimes = pending
    }

    @Composable
    private fun TimesDialog(pending: PendingTimes) {
        val now = DateFormats.time(Instant.now())
        ConfirmDialog(
            title = stringResource(
                when {
                    pending.clears -> R.string.clear_times_question
                    pending.endedAt != null -> R.string.end_session_question
                    else -> R.string.start_session_question
                }
            ),
            message = buildString {
                append(
                    when {
                        pending.clears -> stringResource(R.string.clear_times_info, pending.names)
                        pending.endedAt != null -> stringResource(R.string.end_session_info, now, pending.names)
                        else -> stringResource(R.string.session_start_info, now, pending.names)
                    }
                )
                if (pending.losesHeartRate) append("\n\n").append(stringResource(R.string.clear_times_heart_rate))
            },
            confirmText = stringResource(
                when {
                    pending.clears -> R.string.clear_training_times
                    pending.endedAt != null -> R.string.end_training
                    else -> R.string.start_training
                }
            ),
            destructive = pending.clears,
            onConfirm = { launch { saveTimes(pending) } },
            onDismiss = { pendingTimes = null }
        )
    }

    // Saves the times of every training of the change; Start and End can be undone for a few
    // seconds (Clear can't: the heart rate is gone).
    private suspend fun saveTimes(pending: PendingTimes, isUndo: Boolean = false) {
        val previous = pending.trainings.map { Triple(it, it.startedAt, it.endedAt) }
        isSavingTimes = true
        try {
            training = training.settingTimes(pending.startedAt, pending.endedAt)
            onSaved?.invoke(training)
            saveSessionTimes(pending)
        } catch (e: Exception) {
            showError(e)
            return
        } finally {
            isSavingTimes = false
        }
        if (isUndo || pending.clears) return
        ToastManager.showUndo(if (pending.endedAt != null) R.string.training_ended_toast else R.string.training_started_toast) {
            launch { undoTimes(previous) }
        }
    }

    // Puts back the times the trainings had; an End also made them completed, which goes back too.
    private suspend fun undoTimes(previous: List<Triple<Training, Instant?, Instant?>>) {
        isSavingTimes = true
        var failed = false
        try {
            for ((before, startedAt, endedAt) in previous) {
                try {
                    var undone = before.settingTimes(startedAt, endedAt)
                    if (!before.isCompleted && undone.isCompleted) undone = undone.settingCompletion(false)
                    if (before.id == training.id) training = undone
                    onSaved?.invoke(undone)
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    failed = true
                }
            }
        } finally {
            isSavingTimes = false
        }
        if (failed) ToastManager.show(R.string.session_times_not_saved, ToastType.ERROR)
    }

    // The other trainings of its session (clients training at the same time)
    // share the time: they get the same start and end.
    private suspend fun saveSessionTimes(pending: PendingTimes) {
        var failed = false
        for (other in pending.trainings.filter { it.id != training.id }) {
            try {
                onSaved?.invoke(other.settingTimes(pending.startedAt, pending.endedAt))
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                failed = true
            }
        }
        if (failed) ToastManager.show(R.string.session_times_not_saved, ToastType.ERROR)
    }

    @Composable
    private fun StatusLabel(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: Color) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Text(text, style = ApexText.subheadline, color = color)
        }
    }

    // Edit, mark as completed or planned and delete (staff only).
    @Composable
    private fun ActionsMenu(navigator: Navigator) {
        Box {
            ToolbarIcon(
                Icons.Outlined.MoreHoriz,
                contentDescription = stringResource(R.string.training_actions),
                isLoading = isUpdating
            ) { showMenu = true }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                containerColor = ApexColors.card
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.edit_training)) },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        // A training of a session opens the session with all its trainings.
                        launch {
                            isUpdating = true
                            val screen = try {
                                trainingEditScreen(training, history) { saved ->
                                    if (saved.id == training.id) training = saved
                                    onSaved?.invoke(saved)
                                }
                            } finally {
                                isUpdating = false
                            }
                            navigator.push(screen)
                        }
                    }
                )

                CompletionMenuItem(isCompleted = training.isCompleted) {
                    showMenu = false
                    launch {
                        isUpdating = true
                        try {
                            toggleCompletion(training)?.let { updated ->
                                training = updated
                                onSaved?.invoke(updated)
                            }
                        } finally {
                            isUpdating = false
                        }
                    }
                }

                DropdownMenuItem(
                    text = { Text(stringResource(R.string.copy_training)) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        // The copy is a new training, so it is only added to the list.
                        navigator.push(
                            TrainingSessionScreen(copying = training, history = history) { saved ->
                                onSaved?.invoke(saved)
                            }
                        )
                    }
                )

                DropdownMenuItem(
                    text = { Text(stringResource(R.string.save_as_template)) },
                    leadingIcon = { Icon(Icons.Outlined.BookmarkBorder, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        templateName = training.name
                        showSaveAsTemplate = true
                    }
                )

                if (onDeleted != null) {
                    DeleteTrainingMenuItem {
                        showMenu = false
                        showDeleteDialog = true
                    }
                }
            }
        }
    }

    private suspend fun saveAsTemplate() {
        isUpdating = true
        try {
            TrainingTemplate.save(SaveTrainingTemplateRequest.from(templateName.trim(), training))
            ToastManager.show(R.string.template_created, ToastType.SUCCESS)
        } catch (e: Exception) {
            showError(e)
        } finally {
            isUpdating = false
        }
    }

    private suspend fun delete(navigator: Navigator) {
        isUpdating = true
        try {
            if (deleteTraining(training)) {
                onDeleted?.invoke(training.id)
                navigator.pop()
            }
        } finally {
            isUpdating = false
        }
    }
}

// Cards of a training's or template's exercises with their sets,
// numbered "1.", "2a", "2b"... like the web.
@Composable
internal fun TrainingExerciseCards(
    exercises: List<Training.Exercise>,
    // Exercise id to the id of its new record set (training details).
    newRecords: Map<String, String> = emptyMap()
) {
    val sorted = exercises.sortedBy { it.order }
    val labels = SupersetLabels.labels(sorted.map { it.isSupersetWithPrevious })
    sorted.forEachIndexed { index, exercise ->
        val isInSuperset = exercise.isSupersetWithPrevious ||
            (index + 1 < sorted.size && sorted[index + 1].isSupersetWithPrevious)
        key(exercise.id) {
            TrainingExerciseCard(exercise, labels[index], isInSuperset, newRecords[exercise.id])
        }
    }
}

@Composable
private fun TrainingExerciseCard(exercise: Training.Exercise, label: String, isInSuperset: Boolean, recordSetId: String?) {
    CardView(modifier = Modifier.testTag("exercise-card").padding(horizontal = 20.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isInSuperset || recordSetId != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                    // Exercises of a superset are done one after another without rest.
                    if (isInSuperset) SupersetBadge()
                    // Heavier than any earlier set of this exercise.
                    if (recordSetId != null) NewRecordBadge()
                }
            }

            // Opens the workout with its description, video and muscles.
            val navigator = LocalNavigator.current
            val scope = rememberCoroutineScope()
            var isOpening by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isOpening) {
                        isOpening = true
                        scope.launch {
                            try {
                                navigator.push(WorkoutDetailScreen(loadWorkout(exercise.workoutId), canEdit = false, onSaved = {}))
                            } catch (e: Exception) {
                                ToastManager.show(R.string.workout_not_available, ToastType.ERROR)
                            } finally {
                                isOpening = false
                            }
                        }
                    }
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "$label ${exercise.workoutName.localized}",
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                if (isOpening) {
                    SmallProgress(size = 14.dp)
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = ApexColors.tertiaryLabel,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            val sets = exercise.sets.sortedBy { it.order }
            // Sets over a distance (e.g. rowing) show the distance, duration and pace.
            val hasDistance = sets.any { it.distanceMeters != null }
            // Any set can have a duration: a time column then, next to repetitions and weight.
            val hasDuration = !hasDistance && sets.any { it.durationSeconds != null }
            if (sets.isNotEmpty()) {
                TrainingSetRow(
                    stringResource(R.string.set),
                    stringResource(if (hasDistance) R.string.distance else R.string.reps),
                    stringResource(R.string.kg),
                    time = if (hasDuration) stringResource(R.string.time) else null,
                    isHeader = true
                )
            }
            val numbers = sets.setNumbers
            sets.forEachIndexed { index, set ->
                val number = numbers[index]
                HorizontalDivider(thickness = 0.5.dp, color = ApexColors.border)
                TrainingSetRow(
                    // Drop set of the set above, done right after it.
                    number?.toString() ?: "↳ ${stringResource(R.string.drop_set_short)}",
                    distanceSetParts(set, exercise.paceType).takeIf { it.isNotEmpty() }?.joinToString(" · ")
                        ?: set.reps?.trim()?.takeIf { it.isNotEmpty() }
                        ?: "—",
                    set.weight?.let(::formatWeight) ?: "—",
                    time = if (hasDuration) set.durationSeconds?.let { setDuration(it) } ?: "—" else null,
                    isDropSet = number == null,
                    isRecord = set.id == recordSetId
                )
            }

            val note = exercise.note
            if (!note.isNullOrEmpty()) {
                ExpandableText(
                    note,
                    style = ApexText.footnote,
                    color = ApexColors.secondaryLabel,
                    collapsedLines = 2,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
    }
}

// Row of the sets table: set number, repetitions, weight and the duration when sets have one.
@Composable
private fun TrainingSetRow(
    set: String,
    reps: String,
    weight: String,
    time: String? = null,
    isHeader: Boolean = false,
    isDropSet: Boolean = false,
    // The set of a new record gets a trophy next to its weight.
    isRecord: Boolean = false
) {
    val style = if (isHeader) {
        TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ApexColors.secondaryLabel)
    } else {
        ApexText.subheadline.copy(color = ApexColors.label)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (isHeader) 6.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            set,
            style = if (isDropSet) ApexText.caption.copy(fontWeight = FontWeight.SemiBold, color = ApexColors.main) else style,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .width(64.dp)
                .padding(start = if (isDropSet) 8.dp else 0.dp)
        )
        Text(reps, style = style, modifier = Modifier.weight(1f))
        Text(
            if (isRecord) "🏆 $weight" else weight,
            style = if (isRecord) style.copy(fontWeight = FontWeight.Bold) else style,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 64.dp)
        )
        if (time != null) {
            Text(time, style = style, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
        }
    }
}

// Accent capsule marking exercises done together without rest.
@Composable
internal fun SupersetBadge(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.superset),
        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold),
        color = ApexColors.onAccent,
        modifier = modifier
            .background(ApexColors.accent, CircleShape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

// Asks for the name of a template made from a training ("Save as template").
@Composable
internal fun TemplateNameDialog(
    name: String,
    onNameChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val isValid = name.trim().isNotEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ApexColors.background,
        title = { Text(stringResource(R.string.save_as_template), style = ApexText.headline) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.save_as_template_hint), style = ApexText.subheadline, color = ApexColors.secondaryLabel)
                PlainTextField(
                    value = name,
                    onValueChange = onNameChange,
                    placeholder = stringResource(R.string.name),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ApexColors.groupedBackground)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = {
                    onDismiss()
                    onSave()
                }
            ) {
                Text(
                    stringResource(R.string.save),
                    color = if (isValid) ApexColors.main else ApexColors.tertiaryLabel,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = ApexColors.main, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
