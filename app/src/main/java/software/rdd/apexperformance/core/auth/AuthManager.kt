package software.rdd.apexperformance.core.auth

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import software.rdd.apexperformance.core.network.ApiClient
import software.rdd.apexperformance.core.widget.ApexWidget
import software.rdd.apexperformance.core.network.HttpMethod
import software.rdd.apexperformance.core.util.Roles
import software.rdd.apexperformance.model.LoginRequest
import software.rdd.apexperformance.model.LoginResponse

object AuthManager {

    private lateinit var storage: TokenStorage
    private var appContext: Context? = null

    // Decrypting on every request is wasteful, so the token is kept in memory.
    var token: String? by mutableStateOf(null)
        private set

    var isAuthenticated by mutableStateOf(false)
        private set

    // Set when the user was logged out because the session expired,
    // so login can tell why.
    var sessionExpired by mutableStateOf(false)
        private set

    fun init(context: Context) {
        appContext = context.applicationContext
        storage = TokenStorage(context)
        token = storage.getToken()
        validateToken()
    }

    val userPermissions: List<String>
        get() = token?.let { JwtDecoder.getUserPermissions(it) }.orEmpty()

    val userRole: String
        get() = token?.let { JwtDecoder.getUserRole(it) }.orEmpty()

    val username: String
        get() = token?.let { JwtDecoder.getUsername(it) }.orEmpty()

    val userId: String?
        get() = token?.let { JwtDecoder.getUserId(it) }

    fun validateToken() {
        val current = token
        if (current == null || !JwtDecoder.isTokenValid(current)) {
            logout()
            return
        }
        isAuthenticated = true
    }

    fun login(token: String) {
        storage.saveToken(token)
        this.token = token
        sessionExpired = false
        isAuthenticated = true
        // The widget shows the new user's data once home or appointments load.
        appContext?.let { ApexWidget.loggedIn(it) }
    }

    // Logs out a user whose session ended (401 or expired token)
    // and shows login with a message.
    fun expireSession() {
        if (!isAuthenticated) return
        logout()
        sessionExpired = true
    }

    // Checks the token again, e.g. when the app comes back to the foreground.
    fun checkSession() {
        if (!isAuthenticated) return
        val current = token
        if (current != null && JwtDecoder.isTokenValid(current)) return
        expireSession()
    }

    fun logout() {
        storage.deleteToken()
        token = null
        sessionExpired = false
        isAuthenticated = false
        appContext?.let { ApexWidget.loggedOut(it) }
    }

    fun hasPermission(permission: String): Boolean = userPermissions.contains(permission)

    fun hasRole(role: String): Boolean = userRole == role

    // Coach or administrator (Roles.isStaff).
    val isStaff: Boolean get() = Roles.isStaff(userRole)

    suspend fun sendLoginRequest(username: String, password: String, profile: String? = null): LoginResponse =
        ApiClient.request("authentication/login", HttpMethod.POST, LoginRequest(username, password, profile))
}
