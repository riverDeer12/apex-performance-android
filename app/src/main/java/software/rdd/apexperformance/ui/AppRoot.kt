package software.rdd.apexperformance.ui

import androidx.compose.ui.platform.testTag
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import software.rdd.apexperformance.MainActivity
import software.rdd.apexperformance.R
import software.rdd.apexperformance.core.network.PushTokenService
import software.rdd.apexperformance.core.network.OfflineTrainingQueue
import software.rdd.apexperformance.ui.components.OfflineTrainingBanner
import software.rdd.apexperformance.core.auth.AuthManager
import software.rdd.apexperformance.core.navigation.Navigator
import software.rdd.apexperformance.core.navigation.NavigatorHost
import software.rdd.apexperformance.core.navigation.Screen
import software.rdd.apexperformance.core.util.AppTab
import software.rdd.apexperformance.core.util.AppUpdateChecker
import software.rdd.apexperformance.core.util.NotificationRouter
import software.rdd.apexperformance.core.util.Permissions
import software.rdd.apexperformance.core.util.Roles
import software.rdd.apexperformance.core.util.ToastManager
import software.rdd.apexperformance.ui.appointments.AppointmentRequestsScreen
import software.rdd.apexperformance.ui.appointments.AppointmentsScreen
import software.rdd.apexperformance.core.network.ChatStore
import software.rdd.apexperformance.ui.bodymeasurements.ClientProgressScreen
import software.rdd.apexperformance.ui.chat.ChatTopBarButton
import software.rdd.apexperformance.ui.components.LocalChatButton
import software.rdd.apexperformance.ui.components.LocalNotificationBell
import software.rdd.apexperformance.ui.home.NotificationBell
import software.rdd.apexperformance.ui.home.ClientLockGate
import software.rdd.apexperformance.ui.home.ClientLockedScreen
import software.rdd.apexperformance.ui.home.CooperationRulesGate
import software.rdd.apexperformance.ui.home.CooperationRulesPopup
import software.rdd.apexperformance.ui.home.NotificationInbox
import software.rdd.apexperformance.ui.chat.ChatListScreen
import software.rdd.apexperformance.ui.clients.ClientsScreen
import software.rdd.apexperformance.ui.components.ConfirmDialog
import software.rdd.apexperformance.ui.components.ProfilePictureStore
import software.rdd.apexperformance.ui.components.SplashOverlay
import software.rdd.apexperformance.ui.components.ToastView
import software.rdd.apexperformance.ui.home.ClientHomeScreen
import software.rdd.apexperformance.ui.login.LoginScreen
import software.rdd.apexperformance.ui.profile.UserProfileScreen
import software.rdd.apexperformance.ui.theme.ApexColors
import software.rdd.apexperformance.ui.theme.ApexTheme
import software.rdd.apexperformance.ui.trainings.CompletedTrainingsScreen
import software.rdd.apexperformance.ui.trainings.StaffTrainingsScreen
import software.rdd.apexperformance.ui.workouts.WorkoutsScreen

@Composable
fun AppRoot() {
    // Animated splash shown over the app right after launch.
    var showSplash by rememberSaveable { mutableStateOf(true) }

    ApexTheme {
        val activity = LocalContext.current as? MainActivity
        val isDark = ApexColors.isDark
        LaunchedEffect(isDark) { activity?.setDarkSystemBars(isDark) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ApexColors.groupedBackground)
        ) {
            if (AuthManager.isAuthenticated) {
                HomeView()
            } else {
                LoginScreen()
            }

            val toast = ToastManager.toast
            AnimatedVisibility(
                visible = toast != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 60.dp)
            ) {
                // Keeps showing the last toast while it slides out.
                var shown by androidx.compose.runtime.remember { mutableStateOf(toast) }
                if (toast != null) shown = toast
                shown?.let { ToastView(it) }
            }

            if (showSplash) {
                SplashOverlay { showSplash = false }
            }

            // Newer version on Google Play, once per launch, like on iOS.
            if (!showSplash) {
                AppUpdateChecker.available?.let { info ->
                    ConfirmDialog(
                        title = stringResource(R.string.update_available_title),
                        message = stringResource(R.string.update_available_message_play),
                        confirmText = stringResource(R.string.update),
                        dismissText = stringResource(R.string.later),
                        destructive = false,
                        onConfirm = { activity?.let { AppUpdateChecker.start(it, info, it.updateLauncher) } },
                        onDismiss = { AppUpdateChecker.dismiss() }
                    )
                }
            }
        }
    }
}

