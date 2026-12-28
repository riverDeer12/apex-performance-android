package software.rdd.apexperformance

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.printToLog
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import software.rdd.apexperformance.core.auth.AuthManager
import software.rdd.apexperformance.core.network.DemoAPI
import software.rdd.apexperformance.core.util.AppLanguage
import java.io.File
import java.util.Locale

// Accessibility audit (audit branch only, not merged): the user manual's screens with the demo
// data, each in a variant chosen by the "variant" argument: normal, font (font scale 2.0) or dark
// (system dark mode). For every screen it saves a screenshot and checks the semantics tree:
// clickable nodes without a label for TalkBack and touch targets under 48 dp.
// Results: <external files>/a11y-audit/<variant>/NN_name.png and findings.txt.
// Run by .github/workflows/a11y-audit.yml.
@RunWith(AndroidJUnit4::class)
class AccessibilityAudit {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context: Context get() = instrumentation.targetContext

    private val language = "hr"
    private val variant: String get() = InstrumentationRegistry.getArguments().getString("variant") ?: "normal"
    private val findings = mutableListOf<String>()
    private val failed = mutableListOf<String>()

    @Test
    fun takeScreenshots() {
        DemoAPI.isEnabled = true
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit().putString("appLanguage", language).commit()
        instrumentation.runOnMainSync { ApexApp.applyLanguage() }
        shell(if (variant == "font") "settings put system font_scale 2.0" else "settings put system font_scale 1.0")
        shell(if (variant == "dark") "cmd uimode night yes" else "cmd uimode night no")
        Thread.sleep(1500)

        // Getting started
        screen(1, "login", role = null) { waitForTag("login-language") }
        screen(2, "forgot_password", role = null) { clickText(R.string.forgot_password) }

        // Client: Ana Kovač
        val client = DemoAPI.Role.CLIENT
        screen(10, "client_home", client) { waitForTag("next-appointment") }
        screen(11, "my_package", client) { clickText(R.string.my_package) }
        screen(12, "book_appointment", client) { click("book-appointment-button") }
        screen(13, "client_appointments", client) { clickTab("appointments", "appointment_requests") }
        screen(14, "client_trainings", client) { click("tab-trainings"); waitForTag("training-row") }
        screen(15, "training_details", client) {
            click("tab-trainings")
            click("training-row")
            waitForTag("exercise-card")
        }
        screen(16, "body_progress", client) {
            click("progress-row")
            waitForTag("body-mass-value")
        }
        screen(17, "training_progress", client) {
            click("progress-row")
            // Progress hands its loaded trainings on: opened before they are there, it has none.
            waitForTag("body-mass-value")
            waitForTag("monthly-review")
            node("training-progress-row").performScrollTo().performClick()
            waitForTag("muscle-groups-chart")
        }
        screen(18, "exercise_library", client) {
            clickText(R.string.exercise_library, R.string.mobility_and_stretching)
            waitForTag("workout-row")
        }
        screen(19, "chats", client) { click("chat-button"); waitForTag("chat-row") }
        screen(20, "chat", client) {
            click("chat-button")
            click("chat-row")
            waitForTag("chat-image")
        }
        screen(21, "notifications", client) { click("notifications-bell") }
        screen(22, "profile", client) { click("tab-profile"); waitForText(R.string.my_profile) }

        // Coach: Luka Marić
        val coach = DemoAPI.Role.COACH
        screen(30, "coach_appointments", coach) { waitForTag("appointment-request-row") }
        screen(31, "appointment_requests", coach) { clickText(R.string.appointment_requests) }
        screen(32, "new_appointment", coach) { clickText(R.string.new_appointment) }
        screen(33, "coach_trainings", coach) { click("tab-trainings"); waitForText(R.string.training_templates) }
        screen(34, "new_training", coach) {
            click("tab-trainings")
            clickText(R.string.new_training)
            clickLiteral(DemoAPI.clients[0].fullName)
            waitForText(R.string.add_exercise)
        }
        screen(35, "training_templates", coach) {
            click("tab-trainings")
            clickText(R.string.training_templates)
        }
        screen(36, "workouts", coach) { click("tab-workouts"); waitForTag("workout-row") }
        screen(37, "clients", coach) { click("tab-clients"); waitForTag("client-row") }
        screen(38, "client_details", coach) {
            click("tab-clients")
            waitForTag("client-row")
            compose.onAllNodes(
                hasTestTag("client-row") and hasAnyDescendant(hasText(DemoAPI.clients[0].fullName, substring = true)),
                useUnmergedTree = true
            )[0].performClick()
            waitForTag("client-training-progress")
        }
        screen(39, "new_client", coach) { click("tab-clients"); clickText(R.string.new_client) }

        writeFindings()
        shell("settings put system font_scale 1.0")
        shell("cmd uimode night no")
        if (failed.isNotEmpty()) Log.e(TAG, "Not taken: ${failed.joinToString()}")
    }

