package sk.sksv.timepassapp.feature.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopBackground
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopWordmarkStyle
import sk.sksv.timepassapp.feature.auth.ui.components.AuthPrimaryButton
import sk.sksv.timepassapp.feature.auth.ui.components.AuthTextField

private val UsernameAvailableColor = Color(0xFF2E7D32)

@Composable
fun SignUpRoute(
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SignUpViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SignUpScreen(
        uiState = uiState,
        onDisplayNameChanged = viewModel::onDisplayNameChanged,
        onUsernameChanged = viewModel::onUsernameChanged,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onSubmit = viewModel::onSubmit,
        onNavigateToLogin = onNavigateToLogin,
        modifier = modifier,
    )
}

@Composable
fun SignUpScreen(
    uiState: SignUpUiState,
    onDisplayNameChanged: (String) -> Unit,
    onUsernameChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = TimeHopBackground,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "TimeHop",
                style = TimeHopWordmarkStyle,
                color = TimeHopCoral,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Create your account",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(28.dp))

            AuthTextField(
                value = uiState.displayName,
                onValueChange = onDisplayNameChanged,
                label = "Display name",
                error = uiState.displayNameError,
                imeAction = ImeAction.Next,
                enabled = !uiState.isSubmitting,
            )
            Spacer(modifier = Modifier.height(14.dp))
            AuthTextField(
                value = uiState.username,
                onValueChange = onUsernameChanged,
                label = "Username",
                error = uiState.usernameError,
                supportingMessage = uiState.usernameHint,
                supportingColor = if (uiState.isUsernameAvailable) {
                    UsernameAvailableColor
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                imeAction = ImeAction.Next,
                enabled = !uiState.isSubmitting,
            )
            Spacer(modifier = Modifier.height(14.dp))
            AuthTextField(
                value = uiState.email,
                onValueChange = onEmailChanged,
                label = "Email",
                error = uiState.emailError,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                enabled = !uiState.isSubmitting,
            )
            Spacer(modifier = Modifier.height(14.dp))
            AuthTextField(
                value = uiState.password,
                onValueChange = onPasswordChanged,
                label = "Password",
                error = uiState.passwordError,
                isPassword = true,
                imeAction = ImeAction.Done,
                onImeAction = onSubmit,
                enabled = !uiState.isSubmitting,
            )

            if (uiState.errorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = uiState.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            AuthPrimaryButton(
                text = "Sign up",
                isLoading = uiState.isSubmitting,
                onClick = onSubmit,
            )

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Already have an account?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onNavigateToLogin, enabled = !uiState.isSubmitting) {
                    Text(
                        text = "Log in",
                        color = TimeHopCoral,
                    )
                }
            }
        }
    }
}