// Tabs and their navigation stacks for the logged-in user. Kept in a
// ViewModel so they survive rotation; a new login starts fresh.
class HomeViewModel : ViewModel() {
    private var token: String? = null
    var state: HomeState? = null
        private set

    fun stateFor(token: String?): HomeState {
        val current = state
        if (current != null && this.token == token) return current
        current?.dispose()
        this.token = token
        return HomeState().also { state = it }
    }

    override fun onCleared() {
        state?.dispose()
    }
}

class HomeState {
    private val allTabs: List<AppTab> = availableTabs()

    // A client whose package is used up (ClientLockGate) has only home,
    // which says so, and the profile.
    private val isLocked: Boolean
        get() = ClientLockGate.isLocked && AuthManager.hasRole(Roles.CLIENT)

    val tabs: List<AppTab>
        get() = if (isLocked) listOf(AppTab.HOME, AppTab.PROFILE) else allTabs
    var selectedTab by mutableStateOf(allTabs.first())

    // Chat is between coaches and their clients. It opens over the tabs
    // from a button in the top bar, with its own stack. A locked client has none.
    val canChat: Boolean
        get() = (AuthManager.hasRole(Roles.CLIENT) && !isLocked) || AuthManager.hasRole(Roles.COACH)

    // The bell is in the top bars of clients and of staff with appointments.
    val showsNotificationBell: Boolean
        get() = (AuthManager.hasRole(Roles.CLIENT) && !isLocked) || AppTab.APPOINTMENTS in tabs
    var showsChat by mutableStateOf(false)
    private var chatNavigatorOrNull: Navigator? = null
    val chatNavigator: Navigator
        get() = chatNavigatorOrNull ?: Navigator(ChatListScreen(onClose = ::closeChat)).also { chatNavigatorOrNull = it }

    fun closeChat() {
        chatNavigatorOrNull?.popToRoot()
        showsChat = false
    }

    private val navigators = mutableMapOf<AppTab, Navigator>()

    fun navigator(tab: AppTab): Navigator = navigators.getOrPut(tab) { Navigator(rootScreen(tab)) }

    // A tab tapped in the tab bar (or opened from home's shortcuts) shows its
    // first screen, also when it was left on a pushed one, as does tapping the
    // open tab again. Notifications open their screen with openPendingTab.
    // A form with changes not saved yet (e.g. a training being written) is
    // kept, so a look at another tab doesn't lose it.
    fun select(tab: AppTab) {
        navigators[tab]?.let { navigator ->
            if (navigator.stack.none { it.hasUnsavedChanges }) navigator.popToRoot()
        }
        selectedTab = tab
    }

    // Home is the locked screen or the client's home: its stack starts again,
    // chat closes and home opens.
    fun onLockChanged() {
        navigators.remove(AppTab.HOME)?.disposeAll()
        if (isLocked) {
            closeChat()
            selectedTab = AppTab.HOME
        } else if (selectedTab !in tabs) {
            selectedTab = tabs.first()
        }
    }

    fun openPendingTab() {
        var tab = NotificationRouter.pendingTab ?: return
        NotificationRouter.pendingTab = null
        if (tab == AppTab.CHAT) {
            // Chat isn't a tab, it opens over the current one.
            if (canChat) showsChat = true
            return
        }
        when {
            tab == AppTab.BODY_MEASUREMENTS -> {
                // Clients see measurements in progress on home,
                // coaches through their clients list.
                if (AppTab.HOME in tabs) {
                    tab = AppTab.HOME
                    val home = navigator(AppTab.HOME)
                    home.popToRoot()
                    home.push(ClientProgressScreen())
                } else {
                    tab = AppTab.CLIENTS
                }
            }
            // The appointment reminder opens the appointment from the appointments
            // tab's first screen; clients without that tab get home.
            tab == AppTab.APPOINTMENTS && NotificationRouter.pendingAppointmentId != null -> {
                if (tab in tabs) {
                    navigator(AppTab.APPOINTMENTS).popToRoot()
                } else {
                    NotificationRouter.pendingAppointmentId = null
                    tab = AppTab.HOME
                }
            }
            // The package reminder opens the package from home's first screen.
            tab == AppTab.HOME && NotificationRouter.opensPackage -> {
                if (tab in tabs) {
                    navigator(AppTab.HOME).popToRoot()
                } else {
                    // Only clients have a package (and home).
                    NotificationRouter.opensPackage = false
                }
            }
            // Requests open from appointments when there is no requests tab.
            tab == AppTab.APPOINTMENT_REQUESTS && tab !in tabs -> {
                tab = AppTab.APPOINTMENTS
                NotificationRouter.opensAppointmentRequests = true
            }
        }
        if (tab in tabs) selectedTab = tab
    }

