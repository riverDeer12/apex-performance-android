package software.rdd.apexperformance.ui.trainings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsBike
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DownhillSkiing
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Hiking
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pool
import androidx.compose.material.icons.outlined.Rowing
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.SportsGymnastics
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.SportsTennis
import androidx.compose.material.icons.outlined.Stairs
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import software.rdd.apexperformance.R
import software.rdd.apexperformance.core.health.HealthConnect
import software.rdd.apexperformance.core.health.HealthConnectWorkouts
import software.rdd.apexperformance.core.navigation.Screen
import software.rdd.apexperformance.core.navigation.showError
import software.rdd.apexperformance.core.util.DateFormats
import software.rdd.apexperformance.core.util.ToastManager
import software.rdd.apexperformance.core.util.ToastType
import software.rdd.apexperformance.model.ExternalActivity
import software.rdd.apexperformance.model.ExternalActivityType
import software.rdd.apexperformance.ui.components.ApexDestructiveButton
import software.rdd.apexperformance.ui.components.ApexLabel
import software.rdd.apexperformance.ui.components.ApexPrimaryButton
import software.rdd.apexperformance.ui.components.ApexSectionTitle
import software.rdd.apexperformance.ui.components.ApexTitle
import software.rdd.apexperformance.ui.components.CardView
import software.rdd.apexperformance.ui.components.EmptyStateView
import software.rdd.apexperformance.ui.components.ScrollScreen
import software.rdd.apexperformance.ui.components.ShowMoreItems
import software.rdd.apexperformance.ui.components.TopBar
import software.rdd.apexperformance.ui.components.apexCard
import software.rdd.apexperformance.ui.theme.ApexColors
import software.rdd.apexperformance.ui.theme.ApexText

// Icon of the activity type.
val ExternalActivityType.icon: ImageVector
    get() = when (this) {
        ExternalActivityType.RUNNING, ExternalActivityType.ELLIPTICAL -> Icons.AutoMirrored.Outlined.DirectionsRun
        ExternalActivityType.WALKING -> Icons.AutoMirrored.Outlined.DirectionsWalk
        ExternalActivityType.HIKING -> Icons.Outlined.Hiking
        ExternalActivityType.CYCLING -> Icons.AutoMirrored.Outlined.DirectionsBike
        ExternalActivityType.SWIMMING -> Icons.Outlined.Pool
        ExternalActivityType.ROWING -> Icons.Outlined.Rowing
        ExternalActivityType.STAIR_CLIMBING -> Icons.Outlined.Stairs
        ExternalActivityType.STRENGTH -> Icons.Outlined.FitnessCenter
        ExternalActivityType.FUNCTIONAL -> Icons.Outlined.SportsGymnastics
        ExternalActivityType.HIIT -> Icons.Outlined.Bolt
        ExternalActivityType.YOGA, ExternalActivityType.PILATES -> Icons.Outlined.SelfImprovement
        ExternalActivityType.MOBILITY -> Icons.Outlined.AccessibilityNew
        ExternalActivityType.DANCE -> Icons.Outlined.MusicNote
        ExternalActivityType.MARTIAL_ARTS -> Icons.Outlined.SportsMartialArts
        ExternalActivityType.RACKET -> Icons.Outlined.SportsTennis
        ExternalActivityType.TEAM_SPORT -> Icons.Outlined.SportsSoccer
        ExternalActivityType.WINTER_SPORT -> Icons.Outlined.DownhillSkiing
        ExternalActivityType.OTHER -> Icons.Outlined.Watch
    }

// A workout from another device in a list: activity icon, the app that
// recorded it ("Garmin Connect") and duration · distance · kcal · heart rate.
// Looks apart from the Apex training cards (no picture, round icon).
@Composable
fun ExternalActivityCard(activity: ExternalActivity, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .testTag("external-activity-row")
            .fillMaxWidth()
            .apexCard()
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActivityIcon(activity.type, 48)

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(DateFormats.date(activity.startedAt), style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold))
                Text(
                    activity.sourceName,
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = ApexColors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .background(ApexColors.secondaryLabel.copy(alpha = 0.12f), CircleShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Text(
                stringResource(activity.type.title),
                style = ApexText.subheadline.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                activity.summary,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = ApexColors.secondaryLabel,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun ActivityIcon(type: ExternalActivityType, size: Int) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .background(ApexColors.main.copy(alpha = 0.12f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(type.icon, contentDescription = null, tint = ApexColors.main, modifier = Modifier.size((size / 2).dp))
    }
}

// Small sheet with everything known about an activity. The client can remove
// their own from Apex (it stays in Health Connect); the coach only reads.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExternalActivitySheet(
    activity: ExternalActivity,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onDeleted: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var isDeleting by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ApexColors.groupedBackground
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ActivityIcon(activity.type, 56)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(activity.type.title), style = ApexText.title3, color = ApexColors.label)
                    Text(activity.sourceName, style = ApexText.subheadline, color = ApexColors.secondaryLabel)
                }
            }

            Column(modifier = Modifier.fillMaxWidth().apexCard().padding(horizontal = 16.dp)) {
                DetailRow(stringResource(R.string.date), DateFormats.date(activity.startedAt))
                DetailRow(
                    stringResource(R.string.external_activity_time),
                    "${DateFormats.time(activity.startedAt)} – ${DateFormats.time(activity.endedAt)}"
                )
                DetailRow(stringResource(R.string.external_activity_duration), ExternalActivity.durationText(activity.durationSeconds))
                activity.distanceText?.let { DetailRow(stringResource(R.string.external_activity_distance), it) }
                activity.activeEnergyKcal?.let { DetailRow(stringResource(R.string.external_activity_energy), "${Math.round(it)} kcal") }
                activity.avgHeartRate?.let { DetailRow(stringResource(R.string.external_activity_avg_hr), "$it bpm") }
                activity.maxHeartRate?.let { DetailRow(stringResource(R.string.external_activity_max_hr), "$it bpm", last = true) }
            }

            if (canDelete) {
                ApexDestructiveButton(stringResource(R.string.external_activity_remove), isLoading = isDeleting) {
                    isDeleting = true
                    scope.launch {
                        try {
                            ExternalActivity.delete(activity.id)
                            onDeleted(activity.id)
                            onDismiss()
                        } catch (e: Exception) {
                            showError(e)
                        } finally {
                            isDeleting = false
                        }
                    }
                }
                Text(stringResource(R.string.external_activity_remove_hint), style = ApexText.footnote, color = ApexColors.secondaryLabel)
            }
        }
    }
}

