package software.rdd.apexperformance.ui.trainings

import software.rdd.apexperformance.model.setFavoriteWorkout
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import software.rdd.apexperformance.ui.workouts.FavoriteStarButton
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import software.rdd.apexperformance.R
import software.rdd.apexperformance.core.auth.AuthManager
import software.rdd.apexperformance.core.navigation.LocalNavigator
import software.rdd.apexperformance.core.navigation.Navigator
import software.rdd.apexperformance.core.navigation.Screen
import software.rdd.apexperformance.core.navigation.launch
import software.rdd.apexperformance.core.navigation.showError
import software.rdd.apexperformance.core.network.ApiClient
import software.rdd.apexperformance.core.network.ApiException
import software.rdd.apexperformance.core.network.HttpMethod
import software.rdd.apexperformance.core.network.OfflineTrainingQueue
import software.rdd.apexperformance.core.network.PendingTrainingSave
import software.rdd.apexperformance.core.network.SaveFailure
import software.rdd.apexperformance.core.network.SendResult
import software.rdd.apexperformance.core.network.mapError
import software.rdd.apexperformance.core.util.DateFormats
import software.rdd.apexperformance.core.util.ToastManager
import software.rdd.apexperformance.core.util.ToastType
import software.rdd.apexperformance.model.LocalizedText
import software.rdd.apexperformance.model.PaceType
import software.rdd.apexperformance.model.SaveTrainingRequest
import software.rdd.apexperformance.model.SaveTrainingTemplateRequest
import software.rdd.apexperformance.model.SupersetLabels
import software.rdd.apexperformance.model.Training
import software.rdd.apexperformance.model.TrainingHistory
import software.rdd.apexperformance.model.TrainingSession
import software.rdd.apexperformance.model.TrainingTemplate
import software.rdd.apexperformance.model.UpdateWorkoutRequest
import software.rdd.apexperformance.model.Workout
import software.rdd.apexperformance.model.WorkoutCategory
import software.rdd.apexperformance.model.formatPace
import software.rdd.apexperformance.model.setNumbers
import software.rdd.apexperformance.ui.components.Chevron
import software.rdd.apexperformance.ui.components.FormSection
import software.rdd.apexperformance.ui.components.MenuPicker
import software.rdd.apexperformance.ui.components.NotifyClientRow
import software.rdd.apexperformance.ui.components.DurationWheelField
import software.rdd.apexperformance.ui.components.NumberWheelField
import software.rdd.apexperformance.ui.components.PlainTextField
import software.rdd.apexperformance.ui.components.SaveAction
import software.rdd.apexperformance.ui.components.ScrollScreen
import software.rdd.apexperformance.ui.components.SmallProgress
import software.rdd.apexperformance.ui.components.TopBar
import software.rdd.apexperformance.ui.components.apexCard
import software.rdd.apexperformance.ui.theme.ApexColors
import software.rdd.apexperformance.ui.theme.ApexText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import software.rdd.apexperformance.ApexApp
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import software.rdd.apexperformance.ui.components.SHOW_MORE_PAGE_SIZE
import software.rdd.apexperformance.ui.components.ShowMoreItems