    private fun shell(command: String) {
        instrumentation.uiAutomation.executeShellCommand(command).close()
    }

    // Every clickable node of every window (dialogs are separate roots), in the merged tree
    // TalkBack reads: it needs a label (text or content description) and a 48 dp touch target.
    private fun audit(name: String) {
        val density = context.resources.displayMetrics.density
        val roots = compose.onAllNodes(isRoot(), useUnmergedTree = false).fetchSemanticsNodes()
        fun visit(node: SemanticsNode) {
            val clickable = node.config.contains(SemanticsActions.OnClick)
            if (clickable && !node.config.contains(SemanticsProperties.Disabled)) {
                val label = listOfNotNull(
                    node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" "),
                    node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text },
                    node.config.getOrNull(SemanticsProperties.EditableText)?.text,
                    node.config.getOrNull(SemanticsActions.OnClick)?.label
                ).joinToString(" ").trim()
                val tag = node.config.getOrNull(SemanticsProperties.TestTag) ?: ""
                val bounds = node.touchBoundsInRoot
                val w = bounds.width / density
                val h = bounds.height / density
                val where = "${bounds.left.toInt()},${bounds.top.toInt()}"
                if (label.isEmpty()) findings += "$variant\t$name\tno-label\ttag=$tag at=$where size=${w.toInt()}x${h.toInt()}dp"
                if (w > 0 && h > 0 && (w < 47.5f || h < 47.5f)) findings += "$variant\t$name\ttarget<48dp\t\"${label.take(40)}\" tag=$tag size=${w.toInt()}x${h.toInt()}dp at=$where"
            }
            node.children.forEach(::visit)
        }
        roots.forEach(::visit)
    }

    private fun writeFindings() {
        val directory = File(context.getExternalFilesDir(null), "a11y-audit/$variant").apply { mkdirs() }
        File(directory, "findings.txt").writeText(findings.joinToString("\n") + "\n")
        Log.i(TAG, "${findings.size} findings")
    }

    @After
    fun tearDown() {
        DemoAPI.isEnabled = false
        instrumentation.runOnMainSync { AuthManager.logout() }
    }

    // MARK: - Helpers

    // Opens the app (logged in with the role, or logged out), runs the steps
    // and takes the screenshot; a failure is noted and the next screen goes on.
    private fun screen(number: Int, name: String, role: DemoAPI.Role?, steps: () -> Unit) {
        instrumentation.runOnMainSync {
            AuthManager.logout()
            if (role != null) AuthManager.login(DemoAPI.token(role))
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            try {
                compose.waitUntil(TIMEOUT) {
                    compose.onAllNodes(hasTestTag("splash"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
                }
                if (role != null) waitForTag("tab-${if (role == DemoAPI.Role.CLIENT) "home" else "profile"}")
                steps()
                Thread.sleep(SETTLE_MILLIS * 2)
                runCatching { audit(name) }.onFailure { Log.e(TAG, "audit $name failed", it) }
                capture(number, name)
            } catch (e: Throwable) {
                // What was on screen, while the app is still open.
                Log.e(TAG, "$name failed", e)
                runCatching { capture(0, "failed_$name") }
                runCatching {
                    val roots = compose.onAllNodes(isRoot(), useUnmergedTree = true)
                    for (index in roots.fetchSemanticsNodes().indices) roots[index].printToLog(TAG)
                }
                failed += name
            }
        }
    }

    // In the app's language (the test's own context has the device's).
    private fun text(@StringRes id: Int): String = AppLanguage.wrap(context).getString(id)

    private fun matching(matcher: SemanticsMatcher) =
        compose.onAllNodes(matcher, useUnmergedTree = true)

    private fun waitFor(what: String, matcher: SemanticsMatcher) {
        try {
            compose.waitUntil(TIMEOUT) { matching(matcher).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: Throwable) {
            throw AssertionError("\"$what\" not shown", e)
        }
    }

    private fun waitForTag(tag: String) = waitFor(tag, hasTestTag(tag))

    private fun waitForText(@StringRes id: Int) = text(id).let { waitFor(it, textOrDescription(it)) }

    // Section titles are shown in capitals.
    private fun textOrDescription(value: String) =
        hasText(value, ignoreCase = true) or hasContentDescription(value, ignoreCase = true)

    private fun node(tag: String): SemanticsNodeInteraction {
        waitForTag(tag)
        return matching(hasTestTag(tag))[0]
    }

    private fun clickNode(node: SemanticsNodeInteraction) {
        runCatching { node.performScrollTo() }
        node.performClick()
        compose.waitForIdle()
    }

    private fun click(tag: String) = clickNode(node(tag))

    // The first of the texts that is shown: a label, a button or an icon's description.
    private fun clickText(@StringRes vararg ids: Int) {
        val values = ids.map { text(it) }
        val matcher = values.map(::textOrDescription).reduce { a, b -> a or b }
        waitFor(values.joinToString(" / "), matcher)
        clickNode(matching(matcher)[0])
    }

    private fun clickLiteral(text: String) {
        val matcher = hasText(text, substring = true)
        waitFor(text, matcher)
        clickNode(matching(matcher)[0])
    }

    // Clients have the appointments tab or, by their plan, the requests tab.
    private fun clickTab(vararg names: String) {
        val matcher = names.map { hasTestTag("tab-$it") }.reduce { a, b -> a or b }
        waitFor(names.joinToString(" / "), matcher)
        clickNode(matching(matcher)[0])
    }

    private fun capture(number: Int, name: String) {
        compose.waitForIdle()
        instrumentation.waitForIdleSync()
        Thread.sleep(SETTLE_MILLIS)
        var bitmap = instrumentation.uiAutomation.takeScreenshot()
        var attempt = 0
        while ((bitmap == null || bitmap.isBlank()) && attempt < 20) {
            Thread.sleep(SETTLE_MILLIS)
            compose.waitForIdle()
            bitmap = instrumentation.uiAutomation.takeScreenshot()
            attempt++
        }
        if (bitmap == null || (bitmap.isBlank() && number > 0)) throw AssertionError("blank screenshot for $name")
        val picture = bitmap.forManual()
        val directory = File(context.getExternalFilesDir(null), "a11y-audit/$variant").apply { mkdirs() }
        val file = File(directory, String.format(Locale.ROOT, "%02d_%s.png", number, name))
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i(TAG, "Saved ${file.absolutePath} (${picture.width}×${picture.height})")
    }

    // Without the status bar (the emulator's clock, icons and notifications
    // aren't the app's) and half size, enough for the manual and lighter in git.
    private fun Bitmap.forManual(): Bitmap {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        val top = if (id > 0) context.resources.getDimensionPixelSize(id) else 0
        val cropped = Bitmap.createBitmap(this, 0, top, width, height - top)
        return Bitmap.createScaledBitmap(cropped, width / 2, cropped.height / 2, true)
    }

    private fun Bitmap.isBlank(): Boolean {
        val first = getPixel(width / 2, height / 2)
        for (x in 1..9) for (y in 1..9) {
            if (getPixel(width * x / 10, height * y / 10) != first) return false
        }
        return true
    }

    private companion object {
        const val TAG = "AccessibilityAudit"
        const val TIMEOUT = 20_000L
        const val SETTLE_MILLIS = 400L
    }
}
