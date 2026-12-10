package software.rdd.apexperformance.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import software.rdd.apexperformance.R
import software.rdd.apexperformance.core.util.AppStrings
import software.rdd.apexperformance.core.util.StringProvider
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

// API errors come as codes (e.g. "1102"), translated the same way the iOS
// app does it through the string catalog. Tests pass their own strings.
fun mapError(error: Throwable, strings: StringProvider = AppStrings): String {
    return when (error) {
        is UnknownHostException -> strings.string(R.string.error_no_internet)
        is SocketTimeoutException -> strings.string(R.string.error_timed_out)
        is IOException -> strings.string(R.string.error_network)
        // The user is taken to login, which explains it.
        is UnauthorizedException -> strings.string(R.string.session_expired)
        is ApiException.Validation -> {
            val response = error.response
            val messages = response.errors.orEmpty().flatMap { (key, values) ->
                values.map { value ->
                    val message = strings.forKey(value)
                    // General errors aren't tied to a form field.
                    if (key.equals("generalErrors", ignoreCase = true)) message
                    else "${key.replaceFirstChar { it.uppercase() }}: $message"
                }
            }
            if (messages.isNotEmpty()) messages.joinToString("\n")
            else strings.forKey(response.message)
        }
        // Too many requests without the API's body (e.g. from a proxy).
        is ApiException.Server -> if (error.code == 429) strings.forKey(ErrorCodes.TOO_MANY_REQUESTS)
            else strings.string(R.string.error_unknown_server)
        is SerializationException, is IllegalArgumentException ->
            strings.string(R.string.error_unexpected_response)
        else -> strings.string(R.string.error_generic)
    }
}

// API error codes the app handles itself (ErrorCodes on the API).
object ErrorCodes {
    const val WRONG_USERNAME_OR_PASSWORD = "1102"
    const val USER_NOT_FOUND = "1202"
    const val TOO_MANY_REQUESTS = "1500"
}

// Message of a failed login. A wrong password and an unknown username say the
// same (wrong username or password), and so does a 401: on the login screen
// it isn't an expired session.
fun loginErrorMessage(error: Throwable, strings: StringProvider = AppStrings): String =
    when {
        error is UnauthorizedException -> strings.forKey(ErrorCodes.WRONG_USERNAME_OR_PASSWORD)
        error is ApiException.Validation &&
            error.response.errors.orEmpty().values.flatten().contains(ErrorCodes.USER_NOT_FOUND) ->
            strings.forKey(ErrorCodes.WRONG_USERNAME_OR_PASSWORD)
        else -> mapError(error, strings)
    }

// Request was cancelled because the screen went away or a refresh
// started again. Not a real error, so nothing should be shown.
val Throwable.isCancellation: Boolean
    get() = this is CancellationException
