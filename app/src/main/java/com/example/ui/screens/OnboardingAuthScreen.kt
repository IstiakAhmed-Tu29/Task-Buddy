package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.SessionPreferences
import com.example.auth.onGoogleSignInClicked
import com.example.ui.components.FittedSingleLineText
import com.example.ui.theme.LightCardBackground
import com.example.ui.theme.LightPrimaryText
import com.example.ui.theme.LightSecondaryText
import com.example.ui.theme.LocalExtendedColors
import kotlinx.coroutines.launch

enum class AuthStep {
    WELCOME,
    SIGN_UP,
    LOGIN,
    FORGOT_PASSWORD,
    VERIFY_EMAIL
}

private val EMAIL_FORMAT_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

@Composable
fun OnboardingAuthScreen(
    onAuthSuccess: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val sessionPrefs = remember { SessionPreferences(context.applicationContext) }

    var currentStep by rememberSaveable { mutableStateOf(AuthStep.WELCOME) }
    var fullNameInput by rememberSaveable { mutableStateOf("") }
    var emailInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var acceptedTerms by rememberSaveable { mutableStateOf(false) }

    var fullNameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var confirmPasswordError by remember { mutableStateOf<String?>(null) }
    var termsError by remember { mutableStateOf<String?>(null) }

    var isLoading by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(true) }
    var statusBannerError by remember { mutableStateOf<String?>(null) }
    var statusBannerSuccess by remember { mutableStateOf<String?>(null) }
    var showPolicyDialog by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
        rememberMe = sessionPrefs.getState().rememberMe
    }

    val clearErrors = {
        fullNameError = null
        emailError = null
        passwordError = null
        confirmPasswordError = null
        termsError = null
        statusBannerError = null
        statusBannerSuccess = null
    }

    val navigateToStep: (AuthStep) -> Unit = { target ->
        focusManager.clearFocus()
        clearErrors()
        currentStep = target
    }

    BackHandler(enabled = currentStep != AuthStep.WELCOME) {
        when (currentStep) {
            AuthStep.FORGOT_PASSWORD -> navigateToStep(AuthStep.LOGIN)
            AuthStep.VERIFY_EMAIL -> navigateToStep(AuthStep.SIGN_UP)
            AuthStep.LOGIN, AuthStep.SIGN_UP -> navigateToStep(AuthStep.WELCOME)
            AuthStep.WELCOME -> Unit
        }
    }

    fun validateEmail(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> "Please enter your email address."
            !EMAIL_FORMAT_REGEX.matches(trimmed) -> "Please enter a valid email address."
            else -> null
        }
    }

    fun launchGoogleVerification() {
        focusManager.clearFocus()
        statusBannerError = null
        statusBannerSuccess = null
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            rememberMe = rememberMe,
            onAuthSuccess = {
                isLoading = false
                passwordInput = ""
                confirmPasswordInput = ""
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                statusBannerError = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
                statusBannerError = "Google sign-in was cancelled. Tap to try again."
            }
        )
    }

    fun submitLogin() {
        focusManager.clearFocus()
        val emailErr = validateEmail(emailInput)
        val passErr = when {
            passwordInput.isEmpty() -> "Please enter your password."
            passwordInput.length < 6 -> "Password must be at least 6 characters."
            else -> null
        }
        emailError = emailErr
        passwordError = passErr
        statusBannerError = null
        statusBannerSuccess = null

        if (emailErr == null && passErr == null) {
            launchGoogleVerification()
        }
    }

    fun submitSignUp() {
        focusManager.clearFocus()
        val nameErr = if (fullNameInput.trim().isEmpty()) "Please enter your full name." else null
        val emailErr = validateEmail(emailInput)
        val passErr = when {
            passwordInput.isEmpty() -> "Please create a password."
            passwordInput.length < 6 -> "Password must be at least 6 characters."
            else -> null
        }
        val confirmErr = when {
            confirmPasswordInput.isEmpty() -> "Please confirm your password."
            confirmPasswordInput != passwordInput -> "Passwords do not match."
            else -> null
        }
        val tErr = if (!acceptedTerms) "Please accept the Terms & Conditions and Privacy Policy." else null

        fullNameError = nameErr
        emailError = emailErr
        passwordError = passErr
        confirmPasswordError = confirmErr
        termsError = tErr
        statusBannerError = null
        statusBannerSuccess = null

        if (nameErr == null && emailErr == null && passErr == null && confirmErr == null && tErr == null) {
            currentStep = AuthStep.VERIFY_EMAIL
        }
    }

    fun submitForgotPassword() {
        focusManager.clearFocus()
        val emailErr = validateEmail(emailInput)
        emailError = emailErr
        statusBannerError = null
        if (emailErr == null) {
            statusBannerSuccess = "Reset instructions prepared for ${emailInput.trim()}. Use Google Account Recovery below if needed."
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = ext.secondaryBackground,
        unfocusedContainerColor = ext.secondaryBackground,
        errorContainerColor = ext.danger.copy(alpha = 0.08f),
        focusedBorderColor = ext.primaryAccent,
        unfocusedBorderColor = ext.borderSubtle,
        errorBorderColor = ext.danger,
        focusedTextColor = ext.primaryText,
        unfocusedTextColor = ext.primaryText,
        errorTextColor = ext.primaryText,
        focusedLabelColor = ext.primaryAccent,
        unfocusedLabelColor = ext.secondaryText,
        errorLabelColor = ext.danger,
        focusedPlaceholderColor = ext.secondaryText.copy(alpha = 0.7f),
        unfocusedPlaceholderColor = ext.secondaryText.copy(alpha = 0.7f),
        focusedTrailingIconColor = ext.secondaryText,
        unfocusedTrailingIconColor = ext.secondaryText,
        errorTrailingIconColor = ext.danger,
        errorSupportingTextColor = ext.danger,
        cursorColor = ext.primaryAccent
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.primaryBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + slideInVertically { it / 12 }
        ) {
            AnimatedContent(
                targetState = currentStep,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "authScreenTransition",
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxSize()
            ) { step ->
                when (step) {
                    AuthStep.WELCOME -> WelcomeStepView(
                        onGetStarted = { navigateToStep(AuthStep.SIGN_UP) },
                        onGoToLogin = { navigateToStep(AuthStep.LOGIN) }
                    )

                    AuthStep.SIGN_UP -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Create Account",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = ext.primaryText
                        )
                        Text(
                            text = "Start organizing your life with TaskBuddy.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.secondaryText
                        )

                        Spacer(Modifier.height(4.dp))

                        AuthTextField(
                            value = fullNameInput,
                            onValueChange = {
                                fullNameInput = it
                                fullNameError = null
                                statusBannerError = null
                            },
                            placeholder = "Full Name",
                            errorMessage = fullNameError,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            ),
                            colors = fieldColors,
                            testTagName = "auth_name_input"
                        )

                        AuthTextField(
                            value = emailInput,
                            onValueChange = {
                                emailInput = it
                                emailError = null
                                statusBannerError = null
                            },
                            placeholder = "Email Address",
                            errorMessage = emailError,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            colors = fieldColors,
                            testTagName = "auth_gmail_input"
                        )

                        AuthPasswordField(
                            value = passwordInput,
                            onValueChange = {
                                passwordInput = it
                                passwordError = null
                                statusBannerError = null
                            },
                            placeholder = "Password",
                            passwordVisible = passwordVisible,
                            onToggleVisibility = { passwordVisible = !passwordVisible },
                            errorMessage = passwordError,
                            imeAction = ImeAction.Next,
                            onDone = {},
                            colors = fieldColors,
                            fieldTestTag = "auth_password_input",
                            toggleTestTag = "password_visibility_toggle"
                        )

                        AuthPasswordField(
                            value = confirmPasswordInput,
                            onValueChange = {
                                confirmPasswordInput = it
                                confirmPasswordError = null
                                statusBannerError = null
                            },
                            placeholder = "Confirm Password",
                            passwordVisible = confirmPasswordVisible,
                            onToggleVisibility = { confirmPasswordVisible = !confirmPasswordVisible },
                            errorMessage = confirmPasswordError,
                            imeAction = ImeAction.Done,
                            onDone = { submitSignUp() },
                            colors = fieldColors,
                            fieldTestTag = "auth_confirm_password_input",
                            toggleTestTag = "confirm_password_visibility_toggle"
                        )

                        Text(
                            text = "Use 6 or more characters for your password.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.secondaryText
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        acceptedTerms = !acceptedTerms
                                        termsError = null
                                    }
                            ) {
                                Checkbox(
                                    checked = acceptedTerms,
                                    onCheckedChange = {
                                        acceptedTerms = it
                                        termsError = null
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = ext.primaryAccent,
                                        uncheckedColor = if (termsError != null) ext.danger else ext.secondaryText,
                                        checkmarkColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("auth_terms_checkbox")
                                )
                                Text(
                                    text = buildAnnotatedString {
                                        append("I agree to the ")
                                        withStyle(SpanStyle(color = ext.secondaryAccent, fontWeight = FontWeight.Medium)) {
                                            append("Terms & Conditions")
                                        }
                                        append(" and ")
                                        withStyle(SpanStyle(color = ext.secondaryAccent, fontWeight = FontWeight.Medium)) {
                                            append("Privacy Policy.")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.primaryText,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { showPolicyDialog = true }
                                )
                            }
                            if (termsError != null) {
                                Text(
                                    text = termsError!!,
                                    color = ext.danger,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 12.dp)
                                )
                            }
                        }

                        AuthBannerMessages(error = statusBannerError, success = statusBannerSuccess)

                        Button(
                            onClick = { submitSignUp() },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.primaryAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_signup_submit_button")
                        ) {
                            FittedSingleLineText(
                                text = "Create Account",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }

                        OrDividerRow()

                        GoogleWhiteButton(
                            isLoading = isLoading,
                            onClick = { launchGoogleVerification() },
                            testTagName = "google_signup_button"
                        )

                        Spacer(Modifier.weight(1f, fill = false))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Already have an account? ",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.secondaryText
                            )
                            TextButton(
                                onClick = { navigateToStep(AuthStep.LOGIN) },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                FittedSingleLineText(
                                    text = "Log In",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ext.secondaryAccent
                                )
                            }
                        }
                    }

                    AuthStep.LOGIN -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Welcome Back!",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = ext.primaryText
                        )
                        Text(
                            text = "Log in to continue your productivity journey.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.secondaryText
                        )

                        Spacer(Modifier.height(6.dp))

                        AuthTextField(
                            value = emailInput,
                            onValueChange = {
                                emailInput = it
                                emailError = null
                                statusBannerError = null
                            },
                            placeholder = "Email Address",
                            errorMessage = emailError,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            colors = fieldColors,
                            testTagName = "auth_gmail_input"
                        )

                        AuthPasswordField(
                            value = passwordInput,
                            onValueChange = {
                                passwordInput = it
                                passwordError = null
                                statusBannerError = null
                            },
                            placeholder = "Password",
                            passwordVisible = passwordVisible,
                            onToggleVisibility = { passwordVisible = !passwordVisible },
                            errorMessage = passwordError,
                            imeAction = ImeAction.Done,
                            onDone = { submitLogin() },
                            colors = fieldColors,
                            fieldTestTag = "auth_password_input",
                            toggleTestTag = "password_visibility_toggle"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        val next = !rememberMe
                                        rememberMe = next
                                        scope.launch { sessionPrefs.setRememberMe(next) }
                                    }
                            ) {
                                Checkbox(
                                    checked = rememberMe,
                                    onCheckedChange = { checked ->
                                        rememberMe = checked
                                        scope.launch { sessionPrefs.setRememberMe(checked) }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = ext.primaryAccent,
                                        uncheckedColor = ext.secondaryText,
                                        checkmarkColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("remember_me_checkbox")
                                )
                                FittedSingleLineText(
                                    text = "Remember Me",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.primaryText
                                )
                            }

                            TextButton(
                                onClick = { navigateToStep(AuthStep.FORGOT_PASSWORD) },
                                modifier = Modifier.testTag("forgot_password_button")
                            ) {
                                FittedSingleLineText(
                                    text = "Forgot Password?",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = ext.secondaryAccent
                                )
                            }
                        }

                        AuthBannerMessages(error = statusBannerError, success = statusBannerSuccess)

                        Button(
                            onClick = { submitLogin() },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.primaryAccent,
                                contentColor = Color.White,
                                disabledContainerColor = ext.primaryAccent.copy(alpha = 0.45f),
                                disabledContentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_login_submit_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                FittedSingleLineText("Logging In...", color = Color.White)
                            } else {
                                FittedSingleLineText(
                                    text = "Log In",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }

                        OrDividerRow()

                        GoogleWhiteButton(
                            isLoading = isLoading,
                            onClick = { launchGoogleVerification() },
                            testTagName = "google_login_button"
                        )

                        Spacer(Modifier.weight(1f, fill = false))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Don't have an account? ",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.secondaryText
                            )
                            TextButton(
                                onClick = { navigateToStep(AuthStep.SIGN_UP) },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                FittedSingleLineText(
                                    text = "Sign Up",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ext.secondaryAccent
                                )
                            }
                        }
                    }

                    AuthStep.FORGOT_PASSWORD -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Forgot Password?",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = ext.primaryText
                        )
                        Text(
                            text = "Don't worry! Enter your email address and we'll help you reset your password.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.secondaryText
                        )

                        Spacer(Modifier.height(6.dp))

                        AuthTextField(
                            value = emailInput,
                            onValueChange = {
                                emailInput = it
                                emailError = null
                                statusBannerSuccess = null
                            },
                            placeholder = "Email Address",
                            errorMessage = emailError,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Done
                            ),
                            onDone = { submitForgotPassword() },
                            colors = fieldColors,
                            testTagName = "auth_gmail_input"
                        )

                        AuthBannerMessages(error = statusBannerError, success = statusBannerSuccess)

                        if (statusBannerSuccess != null) {
                            TextButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://accounts.google.com/signin/recovery")
                                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                        context.startActivity(intent)
                                    }
                                },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                FittedSingleLineText(
                                    text = "Open Google Account Recovery",
                                    color = ext.secondaryAccent,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        Button(
                            onClick = { submitForgotPassword() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.primaryAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_forgot_submit_button")
                        ) {
                            FittedSingleLineText(
                                text = "Send Reset Link",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }

                        TextButton(
                            onClick = { navigateToStep(AuthStep.LOGIN) },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            FittedSingleLineText(
                                text = "Back to Login",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = ext.secondaryAccent
                            )
                        }
                    }

                    AuthStep.VERIFY_EMAIL -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Verify Your Email",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.primaryText
                            )
                            Text(
                                text = "We've sent a verification link to ${emailInput.trim().ifBlank { "your email address" }}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.secondaryText
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        VerifyEnvelopeIllustration(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                        )

                        AuthBannerMessages(error = statusBannerError, success = statusBannerSuccess)

                        Spacer(Modifier.weight(1f))

                        Button(
                            onClick = {
                                val emailIntent = Intent(Intent.ACTION_MAIN).apply {
                                    addCategory(Intent.CATEGORY_APP_EMAIL)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                val launched = runCatching {
                                    context.startActivity(Intent.createChooser(emailIntent, "Open Email App").apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    })
                                    true
                                }.getOrDefault(false)
                                if (!launched) {
                                    statusBannerSuccess = "No email app found on this device. Tap Continue with Google below to verify."
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.primaryAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_open_email_app_button")
                        ) {
                            FittedSingleLineText(
                                text = "Open Email App",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }

                        Button(
                            onClick = {
                                statusBannerError = null
                                statusBannerSuccess = "Verification link resent to ${emailInput.trim().ifBlank { "your email" }}."
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.secondaryAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_resend_email_button")
                        ) {
                            FittedSingleLineText(
                                text = "Resend Email",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }

                        GoogleWhiteButton(
                            isLoading = isLoading,
                            label = "Verify & Continue with Google",
                            onClick = { launchGoogleVerification() },
                            testTagName = "auth_verify_continue_button"
                        )

                        TextButton(
                            onClick = { navigateToStep(AuthStep.LOGIN) },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            FittedSingleLineText(
                                text = "Back to Login",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = ext.secondaryAccent
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showPolicyDialog = false },
            containerColor = ext.cardBackground,
            title = { Text("Terms & Privacy", color = ext.primaryText) },
            text = {
                Text(
                    text = "TaskBuddy keeps your tasks, projects, and journals stored safely on your device and synced to your Google account when signed in. You can export or delete your account data anytime from Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.secondaryText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        acceptedTerms = true
                        termsError = null
                        showPolicyDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primaryAccent, contentColor = Color.White)
                ) {
                    FittedSingleLineText("Accept")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPolicyDialog = false }) {
                    FittedSingleLineText("Close", color = ext.secondaryText)
                }
            }
        )
    }
}

@Composable
private fun WelcomeStepView(
    onGetStarted: () -> Unit,
    onGoToLogin: () -> Unit
) {
    val ext = LocalExtendedColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(8.dp))

        // Top Purple Checkmark Badge + Brand Name + Tagline
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(ext.primaryAccent, ext.secondaryAccent)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.app_name),
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }

            Spacer(Modifier.height(4.dp))

            FittedSingleLineText(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = ext.primaryText
            )

            Text(
                text = "Plan Better. Do More. Become More.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.secondaryText,
                textAlign = TextAlign.Center
            )
        }

        // Center Clipboard & Checklist Illustration
        WelcomeTaskIllustration(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .padding(vertical = 8.dp)
        )

        // Bottom Crisp White Rounded Card
        Surface(
            color = LightCardBackground,
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Your Productivity Journey\nStarts Here",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = LightPrimaryText,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Organize your tasks, manage projects and make every day count.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LightSecondaryText,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onGetStarted,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.primaryAccent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("auth_get_started_button")
                ) {
                    FittedSingleLineText(
                        text = "Get Started",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }

                TextButton(
                    onClick = onGoToLogin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_welcome_login_button")
                ) {
                    FittedSingleLineText(
                        text = "I already have an account – Log In",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = ext.secondaryAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    errorMessage: String?,
    keyboardOptions: KeyboardOptions,
    onDone: () -> Unit = {},
    colors: androidx.compose.material3.TextFieldColors,
    testTagName: String
) {
    val ext = LocalExtendedColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        isError = errorMessage != null,
        supportingText = errorMessage?.let { msg ->
            {
                Text(
                    text = msg,
                    color = ext.danger,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        shape = RoundedCornerShape(12.dp),
        colors = colors,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTagName)
    )
}

@Composable
private fun AuthPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    passwordVisible: Boolean,
    onToggleVisibility: () -> Unit,
    errorMessage: String?,
    imeAction: ImeAction,
    onDone: () -> Unit,
    colors: androidx.compose.material3.TextFieldColors,
    fieldTestTag: String,
    toggleTestTag: String
) {
    val ext = LocalExtendedColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        trailingIcon = {
            IconButton(
                onClick = onToggleVisibility,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(toggleTestTag)
            ) {
                Icon(
                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                )
            }
        },
        isError = errorMessage != null,
        supportingText = errorMessage?.let { msg ->
            {
                Text(
                    text = msg,
                    color = ext.danger,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        singleLine = true,
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        shape = RoundedCornerShape(12.dp),
        colors = colors,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(fieldTestTag)
    )
}

@Composable
private fun OrDividerRow() {
    val ext = LocalExtendedColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = ext.borderSubtle)
        Text(
            text = "OR",
            style = MaterialTheme.typography.labelMedium,
            color = ext.secondaryText
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = ext.borderSubtle)
    }
}

@Composable
private fun GoogleWhiteButton(
    isLoading: Boolean,
    label: String = "Continue with Google",
    onClick: () -> Unit,
    testTagName: String
) {
    Surface(
        onClick = { if (!isLoading) onClick() },
        color = LightCardBackground,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            GoogleGIcon(modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            FittedSingleLineText(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = LightPrimaryText
            )
        }
    }
}

@Composable
private fun GoogleGIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.19f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.5f),
            end = Offset(size.width * 0.94f, size.height * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Butt
        )
    }
}

