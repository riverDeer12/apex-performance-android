package software.rdd.apexperformance

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import software.rdd.apexperformance.core.AppEnvironment
import software.rdd.apexperformance.core.network.DemoAPI
import software.rdd.apexperformance.core.util.TestLab

// Google's test devices (pre-launch report) run with demo data: nothing they do
// reaches the API (21.12.2026: the robot saved trainings for real clients).
class TestLabDemoTest {

    private var reachedApi = false

    // The demo interceptor in front of a stand-in for the network.
    private val client = OkHttpClient.Builder()
        .addInterceptor(DemoAPI.DemoInterceptor())
        .addInterceptor { chain ->
            reachedApi = true
            okhttp3.Response.Builder()
                .request(chain.request())
                .protocol(okhttp3.Protocol.HTTP_1_1)
                .code(200)
                .message("API")
                .body("".toResponseBody())
                .build()
        }
        .build()

    private fun post(path: String, body: String): Int {
        val request = Request.Builder()
            .url(AppEnvironment.apiUrl(path))
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        return client.newCall(request).execute().use { it.code }
    }

    @After
    fun reset() {
        DemoAPI.isEnabled = false
        DemoAPI.coachByDefault = false
    }

    @Test
    fun onlyTheTestLabValueTurnsItOn() {
        assertTrue(TestLab.isTestLabValue("true"))
        assertFalse(TestLab.isTestLabValue(null))
        assertFalse(TestLab.isTestLabValue("false"))
        assertFalse(TestLab.isTestLabValue(""))
    }

    @Test
    fun onTestLabNothingReachesTheApi() {
        DemoAPI.enableForTestLab()

        assertEquals(200, post("authentication/login", """{"username":"superadmin","password":"x"}"""))
        // Whatever the demo answers, the save stays on the device.
        runCatching { post("trainings", """{"client":"00000000-0000-0000-0000-000000000001","name":"Test Template"}""") }

        assertFalse(reachedApi)
    }

    @Test
    fun otherwiseTheApiAnswers() {
        post("authentication/login", """{"username":"superadmin","password":"x"}""")

        assertTrue(reachedApi)
    }

    @Test
    fun theReviewAccountIsTheCoachOnTestLab() {
        // Screenshot tests: "coach" in the name is the coach, any other Ana.
        assertEquals(DemoAPI.Role.CLIENT, DemoAPI.loginRole("superadmin"))
        assertEquals(DemoAPI.Role.COACH, DemoAPI.loginRole("demo.coach"))

        DemoAPI.enableForTestLab()

        assertEquals(DemoAPI.Role.COACH, DemoAPI.loginRole("superadmin"))
        assertEquals(DemoAPI.Role.COACH, DemoAPI.loginRole("Demo Trener"))
        assertEquals(DemoAPI.Role.CLIENT, DemoAPI.loginRole("demo.client"))
    }
}