    fun dispose() {
        navigators.values.forEach { it.disposeAll() }
        chatNavigatorOrNull?.disposeAll()
    }

    private fun rootScreen(tab: AppTab): Screen = when (tab) {
        AppTab.HOME -> if (isLocked) ClientLockedScreen(openProfile = { select(AppTab.PROFILE) })
            else ClientHomeScreen(openTab = ::select)
        AppTab.APPOINTMENTS -> AppointmentsScreen()
        AppTab.APPOINTMENT_REQUESTS -> AppointmentRequestsScreen()
        AppTab.WORKOUTS -> WorkoutsScreen()
        AppTab.CLIENTS -> ClientsScreen()
        // Clients see their measurements in progress on home.
        AppTab.BODY_MEASUREMENTS, AppTab.PROFILE -> UserProfileScreen()
        AppTab.TRAININGS -> if (AuthManager.hasRole(Roles.CLIENT)) CompletedTrainingsScreen() else StaffTrainingsScreen()
        AppTab.CHAT -> ChatListScreen()
    }

    private companion object {
        fun availableTabs(): List<AppTab> {
            val isClient = AuthManager.hasRole(Roles.CLIENT)
            val canGetAppointments = AuthManager.hasPermission(Permissions.CAN_GET_APPOINTMENTS)
            return buildList {
                if (isClient) {
                    // Clients: home, appointments, trainings and profile. Sent requests
                    // open from appointments, body measurements from home (progress).
                    add(AppTab.HOME)
                    add(if (canGetAppointments) AppTab.APPOINTMENTS else AppTab.APPOINTMENT_REQUESTS)
                    add(AppTab.TRAININGS)
                } else if (AuthManager.isStaff) {
                    // Five tabs fit the tab bar, so requests open from appointments
                    // when there are both, as for clients.
                    if (canGetAppointments) {
                        add(AppTab.APPOINTMENTS)
                    } else if (AuthManager.hasPermission(Permissions.CAN_GET_APPOINTMENT_REQUESTS)) {
                        add(AppTab.APPOINTMENT_REQUESTS)
                    }
                    // Role-based like the web: coaches and administrators manage
                    // trainings (with templates and records) and workouts.
                    add(AppTab.TRAININGS)
                    add(AppTab.WORKOUTS)
                    add(AppTab.CLIENTS)
                }
                add(AppTab.PROFILE)
            }
        }
    }
}