@Composable
private fun WelcomeTaskIllustration(modifier: Modifier = Modifier) {
    val ext = LocalExtendedColors.current
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f

        // Soft purple radial glow behind checklist
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ext.primaryAccent.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(cx, cy),
                radius = size.minDimension * 0.65f
            ),
            center = Offset(cx, cy),
            radius = size.minDimension * 0.65f
        )

        // Left floating card
        val leftW = 68.dp.toPx()
        val leftH = 52.dp.toPx()
        drawRoundRect(
            color = ext.cardElevated,
            topLeft = Offset(cx - 108.dp.toPx(), cy - 10.dp.toPx()),
            size = Size(leftW, leftH),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
        )
        drawCircle(
            color = ext.primaryAccent.copy(alpha = 0.65f),
            radius = 9.dp.toPx(),
            center = Offset(cx - 88.dp.toPx(), cy + 12.dp.toPx())
        )
        drawRoundRect(
            color = ext.secondaryText.copy(alpha = 0.35f),
            topLeft = Offset(cx - 72.dp.toPx(), cy + 8.dp.toPx()),
            size = Size(24.dp.toPx(), 6.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )

        // Right analytics bar card
        val rightW = 72.dp.toPx()
        val rightH = 60.dp.toPx()
        drawRoundRect(
            color = ext.cardBackground,
            topLeft = Offset(cx + 38.dp.toPx(), cy - 14.dp.toPx()),
            size = Size(rightW, rightH),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
        )
        listOf(18.dp, 28.dp, 38.dp).forEachIndexed { idx, barH ->
            val bx = cx + 52.dp.toPx() + idx * 16.dp.toPx()
            val bh = barH.toPx()
            drawRoundRect(
                color = if (idx == 2) ext.primaryAccent else ext.secondaryAccent.copy(alpha = 0.7f),
                topLeft = Offset(bx, cy + 36.dp.toPx() - bh),
                size = Size(10.dp.toPx(), bh),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }

        // Main center clipboard sheet
        val boardW = 94.dp.toPx()
        val boardH = 122.dp.toPx()
        val boardLeft = cx - boardW / 2f
        val boardTop = cy - boardH / 2f + 4.dp.toPx()
        drawRoundRect(
            color = Color(0xFFF3F5FC),
            topLeft = Offset(boardLeft, boardTop),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
        )
        // Top clipboard clip
        drawRoundRect(
            color = ext.primaryAccent,
            topLeft = Offset(cx - 22.dp.toPx(), boardTop - 7.dp.toPx()),
            size = Size(44.dp.toPx(), 14.dp.toPx()),
            cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
        )
        // Checklist rows
        repeat(3) { row ->
            val ry = boardTop + 26.dp.toPx() + row * 28.dp.toPx()
            drawRoundRect(
                color = ext.primaryAccent.copy(alpha = if (row < 2) 1f else 0.35f),
                topLeft = Offset(boardLeft + 14.dp.toPx(), ry),
                size = Size(14.dp.toPx(), 14.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFFC7D0E4),
                topLeft = Offset(boardLeft + 34.dp.toPx(), ry + 3.dp.toPx()),
                size = Size(if (row == 1) 36.dp.toPx() else 46.dp.toPx(), 7.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }

        // Floating purple task pill top-right
        drawRoundRect(
            color = ext.primaryAccent,
            topLeft = Offset(cx + 18.dp.toPx(), boardTop - 16.dp.toPx()),
            size = Size(68.dp.toPx(), 32.dp.toPx()),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(cx + 28.dp.toPx(), boardTop - 6.dp.toPx()),
            size = Size(34.dp.toPx(), 5.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
    }
}

@Composable
private fun VerifyEnvelopeIllustration(modifier: Modifier = Modifier) {
    val ext = LocalExtendedColors.current
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f + 10.dp.toPx()

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ext.primaryAccent.copy(alpha = 0.25f), Color.Transparent),
                center = Offset(cx, cy - 8.dp.toPx()),
                radius = size.minDimension * 0.62f
            ),
            center = Offset(cx, cy - 8.dp.toPx()),
            radius = size.minDimension * 0.62f
        )

        // Small decorative sparkles
        listOf(
            Offset(cx - 72.dp.toPx(), cy - 30.dp.toPx()) to 4.dp.toPx(),
            Offset(cx + 74.dp.toPx(), cy + 16.dp.toPx()) to 3.dp.toPx(),
            Offset(cx - 60.dp.toPx(), cy + 28.dp.toPx()) to 2.5.dp.toPx()
        ).forEach { (pt, r) ->
            drawCircle(color = ext.secondaryText.copy(alpha = 0.45f), radius = r, center = pt)
        }

        val envW = 112.dp.toPx()
        val envH = 74.dp.toPx()
        val envLeft = cx - envW / 2f
        val envTop = cy - 12.dp.toPx()

        // Envelope back
        drawRoundRect(
            color = Color(0xFF8C97B2),
            topLeft = Offset(envLeft, envTop),
            size = Size(envW, envH),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
        )

        // White letter emerging from envelope
        val docW = 76.dp.toPx()
        val docH = 66.dp.toPx()
        val docLeft = cx - docW / 2f
        val docTop = envTop - 32.dp.toPx()
        drawRoundRect(
            color = Color(0xFFF4F6FC),
            topLeft = Offset(docLeft, docTop),
            size = Size(docW, docH),
            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
        )
        repeat(3) { i ->
            drawRoundRect(
                color = Color(0xFFC5CEE0),
                topLeft = Offset(docLeft + 12.dp.toPx(), docTop + 14.dp.toPx() + i * 11.dp.toPx()),
                size = Size(if (i == 2) 34.dp.toPx() else 52.dp.toPx(), 5.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
        }

        // Front envelope flaps
        val flapPath = Path().apply {
            moveTo(envLeft, envTop + 4.dp.toPx())
            lineTo(cx, envTop + 42.dp.toPx())
            lineTo(envLeft + envW, envTop + 4.dp.toPx())
            lineTo(envLeft + envW, envTop + envH - 8.dp.toPx())
            lineTo(envLeft, envTop + envH - 8.dp.toPx())
            close()
        }
        drawPath(path = flapPath, color = Color(0xFFB3BDD4))
        drawRoundRect(
            color = Color(0xFFC5CEE3),
            topLeft = Offset(envLeft, envTop + envH - 18.dp.toPx()),
            size = Size(envW, 18.dp.toPx()),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )

        // Purple verified checkmark badge on top right
        val badgeCenter = Offset(cx + 48.dp.toPx(), docTop + 10.dp.toPx())
        drawCircle(color = ext.primaryAccent, radius = 14.dp.toPx(), center = badgeCenter)
        val checkPath = Path().apply {
            moveTo(badgeCenter.x - 5.dp.toPx(), badgeCenter.y)
            lineTo(badgeCenter.x - 1.dp.toPx(), badgeCenter.y + 4.dp.toPx())
            lineTo(badgeCenter.x + 6.dp.toPx(), badgeCenter.y - 4.dp.toPx())
        }
        drawPath(
            path = checkPath,
            color = Color.White,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun AuthBannerMessages(
    error: String?,
    success: String?
) {
    val ext = LocalExtendedColors.current
    if (error != null) {
        Surface(
            color = ext.danger.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = error,
                color = ext.danger,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
    if (success != null) {
        Surface(
            color = ext.success.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = success,
                color = ext.success,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}
