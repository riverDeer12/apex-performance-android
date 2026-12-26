package software.rdd.apexperformance.ui.trainings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import software.rdd.apexperformance.ApexApp
import software.rdd.apexperformance.R
import software.rdd.apexperformance.core.navigation.LocalNavigator
import software.rdd.apexperformance.core.navigation.Navigator
import software.rdd.apexperformance.core.navigation.Screen
import software.rdd.apexperformance.core.navigation.launch
import software.rdd.apexperformance.core.navigation.showError
import software.rdd.apexperformance.core.network.OfflineTrainingQueue
import software.rdd.apexperformance.core.auth.AuthManager
import software.rdd.apexperformance.core.util.ToastManager
import software.rdd.apexperformance.core.util.ToastType
import software.rdd.apexperformance.model.Client
import software.rdd.apexperformance.model.Training
import software.rdd.apexperformance.model.TrainingSession
import software.rdd.apexperformance.ui.components.ApexPrimaryButton
import software.rdd.apexperformance.ui.components.ConfirmDialog
import software.rdd.apexperformance.ui.components.SaveAction
import software.rdd.apexperformance.ui.components.ScrollScreen
import software.rdd.apexperformance.ui.components.SmallProgress
import software.rdd.apexperformance.ui.components.TopBar
import software.rdd.apexperformance.ui.components.UserAvatar
import software.rdd.apexperformance.ui.components.UserNameLabel
import software.rdd.apexperformance.ui.theme.ApexColors
import software.rdd.apexperformance.ui.theme.ApexText
import java.time.Duration
import java.time.Instant
import java.util.Locale
import java.util.UUID
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import software.rdd.apexperformance.core.util.DateFormats

// New training form of the coach, for one client or for several clients who
// train at the same time ("+ Client"): every client has their own training
// (the usual training form, one per client, kept while switching), all of
// them share one time. Save saves every training as a normal training of its
// client; one that fails shows its error and Save tries again.
private fun participantOf(person: Training.Person) =
    TrainingSession.Participant(person.id, person.firstName, person.lastName, person.pictureUrl)