@Composable
private fun DetailRow(title: String, value: String, last: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = ApexText.subheadline, color = ApexColors.secondaryLabel, modifier = Modifier.weight(1f))
        Text(value, style = ApexText.subheadline.copy(fontWeight = FontWeight.SemiBold), color = ApexColors.label)
    }
    if (!last) HorizontalDivider(color = ApexColors.border)
}

// "Aktivnosti s drugih uređaja ovaj mjesec: 6 · 4 h 20 min".
@Composable
fun ExternalActivitiesMonthCard(activities: List<ExternalActivity>, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val (count, seconds) = ExternalActivity.monthTotals(activities)
    Row(
        modifier = modifier
            .testTag("external-activities-month")
            .fillMaxWidth()
            .apexCard()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Watch, contentDescription = null, tint = ApexColors.accent, modifier = Modifier.size(26.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ApexSectionTitle(stringResource(R.string.external_activities_month))
            Text("$count · ${ExternalActivity.durationText(seconds)}", style = ApexText.title3, color = ApexColors.label)
        }
    }
}

// "Poveži aktivnosti": asks Health Connect for workouts while they aren't allowed.
@Composable
fun ConnectActivitiesCard(modifier: Modifier = Modifier, onConnected: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    var isNeeded by remember { mutableStateOf(false) }
    var isConnecting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { isNeeded = HealthConnectWorkouts.needsPermission() }

    val permissions = rememberLauncherForActivityResult(HealthConnect.permissionContract()) { granted ->
        scope.launch {
            isConnecting = false
            if (HealthConnectWorkouts.exercisePermission in granted || HealthConnectWorkouts.isConnected()) {
                isNeeded = false
                onConnected()
            } else {
                ToastManager.show(R.string.health_not_allowed, ToastType.ERROR)
            }
        }
    }

    if (!isNeeded) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .apexCard()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(stringResource(R.string.external_activities_connect_hint), style = ApexText.footnote, color = ApexColors.secondaryLabel)
        ApexPrimaryButton(
            stringResource(R.string.external_activities_connect),
            modifier = Modifier.testTag("connect-activities"),
            icon = Icons.Outlined.Watch,
            isLoading = isConnecting
        ) {
            isConnecting = true
            permissions.launch(HealthConnectWorkouts.permissions)
        }
    }
}

// A client's activities from other devices, newest first: read-only for the
// coach (from client details), removable by the client.
class ExternalActivitiesScreen(
    private val clientId: String? = null,
    private val clientName: String = "",
    private val canDelete: Boolean = false
) : Screen() {

    private var activities by mutableStateOf<List<ExternalActivity>>(emptyList())
    private var isLoading by mutableStateOf(false)
    private var selected by mutableStateOf<ExternalActivity?>(null)

    @Composable
    override fun Content() {
        LaunchedEffect(Unit) { load() }

        ScrollScreen(
            topBar = { TopBar(title = clientName.ifBlank { stringResource(R.string.external_activities_title) }) },
            showLoading = isLoading && activities.isEmpty(),
            onRefresh = { load() }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp).padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (clientName.isNotBlank()) ApexLabel(clientName)
                    ApexTitle(stringResource(R.string.external_activities_title))
                }

                if (activities.isNotEmpty()) ExternalActivitiesMonthCard(activities)

                if (activities.isEmpty() && !isLoading) {
                    CardView {
                        EmptyStateView(Icons.Outlined.Watch, stringResource(R.string.external_activities_empty))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ShowMoreItems(activities) { activity ->
                            ExternalActivityCard(activity) { selected = activity }
                        }
                    }
                }
            }
        }

        selected?.let { activity ->
            ExternalActivitySheet(
                activity,
                canDelete = canDelete,
                onDismiss = { selected = null },
                onDeleted = { id -> activities = activities.filterNot { it.id == id } }
            )
        }
    }

    private suspend fun load() {
        isLoading = true
        try {
            activities = ExternalActivity.load(clientId)
        } catch (e: Exception) {
            showError(e)
        } finally {
            isLoading = false
        }
    }
}
