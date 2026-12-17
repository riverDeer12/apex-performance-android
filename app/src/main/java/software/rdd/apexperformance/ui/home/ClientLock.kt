package software.rdd.apexperformance.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import software.rdd.apexperformance.R
import software.rdd.apexperformance.core.auth.AuthManager
import software.rdd.apexperformance.core.navigation.Screen
import software.rdd.apexperformance.core.network.ApiClient
import software.rdd.apexperformance.core.util.Roles
import software.rdd.apexperformance.ui.components.ApexPrimaryButton
import software.rdd.apexperformance.ui.components.ScrollScreen
import software.rdd.apexperformance.ui.theme.ApexColors
import software.rdd.apexperformance.ui.theme.ApexText

// isLocked from GET clients/current-client: a client on private coaching
// with no credits and no approved training still to come (worked out by the
// API). Missing (older API) means not locked. Like ClientLockStatus on iOS.
@Serializable
data class ClientLockStatus(val isLocked: Boolean? = null) {
    val locks: Boolean get() = isLocked == true

    companion object {
        suspend fun load(): ClientLockStatus = ApiClient.get("clients/current-client")
    }
}

// Package used up: the client has only home (which says so) and the
// profile, without chat and the bell. Checked on entry and when the app
// comes back, since the credits can be topped up or used up any time.
object ClientLockGate {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var isLocked by mutableStateOf(false)
        private set

    fun checkLater() {
        if (AuthManager.token == null || !AuthManager.hasRole(Roles.CLIENT)) return
        scope.launch {
            val status = runCatching { ClientLockStatus.load() }.getOrNull() ?: return@launch
            isLocked = status.locks
        }
    }

    // After logout.
    fun reset() {
        isLocked = false
    }
}

// Home of a client whose package is used up: the rest of the app is
// available again once the credits are topped up, the profile stays open.
class ClientLockedScreen(private val openProfile: () -> Unit) : Screen() {

    @Composable
    override fun Content() {
        ScrollScreen(
            topBar = { ApexTitleTopBar() },
            onRefresh = { ClientLockGate.checkLater() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = null,
                    tint = ApexColors.accent,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    stringResource(R.string.client_lock_title),
                    style = ApexText.title3,
                    color = ApexColors.label,
                    textAlign = TextAlign.Center
                )
                Text(
                    stringResource(R.string.client_lock_message),
                    style = ApexText.body,
                    color = ApexColors.secondaryLabel,
                    textAlign = TextAlign.Center
                )
                ApexPrimaryButton(
                    text = stringResource(R.string.client_lock_open_profile),
                    icon = Icons.Outlined.Person,
                    modifier = Modifier.padding(top = 8.dp),
                    onClick = openProfile
                )
            }
        }
    }
}