class TrainingSessionScreen private constructor(
    seeds: List<Seed>,
    selectedTrainingId: String?,
    private val onSaved: ((Training) -> Unit)?,
    // A saved session opened to edit: its trainings are edited together.
    private val isEditing: Boolean
) : Screen() {

    // What a client's form starts with: the saved training it edits, or the
    // training a new one copies.
    private class Seed(
        val participant: TrainingSession.Participant,
        val history: List<Training>,
        val copying: Training? = null,
        val training: Training? = null
    )

    constructor(client: Training.Person, history: List<Training>, onSaved: ((Training) -> Unit)? = null) :
        this(listOf(Seed(participantOf(client), history)), null, onSaved, false)

    // New training for the same client with the exercises and sets of the given one ("Copy training").
    constructor(copying: Training, history: List<Training>, onSaved: ((Training) -> Unit)? = null) :
        this(listOf(Seed(participantOf(copying.client), history, copying = copying)), null, onSaved, false)

    // New session for the clients of today's appointment, each with their own trainings for "last time".
    // It starts with Start, like any new session.
    constructor(clients: List<Training.Person>, history: List<Training>, onSaved: ((Training) -> Unit)? = null) :
        this(clients.map { client -> Seed(participantOf(client), history.filter { it.client.id == client.id }) }, null, onSaved, false)

    // A saved session (trainings of clients who trained at the same time)
    // opened to edit, with the tapped training's client shown.
    constructor(editing: List<Training>, selectedTrainingId: String, history: List<Training>, onSaved: ((Training) -> Unit)? = null) :
        this(
            editing.map { training -> Seed(participantOf(training.client), history.filter { it.client.id == training.client.id }, training = training) },
            selectedTrainingId, onSaved, true
        )

    private val firstStarted = seeds.firstNotNullOfOrNull { it.training?.takeIf { training -> training.startedAt != null } }

    private var session by mutableStateOf(
        TrainingSession(
            participants = seeds.map { it.participant },
            activeId = seeds.firstOrNull { it.training?.id == selectedTrainingId }?.participant?.id ?: seeds.first().participant.id,
            startedAt = firstStarted?.startedAt
        )
    )

    // When the edited session ended; clients added to it get the same times.
    private val endedAt: Instant? = firstStarted?.endedAt

    // Links the trainings of the session; trainings saved before it get it with this save.
    private val sessionKey: String = seeds.firstNotNullOfOrNull { it.training?.sessionId } ?: UUID.randomUUID().toString()

    // The saved trainings being edited, by participant.
    private var existing by mutableStateOf(seeds.mapNotNull { seed -> seed.training?.let { seed.participant.id to it } }.toMap())

    // Every client's form; it keeps its state while another client is shown.
    private var forms by mutableStateOf(seeds.associate { it.participant.id to makeForm(it.participant, it.history, it.copying, it.training) })

    private var isSaving by mutableStateOf(false)
    private var isAddingClient by mutableStateOf(false)

    // Start asks first and names every client whose training starts.
    private var isConfirmingStart by mutableStateOf(false)
    // When clients added to a running session started, by participant (they start when added).
    private var joinedAt by mutableStateOf<Map<String, Instant>>(emptyMap())
    // A client chosen while the session runs: added once the coach says when their training starts.
    private var joining by mutableStateOf<Client?>(null)

    // A new session not started yet: its trainings start with Start, not when a name is written.
    private val canStart: Boolean
        get() = session.startedAt == null && existing.isEmpty() && !isSaving

    private fun start() {
        session = session.starting(Instant.now())
    }
    private var removing by mutableStateOf<TrainingSession.Participant?>(null)
    // All trainings, loaded once a client is added, for their "last time" sets.
    private var allTrainings: List<Training>? = null

    private fun makeForm(
        participant: TrainingSession.Participant,
        history: List<Training>,
        copying: Training?,
        training: Training? = null
    ): TrainingFormScreen {
        val form = if (training != null) {
            TrainingFormScreen(participant.clientId, training = training, history = history, onSaved = onSaved)
        } else if (copying != null) {
            TrainingFormScreen(copying = copying, history = history, onSaved = onSaved)
        } else {
            TrainingFormScreen(participant.clientId, history = history, onSaved = onSaved)
        }
        form.session = TrainingFormScreen.SessionHooks(
            // A client added to a running session starts when added, unless the coach chose the session's start.
            startedAt = { joinedAt[participant.id] ?: session.startedAt },
            isShared = { session.isShared },
            // Writing a name no longer starts the training: only Start does (isConfirmingStart).
            onStart = {},
            sessionId = { if (session.isShared) sessionKey else null },
            onExercises = { list -> session = session.notingExercises(list, participant.id) }
        )
        return form
    }

    // Asked once for all trainings of the session.
    override val hasUnsavedChanges: Boolean get() = forms.values.any { it.hasUnsavedChanges }

    // New trainings saved without Save (in the background) or kept on the
    // phone to be saved later: they run until ended, so closing asks.
    private val autosavedNew: List<TrainingSession.Participant>
        get() = session.participants.filter { participant ->
            val form = forms[participant.id]
            existing[participant.id] == null && form != null && (form.savedTrainingId != null || form.isQueued)
        }

    private var isConfirmingAutosaved by mutableStateOf(false)

    // Save of a session with new trainings asks first (TrainingSession.needsSaveConfirmation).
    private var isConfirmingSave by mutableStateOf(false)

    private val newParticipants: List<TrainingSession.Participant>
        get() = session.participants.filter { existing[it.id] == null }

    // "Ana Anić: starts now", one line per new training.
    private fun saveSummary(): String {
        val context = ApexApp.appContext
        val start = session.startedAt
        val sessionEnded = start != null && endedAt != null
        return newParticipants.joinToString("\n") { participant ->
            val form = forms[participant.id]
            val kind = TrainingSession.saveKind(
                completes = form?.completesOnSave == true,
                starts = form?.startsWithSession == true,
                sessionEnded = sessionEnded
            )
            val what = when (kind) {
                TrainingSession.SaveKind.STARTS -> context.getString(R.string.session_save_starts)
                TrainingSession.SaveKind.COMPLETED -> context.getString(R.string.session_save_completed)
                TrainingSession.SaveKind.PLANNED -> context.getString(R.string.session_save_planned)
                TrainingSession.SaveKind.SESSION_TIMES -> context.getString(
                    R.string.session_save_session_times,
                    "${DateFormats.time(start!!)}–${DateFormats.time(endedAt!!)}"
                )
            }
            "${participant.fullName}: $what"
        }
    }

    override fun handlesBack(): Boolean {
        if (hasUnsavedChanges || autosavedNew.isEmpty()) return false
        isConfirmingAutosaved = true
        return true
    }

    private suspend fun deleteAutosaved(navigator: Navigator) {
        isConfirmingAutosaved = false
        for (participant in autosavedNew) {
            val form = forms[participant.id] ?: continue
            form.savedTrainingId?.let { id ->
                try {
                    Training.delete(id)
                } catch (e: Exception) {
                    showError(e)
                    return
                }
            }
            if (form.isQueued) OfflineTrainingQueue.discard(form.queueKey)
        }
        navigator.pop()
    }

    @Composable
    private fun AutosavedDialog(navigator: Navigator) {
        AlertDialog(
            onDismissRequest = { isConfirmingAutosaved = false },
            containerColor = ApexColors.background,
            title = { Text(stringResource(R.string.training_autosaved_question), style = ApexText.headline) },
            text = {
                Text(
                    stringResource(R.string.training_autosaved_info, autosavedNew.joinToString(", ") { it.fullName }),
                    style = ApexText.subheadline,
                    color = ApexColors.secondaryLabel
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { isConfirmingAutosaved = false; navigator.pop() }) {
                        Text(stringResource(R.string.training_autosaved_keep), color = ApexColors.main, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { launch { deleteAutosaved(navigator) } }) {
                        Text(stringResource(R.string.training_autosaved_delete), color = ApexColors.red, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { isConfirmingAutosaved = false }) {
                        Text(stringResource(R.string.keep_editing), color = ApexColors.main, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        )
    }

    override fun onDispose() {
        forms.values.forEach { it.onDispose() }
        super.onDispose()
    }

    private val canSave: Boolean
        get() = TrainingSession.canSave(session.participants.map { forms[it.id]?.canBeSaved == true }, isSaving)

    private fun form(participant: TrainingSession.Participant): TrainingFormScreen? = forms[participant.id]

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.current

        // Locking the phone or leaving the app saves every running training.
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) {
                    // A client added to a saved session opened to edit is saved only
                    // with Save: in the background it would start at the old
                    // session's time without the coach saving it.
                    forms.filterKeys { !isEditing || it in existing }.values
                        .forEach { form -> form.launch { form.autosave() } }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        // The shown client's new training gets the exercises the others have.
        LaunchedEffect(session.activeId) { copyExercises(session.activeId) }

        ScrollScreen(
            topBar = {
                Column(modifier = Modifier.background(ApexColors.groupedBackground)) {
                    TopBar(
                        title = stringResource(
                            when {
                                session.isShared -> R.string.training_session
                                isEditing -> R.string.edit_training
                                else -> R.string.new_training
                            }
                        )
                    ) {
                        // Not greyed out: a tap on an unfinished training tells what is missing.
                        SaveAction(enabled = !isSaving, isSaving = isSaving) { launch { saveAll(navigator) } }
                    }
                    Header(navigator)
                }
            },
            overlay = {
                if (session.isShared) {
                    OthersCard(modifier = Modifier.align(Alignment.BottomCenter))
                }
            }
        ) {
            val active = forms[session.activeId]
            if (active != null) {
                key(session.activeId) {
                    active.FormSections(navigator)
                }
            }
            // Room for the lines about the other clients at the bottom.
            if (session.isShared) Spacer(Modifier.height((56 * session.others.size).dp))
        }

        if (isConfirmingAutosaved) AutosavedDialog(navigator)

        if (isConfirmingStart) {
            ConfirmDialog(
                title = stringResource(if (session.isShared) R.string.session_start_question else R.string.training_start_question),
                message = stringResource(
                    R.string.session_start_info,
                    DateFormats.time(Instant.now()),
                    session.participants.joinToString(", ") { it.fullName }
                ),
                confirmText = stringResource(R.string.session_start_confirm),
                destructive = false,
                onConfirm = { start() },
                onDismiss = { isConfirmingStart = false }
            )
        }

        joining?.let { client ->
            val start = session.startedAt
            AlertDialog(
                onDismissRequest = { joining = null },
                containerColor = ApexColors.background,
                title = {
                    Text(
                        stringResource(R.string.late_join_question, "${client.firstName} ${client.lastName}".trim(), start?.let { DateFormats.time(it) }.orEmpty()),
                        style = ApexText.headline
                    )
                },
                text = { Text(stringResource(R.string.late_join_info), style = ApexText.subheadline, color = ApexColors.secondaryLabel) },
                confirmButton = {
                    TextButton(onClick = {
                        joining = null
                        launch { addClient(client, startsNow = true) }
                    }) { Text(stringResource(R.string.late_join_now), color = ApexColors.main, fontWeight = FontWeight.SemiBold) }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { joining = null }) { Text(stringResource(R.string.cancel), color = ApexColors.main) }
                        TextButton(onClick = {
                            joining = null
                            launch { addClient(client, startsNow = false) }
                        }) { Text(stringResource(R.string.late_join_from_start), color = ApexColors.main) }
                    }
                }
            )
        }

        if (isConfirmingSave) {
            ConfirmDialog(
                title = stringResource(R.string.session_save_question),
                message = stringResource(R.string.session_save_info, saveSummary()),
                confirmText = stringResource(R.string.save),
                dismissText = stringResource(R.string.keep_editing),
                destructive = false,
                onConfirm = { launch { saveAll(navigator, confirmed = true) } },
                onDismiss = { isConfirmingSave = false }
            )
        }

        removing?.takeIf { existing[it.id] != null }?.let { participant ->
            RemoveSavedDialog(participant, existing.getValue(participant.id))
        }
        removing?.takeIf { existing[it.id] == null }?.let { participant ->
            ConfirmDialog(
                title = stringResource(R.string.remove_client_question),
                message = stringResource(R.string.remove_client_info, participant.fullName),
                confirmText = stringResource(R.string.remove_client),
                onConfirm = { launch { remove(participant) } },
                onDismiss = { removing = null }
            )
        }
    }

    // MARK: - Header

    @Composable
    private fun Header(navigator: Navigator) {
        if (session.isShared) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ApexColors.card)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.training_session_hint) + " · " + stringResource(R.string.session_led_by, AuthManager.username),
                            style = ApexText.footnote,
                            color = ApexColors.secondaryLabel
                        )
                        Text(
                            session.headerNames,
                            style = ApexText.subheadline.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val start = session.startedAt
                    if (start == null && canStart) {
                        Text(stringResource(R.string.session_not_started), style = ApexText.footnote, color = ApexColors.secondaryLabel)
                    } else if (start != null && endedAt != null) {
                        // An ended session (edited later): its times.
                        Text(
                            "${DateFormats.time(start)}–${DateFormats.time(endedAt)}",
                            style = ApexText.headline,
                            color = ApexColors.secondaryLabel
                        )
                    } else if (start != null) {
                        SharedTimer(start)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switcher()
                    AddClientButton(navigator, compact = true)
                }
                if (canStart) StartButton()
            }
        } else {
            // One client: whose training it is, and another client can join.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserNameLabel(session.leader.fullName, session.leader.pictureUrl, modifier = Modifier.weight(1f))
                AddClientButton(navigator, compact = false)
            }
            if (canStart) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { StartButton() }
            }
        }
    }

    // Starts the session's trainings: the only way they start (not by writing a name).
    @Composable
    private fun StartButton() {
        ApexPrimaryButton(
            if (session.isShared) stringResource(R.string.session_start_many, session.participants.size)
            else stringResource(R.string.start_training),
            icon = Icons.Filled.PlayArrow
        ) { isConfirmingStart = true }
    }

    @Composable
    private fun SharedTimer(start: Instant) {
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
        Text(elapsed, style = ApexText.title3.copy(fontWeight = FontWeight.Bold), color = ApexColors.orange)
    }

    // One segment per client: "Ana · Upper body"; held, it can remove the client.
    // Two share the width, more scroll.
    @Composable
    private fun RowScope.Switcher() {
        val fits = session.participants.size <= 2
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(ApexColors.label.copy(alpha = 0.08f))
                .then(if (fits) Modifier else Modifier.horizontalScroll(rememberScrollState()))
                .padding(4.dp)
        ) {
            session.participants.forEach { participant ->
                key(participant.id) {
                    Segment(participant, if (fits) Modifier.weight(1f) else Modifier.widthIn(max = 220.dp))
                }
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun Segment(participant: TrainingSession.Participant, modifier: Modifier) {
        val isActive = participant.id == session.activeId
        var showMenu by remember { mutableStateOf(false) }
        Box(modifier = modifier) {
            Row(
                modifier = Modifier
                    .testTag("training-session-segment")
                    .heightIn(min = 36.dp)
                    .clip(CircleShape)
                    .background(if (isActive) ApexColors.card else ApexColors.label.copy(alpha = 0f))
                    .combinedClickable(
                        onClick = { session = session.selecting(participant.id) },
                        onLongClick = { if (session.canRemove(participant.id) && !isSaving) showMenu = true }
                    )
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UserAvatar(participant.fullName, participant.pictureUrl, size = 22.dp)
                Text(
                    session.segmentLabel(participant, form(participant)?.trainingName.orEmpty()),
                    style = ApexText.subheadline.copy(fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold),
                    color = if (isActive) ApexColors.main else ApexColors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, containerColor = ApexColors.card) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.remove_client), color = ApexColors.red) },
                    leadingIcon = { Icon(Icons.Outlined.PersonRemove, contentDescription = null, tint = ApexColors.red) },
                    onClick = {
                        showMenu = false
                        requestRemoval(participant)
                    }
                )
            }
        }
    }

    @Composable
    private fun AddClientButton(navigator: Navigator, compact: Boolean) {
        val enabled = !isAddingClient && !isSaving
        Row(
            modifier = Modifier
                .testTag("training-session-add-client")
                .heightIn(min = 36.dp)
                .clip(CircleShape)
                .background(ApexColors.main.copy(alpha = 0.12f))
                .clickable(enabled = enabled) { pickClient(navigator) }
                .padding(horizontal = if (compact) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isAddingClient) {
                SmallProgress()
            } else if (compact) {
                Icon(Icons.Outlined.PersonAdd, contentDescription = stringResource(R.string.add_client_to_session), tint = ApexColors.main, modifier = Modifier.size(20.dp))
            } else {
                Icon(Icons.Filled.Add, contentDescription = null, tint = ApexColors.main, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.add_client_short), style = ApexText.subheadline.copy(fontWeight = FontWeight.SemiBold), color = ApexColors.main)
            }
        }
    }

    // Under the shown client's exercises: what the others do, a tap shows their training.
    @Composable
    private fun OthersCard(modifier: Modifier) {
        var now by remember { mutableStateOf(Instant.now()) }
        LaunchedEffect(Unit) {
            while (true) {
                now = Instant.now()
                delay(30_000)
            }
        }
        Column(
            modifier = modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ApexColors.card)
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            session.others.forEach { other ->
                Row(
                    modifier = Modifier
                        .testTag("training-session-other")
                        .fillMaxWidth()
                        .clickable { session = session.selecting(other.id) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(ApexColors.orange))
                    Text(
                        otherLine(other, now),
                        style = ApexText.subheadline,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = ApexColors.tertiaryLabel)
                }
            }
        }
    }

    // "Marko: last set 2 min ago (Squat 3/4)", "Marko: no sets yet".
    @Composable
    private fun otherLine(other: TrainingSession.Participant, now: Instant): String {
        val lastSet = form(other)?.lastSet ?: return stringResource(R.string.training_session_no_sets, other.shortName)
        val minutes = Duration.between(lastSet.at, now).toMinutes()
        val ago = when {
            minutes < 1 -> stringResource(R.string.time_just_now)
            minutes < 60 -> stringResource(R.string.time_minutes_ago, minutes.toInt())
            else -> stringResource(R.string.time_hours_ago, (minutes / 60).toInt())
        }
        return stringResource(R.string.training_session_last_set, other.shortName, ago, lastSet.summary)
    }

    // MARK: - Clients

    private fun pickClient(navigator: Navigator) {
        navigator.push(
            ClientListScreen(R.string.add_client_to_session) { listNavigator, client ->
                listNavigator.pop()
                // Into a running new session: the coach says when the client's training starts.
                if (session.startedAt != null && endedAt == null && !session.contains(client.id)) joining = client
                else launch { addClient(client, startsNow = false) }
            }
        )
    }

    private suspend fun addClient(client: Client, startsNow: Boolean) {
        if (session.contains(client.id)) {
            ToastManager.show(R.string.client_already_in_session, ToastType.INFO)
            return
        }
        isAddingClient = true
        try {
            // Their earlier trainings give "last time" and "repeat last training";
            // the form works without them.
            val trainings = allTrainings ?: try {
                Training.loadAll().also { allTrainings = it }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                emptyList()
            }
            val participant = TrainingSession.Participant(client.id, client.firstName, client.lastName, client.pictureUrl)
            val added = session.adding(participant) ?: return
            if (startsNow) joinedAt = joinedAt + (participant.id to Instant.now())
            forms = forms + (participant.id to makeForm(participant, trainings.filter { it.client.id == client.id }, null))
            session = added
        } finally {
            isAddingClient = false
        }
    }

    // A saved training of an edited session: close its tab (it stays as it is,
    // in the session), take it out of the session or delete it.
    @Composable
    private fun RemoveSavedDialog(participant: TrainingSession.Participant, training: Training) {
        AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = ApexColors.background,
            title = { Text(stringResource(R.string.remove_client_question), style = ApexText.headline) },
            text = {
                Text(
                    stringResource(R.string.remove_saved_client_info, participant.fullName),
                    style = ApexText.subheadline,
                    color = ApexColors.secondaryLabel
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { removing = null; close(participant) }) {
                        Text(stringResource(R.string.close_client_tab), color = ApexColors.main, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { removing = null; launch { detach(participant, training) } }) {
                        Text(stringResource(R.string.remove_from_session), color = ApexColors.main, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { removing = null; launch { delete(participant, training) } }) {
                        Text(stringResource(R.string.delete_training), color = ApexColors.red, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { removing = null }) {
                        Text(stringResource(R.string.cancel), color = ApexColors.main, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        )
    }

    // Takes a saved training out of the session: it stays on its own, as it
    // was last saved.
    private suspend fun detach(participant: TrainingSession.Participant, training: Training) {
        try {
            val saved = Training.save(training.saveRequest(Training.NO_SESSION), training.id)
            onSaved?.invoke(saved)
            close(participant)
        } catch (e: Exception) {
            showError(e)
        }
    }

    private suspend fun delete(participant: TrainingSession.Participant, training: Training) {
        try {
            Training.delete(training.id)
            close(participant)
            ToastManager.show(R.string.training_deleted_successfully, ToastType.SUCCESS)
        } catch (e: Exception) {
            showError(e)
        }
    }

    // Only its tab closes; nothing of its training changes.
    private fun close(participant: TrainingSession.Participant) {
        val form = form(participant) ?: return
        session = session.removing(participant.id) ?: return
        forms = forms - participant.id
        existing = existing - participant.id
        form.onDispose()
    }

    private fun requestRemoval(participant: TrainingSession.Participant) {
        val form = form(participant) ?: return
        if (!session.canRemove(participant.id) || isSaving) return
        val isPersisted = form.savedTrainingId != null || form.isQueued || existing[participant.id] != null
        if (TrainingSession.needsConfirmationToRemove(form.enteredSets, isPersisted)) {
            removing = participant
        } else {
            launch { remove(participant) }
        }
    }

    // A training saved already (e.g. autosaved in the background) is deleted;
    // one kept on the phone is dropped.
    private suspend fun remove(participant: TrainingSession.Participant) {
        removing = null
        val form = form(participant) ?: return
        if (!session.canRemove(participant.id)) return
        val savedId = form.savedTrainingId
        if (savedId != null) {
            try {
                Training.delete(savedId)
            } catch (e: Exception) {
                showError(e)
                return
            }
        }
        if (form.isQueued) OfflineTrainingQueue.discard(form.queueKey)
        session = session.removing(participant.id) ?: return
        forms = forms - participant.id
        form.onDispose()
    }

    // MARK: - Copying exercises

    // Clients training together mostly do the same exercises: the shown
    // client's new training gets those entered for the others, with their
    // sets, and the coach changes the reps or weights that differ.
    private fun copyExercises(into: String) {
        if (isSaving) return
        // A client added to a saved session starts empty: the coach enters
        // their training, it isn't filled with the others' one by itself.
        if (isEditing && existing[into] == null) return
        // Every form's exercises as they are now (the owners noted earlier stay).
        var current = session
        for (participant in current.participants) {
            val form = forms[participant.id] ?: continue
            current = current.notingExercises(form.sessionExercises, participant.id)
        }
        val (updated, copy) = current.takingExercisesToCopy(
            into = into,
            isNew = existing[into] == null,
            trainingNames = forms.mapValues { it.value.trainingName }
        )
        session = updated
        if (copy != null) forms[into]?.applyCopy(copy)
    }

    // MARK: - Save

    // "Marko: write the training's name".
    private fun problemMessage(problem: TrainingSession.TrainingProblem, name: String): String =
        ApexApp.appContext.getString(
            when (problem) {
                TrainingSession.TrainingProblem.MISSING_NAME -> R.string.training_missing_name
                TrainingSession.TrainingProblem.EXERCISE_NOT_PICKED -> R.string.training_missing_exercise
                TrainingSession.TrainingProblem.INVALID_VALUES -> R.string.training_invalid_values
            },
            name
        )

    // Saves every training (again, also those saved by an earlier try, so
    // later changes aren't lost). All saved: the form closes; otherwise the
    // first one not saved is shown with its error.
    private suspend fun saveAll(navigator: Navigator, confirmed: Boolean = false) {
        if (isSaving) return
        val incomplete = session.firstIncomplete(session.participants.associate { it.id to forms[it.id]?.problem })
        if (incomplete != null) {
            // The training that can't be saved yet is shown, with what it needs.
            val (participant, problem) = incomplete
            session = session.selecting(participant.id)
            ToastManager.show(problemMessage(problem, participant.shortName), ToastType.ERROR)
            return
        }
        if (!canSave) return
        if (!confirmed && TrainingSession.needsSaveConfirmation(session.isShared, newParticipants.size)) {
            isConfirmingSave = true
            return
        }
        isSaving = true
        val starting = forms.values.any { it.startsWithSession }
        try {
            val participants = session.participants
            val outcomes = coroutineScope {
                participants.map { participant -> participant.id to async { forms.getValue(participant.id).saveInSession() } }
                    .associate { (id, outcome) -> id to outcome.await() }
            }
            when (val result = session.result(outcomes)) {
                is TrainingSession.SaveAllResult.Saved -> {
                    // Clients added to an ended session get its times too.
                    val start = session.startedAt
                    if (start != null && endedAt != null) {
                        for (participant in session.participants.filter { existing[it.id] == null }) {
                            val saved = forms[participant.id]?.savedTraining ?: continue
                            if (saved.endedAt != null) continue
                            try {
                                onSaved?.invoke(saved.settingTimes(start, endedAt))
                            } catch (e: Exception) {
                                if (e is kotlinx.coroutines.CancellationException) throw e
                                showError(e)
                            }
                        }
                    }
                    if (result.anyQueued) {
                        ToastManager.show(R.string.offline_will_save, ToastType.WARNING)
                    } else {
                        ToastManager.show(if (starting) R.string.training_started_toast else R.string.training_saved_successfully, ToastType.SUCCESS)
                    }
                    navigator.pop()
                }
                is TrainingSession.SaveAllResult.Failed -> {
                    val first = result.ids.first()
                    val participant = session.participant(first) ?: return
                    session = session.selecting(first)
                    val message = (outcomes[first] as? TrainingSession.SaveOutcome.Failed)?.message.orEmpty()
                    ToastManager.show(
                        ApexApp.appContext.getString(R.string.training_not_saved_for, participant.shortName, message),
                        ToastType.ERROR
                    )
                }
            }
        } finally {
            isSaving = false
        }
    }
}

// Edit of a saved training. A training of a session (clients who trained at
// the same time with the coach) opens the session with all its trainings and
// the tapped client shown; any other training (or an API without sessions)
// opens the usual form. Clients never see the session.
suspend fun trainingEditScreen(training: Training, history: List<Training>, onSaved: ((Training) -> Unit)?): Screen =
    sessionScreenOrNull(training, history, onSaved)
        ?: TrainingFormScreen(clientId = training.client.id, training = training, history = history, onSaved = onSaved)

// For staff, the session screen of a training of a session (two or more
// trainings); null for a training on its own, a client or an API without sessions.
suspend fun sessionScreenOrNull(training: Training, history: List<Training>, onSaved: ((Training) -> Unit)?): Screen? {
    val isStaff = AuthManager.isStaff
    if (isStaff && TrainingSession.mayHaveSession(training.sessionId, training.startedAt)) {
        val session = try {
            Training.loadSession(training.id)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        }
        if (session != null && TrainingSession.opensAsSession(session.size, isStaff)) {
            // "Last time" of every client of the session; without it the forms still work.
            val all = try {
                Training.loadAll()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                history
            }
            return TrainingSessionScreen(editing = session, selectedTrainingId = training.id, history = all, onSaved = onSaved)
        }
    }
    return null
}
