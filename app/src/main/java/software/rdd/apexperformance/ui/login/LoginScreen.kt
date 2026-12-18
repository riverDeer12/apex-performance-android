package software.rdd.apexperformance.ui.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import software.rdd.apexperformance.R
import software.rdd.apexperformance.core.auth.AuthManager
import software.rdd.apexperformance.core.network.isCancellation
import software.rdd.apexperformance.core.network.loginErrorMessage
import software.rdd.apexperformance.core.util.ToastManager
import software.rdd.apexperformance.core.util.ToastType
import software.rdd.apexperformance.core.network.PushTokenService
import software.rdd.apexperformance.model.LoginResponse
import software.rdd.apexperformance.ui.components.PlainTextField
import software.rdd.apexperformance.ui.profile.LanguageMenu
import software.rdd.apexperformance.ui.theme.ApexColors
import software.rdd.apexperformance.ui.theme.ApexText

@Composable
fun LoginScreen() {
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var showForgotPassword by rememberSaveable { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val passwordFocus = remember { FocusRequester() }

    // A coach's first login, kept while they choose how to log in.
    var coachLogin by remember { mutableStateOf<LoginResponse?>(null) }

    fun completeLogin(token: String) {
        coachLogin = null
        AuthManager.login(token)
        PushTokenService.registerCurrentToken()
    }

    // The first login already uses the coach profile; another profile logs in
    // again with it (which ends the first session).
    fun chooseProfile(profile: String, login: LoginResponse) {
        if (profile == (login.profile ?: LoginResponse.COACH_PROFILE)) {
            completeLogin(login.token)
            return
        }
        coachLogin = null
        scope.launch {
            isLoading = true
            try {
                completeLogin(AuthManager.sendLoginRequest(username, password, profile).token)
            } catch (e: Exception) {
                if (!e.isCancellation) ToastManager.show(loginErrorMessage(e), ToastType.ERROR)
            } finally {
                isLoading = false
            }
        }
    }

    fun login() {
        if (isLoading) return
        focusManager.clearFocus()
        scope.launch {
            isLoading = true
            try {
                val response = AuthManager.sendLoginRequest(username, password)
                // A coach chooses: as a coach or as a client.
                if (response.needsProfileChoice) coachLogin = response
                else completeLogin(response.token)
            } catch (e: Exception) {
                if (!e.isCancellation) ToastManager.show(loginErrorMessage(e), ToastType.ERROR)
            } finally {
                isLoading = false
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ApexColors.groupedBackground)
            .systemBarsPadding()
            .imePadding()
    ) {
        val height = maxHeight
        val width = maxWidth

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = height)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // The logo artwork has wide transparent margins, so its frame is larger.
                Image(
                    painter = painterResource(R.drawable.logo),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier
                        .widthIn(max = width * 0.9f)
                        .heightIn(max = height * 0.22f)
                )

                if (AuthManager.sessionExpired) {
                    SessionExpiredMessage()
                }

                Column(verticalArrangement = Arrangement.spacedBy(30.dp)) {
                    FieldBox {
                        PlainTextField(
                            value = username,
                            onValueChange = { username = it },
                            placeholder = stringResource(R.string.username),
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                                autoCorrectEnabled = false
                            ),
                            keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentType = ContentType.Username }
                        )
                    }

                    FieldBox {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PlainTextField(
                                value = password,
                                onValueChange = { password = it },
                                placeholder = stringResource(R.string.password),
                                enabled = !isLoading,
                                visualTransformation = if (isPasswordVisible) VisualTransformation.None
                                else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Go,
                                    autoCorrectEnabled = false
                                ),
                                keyboardActions = KeyboardActions(onGo = { login() }),
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(passwordFocus)
                                    .semantics { contentType = ContentType.Password }
                            )
                            IconButton(
                                onClick = { isPasswordVisible = !isPasswordVisible },
                                enabled = !isLoading,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    if (isPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = stringResource(
                                        if (isPasswordVisible) R.string.hide_password else R.string.show_password
                                    ),
                                    tint = ApexColors.main
                                )
                            }
                        }
                    }

                    // Dark text on the sky blue, like the other filled buttons.
                    val onMain = ApexColors.onAccent

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ApexColors.main)
                            .clickable(enabled = !isLoading) { login() },
                        contentAlignment = Alignment.Center
                    ) {
                        // Hidden content keeps the button size while loading.
                        Row(
                            modifier = Modifier.alpha(if (isLoading) 0f else 1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(stringResource(R.string.login), color = onMain, style = ApexText.body.copy(fontWeight = FontWeight.SemiBold))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = onMain, modifier = Modifier.size(20.dp))
                        }
                        if (isLoading) {
                            CircularProgressIndicator(color = onMain, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                        }
                    }

                    Text(
                        stringResource(R.string.forgot_password),
                        style = ApexText.subheadline.copy(fontWeight = FontWeight.SemiBold),
                        color = ApexColors.main,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .alpha(if (isLoading) 0.5f else 1f)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = !isLoading) { showForgotPassword = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Language can be changed before logging in, like on iOS.
        LanguageMenu(modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) { open ->
            Row(
                modifier = Modifier
                    .testTag("login-language")
                    .clip(RoundedCornerShape(50))
                    .background(ApexColors.background)
                    .clickable(onClick = open)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Language, contentDescription = stringResource(R.string.language), tint = ApexColors.main, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(R.string.app_language_code).uppercase(),
                    style = ApexText.subheadline.copy(fontWeight = FontWeight.SemiBold),
                    color = ApexColors.main
                )
            }
        }
    }

    if (showForgotPassword) {
        ForgotPasswordSheet(onDismiss = { showForgotPassword = false })
    }
    coachLogin?.let { login ->
        ProfileChoiceDialog(
            onCoach = { chooseProfile(LoginResponse.COACH_PROFILE, login) },
            onClient = { chooseProfile(LoginResponse.CLIENT_PROFILE, login) },
            onBack = { coachLogin = null }
        )
    }
}

// As on the web: a coach logs in as a coach, or as a client to see their own
// trainings. Back stays on login.
@Composable
private fun ProfileChoiceDialog(onCoach: () -> Unit, onClient: () -> Unit, onBack: () -> Unit) {
    AlertDialog(
        onDismissRequest = onBack,
        containerColor = ApexColors.background,
        title = { Text(stringResource(R.string.login_choose_profile), style = ApexText.headline) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onCoach, modifier = Modifier.fillMaxWidth().testTag("login-profile-coach")) {
                    Text(stringResource(R.string.login_profile_coach), color = ApexColors.main, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onClient, modifier = Modifier.fillMaxWidth().testTag("login-profile-client")) {
                    Text(stringResource(R.string.login_profile_client), color = ApexColors.main, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.login_choose_profile_back), color = ApexColors.main, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun SessionExpiredMessage() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ApexColors.orange.copy(alpha = 0.12f))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = ApexColors.orange, modifier = Modifier.size(18.dp))
        Text(
            stringResource(R.string.session_expired),
            style = ApexText.subheadline.copy(fontWeight = FontWeight.SemiBold),
            color = ApexColors.orange,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FieldBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(ApexColors.background)
            .padding(16.dp)
    ) {
        content()
    }
}
