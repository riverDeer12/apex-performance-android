package software.rdd.apexperformance

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import software.rdd.apexperformance.core.auth.AuthManager
import software.rdd.apexperformance.core.health.HealthConnectWorkouts
import software.rdd.apexperformance.core.network.OfflineTrainingQueue
import software.rdd.apexperformance.core.network.PushTokenService
import software.rdd.apexperformance.core.util.AppLanguage
import software.rdd.apexperformance.core.util.AppUpdateChecker
import software.rdd.apexperformance.core.util.NotificationRouter
import software.rdd.apexperformance.ui.home.ClientLockGate
import software.rdd.apexperformance.ui.home.CooperationRulesGate
import software.rdd.apexperformance.ui.home.NotificationInbox
import software.rdd.apexperformance.ui.AppRoot

class MainActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    // Google Play's update screen (AppUpdateChecker).
    val updateLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        // System bars follow the appearance picked in the app, see setDarkSystemBars.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Same as iOS, notification permission is asked on the first launch.
        if (savedInstanceState == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (savedInstanceState == null) handleNotificationTap(intent)

        setContent { AppRoot() }
    }

    // The language picked in the app (AppLanguage).
    override fun attachBaseContext(newBase: Context) {
        val language = AppLanguage.selected(newBase)
        super.attachBaseContext(AppLanguage.wrap(newBase))
        // Changed in the system settings (Android 13+): texts outside of
        // composables and pushes follow it too.
        if (AppLanguage.selected(newBase) != language) {
            ApexApp.applyLanguage()
            PushTokenService.registerCurrentToken()
        }
    }

    // Light or dark status and navigation bar icons for the app's appearance.
    fun setDarkSystemBars(isDark: Boolean) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (isDark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    override fun onResume() {
        super.onResume()
        // A token can expire while the app is in the background.
        AuthManager.checkSession()
        // Notifications may have come while the app was in the background.
        NotificationInbox.refreshCountLater()
        // A new version of the cooperation rules can come any time.
        CooperationRulesGate.checkLater()
        // The credits can be topped up or used up any time.
        ClientLockGate.checkLater()
        // Newer version on Google Play.
        AppUpdateChecker.check(this, updateLauncher)
        // Training saves made without a connection.
        OfflineTrainingQueue.syncLater()
        // Workouts from other apps in Health Connect (clients only, once allowed).
        HealthConnectWorkouts.syncLater()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotificationTap(intent)
    }

    // Tapped push notifications carry their "type" in the intent extras, both
    // when shown by the system (app in background) and by ApexMessagingService.
    private fun handleNotificationTap(intent: Intent?) {
        val type = intent?.getStringExtra(EXTRA_NOTIFICATION_TYPE) ?: return
        val conversationId = intent.getStringExtra(EXTRA_CONVERSATION_ID)
        val trainingId = intent.getStringExtra(EXTRA_TRAINING_ID)
        val appointmentId = intent.getStringExtra(EXTRA_APPOINTMENT_ID)
        intent.removeExtra(EXTRA_NOTIFICATION_TYPE)
        intent.removeExtra(EXTRA_CONVERSATION_ID)
        intent.removeExtra(EXTRA_TRAINING_ID)
        intent.removeExtra(EXTRA_APPOINTMENT_ID)
        NotificationRouter.handle(type, conversationId, trainingId, appointmentId)
    }

    companion object {
        const val EXTRA_NOTIFICATION_TYPE = "type"
        // Chat message pushes open their conversation.
        const val EXTRA_CONVERSATION_ID = "conversationId"
        // Training pushes open their training.
        const val EXTRA_TRAINING_ID = "trainingId"
        // The appointment reminder opens its appointment.
        const val EXTRA_APPOINTMENT_ID = "appointmentId"
    }
}
