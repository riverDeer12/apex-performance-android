package software.rdd.apexperformance.core.util

import android.content.Context
import android.provider.Settings

// Google's test devices (Firebase Test Lab): Google Play runs every uploaded version
// on them for the pre-launch report, with a robot tapping through the app. The app
// then runs with demo data (DemoAPI.enableForTestLab), so the robot never changes
// real data, whatever account the Play Console gives it.
object TestLab {
    // Set by Test Lab on its devices, documented by Firebase.
    internal const val SETTING = "firebase.test.lab"

    fun isRunning(context: Context): Boolean =
        isTestLabValue(runCatching { Settings.System.getString(context.contentResolver, SETTING) }.getOrNull())

    internal fun isTestLabValue(value: String?): Boolean = value == "true"
}
