package sk.sksv.timepassapp.feature.auth.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.R
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopBackground
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopBorder
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopTextPrimary
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopWordmarkStyle
import sk.sksv.timepassapp.feature.auth.ui.components.AuthPrimaryButton
import sk.sksv.timepassapp.feature.auth.ui.components.AuthTextField

@Composable
fun LoginRoute(
    onNavigateToSignUp: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LoginScreen(
        uiState = uiState,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onSubmit = viewModel::onSubmit,
        onGoogleSignInClick = {
            if (uiState.isBusy) return@LoginScreen
            viewModel.onGoogleSignInStarted()
            scope.launch {
                when (val outcome = requestGoogleIdToken(context)) {
                    is GoogleCredentialOutcome.Success ->
                        viewModel.onGoogleIdTokenReceived(outcome.idToken)
                    GoogleCredentialOutcome.Cancelled ->
                        viewModel.onGoogleSignInCancelled()
                    is GoogleCredentialOutcome.Error ->
                        viewModel.onGoogleSignInFailed(outcome.message)
                }
            }
        },
        onNavigateToSignUp = onNavigateToSignUp,
        modifier = modifier,
    )
}

@Composable
fun LoginScreen(
    uiState: LoginUiState,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onGoogleSignInClick: () -> Unit,
    onNavigateToSignUp: () -> Unit,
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
            Image(
                painter = painterResource(id = R.drawable.ic_timehop_logo),
                contentDescription = "TimeHop logo",
                modifier = Modifier.size(68.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "TimeHop",
                style = TimeHopWordmarkStyle,
                color = TimeHopCoral,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Log in to see photos from people you follow",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(32.dp))

            AuthTextField(
                value = uiState.email,
                onValueChange = onEmailChanged,
                label = "Email",
                error = uiState.emailError,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                enabled = !uiState.isBusy,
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
                enabled = !uiState.isBusy,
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
                text = "Log in",
                isLoading = uiState.isSubmitting,
                enabled = !uiState.isGoogleSubmitting,
                onClick = onSubmit,
            )

            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = TimeHopBorder,
                )
                Text(
                    text = "OR",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = TimeHopBorder,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            OutlinedButton(
                onClick = onGoogleSignInClick,
                enabled = !uiState.isBusy,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, TimeHopBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = TimeHopTextPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                if (uiState.isGoogleSubmitting) {
                    CircularProgressIndicator(
                        color = TimeHopCoral,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        text = "G",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TimeHopCoral,
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(text = "Continue with Google")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Don't have an account?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onNavigateToSignUp, enabled = !uiState.isBusy) {
                    Text(
                        text = "Sign up",
                        color = TimeHopCoral,
                    )
                }
            }
        }
    }
}
