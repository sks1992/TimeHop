package sk.sksv.timepassapp.feature.profile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.component.UserAvatar
import sk.sksv.timepassapp.core.designsystem.component.rememberPhotoSourceController
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopBorder
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopSurfaceVariant
import sk.sksv.timepassapp.feature.auth.ui.components.AuthTextField
import sk.sksv.timepassapp.feature.profile.domain.validation.ProfileValidator

@Composable
fun EditProfileRoute(
    currentUid: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditProfileViewModel = hiltViewModel(),
) {
    LaunchedEffect(currentUid) {
        viewModel.loadInitialProfile(currentUid)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) {
            onNavigateBack()
        }
    }

    val photoSourceController = rememberPhotoSourceController(
        sheetTitle = "Change profile photo",
        onPhotoSelected = viewModel::onPhotoSelected,
        onError = viewModel::onPhotoCaptureFailed,
    )

    EditProfileScreen(
        uiState = uiState,
        onDisplayNameChanged = viewModel::onDisplayNameChanged,
        onBioChanged = viewModel::onBioChanged,
        onChangePhotoClick = photoSourceController.openSourceSheet,
        onSaveClick = viewModel::onSave,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

@Composable
fun EditProfileScreen(
    uiState: EditProfileUiState,
    onDisplayNameChanged: (String) -> Unit,
    onBioChanged: (String) -> Unit,
    onChangePhotoClick: () -> Unit,
    onSaveClick: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TimeHopTopBar(
            title = "Edit profile",
            onNavigateBack = { if (!uiState.isSaving) onNavigateBack() },
            actions = {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        color = TimeHopCoral,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .size(20.dp),
                    )
                } else {
                    TextButton(
                        onClick = onSaveClick,
                        enabled = !uiState.isLoading,
                    ) {
                        Text(
                            text = "Save",
                            color = TimeHopCoral,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            },
        )

        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = TimeHopCoral)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                UserAvatar(
                    photoUrl = uiState.existingPhotoUrl,
                    displayName = uiState.displayName,
                    overrideModel = uiState.selectedPhotoUri,
                    size = 96.dp,
                    modifier = Modifier.clickable(enabled = !uiState.isSaving) {
                        onChangePhotoClick()
                    },
                )
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onChangePhotoClick,
                    enabled = !uiState.isSaving,
                ) {
                    Text(
                        text = "Change photo",
                        color = TimeHopCoral,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                AuthTextField(
                    value = uiState.displayName,
                    onValueChange = onDisplayNameChanged,
                    label = "Display name",
                    error = uiState.displayNameError,
                    enabled = !uiState.isSaving,
                )

                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = uiState.bio,
                    onValueChange = onBioChanged,
                    label = { Text(text = "Bio") },
                    enabled = !uiState.isSaving,
                    isError = uiState.bioError != null,
                    minLines = 3,
                    maxLines = 4,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = TimeHopSurfaceVariant,
                        unfocusedContainerColor = TimeHopSurfaceVariant,
                        focusedBorderColor = TimeHopCoral,
                        unfocusedBorderColor = TimeHopBorder,
                        cursorColor = TimeHopCoral,
                        focusedLabelColor = TimeHopCoral,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                val bioSupport = uiState.bioError
                    ?: "${ProfileValidator.normalizeBio(uiState.bio).length}/${ProfileValidator.MAX_BIO_LENGTH}"
                Text(
                    text = bioSupport,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (uiState.bioError != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, top = 4.dp),
                )

                if (uiState.errorMessage != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
