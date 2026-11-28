package software.rdd.apexperformance

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.core.util.AppTab
import software.rdd.apexperformance.core.util.NotificationRouter

class NotificationRouterTest {

    @After
    fun reset() {
        NotificationRouter.pendingTab = null
        NotificationRouter.opensPackage = false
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