// Creates or edits a client's training (staff only). Next to every
// exercise it shows the sets the client did in the same exercise on
// the previous training, same as the web form. The same form creates
// and edits training templates, which have no client, date or state.
class TrainingFormScreen private constructor(
    private val clientId: String?,
    // Training being edited, null for a new one.
    private val training: Training?,
    // Client's other trainings, used for the "last time" sets.
    private val history: List<Training>,
    private val onSaved: ((Training) -> Unit)?,
    // Template form: the template being edited, null for a new one.
    private val isTemplate: Boolean,
    private val template: TrainingTemplate?,
    private val onTemplateSaved: ((TrainingTemplate) -> Unit)?,
    // Training whose exercises and sets a new training starts with.
    copying: Training?
) : Screen() {

    constructor(
        clientId: String,
        training: Training? = null,
        history: List<Training>,
        onSaved: ((Training) -> Unit)? = null
    ) : this(clientId, training, history, onSaved, false, null, null, null)

    // New training for the same client with the exercises and sets of
    // the given one ("Copy training"), planned for today.
    constructor(
        copying: Training,
        history: List<Training>,
        onSaved: ((Training) -> Unit)? = null
    ) : this(copying.client.id, null, history, onSaved, false, null, null, copying)

    // Form of a new template, or of the given one to edit it.
    constructor(
        template: TrainingTemplate?,
        onSaved: ((TrainingTemplate) -> Unit)? = null
    ) : this(null, null, emptyList(), null, true, template, onSaved, null)

    private var name by mutableStateOf(training?.name ?: copying?.name ?: template?.name.orEmpty())
    private var date by mutableStateOf(training?.date ?: Instant.now())
    private var note by mutableStateOf(training?.note ?: copying?.note ?: template?.note.orEmpty())
    private var isCompleted by mutableStateOf(training?.isCompleted ?: false)
    // Planned trainings are saved without starting; others start on save.
    private var isPlanned by mutableStateOf(training?.let { !it.isCompleted && it.startedAt == null } ?: false)

    // Set when this is one client's training of a session of several clients
    // (TrainingSessionScreen), which has the top bar and the shared time.
    internal var session: SessionHooks? = null

    // What a training form of a session gets from it.
    internal class SessionHooks(
        // The shared start of all trainings of the session, null until a name is written.
        val startedAt: () -> Instant?,
        // More than one client: the session shows the time and the switcher.
        val isShared: () -> Boolean,
        // A name was written: the session's time starts.
        val onStart: () -> Unit,
        // The id linking the session's trainings, null while it has one client.
        val sessionId: () -> String? = { null },
        // The exercises changed, for copying them into the other clients' trainings.
        val onExercises: (List<TrainingSession.SessionExercise>) -> Unit = {}
    )

    // The set entered last, shown in the other clients' trainings of a session.
    internal var lastSet by mutableStateOf<TrainingSession.SetActivity?>(null)
        private set
    // When the coach wrote the new training's name: its start, so the time
    // is right even when the form stays open during the training.
    private var startedAt by mutableStateOf<Instant?>(null)
    // The running new training saved when the app went to the background,
    // so it isn't lost; the form then goes on editing it.
    private var autosaved by mutableStateOf<Training?>(null)

    // The training being edited: the given one or the autosaved new one.
    private val currentTraining: Training? get() = autosaved ?: training
    // The client gets a push about a new training, about an edit only when asked.
    private var notifyClient by mutableStateOf(training == null)
    private var exercises by mutableStateOf(
        (training?.exercises ?: copying?.exercises ?: template?.exercises).orEmpty()
            .sortedBy { it.order }
            .map { ExerciseDraft.from(it) }
    )

    // What the form saves, as it was when it opened.
    private var initialState = formState()

    private fun formState(): List<Any?> = listOf(name, date, note, isCompleted, isPlanned, exercises)

    override val hasUnsavedChanges: Boolean get() = formState() != initialState

    private var workouts by mutableStateOf<List<Workout>>(emptyList())
    private var isSaving by mutableStateOf(false)
    private var showDatePicker by mutableStateOf(false)

    // Training "Repeat last training" copied, shown under the button.
    private var repeatedFrom by mutableStateOf<Training?>(null)

    // This form's saves in the offline queue: kept when there is no
    // connection and sent when it returns, then the form edits that training.
    private val offlineKey = UUID.randomUUID().toString()

    init {
        OfflineTrainingQueue.observe(offlineKey) { saved ->
            if (isTemplate) return@observe
            autosaved = saved
            notifyClient = false
            onSaved?.invoke(saved)
        }
    }

    override fun onDispose() {
        OfflineTrainingQueue.stopObserving(offlineKey)
        super.onDispose()
    }

    // MARK: - Session

    internal val trainingName: String get() = name.trim()

    internal val canBeSaved: Boolean get() = isValid

    // What keeps the training from being saved, null when it can be.
    internal val problem: TrainingSession.TrainingProblem?
        get() = when {
            name.isBlank() -> TrainingSession.TrainingProblem.MISSING_NAME
            exercises.any { it.workoutId == null } -> TrainingSession.TrainingProblem.EXERCISE_NOT_PICKED
            exercises.all { it.isValid } -> null
            else -> TrainingSession.TrainingProblem.INVALID_VALUES
        }

    // Exercises with a workout picked, copied into the other clients' trainings.
    internal val sessionExercises: List<TrainingSession.SessionExercise>
        get() = exercises.mapNotNull { it.sessionExercise }

    // Adds the exercises entered for another client, with their sets, after
    // this training's own (and its name, when this one has none yet); the
    // coach then changes what is different.
    internal fun applyCopy(copy: TrainingSession.ExerciseCopy) {
        val copiedName = copy.trainingName
        if (name.isBlank() && copiedName != null) {
            name = copiedName
            startTimerIfNeeded()
        }
        val have = exercises.mapNotNull { it.workoutId }.toSet()
        val new = copy.exercises.filter { it.workoutId !in have }
        if (new.isEmpty()) return
        val drafts = new.map { ExerciseDraft.copying(it) }.toMutableList()
        // A new empty exercise at the end (no workout picked yet) stays last,
        // unless it is in a superset with the one before it.
        var position = exercises.size
        val last = exercises.lastOrNull()
        if (last != null && last.workoutId == null && !last.isSupersetWithPrevious && last.sets.all { it.request == null }) {
            position -= 1
        }
        if (position == 0) drafts[0] = drafts[0].copy(isSupersetWithPrevious = false)
        exercises = exercises.toMutableList().apply { addAll(position, drafts) }
        ToastManager.show(ApexApp.appContext.getString(R.string.exercises_copied_from, copy.fromName), ToastType.INFO)
    }

    // Sets with something entered (reps, weight, time or distance).
    internal val enteredSets: Int get() = exercises.sumOf { exercise -> exercise.sets.count { it.request != null } }

    // Not planned and not completed: started with the session's time.
    internal val startsWithSession: Boolean get() = startsOnSave

    // Marked as completed: saved as a completed training.
    internal val completesOnSave: Boolean get() = isCompleted

    // The training exists on the server (autosaved or saved).
    internal val savedTrainingId: String? get() = serverTrainingId

    // Kept on the phone to be saved when the connection is back.
    internal val isQueued: Boolean get() = OfflineTrainingQueue.entries.any { it.key == offlineKey }

    internal val queueKey: String get() = offlineKey

    // The new training once saved (autosaved or by the session's Save).
    internal val savedTraining: Training? get() = autosaved

    // Trainings of several clients aren't planned: they run at the session's time.
    private val isPlannedNow: Boolean get() = isPlanned && session?.isShared?.invoke() != true

    // The start of the new training: the session's shared one, or the form's own.
    private val runningStart: Instant?
        get() = session?.let { it.startedAt() } ?: startedAt

    // Id of the training on the server: edited, autosaved or created by the queue.
    private val serverTrainingId: String?
        get() = currentTraining?.id ?: OfflineTrainingQueue.knownTrainingId(offlineKey)

    // Templates a new training can be filled from.
    private var templates by mutableStateOf<List<TrainingTemplate>>(emptyList())
    private var selectedTemplateId by mutableStateOf<String?>(null)

    // Only a new training can be filled from a template.
    private val canUseTemplates: Boolean
        get() = !isTemplate && training == null

    @get:StringRes
    private val title: Int
        get() = if (isTemplate) {
            if (template == null) R.string.new_template else R.string.edit_template
        } else {
            if (training == null) R.string.new_training else R.string.edit_training
        }

    private val isValid: Boolean
        get() = name.trim().isNotEmpty() && exercises.all { it.isValid }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.current

        // Locking the phone or leaving the app saves the running training.
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) launch { autosave() }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        ScrollScreen(
            topBar = {
                TopBar(title = stringResource(title)) {
                    SaveAction(enabled = isValid, isSaving = isSaving) { launch { save(navigator) } }
                }
            }
        ) {
            FormSections(navigator)
        }

        if (showDatePicker) TrainingDatePicker()
    }

    // The form's sections, also shown by a session of several clients for
    // the shown client (its state stays here while another one is shown).
    @Composable
    internal fun FormSections(navigator: Navigator) {
        LaunchedEffect(Unit) { loadWorkouts() }
        // A copied training comes with its name.
        LaunchedEffect(Unit) { startTimerIfNeeded() }
        LaunchedEffect(Unit) { loadTemplates() }
        // The session hears the exercises, to copy them into the other clients' trainings.
        LaunchedEffect(Unit) {
            val session = session ?: return@LaunchedEffect
            snapshotFlow { sessionExercises }.distinctUntilChanged().collect { session.onExercises(it) }
        }

        if (session != null && showDatePicker) TrainingDatePicker()

        if (canRepeatLastTraining) {
            RepeatLastTrainingSection()
        }

        if (canUseTemplates && templates.isNotEmpty()) {
            Section(
                footer = { Text(stringResource(R.string.from_template_hint), style = ApexText.footnote, color = ApexColors.secondaryLabel) }
            ) {
                val noTemplate = stringResource(R.string.no_template)
                MenuPicker(
                    label = stringResource(R.string.from_template),
                    selectedText = templates.firstOrNull { it.id == selectedTemplateId }?.name ?: noTemplate,
                    options = listOf<TrainingTemplate?>(null) + templates,
                    optionText = { it?.name ?: noTemplate },
                    onSelect = { selected ->
                        selectedTemplateId = selected?.id
                        if (selected != null) applyTemplate(selected)
                    }
                )
            }
        }

        Section(
            footer = if (!isTemplate && canBePlanned) {
                {
                    Text(
                        stringResource(
                            when {
                                isPlannedNow -> R.string.planned_training_hint
                                session != null && runningStart == null -> R.string.session_not_started_hint
                                else -> R.string.starts_on_save_hint
                            }
                        ),
                        style = ApexText.footnote,
                        color = ApexColors.secondaryLabel
                    )
                }
            } else null
        ) {
            PlainTextField(
                value = name,
                onValueChange = {
                    name = it
                    startTimerIfNeeded()
                },
                placeholder = stringResource(R.string.name),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
            Divider()
            // With several clients the session shows the time above them.
            runningStart?.takeIf { (startsOnSave || autosaved != null) && session?.isShared?.invoke() != true }?.let { start ->
                TrainingTimerRow(start)
                Divider()
            }
            if (!isTemplate) {
                DateRow()
                Divider()
                SwitchRow(stringResource(R.string.completed), isCompleted) { isCompleted = it }
                Divider()
                // Trainings of several clients all run at the session's time.
                if (canBePlanned && session?.isShared?.invoke() != true) {
                    SwitchRow(stringResource(R.string.planned), isPlanned) { isPlanned = it }
                    Divider()
                }
                NotifyClientRow(notifyClient) { notifyClient = it }
                Divider()
            }
            PlainTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = stringResource(R.string.note),
                singleLine = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
        }

        val labels = SupersetLabels.labels(exercises.map { it.isSupersetWithPrevious })
        exercises.forEachIndexed { index, exercise ->
            key(exercise.id) {
                ExerciseSection(index, exercise, labels.getOrElse(index) { "${index + 1}." }, navigator)
            }
        }

        Section(
            footer = if (exercises.isEmpty()) {
                { Text(stringResource(R.string.no_exercises_yet), style = ApexText.footnote, color = ApexColors.secondaryLabel) }
            } else null
        ) {
            ButtonRow(Icons.Filled.Add, stringResource(R.string.add_exercise)) {
                exercises = exercises + ExerciseDraft()
            }
        }
    }

    // MARK: - Repeat last training

    // A new training of a client can start as a copy of their latest one.
    private val canRepeatLastTraining: Boolean
        get() {
            val clientId = clientId ?: return false
            return canUseTemplates && TrainingHistory.repeatSource(history, clientId, "") != null
        }

    @Composable
    private fun RepeatLastTrainingSection() {
        val source = repeatedFrom
        Section(
            footer = {
                Text(
                    if (source != null) stringResource(R.string.repeated_from_training, DateFormats.date(source.date), source.name)
                    else stringResource(R.string.repeat_last_training_hint),
                    style = ApexText.footnote,
                    color = ApexColors.secondaryLabel
                )
            }
        ) {
            Row(
                modifier = Modifier
                    .testTag("repeat-last-training")
                    .fillMaxWidth()
                    .clickable { repeatLastTraining() }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.History, contentDescription = null, tint = ApexColors.main, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.repeat_last_training), style = ApexText.body, color = ApexColors.main)
            }
        }
    }

    // Fills the form from the client's latest training (the latest with the
    // name being typed, if any): name, exercises in order, their sets with
    // drop sets and notes. Not its times or completion; the coach edits on.
    private fun repeatLastTraining() {
        val clientId = clientId ?: return
        val source = TrainingHistory.repeatSource(history, clientId, name, excludingId = serverTrainingId) ?: return
        if (name.isBlank()) {
            name = source.name
            startTimerIfNeeded()
        }
        exercises = repeatedExercises(source)
        selectedTemplateId = null
        repeatedFrom = source
    }

    // MARK: - Form rows

    @Composable
    private fun DateRow() {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.date), style = ApexText.body, modifier = Modifier.weight(1f))
            Text(
                DateFormats.date(date),
                style = ApexText.body,
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(ApexColors.label.copy(alpha = 0.06f))
                    .clickable { showDatePicker = true }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }

    // Only the day changes, the time of the training is kept.
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun TrainingDatePicker() {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = DateFormats.localDate(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    showDatePicker = false
                    state.selectedDateMillis?.let { millis ->
                        val day = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        val time = date.atZone(DateFormats.zone).toLocalTime()
                        date = day.atTime(time).atZone(DateFormats.zone).toInstant()
                    }
                }) { Text(stringResource(android.R.string.ok), color = ApexColors.main, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel), color = ApexColors.main, fontWeight = FontWeight.SemiBold)
                }
            },
            colors = DatePickerDefaults.colors(containerColor = ApexColors.background)
        ) {
            DatePicker(
                state = state,
                colors = DatePickerDefaults.colors(
                    containerColor = ApexColors.background,
                    selectedDayContainerColor = ApexColors.main,
                    todayDateBorderColor = ApexColors.main,
                    todayContentColor = ApexColors.main
                )
            )
        }
    }

    @Composable
    private fun TrainingTimerRow(start: Instant) {
        // Ticks every second while the form is open.
        var now by remember { mutableStateOf(Instant.now()) }
        LaunchedEffect(start) {
            while (true) {
                now = Instant.now()
                delay(1_000)
            }
        }
        val seconds = maxOf(0L, now.epochSecond - start.epochSecond)
        val elapsed = if (seconds >= 3600) {
            String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
        } else {
            String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Outlined.Timer, contentDescription = null, tint = ApexColors.orange)
            Text(stringResource(R.string.training_in_progress), style = ApexText.body, color = ApexColors.orange, modifier = Modifier.weight(1f))
            Text(elapsed, style = ApexText.body, color = ApexColors.orange)
        }
    }

    @Composable
    private fun SwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = ApexText.body, modifier = Modifier.weight(1f))
            // The row is the switch for TalkBack ("<title>, switch, off"); the Switch only shows it.
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = ApexColors.main,
                    checkedBorderColor = ApexColors.main,
                    checkedThumbColor = ApexColors.card
                )
            )
        }
    }

    @Composable
    private fun ButtonRow(
        icon: androidx.compose.ui.graphics.vector.ImageVector,
        text: String,
        enabled: Boolean = true,
        onClick: () -> Unit
    ) {
        val color = if (enabled) ApexColors.main else ApexColors.tertiaryLabel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Text(text, style = ApexText.body, color = color)
        }
    }

    @Composable
    private fun Divider() = HorizontalDivider(color = ApexColors.separator, thickness = 0.5.dp)

    // Grouped form section like FormSection, with any header content.
    @Composable
    private fun Section(
        header: (@Composable () -> Unit)? = null,
        footer: (@Composable () -> Unit)? = null,
        content: @Composable ColumnScope.() -> Unit
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            if (header != null) {
                Box(modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)) { header() }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ApexColors.secondaryGroupedBackground)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                content = content
            )
            if (footer != null) {
                Box(modifier = Modifier.padding(start = 16.dp, top = 6.dp)) { footer() }
            }
        }
    }

    // MARK: - Exercise

    @Composable
    private fun ExerciseSection(index: Int, exercise: ExerciseDraft, label: String, navigator: Navigator) {
        val previous = previousSets(exercise.workoutId)
        // Done over a distance (e.g. rowing): a duration and a distance, with the pace.
        // Other sets have repetitions, weight and a duration, none of them required.
        val paceType = paceTypeOf(exercise)

        Section(header = { ExerciseHeader(index, exercise, label, previous, paceType) }) {
            // Exercise picker.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        navigator.push(
                            WorkoutPickerScreen(
                                workouts = { workouts },
                                trainingName = name,
                                selection = exercise.workoutId,
                                onCreated = if (canCreateWorkouts) this@TrainingFormScreen::addCreatedWorkout else null,
                                onToggleFavorite = { workout -> launch { toggleFavorite(workout) } }
                            ) { id -> updateExercise(exercise.id) { it.copy(workoutId = id, paceType = null) } }
                        )
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.exercise), style = ApexText.body)
                Spacer(Modifier.weight(1f))
                val workout = workouts.firstOrNull { it.id == exercise.workoutId }
                Text(
                    workout?.name?.localized ?: stringResource(R.string.select_exercise),
                    style = ApexText.body,
                    color = ApexColors.secondaryLabel,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(2f, fill = false)
                )
                Chevron()
            }

            if (exercise.sets.isNotEmpty()) {
                Divider()
                SetsHeader(paceType)
            }

            val setNumbers = setNumbers(exercise.sets.map { it.isDropSet })
            exercise.sets.forEachIndexed { setIndex, set ->
                key(set.id) {
                    SetRow(exercise.id, setNumbers[setIndex], set, paceType)
                }
            }

            // +1 rep and +2.5 kg change the last set, "Repeat set" adds a copy of it.
            QuickSetButtons(exercise, isRepsAndWeight = paceType == null && workouts.firstOrNull { it.id == exercise.workoutId }?.isTimed != true)

            // Same exercise right after the last set, with less weight.
            Divider()
            ButtonRow(
                Icons.Filled.SubdirectoryArrowRight,
                stringResource(R.string.add_drop_set),
                enabled = exercise.sets.isNotEmpty() && exercise.sets.size < ExerciseDraft.MAX_SETS
            ) {
                updateExercise(exercise.id) { it.addingDropSet(after = it.sets.lastIndex) }
            }

            if (previous != null) {
                Divider()
                PreviousSetsView(previous, paceType = paceType) {
                    updateExercise(exercise.id) { draft -> draft.copy(sets = previous.sets.map { SetDraft.from(it) }) }
                }
            }

            Divider()
            PlainTextField(
                value = exercise.note,
                onValueChange = { value -> updateExercise(exercise.id) { it.copy(note = value) } },
                placeholder = stringResource(R.string.note),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
        }
    }

    @Composable
    private fun ExerciseHeader(index: Int, exercise: ExerciseDraft, label: String, previous: PreviousSets?, paceType: String?) {
        var showMenu by remember { mutableStateOf(false) }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "$label ${stringResource(R.string.exercise)}",
                style = ApexText.footnote.copy(fontWeight = FontWeight.Medium),
                color = ApexColors.secondaryLabel
            )
            if (isInSuperset(index)) SupersetBadge()
            // The best set of the previous training, e.g. "Last time 6 × 70 kg".
            val topSet = previous?.topSet
            if (topSet != null) {
                Text(
                    stringResource(R.string.last_time_value, setDescription(topSet, paceType)),
                    style = ApexText.footnote.copy(fontWeight = FontWeight.Medium),
                    color = ApexColors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }

            Box {
                Icon(
                    Icons.Outlined.MoreHoriz,
                    contentDescription = null,
                    tint = ApexColors.main,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { showMenu = true }
                        .padding(4.dp)
                        .size(22.dp)
                )

                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, containerColor = ApexColors.card) {
                    if (index > 0) {
                        // Done right after the previous exercise without rest.
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.superset_with_previous)) },
                            leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                            trailingIcon = {
                                if (exercise.isSupersetWithPrevious) {
                                    Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.a11y_selected), tint = ApexColors.main)
                                }
                            },
                            onClick = {
                                showMenu = false
                                updateExercise(exercise.id) { it.copy(isSupersetWithPrevious = !it.isSupersetWithPrevious) }
                            }
                        )
                    }

                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.add_superset_exercise)) },
                        leadingIcon = { Icon(Icons.Outlined.LibraryAdd, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            addSupersetExercise(after = index)
                        }
                    )

                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.move_up)) },
                        leadingIcon = { Icon(Icons.Filled.ArrowUpward, contentDescription = null) },
                        enabled = index > 0,
                        onClick = {
                            showMenu = false
                            moveExercise(index, -1)
                        }
                    )

                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.move_down)) },
                        leadingIcon = { Icon(Icons.Filled.ArrowDownward, contentDescription = null) },
                        enabled = index < exercises.size - 1,
                        onClick = {
                            showMenu = false
                            moveExercise(index, 1)
                        }
                    )

                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.remove_exercise), color = ApexColors.red) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = ApexColors.red) },
                        onClick = {
                            showMenu = false
                            removeExercise(index)
                        }
                    )
                }
            }
        }
    }

    // Column titles of the sets.
    @Composable
    private fun SetsHeader(paceType: String?) {
        val style = ApexText.footnote.copy(fontWeight = FontWeight.Medium, color = ApexColors.secondaryLabel)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("#", style = style, modifier = Modifier.width(22.dp))
            Text(
                stringResource(if (paceType != null) R.string.time else R.string.reps),
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Text("×", style = style.copy(color = Color.Transparent))
            Text(
                stringResource(if (paceType != null) R.string.distance_meters else R.string.kg),
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            if (paceType == null) {
                Text(
                    stringResource(R.string.time),
                    style = style,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Quick buttons under the sets: +1 rep and +2.5 kg on the last set and
    // "Repeat set" (a copy of the last set that isn't a drop set). Exercises
    // done for a time or a distance only have "Repeat set". No rest timer.
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun QuickSetButtons(exercise: ExerciseDraft, isRepsAndWeight: Boolean) {
        val canAdd = exercise.sets.size < ExerciseDraft.MAX_SETS
        val hasSets = exercise.sets.isNotEmpty()
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isRepsAndWeight && hasSets) {
                QuickSetButton(stringResource(R.string.quick_add_rep), enabled = exercise.sets.last().canAddRep) {
                    updateExercise(exercise.id) { it.addingRepToLastSet() }
                }
                QuickSetButton(stringResource(R.string.quick_add_weight)) {
                    updateExercise(exercise.id) { it.addingWeightToLastSet(2.5) }
                }
            }
            QuickSetButton(
                stringResource(if (hasSets) R.string.repeat_set else R.string.add_set),
                icon = if (hasSets) Icons.Filled.Repeat else Icons.Filled.Add,
                enabled = canAdd
            ) {
                updateExercise(exercise.id) { it.addingSet() }
            }
        }
    }

    @Composable
    private fun QuickSetButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) {
        val color = if (enabled) ApexColors.accent else ApexColors.tertiaryLabel
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color.copy(alpha = 0.12f))
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Text(text, style = ApexText.subheadline.copy(fontWeight = FontWeight.SemiBold), color = color)
        }
    }

    // One set with wheels for the repetitions and the weight. Swipe it
    // to the left to delete it.
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun SetRow(
        exerciseId: String,
        number: Int?,
        set: SetDraft,
        paceType: String?
    ) {
        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                when (value) {
                    SwipeToDismissBoxValue.EndToStart -> {
                        removeSet(exerciseId, set.id)
                        true
                    }
                    // Swiping right adds a drop set after this set; the row stays.
                    SwipeToDismissBoxValue.StartToEnd -> {
                        updateExercise(exerciseId) { draft ->
                            draft.addingDropSet(after = draft.sets.indexOfFirst { it.id == set.id })
                        }
                        false
                    }
                    else -> false
                }
            }
        )

        SwipeToDismissBox(
            state = dismissState,
            backgroundContent = {
                val isAddingDrop = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (isAddingDrop) ApexColors.main else ApexColors.red)
                        .padding(horizontal = 16.dp),
                    contentAlignment = if (isAddingDrop) Alignment.CenterStart else Alignment.CenterEnd
                ) {
                    if (isAddingDrop) {
                        Icon(
                            Icons.Filled.SubdirectoryArrowRight,
                            contentDescription = stringResource(R.string.add_drop_set),
                            // Dark on the light blue, readable in dark mode too.
                            tint = ApexColors.onAccent
                        )
                    } else {
                        Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete), tint = Color.White)
                    }
                }
            }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ApexColors.secondaryGroupedBackground)
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (number != null) {
                    Text("$number", style = ApexText.body.copy(fontWeight = FontWeight.SemiBold), color = ApexColors.secondaryLabel, modifier = Modifier.width(22.dp))
                } else {
                    // Drop set of the set above.
                    Icon(
                        Icons.Filled.SubdirectoryArrowRight,
                        contentDescription = stringResource(R.string.drop_set),
                        tint = ApexColors.main,
                        modifier = Modifier
                            .width(22.dp)
                            .size(18.dp)
                    )
                }
                if (paceType != null) {
                    DurationWheelField(
                        seconds = set.durationSeconds,
                        onSecondsChange = { value -> updateSet(exerciseId, set.id) { it.copy(durationSeconds = value) } },
                        title = stringResource(R.string.time),
                        // Walks and rides over a distance can last over an hour.
                        showsHours = true,
                        large = true,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    NumberWheelField(
                        value = set.repsValue,
                        onValueChange = { value -> updateSet(exerciseId, set.id) { it.withRepsValue(value) } },
                        range = 1..100,
                        defaultValue = 10.0,
                        allowsEmpty = true,
                        title = stringResource(R.string.reps),
                        // Reps written as text earlier (e.g. "8-10") are kept as they are.
                        displayText = if (set.repsValue == null && set.reps.isNotEmpty()) set.reps else null,
                        large = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (paceType != null) {
                    // Distance in metres instead of the weight, like the web,
                    // with the pace shown as it is typed.
                    Text("·", style = ApexText.body, color = ApexColors.secondaryLabel)
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        PlainTextField(
                            value = set.distance,
                            onValueChange = { value ->
                                updateSet(exerciseId, set.id) { it.copy(distance = value.filter(Char::isDigit).take(6)) }
                            },
                            placeholder = "m",
                            textAlign = TextAlign.Center,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        val pace = formatPace(paceType, set.distanceMeters, set.durationSeconds)
                        if (!set.isDistanceValid) {
                            // Same limits as the API.
                            Text(
                                "1–${SetDraft.MAX_DISTANCE_METERS} m",
                                style = ApexText.caption2,
                                color = ApexColors.red,
                                maxLines = 1
                            )
                        } else if (pace.isNotEmpty()) {
                            Text(
                                pace,
                                style = ApexText.caption2.copy(fontWeight = FontWeight.SemiBold),
                                color = ApexColors.main,
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    Text("×", style = ApexText.body, color = ApexColors.secondaryLabel)
                    NumberWheelField(
                        value = set.weightValue,
                        onValueChange = { value -> updateSet(exerciseId, set.id) { it.withWeightValue(value) } },
                        range = 0..300,
                        step = 0.5,
                        unit = stringResource(R.string.kg),
                        defaultValue = 20.0,
                        allowsEmpty = true,
                        title = stringResource(R.string.weight),
                        large = true,
                        modifier = Modifier.weight(1f)
                    )
                    // How long the set lasted, optional for every exercise.
                    DurationWheelField(
                        seconds = set.durationSeconds,
                        onSecondsChange = { value -> updateSet(exerciseId, set.id) { it.copy(durationSeconds = value) } },
                        title = stringResource(R.string.time),
                        showsHours = false,
                        large = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    // The previous training's sets, with a button copying them.
    @Composable
    private fun PreviousSetsView(previous: PreviousSets, paceType: String?, onUse: () -> Unit) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                "${stringResource(R.string.last_time)}: " + previous.sets.joinToString(", ") { setDescription(it, paceType) },
                style = ApexText.footnote,
                color = ApexColors.secondaryLabel
            )

            Row(
                modifier = Modifier
                    .clickable(onClick = onUse)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = ApexColors.main, modifier = Modifier.size(16.dp))
                Text(
                    stringResource(R.string.use_previous_sets_from, DateFormats.date(previous.date)),
                    style = ApexText.subheadline.copy(fontWeight = FontWeight.SemiBold),
                    color = ApexColors.main
                )
            }
        }
    }

    // MARK: - Editing

    // Fills the name, note and exercises from the chosen template, like the web.
    private fun applyTemplate(template: TrainingTemplate) {
        name = template.name
        startTimerIfNeeded()
        note = template.note.orEmpty()
        exercises = template.exercises.sortedBy { it.order }.map { ExerciseDraft.from(it) }
    }

    // Pace type of the exercise's workout: its sets record a distance and show
    // a pace. Sets that already have a distance keep it shown (also when the
    // workout was changed since), like the web.
    // Like the Workouts tab: everyone but clients can add workouts.
    private val canCreateWorkouts: Boolean get() = AuthManager.isStaff

    // A workout added from the picker goes into the list at its place,
    // so its exercise shows its name and the next pickers have it.
    private fun addCreatedWorkout(created: Workout) {
        if (workouts.any { it.id == created.id }) return
        workouts = (workouts + created).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.localized })
    }

    private fun paceTypeOf(exercise: ExerciseDraft): String? =
        workouts.firstOrNull { it.id == exercise.workoutId }?.paceType
            ?: exercise.paceType
            ?: if (exercise.sets.any { it.distance.isNotBlank() }) PaceType.PER_KM else null

    private fun updateExercise(id: String, transform: (ExerciseDraft) -> ExerciseDraft) {
        val before = exercises.firstOrNull { it.id == id }
        exercises = exercises.map { if (it.id == id) transform(it) else it }
        val after = exercises.firstOrNull { it.id == id } ?: return
        if (before?.sets != after.sets) noteLastSet(after)
    }

    // The exercise whose sets just changed, e.g. "Squat 3/4", for the line
    // the other clients' trainings of a session show about this one.
    private fun noteLastSet(exercise: ExerciseDraft) {
        val entered = exercise.sets.count { it.request != null }
        if (entered == 0) return
        lastSet = TrainingSession.SetActivity(
            at = Instant.now(),
            exerciseName = workouts.firstOrNull { it.id == exercise.workoutId }?.name?.localized.orEmpty(),
            enteredSets = entered,
            setCount = exercise.sets.size
        )
    }

    private fun updateSet(exerciseId: String, setId: String, transform: (SetDraft) -> SetDraft) {
        updateExercise(exerciseId) { draft ->
            draft.copy(sets = draft.sets.map { if (it.id == setId) transform(it) else it })
        }
    }

    private fun moveExercise(index: Int, offset: Int) {
        val target = index + offset
        if (index !in exercises.indices || target !in exercises.indices) return
        val list = exercises.toMutableList()
        val moved = list[index]
        list[index] = list[target]
        list[target] = moved
        // The first exercise can't be in a superset with a previous one.
        list[0] = list[0].copy(isSupersetWithPrevious = false)
        exercises = list
    }

    // "1.", "2a", "2b"... same as the web form.
    private fun isLinked(index: Int): Boolean =
        index > 0 && index in exercises.indices && exercises[index].isSupersetWithPrevious

    private fun isInSuperset(index: Int): Boolean = isLinked(index) || isLinked(index + 1)

    // Adds an exercise done right after this one without rest. It goes after
    // the last exercise of the superset and gets the same number of sets.
    private fun addSupersetExercise(after: Int) {
        if (after !in exercises.indices) return
        var last = after
        while (isLinked(last + 1)) last += 1

        val draft = ExerciseDraft(
            isSupersetWithPrevious = true,
            sets = List(maxOf(exercises[after].sets.size, 1)) { SetDraft() }
        )
        exercises = exercises.toMutableList().apply { add(last + 1, draft) }
    }

    // Removed right away, "Obrisano · Poništi" puts it back at its place.
    private fun removeExercise(index: Int) {
        val (list, removed) = removingExercise(exercises, index) ?: return
        exercises = list
        ToastManager.showUndo(R.string.deleted) { exercises = restoringExercise(exercises, removed) }
    }

    // A set or drop set, removed right away with "Poništi" for a few seconds.
    private fun removeSet(exerciseId: String, setId: String) {
        val exercise = exercises.firstOrNull { it.id == exerciseId } ?: return
        val (updated, removed) = exercise.removingSetForUndo(setId) ?: return
        updateExercise(exerciseId) { updated }
        ToastManager.showUndo(R.string.deleted) {
            updateExercise(removed.exerciseId) { it.restoringSet(removed) }
        }
    }

    // MARK: - Previous training

    private class PreviousSets(val date: Instant, val sets: List<Training.ExerciseSet>) {
        // Heaviest set (most reps among equal weights) that isn't a drop set,
        // else the last one: shown as "Last time 6 × 70 kg".
        val topSet: Training.ExerciseSet?
            get() {
                val regular = sets.filter { !it.isDropSet }
                return regular.filter { it.weight != null }
                    .maxWithOrNull(compareBy<Training.ExerciseSet> { it.weight ?: 0.0 }.thenBy { it.reps?.trim()?.toIntOrNull() ?: 0 })
                    ?: regular.lastOrNull()
                    ?: sets.lastOrNull()
            }
    }

    // Sets of the same exercise from the client's latest training
    // before this one, or null when the client didn't do it yet.
    private fun previousSets(workoutId: String?): PreviousSets? {
        if (workoutId == null) return null
        val clientId = clientId ?: return null

        val earlier = history
            .filter { it.client.id == clientId && it.id != currentTraining?.id && !it.date.isAfter(date) }
            .sortedByDescending { it.date }

        for (previous in earlier) {
            val exercise = previous.exercises.firstOrNull { it.workoutId == workoutId && it.sets.isNotEmpty() }
            if (exercise != null) return PreviousSets(previous.date, exercise.sets.sortedBy { it.order })
        }
        return null
    }

    // Star tapped in the exercise picker: shown at once, put back when the API fails.
    private suspend fun toggleFavorite(workout: Workout) {
        val isFavorite = !(workouts.firstOrNull { it.id == workout.id } ?: workout).isFavoriteWorkout
        workouts = workouts.map { if (it.id == workout.id) it.copy(isFavorite = isFavorite) else it }
        try {
            setFavoriteWorkout(workout.id, isFavorite)
        } catch (e: Exception) {
            workouts = workouts.map { if (it.id == workout.id) it.copy(isFavorite = !isFavorite) else it }
            showError(e)
        }
    }

    // MARK: - API

    private suspend fun loadWorkouts() {
        if (workouts.isNotEmpty()) return

        try {
            val response: List<Workout> = ApiClient.get("workouts")
            workouts = response.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.localized })
        } catch (e: Exception) {
            showError(e)
        }
    }

    private suspend fun loadTemplates() {
        if (!canUseTemplates || templates.isNotEmpty()) return
        // Optional, the form works without templates.
        templates = try {
            TrainingTemplate.loadAll()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            emptyList()
        }
    }

    // A training not started or completed yet can be marked as planned.
    private val canBePlanned: Boolean
        get() = !isCompleted && currentTraining?.startedAt == null

    // A training not marked as planned starts when it is saved, so its
    // time is measured without another tap.
    private val startsOnSave: Boolean
        // In a session it starts only once the coach tapped Start (TrainingSessionScreen):
        // before that, Save keeps it planned and nothing runs.
        get() = !isTemplate && canBePlanned && !isPlannedNow && (session == null || runningStart != null)

    // Saves the running new training as in progress when the app goes to the
    // background (locked phone, another app), so nothing is lost if the app is
    // closed. The form stays open and goes on editing it; a failed try is
    // repeated the next time. An unfinished exercise waits for the next save.
    internal suspend fun autosave() {
        val start = runningStart ?: return
        val clientId = clientId ?: return
        if (isTemplate || isSaving || name.isBlank() || (autosaved == null && !startsOnSave)) return
        try {
            val request = SaveTrainingRequest(
                client = clientId,
                name = name.trim(),
                date = (autosaved?.date ?: start).truncatedTo(ChronoUnit.SECONDS).toString(),
                note = note.trim().ifEmpty { null },
                isCompleted = false,
                exercises = exercises.filter { it.isValid }.mapNotNull { it.request },
                // Saved without the coach's Save: the client is told only by Save (since 23.12.2026,
                // after a session saved in the background started two clients' trainings).
                notifyClient = false,
                sessionId = session?.sessionId?.invoke()
            )
            val knownId = autosaved?.id ?: OfflineTrainingQueue.knownTrainingId(offlineKey)
            val entry = PendingTrainingSave(
                key = offlineKey,
                userId = AuthManager.userId,
                trainingName = name.trim(),
                trainingId = knownId,
                request = request,
                // A new training is marked as started once it is created.
                startedAt = if (knownId == null) start.toString() else null,
                timesSaved = knownId != null
            )
            // Without a connection the queue keeps it and sends it later.
            when (val result = OfflineTrainingQueue.submit(entry)) {
                is SendResult.Synced -> {
                    autosaved = result.training
                    // Nothing to discard any more: it is saved.
                    initialState = formState()
                    onSaved?.invoke(result.training)
                }
                is SendResult.Failed -> Log.w("TrainingForm", "Training not autosaved", result.error)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w("TrainingForm", "Training not autosaved", e)
        }
    }

    // A new training starts when its name is written, not when it is saved.
    private fun startTimerIfNeeded() {
        if (training != null || isTemplate || name.isBlank()) return
        // The session's time is shared by all its trainings: the first name starts it.
        val session = session
        if (session != null) {
            if (session.startedAt() == null) session.onStart()
            return
        }
        if (startedAt == null) startedAt = Instant.now()
    }

    // Saves the training; one not marked as planned is also marked as
    // started now (in progress).
    // What Save sends: the training, started now unless it is planned.
    private fun saveEntry(clientId: String): PendingTrainingSave {
        val starting = startsOnSave
        val start = runningStart ?: Instant.now()
        val request = SaveTrainingRequest(
            client = clientId,
            name = name.trim(),
            // ISO 8601 without fractions, like ISO8601DateFormatter on iOS.
            // A started training happens today.
            date = (if (starting) start else date).truncatedTo(ChronoUnit.SECONDS).toString(),
            note = note.trim().ifEmpty { null },
            isCompleted = isCompleted,
            exercises = exercises.mapNotNull { it.request },
            notifyClient = notifyClient,
            sessionId = session?.sessionId?.invoke()
        )
        return PendingTrainingSave(
            key = offlineKey,
            userId = AuthManager.userId,
            trainingName = name.trim(),
            trainingId = serverTrainingId,
            request = request,
            startedAt = if (starting) start.toString() else null,
            timesSaved = !starting
        )
    }

    // Save of a session: the session closes once all its trainings are saved;
    // until then this one is edited, so another try doesn't create it again.
    internal suspend fun saveInSession(): TrainingSession.SaveOutcome {
        val clientId = clientId ?: return TrainingSession.SaveOutcome.Failed("")
        isSaving = true
        try {
            return when (val result = OfflineTrainingQueue.submit(saveEntry(clientId))) {
                is SendResult.Synced -> {
                    autosaved = result.training
                    notifyClient = false
                    initialState = formState()
                    onSaved?.invoke(result.training)
                    TrainingSession.SaveOutcome.Saved
                }
                is SendResult.Failed -> {
                    if (result.failure == SaveFailure.OFFLINE) {
                        notifyClient = false
                        initialState = formState()
                        TrainingSession.SaveOutcome.Queued
                    } else {
                        TrainingSession.SaveOutcome.Failed(mapError(result.error))
                    }
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            return TrainingSession.SaveOutcome.Failed(mapError(e))
        } finally {
            isSaving = false
        }
    }

    private suspend fun save(navigator: Navigator) {
        val starting = startsOnSave
        if (isTemplate) {
            saveTemplate(navigator)
            return
        }
        val clientId = clientId ?: return

        isSaving = true
        try {
            val entry = saveEntry(clientId)
            when (val result = OfflineTrainingQueue.submit(entry)) {
                is SendResult.Synced -> {
                    onSaved?.invoke(result.training)
                    ToastManager.show(if (starting) R.string.training_started_toast else R.string.training_saved_successfully, ToastType.SUCCESS)
                    navigator.pop()
                }
                is SendResult.Failed -> {
                    if (result.failure == SaveFailure.OFFLINE) {
                        // Kept on the phone and sent when the connection returns.
                        ToastManager.show(R.string.offline_will_save, ToastType.WARNING)
                        initialState = formState()
                        navigator.pop()
                    } else {
                        showError(result.error)
                    }
                }
            }
        } catch (e: Exception) {
            showError(e)
        } finally {
            isSaving = false
        }
    }

    private suspend fun saveTemplate(navigator: Navigator) {
        isSaving = true
        try {
            val trimmedNote = note.trim()
            val request = SaveTrainingTemplateRequest(
                name = name.trim(),
                note = trimmedNote.ifEmpty { null },
                exercises = exercises.mapNotNull { it.request }
            )

            val saved = TrainingTemplate.save(request, template?.id)
            onTemplateSaved?.invoke(saved)
            ToastManager.show(if (template == null) R.string.template_created else R.string.template_updated, ToastType.SUCCESS)
            navigator.pop()
        } catch (e: Exception) {
            showError(e)
        } finally {
            isSaving = false
        }
    }
}

// MARK: - Drafts

internal data class ExerciseDraft(
    val id: String = UUID.randomUUID().toString(),
    val workoutId: String? = null,
    val note: String = "",
    // New exercise starts with one empty set.
    val sets: List<SetDraft> = listOf(SetDraft()),
    val isSupersetWithPrevious: Boolean = false,
    // Workout's pace type from the saved training, until the workouts are loaded.
    val paceType: String? = null
) {
    val isValid: Boolean
        get() = workoutId != null && note.length <= 500 && sets.size <= MAX_SETS && sets.all { it.isValid }

    // Adds a set copying the last one that isn't a drop set, as sets
    // usually repeat or change only a little.
    fun addingSet(): ExerciseDraft {
        if (sets.size >= MAX_SETS) return this
        val last = sets.lastOrNull { !it.isDropSet } ?: sets.lastOrNull()
        return copy(
            sets = sets + SetDraft(
                reps = last?.reps.orEmpty(),
                weight = last?.weight.orEmpty(),
                durationSeconds = last?.durationSeconds,
                distance = last?.distance.orEmpty()
            )
        )
    }

    // +1 repetition on the last set (empty counts as 0), up to 100.
    fun addingRepToLastSet(): ExerciseDraft {
        val last = sets.lastOrNull() ?: return this
        if (!last.canAddRep) return this
        val reps = ((last.repsValue ?: 0.0) + 1).coerceAtMost(100.0)
        return copy(sets = sets.dropLast(1) + last.withRepsValue(reps))
    }

    // More weight on the last set (empty counts as 0), up to 300 kg like the wheel.
    fun addingWeightToLastSet(kilograms: Double): ExerciseDraft {
        val last = sets.lastOrNull() ?: return this
        val weight = ((last.weightValue ?: 0.0) + kilograms).coerceAtMost(300.0)
        return copy(sets = sets.dropLast(1) + last.withWeightValue(weight))
    }

    // Adds a drop set after the set at the index and its drop sets:
    // the same reps with about a fifth less weight.
    fun addingDropSet(after: Int): ExerciseDraft {
        if (after !in sets.indices || sets.size >= MAX_SETS) return this
        var end = after + 1
        while (end < sets.size && sets[end].isDropSet) end += 1
        val previous = sets[end - 1]
        val drop = SetDraft(
            reps = previous.reps,
            isDropSet = true,
            durationSeconds = previous.durationSeconds,
            distance = previous.distance
        )
            // Rounded to half a kilogram, like the weight wheel.
            .withWeightValue(previous.weightValue?.let { Math.round(it * 0.8 * 2) / 2.0 })
        return copy(sets = sets.toMutableList().apply { add(end, drop) })
    }

    // Removes a set; the first one left can't be a drop set. Returns
    // what "Poništi" needs to put it back, null when there is no such set.
    fun removingSetForUndo(id: String): Pair<ExerciseDraft, RemovedSet>? {
        val index = sets.indexOfFirst { it.id == id }
        if (index < 0) return null
        val left = sets.filter { it.id != id }
        // A drop set that became the first set is a drop set again after undo.
        val promoted = if (index == 0) left.firstOrNull()?.takeIf { it.isDropSet }?.id else null
        val updated = copy(sets = left.mapIndexed { i, set -> if (i == 0) set.copy(isDropSet = false) else set })
        return updated to RemovedSet(this.id, sets[index], index, promoted)
    }

    // Puts a removed set back at its place.
    fun restoringSet(removed: RemovedSet): ExerciseDraft {
        if (sets.any { it.id == removed.set.id }) return this
        val list = sets.map { if (it.id == removed.promotedDropSetId) it.copy(isDropSet = true) else it }.toMutableList()
        list.add(removed.index.coerceIn(0, list.size), removed.set)
        return copy(sets = list)
    }

    val request: SaveTrainingRequest.Exercise?
        get() {
            val workoutId = workoutId ?: return null
            val note = note.trim()
            return SaveTrainingRequest.Exercise(
                workout = workoutId,
                note = note.ifEmpty { null },
                // Sets without repetitions, weight, duration and distance are not saved.
                sets = sets.mapNotNull { it.request },
                isSupersetWithPrevious = isSupersetWithPrevious
            )
        }

    // The exercise for the session, once its workout is picked.
    val sessionExercise: TrainingSession.SessionExercise?
        get() {
            val workoutId = workoutId ?: return null
            return TrainingSession.SessionExercise(
                workoutId = workoutId,
                isSupersetWithPrevious = isSupersetWithPrevious,
                paceType = paceType,
                sets = sets.map {
                    TrainingSession.SessionExercise.ExerciseSet(it.reps, it.weight, it.isDropSet, it.durationSeconds, it.distance)
                }
            )
        }

    companion object {
        const val MAX_SETS = 50

        // An exercise entered for another client of the session, with its
        // sets; its note is that client's, so it isn't copied.
        fun copying(exercise: TrainingSession.SessionExercise) = ExerciseDraft(
            workoutId = exercise.workoutId,
            isSupersetWithPrevious = exercise.isSupersetWithPrevious,
            paceType = exercise.paceType,
            sets = exercise.sets.map {
                SetDraft(reps = it.reps, weight = it.weight, isDropSet = it.isDropSet, durationSeconds = it.durationSeconds, distance = it.distance)
            }.ifEmpty { listOf(SetDraft()) }
        )

        fun from(exercise: Training.Exercise) = ExerciseDraft(
            workoutId = exercise.workoutId,
            note = exercise.note.orEmpty(),
            isSupersetWithPrevious = exercise.isSupersetWithPrevious,
            paceType = exercise.paceType,
            sets = exercise.sets.sortedBy { it.order }.map { SetDraft.from(it) }
        )
    }
}

internal data class SetDraft(
    val id: String = UUID.randomUUID().toString(),
    val reps: String = "",
    val weight: String = "",
    // Done right after the previous set with less weight.
    val isDropSet: Boolean = false,
    // How long the set lasted, for timed workouts (e.g. plank).
    val durationSeconds: Int? = null,
    // Metres as typed, for workouts with a pace type (e.g. rowing).
    val distance: String = ""
) {
    private val trimmedReps: String get() = reps.trim()

    // Reps for the wheel, null when empty or not a single number.
    val repsValue: Double? get() = trimmedReps.toIntOrNull()?.toDouble()

    fun withRepsValue(value: Double?) = copy(reps = value?.toInt()?.toString().orEmpty())

    // Reps written as text (e.g. "8-10") aren't changed by "+1 rep".
    val canAddRep: Boolean get() = trimmedReps.isEmpty() || repsValue != null

    // Weight for the wheel.
    val weightValue: Double? get() = parsedWeight

    fun withWeightValue(value: Double?) = copy(weight = value?.let { plainNumber(it) }.orEmpty())

    // Accepts both "40,5" and "40.5".
    private val parsedWeight: Double?
        get() {
            val value = weight.trim().replace(',', '.')
            return if (value.isEmpty()) null else value.toDoubleOrNull()
        }

    private val isWeightValid: Boolean
        get() {
            if (weight.isBlank()) return true
            val parsed = parsedWeight ?: return false
            return parsed in 0.0..9999.0
        }

    // Distance in metres, null when empty or not a number.
    val distanceMeters: Int? get() = distance.trim().toIntOrNull()

    // Same limits as the API.
    val isDistanceValid: Boolean
        get() = distance.isBlank() || distanceMeters?.let { it in 1..MAX_DISTANCE_METERS } == true

    val isValid: Boolean get() = trimmedReps.length <= 50 && isWeightValid && isDistanceValid

    val request: SaveTrainingRequest.ExerciseSet?
        get() {
            val reps = trimmedReps
            val meters = distanceMeters
            if (reps.isEmpty() && parsedWeight == null && durationSeconds == null && meters == null) return null
            return SaveTrainingRequest.ExerciseSet(
                reps = reps.ifEmpty { null },
                weight = parsedWeight,
                isDropSet = isDropSet,
                durationSeconds = durationSeconds,
                distanceMeters = meters
            )
        }

    companion object {
        const val MAX_DISTANCE_METERS = 500_000

        fun from(set: Training.ExerciseSet) = SetDraft(
            isDropSet = set.isDropSet,
            durationSeconds = set.durationSeconds,
            distance = set.distanceMeters?.toString().orEmpty(),
            reps = set.reps.orEmpty(),
            weight = set.weight?.let { plainNumber(it) }.orEmpty()
        )

        // "40" or "42.5", without a trailing ".0".
        private fun plainNumber(value: Double): String =
            if (value == Math.floor(value) && !value.isInfinite()) value.toLong().toString() else value.toString()
    }
}

// A set deleted in the form, kept for "Poništi".
internal data class RemovedSet(
    val exerciseId: String,
    val set: SetDraft,
    val index: Int,
    // Drop set that became the first set when this one was removed.
    val promotedDropSetId: String?
)

// An exercise deleted in the form, kept for "Poništi".
internal data class RemovedExercise(
    val exercise: ExerciseDraft,
    val index: Int,
    // Next exercise that started the superset instead of the removed one.
    val unlinkedNextId: String?
)

// Removes an exercise. When the first exercise of a superset is removed,
// the next one starts the superset instead.
internal fun removingExercise(exercises: List<ExerciseDraft>, index: Int): Pair<List<ExerciseDraft>, RemovedExercise>? {
    if (index !in exercises.indices) return null
    fun isLinked(i: Int) = i > 0 && i in exercises.indices && exercises[i].isSupersetWithPrevious
    val list = exercises.toMutableList()
    var unlinked: String? = null
    if (!isLinked(index) && isLinked(index + 1)) {
        list[index + 1] = list[index + 1].copy(isSupersetWithPrevious = false)
        unlinked = list[index + 1].id
    }
    list.removeAt(index)
    return list to RemovedExercise(exercises[index], index, unlinked)
}

// Puts a removed exercise back at its place (and its superset as it was).
internal fun restoringExercise(exercises: List<ExerciseDraft>, removed: RemovedExercise): List<ExerciseDraft> {
    if (exercises.any { it.id == removed.exercise.id }) return exercises
    val list = exercises.map { if (it.id == removed.unlinkedNextId) it.copy(isSupersetWithPrevious = true) else it }.toMutableList()
    list.add(removed.index.coerceIn(0, list.size), removed.exercise)
    // The first exercise can't be in a superset with a previous one.
    list[0] = list[0].copy(isSupersetWithPrevious = false)
    return list
}

// Exercises of a training repeated in a new one: in order, with their sets
// (repetitions, weight, pace, duration, drop sets) and notes.
internal fun repeatedExercises(training: Training): List<ExerciseDraft> =
    training.exercises.sortedBy { it.order }.map { ExerciseDraft.from(it) }

// MARK: - Workout picker

// Searchable list of all workouts to choose a training exercise, with the
// user's favorites on top, then the ones that fit the training's name
// (GET workouts/suggested). The star marks or unmarks a favorite.
// A coach who can't find the exercise adds it here with just a name and
// a category; it is picked right away and edited later in Workouts.
private class WorkoutPickerScreen(
    // Read when shown, as the form may still be loading them.
    private val workouts: () -> List<Workout>,
    private val trainingName: String,
    private val selection: String?,
    // Given when the user can add workouts: gets the new one.
    private val onCreated: ((Workout) -> Unit)? = null,
    private val onToggleFavorite: ((Workout) -> Unit)? = null,
    private val onSelect: (String) -> Unit
) : Screen() {

    private var searchText by mutableStateOf("")
    private var suggestedIds by mutableStateOf<List<String>>(emptyList())

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.current
        val all = workouts()

        // Without suggestions (no name, or an API without them) the list is as before.
        LaunchedEffect(trainingName) {
            val name = trainingName.trim()
            if (name.isNotEmpty()) {
                runCatching { ApiClient.get<List<String>>("workouts/suggested?name=${Uri.encode(name)}") }
                    .getOrNull()?.let { suggestedIds = it }
            }
        }

        ScrollScreen(
            topBar = { TopBar(title = stringResource(R.string.select_exercise)) },
            showLoading = all.isEmpty()
        ) {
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
                    placeholder = stringResource(R.string.search_workouts),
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

            // The user's favorites the search finds, so the coach picks them fast.
            val favorites = all.filter { it.isFavoriteWorkout && it.matches(searchText) }
            if (favorites.isNotEmpty()) {
                SectionTitle(stringResource(R.string.favorites))
                WorkoutList(favorites, limited = false, tag = "picker-favorites") { workout ->
                    onSelect(workout.id)
                    navigator.pop()
                }
            }

            // Suggestions while not searching, in the API's order (best first).
            val suggested = if (searchText.isEmpty()) {
                val byId = all.associateBy { it.id }
                suggestedIds.mapNotNull { byId[it] }
            } else {
                emptyList()
            }
            if (suggested.isNotEmpty()) {
                SectionTitle(stringResource(R.string.suggested_for_training))
                WorkoutList(suggested, limited = false) { workout ->
                    onSelect(workout.id)
                    navigator.pop()
                }
            }
            if (suggested.isNotEmpty() || favorites.isNotEmpty()) {
                SectionTitle(stringResource(R.string.all_workouts))
            }

            val filtered = all.filter { it.matches(searchText) }
            if (filtered.isNotEmpty()) {
                WorkoutList(filtered) { workout ->
                    onSelect(workout.id)
                    navigator.pop()
                }
            }

            // At the end of the list, and the only row when the search finds nothing.
            if (onCreated != null && all.isNotEmpty()) {
                AddWorkoutRow(showNotFound = filtered.isEmpty() && searchText.isNotBlank()) {
                    navigator.push(QuickWorkoutScreen(searchText.trim()) { created ->
                        onCreated?.invoke(created)
                        onSelect(created.id)
                        // Back to the training form: closes the quick form and the picker.
                        navigator.pop()
                        navigator.pop()
                    })
                }
            }
        }
    }

    @Composable
    private fun AddWorkoutRow(showNotFound: Boolean, onClick: () -> Unit) {
        val query = searchText.trim()
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ApexColors.secondaryGroupedBackground)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.AddCircle, contentDescription = null, tint = ApexColors.main, modifier = Modifier.size(22.dp))
                Text(
                    if (query.isEmpty()) stringResource(R.string.add_new_exercise)
                    else stringResource(R.string.add_new_exercise_named, query),
                    style = ApexText.body,
                    color = ApexColors.main,
                    modifier = Modifier.weight(1f)
                )
            }
            if (showNotFound) {
                Text(
                    stringResource(R.string.no_exercise_found_add_hint),
                    style = ApexText.footnote,
                    color = ApexColors.secondaryLabel,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp)
                )
            }
        }
    }

    @Composable
    private fun SectionTitle(text: String) {
        Text(
            text,
            style = ApexText.footnote,
            color = ApexColors.secondaryLabel,
            modifier = Modifier.padding(start = 36.dp, end = 20.dp, top = 8.dp)
        )
    }

    @Composable
    private fun WorkoutList(workouts: List<Workout>, limited: Boolean = true, tag: String? = null, onClick: (Workout) -> Unit) {
        Column(
            modifier = Modifier
                .then(if (tag != null) Modifier.testTag(tag) else Modifier)
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ApexColors.secondaryGroupedBackground)
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            ShowMoreItems(workouts, pageSize = if (limited) SHOW_MORE_PAGE_SIZE else workouts.size.coerceAtLeast(1)) { workout ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onClick(workout) }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(workout.name.localized, style = ApexText.body, modifier = Modifier.weight(1f))
                    if (workout.id == selection) {
                        Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.a11y_selected), tint = ApexColors.main)
                    }
                    // Not with an API without favorites.
                    if (workout.isFavorite != null && onToggleFavorite != null) {
                        FavoriteStarButton(workout.isFavoriteWorkout, Modifier.size(40.dp)) {
                            onToggleFavorite.invoke(workout)
                        }
                    }
                }
                if (workout.id != workouts.last().id) {
                    HorizontalDivider(color = ApexColors.separator, thickness = 0.5.dp)
                }
            }
        }
    }
}

