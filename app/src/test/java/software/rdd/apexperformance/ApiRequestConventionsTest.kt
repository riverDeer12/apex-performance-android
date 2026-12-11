package software.rdd.apexperformance

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// Actions that change data go to the API by POST, never GET: a GET may be repeated
// (retries, prefetching), and the API keeps GET for these only for old app versions.
class ApiRequestConventionsTest {

    // Unit tests run in the module folder; the project folder works too.
    private val sources: File = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }

    // Paths of the API's actions, as the app builds them.
    private val actions = Regex(
        """requestData\("(appointments/(\${'$'}action|approve|decline|cancel|progress)/""" +
            """|appointment-requests/(\${'$'}action|approve|decline|join)/""" +
            """|recurring-appointments/generate-next-week)[^)]*\)"""
    )

    @Test
    fun actionsThatChangeDataArePosts() {
        val calls = sources.walk().filter { it.extension == "kt" }
            .flatMap { file -> actions.findAll(file.readText()).map { file.name to it.value } }
            .toList()

        assertTrue("no calls found, the pattern is out of date", calls.size >= 6)
        val gets = calls.filter { (_, call) -> "HttpMethod.POST" !in call }
        assertTrue("Sent by GET: ${gets.joinToString()}", gets.isEmpty())
    }
}
