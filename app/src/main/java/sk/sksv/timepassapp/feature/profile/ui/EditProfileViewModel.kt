package sk.sksv.timepassapp.feature.profile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.feature.profile.domain.usecase.GetUserProfileUseCase
import sk.sksv.timepassapp.feature.profile.domain.usecase.UpdateProfileUseCase
import sk.sksv.timepassapp.feature.profile.domain.validation.ProfileValidator
import javax.inject.Inject

/** UI state for editing the signed-in user's display name, bio, and profile photo. */
data class EditProfileUiState(
    val displayName: String = "",
    val bio: String = "",
    val existingPhotoUrl: String = "",
    val selectedPhotoUri: String? = null,
    val displayNameError: String? = null,
    val bioError: String? = null,
    val errorMessage: String? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
)

@HiltViewModel
class EditProfileViewModel @Inject constructor(
    private val getUserProfileUseCase: GetUserProfileUseCase,
    private val updateProfileUseCase: UpdateProfileUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    private var activeUid: String = ""
    private var loadedOnce = false

    fun loadInitialProfile(uid: String) {
        if (loadedOnce && activeUid == uid) return
        activeUid = uid
        loadedOnce = true

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = getUserProfileUseCase(uid).first()) {
                is AppResult.Success -> {
                    val user = result.data
                    _uiState.update {
                        it.copy(
                            displayName = user.displayName,
                            bio = user.bio,
                            existingPhotoUrl = user.photoUrl,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun onDisplayNameChanged(value: String) {
        _uiState.update {
            it.copy(displayName = value, displayNameError = null, errorMessage = null)
        }
    }

    fun onBioChanged(value: String) {
        _uiState.update {
            it.copy(bio = value, bioError = null, errorMessage = null)
        }
    }

    fun onPhotoSelected(uriString: String?) {
        if (uriString.isNullOrBlank()) return
        _uiState.update {
            it.copy(selectedPhotoUri = uriString, errorMessage = null)
        }
    }

    fun onPhotoCaptureFailed(message: String) {
        _uiState.update {
            it.copy(errorMessage = message)
        }
    }

    fun onSave() {
        val current = _uiState.value
        if (current.isLoading || current.isSaving || activeUid.isBlank()) return

        val displayNameError = ProfileValidator.validateDisplayName(current.displayName)
        val bioError = ProfileValidator.validateBio(current.bio)
        if (displayNameError != null || bioError != null) {
            _uiState.update {
                it.copy(
                    displayNameError = displayNameError,
                    bioError = bioError,
                    errorMessage = null,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (
                val result = updateProfileUseCase(
                    uid = activeUid,
                    displayName = current.displayName,
                    bio = current.bio,
                    newPhotoUri = current.selectedPhotoUri,
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            isSaved = true,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }
}