// MARK: - Quick new workout

// Short form to add a workout from the training form: only the name (from
// the search) and the category. The API needs a description, so the name
// stands in for it; muscles are guessed from the name. The rest
// (description, video, types, muscles) is edited later in Workouts.
private class QuickWorkoutScreen(
    initialName: String,
    private val onCreated: (Workout) -> Unit
) : Screen() {

    private var name by mutableStateOf(initialName.take(MAX_NAME_LENGTH))
    private var category by mutableStateOf(WorkoutCategory.STRENGTH_CONDITIONING)
    private var isSaving by mutableStateOf(false)

    private val isValid: Boolean
        get() = name.trim().let { it.isNotEmpty() && it.length <= MAX_NAME_LENGTH }

    @Composable
    override fun Content() {
        ScrollScreen(
            topBar = {
                TopBar(title = stringResource(R.string.new_exercise)) {
                    TextButton(onClick = { launch { save() } }, enabled = isValid && !isSaving) {
                        if (isSaving) {
                            SmallProgress()
                        } else {
                            Text(
                                stringResource(R.string.add_to_training),
                                color = if (isValid) ApexColors.main else ApexColors.tertiaryLabel,
                                style = ApexText.body.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        ) {
            FormSection(header = stringResource(R.string.name)) {
                PlainTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = stringResource(R.string.name),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                )
            }

            FormSection(
                header = stringResource(R.string.category),
                footer = {
                    Text(stringResource(R.string.quick_new_exercise_hint), style = ApexText.footnote, color = ApexColors.secondaryLabel)
                }
            ) {
                WorkoutCategory.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { category = option }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(option.title), style = ApexText.body, modifier = Modifier.weight(1f))
                        if (option == category) {
                            Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.a11y_selected), tint = ApexColors.main)
                        }
                    }
                    if (option != WorkoutCategory.entries.last()) {
                        HorizontalDivider(color = ApexColors.separator, thickness = 0.5.dp)
                    }
                }
            }
        }
    }

    private suspend fun save() {
        if (!isValid || isSaving) return
        isSaving = true
        try {
            val text = LocalizedText(mapOf("HR" to name.trim()))
            val request = UpdateWorkoutRequest(
                name = text,
                description = text,
                thumbnailUrl = "",
                videoUrl = "",
                workoutTypes = emptyList(),
                // Guessed from the name on the API.
                muscles = null,
                secondaryMuscles = null,
                isTimed = false,
                category = category.value
            )
            val created: Workout = ApiClient.request("workouts", HttpMethod.POST, request)
            ToastManager.show(R.string.exercise_added_to_training, ToastType.SUCCESS)
            onCreated(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException.Validation) {
            if (e.response.errors?.get("generalErrors")?.contains(DUPLICATE_ERROR_CODE) == true) {
                ToastManager.show(R.string.workout_duplicate, ToastType.ERROR)
            } else {
                showError(e)
            }
        } catch (e: Exception) {
            showError(e)
        } finally {
            isSaving = false
        }
    }

    private companion object {
        // Same limit as the workout form and the API.
        const val MAX_NAME_LENGTH = 60
        // ErrorCodes.AlreadyExists on the API.
        const val DUPLICATE_ERROR_CODE = "1300"
    }
}
