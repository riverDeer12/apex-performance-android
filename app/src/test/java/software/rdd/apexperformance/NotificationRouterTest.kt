package software.rdd.apexperformance

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.core.util.AppTab
import software.rdd.apexperformance.core.util.NotificationRouter

class NotificationRouterTest {

    @After
    fun reset() {
        NotificationRouter.pendingTab = null
        NotificationRouter.opensPackage = false
        NotificationRouter.pendingConversationId = null
        NotificationRouter.pendingTrainingId = null
        NotificationRouter.pendingAppointmentId = null
        NotificationRouter.opensAppointmentRequests = false
    }

    // Push types the backend sends (PushNotificationTypes) and the tab each opens.
    @Test
    fun everyPushTypeOpensItsTab() {
        val expected = mapOf(
            "appointment_request" to AppTab.APPOINTMENT_REQUESTS,
            "appointment_updated" to AppTab.APPOINTMENTS,
            "appointment_reminder" to AppTab.APPOINTMENTS,
            "body_measurement" to AppTab.BODY_MEASUREMENTS,
            "client_goal" to AppTab.HOME,
            "monthly_review" to AppTab.HOME,
            "monthly_review_reminder" to AppTab.CLIENTS,
            "package_reminder" to AppTab.HOME,
            "training" to AppTab.TRAININGS,
            "training_end_reminder" to AppTab.TRAININGS,
            "chat_message" to AppTab.CHAT
        )
        for ((type, tab) in expected) {
            NotificationRouter.pendingTab = null
            NotificationRouter.handle(type)
            assertEquals(type, tab, NotificationRouter.pendingTab)
        }
    }

    @Test
    fun trainingPushesOpenTheirTraining() {
        NotificationRouter.handle("training_end_reminder", trainingId = "training-7")

        assertEquals("training-7", NotificationRouter.pendingTrainingId)
        assertNull(NotificationRouter.pendingConversationId)
    }

    @Test
    fun chatPushOpensItsConversation() {
        NotificationRouter.handle("chat_message", conversationId = "3f2b8c1e-9a4d-4e7f-b0c2-5d6e7f8a9b0c")

        assertEquals("3f2b8c1e-9a4d-4e7f-b0c2-5d6e7f8a9b0c", NotificationRouter.pendingConversationId)
        assertEquals(AppTab.CHAT, NotificationRouter.pendingTab)
    }

    @Test
    fun chatPushWithAnIdThatIsNotAGuidOnlyOpensTheChatTab() {
        listOf(
            "../../appointments/cancel/3f2b8c1e-9a4d-4e7f-b0c2-5d6e7f8a9b0c?",
            "3f2b8c1e-9a4d-4e7f-b0c2-5d6e7f8a9b0c/../x",
            "3f2b8c1e-9a4d-4e7f-b0c2-5d6e7f8a9b0c\n",
            "1-1-1-1-1",
            ""
        ).forEach { id ->
            NotificationRouter.pendingTab = null
            NotificationRouter.handle("chat_message", conversationId = id)

            assertNull(id, NotificationRouter.pendingConversationId)
            assertEquals(AppTab.CHAT, NotificationRouter.pendingTab)
        }
    }

    @Test
    fun guidsAreRecognizedInEitherCase() {
        assertTrue(NotificationRouter.isGuid("DE300000-0008-4000-8000-000000000001"))
        assertTrue(NotificationRouter.isGuid("de300000-0008-4000-8000-000000000001"))
        assertFalse(NotificationRouter.isGuid("de300000000840008000000000000001"))
    }

    @Test
    fun appointmentReminderOpensItsAppointment() {
        NotificationRouter.handle("appointment_reminder", appointmentId = "appointment-5")

        assertEquals(AppTab.APPOINTMENTS, NotificationRouter.pendingTab)
        assertEquals("appointment-5", NotificationRouter.pendingAppointmentId)
    }

    @Test
    fun packageReminderOpensThePackageOnHome() {
        NotificationRouter.handle("package_reminder")

        assertEquals(AppTab.HOME, NotificationRouter.pendingTab)
        assertTrue(NotificationRouter.opensPackage)
    }

    @Test
    fun otherHomeNotificationsDontOpenThePackage() {
        NotificationRouter.handle("monthly_review")

        assertEquals(AppTab.HOME, NotificationRouter.pendingTab)
        assertFalse(NotificationRouter.opensPackage)
    }
}