@Composable
private fun HomeView() {
    val viewModel: HomeViewModel = viewModel()
    val state = viewModel.stateFor(AuthManager.token)

    LaunchedEffect(state, NotificationRouter.pendingTab) {
        state.openPendingTab()
    }

    // Package used up or credits topped up.
    var lockSeen by androidx.compose.runtime.remember(state) { mutableStateOf(false) }
    LaunchedEffect(state, ClientLockGate.isLocked) {
        if (lockSeen || ClientLockGate.isLocked) {
            state.onLockChanged()
            if (ClientLockGate.isLocked) ChatStore.stop() else if (state.canChat) ChatStore.start()
        }
        lockSeen = true
    }

    // Chat is between coaches and their clients; the hub keeps the
    // unread badge fresh while logged in.
    androidx.compose.runtime.DisposableEffect(state) {
        if (state.canChat) ChatStore.start()
        onDispose {
            ChatStore.stop()
            NotificationInbox.reset()
            CooperationRulesGate.reset()
            ClientLockGate.reset()
        }
    }

    // Clients on private coaching accept the cooperation rules first.
    LaunchedEffect(state) {
        CooperationRulesGate.checkLater()
        // Package used up: only home (saying so) and the profile.
        ClientLockGate.checkLater()
        // Training saves made offline, e.g. before the session expired.
        OfflineTrainingQueue.syncLater()
    }

    // Small profile picture on the profile tab.
    LaunchedEffect(state) {
        ProfilePictureStore.image = null
        ProfilePictureStore.refresh()
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) {
            // Each tab keeps its own stack, like a NavigationStack per tab on iOS.
            // Chat and the notifications open from round buttons in the top bar
            // of every screen of the tabs (TopBar).
            val chatButton: (@Composable () -> Unit)? = if (state.canChat) {
                {
                    ChatTopBarButton(
                        unreadCount = ChatStore.unreadCount,
                        modifier = Modifier.testTag("chat-button"),
                        onClick = { state.showsChat = true }
                    )
                }
            } else null
            val notificationBell: (@Composable () -> Unit)? =
                if (state.showsNotificationBell) ({ NotificationBell() }) else null
            CompositionLocalProvider(
                LocalChatButton provides chatButton,
                LocalNotificationBell provides notificationBell
            ) {
                androidx.compose.runtime.key(state.selectedTab) {
                    NavigatorHost(state.navigator(state.selectedTab))
                }
            }
        }

        // Training saves waiting for the connection.
        OfflineTrainingBanner()

        HorizontalDivider(thickness = 0.5.dp, color = ApexColors.separator)
        NavigationBar(containerColor = ApexColors.card, tonalElevation = 0.dp) {
            state.tabs.forEach { tab ->
                val (icon, label) = tab.iconAndLabel()
                NavigationBarItem(
                    modifier = Modifier.testTag("tab-${tab.name.lowercase()}"),
                    selected = tab == state.selectedTab,
                    onClick = { state.select(tab) },
                    icon = {
                        val picture = ProfilePictureStore.image
                        if (tab == AppTab.PROFILE && picture != null) {
                            Image(
                                picture,
                                contentDescription = label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Icon(icon, contentDescription = label)
                        }
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ApexColors.accent,
                        unselectedIconColor = ApexColors.gray,
                        indicatorColor = ApexColors.accent.copy(alpha = 0.14f)
                    )
                )
            }
        }
    }

        if (state.showsChat) {
            Box(modifier = Modifier.fillMaxSize().background(ApexColors.groupedBackground)) {
                androidx.activity.compose.BackHandler(enabled = !state.chatNavigator.canPop) { state.closeChat() }
                NavigatorHost(state.chatNavigator)
            }
        }

        // Over everything, also the chat: accepting or logging out are the only ways out.
        CooperationRulesGate.pending?.let { rules ->
            CooperationRulesPopup(
                rules = rules,
                onAccepted = { CooperationRulesGate.reset() },
                onLogout = {
                    CooperationRulesGate.reset()
                    PushTokenService.unregister()
                    AuthManager.logout()
                }
            )
        }
    }
}

@Composable
private fun AppTab.iconAndLabel(): Pair<ImageVector, String> = when (this) {
    AppTab.HOME -> Icons.Outlined.Home to stringResource(R.string.tab_home)
    AppTab.APPOINTMENTS -> Icons.Outlined.CalendarMonth to stringResource(R.string.tab_appointments)
    AppTab.APPOINTMENT_REQUESTS -> Icons.Outlined.PendingActions to stringResource(R.string.tab_requests)
    AppTab.WORKOUTS -> Icons.Filled.FitnessCenter to stringResource(R.string.tab_workouts)
    AppTab.CLIENTS -> Icons.Outlined.Groups to stringResource(R.string.tab_clients)
    AppTab.BODY_MEASUREMENTS -> Icons.Outlined.Straighten to stringResource(R.string.body_measurements)
    AppTab.TRAININGS -> (if (AuthManager.hasRole(Roles.CLIENT)) Icons.Outlined.FitnessCenter else Icons.AutoMirrored.Outlined.Assignment) to
        stringResource(R.string.tab_trainings)
    AppTab.CHAT -> Icons.AutoMirrored.Outlined.Chat to stringResource(R.string.tab_chat)
    AppTab.PROFILE -> Icons.Outlined.Person to stringResource(R.string.tab_profile)
}
