package sk.sksv.timepassapp.feature.search.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sk.sksv.timepassapp.core.common.AppResult
import sk.sksv.timepassapp.core.designsystem.component.EmptyTabPlaceholder
import sk.sksv.timepassapp.core.designsystem.component.PostMediaGrid
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.model.Post
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import sk.sksv.timepassapp.feature.search.domain.usecase.SearchPostsByHashtagUseCase
import javax.inject.Inject

/** Immutable UI state for browsing posts matching a tapped `#hashtag`. */
data class HashtagExploreUiState(
    val hashtag: String = "",
    val isLoading: Boolean = true,
    val posts: List<Post> = emptyList(),
    val errorMessage: String? = null,
)

@HiltViewModel
class HashtagExploreViewModel @Inject constructor(
    private val searchPostsByHashtagUseCase: SearchPostsByHashtagUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HashtagExploreUiState())
    val uiState: StateFlow<HashtagExploreUiState> = _uiState.asStateFlow()

    fun loadHashtag(rawTag: String) {
        val clean = PostValidator.normalizeHashtag(rawTag)
        if (_uiState.value.hashtag == clean && !_uiState.value.isLoading && _uiState.value.errorMessage == null) {
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(hashtag = clean, isLoading = true, errorMessage = null) }
            when (val result = searchPostsByHashtagUseCase(clean)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(isLoading = false, posts = result.data, errorMessage = null)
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

    fun retry() {
        val tag = _uiState.value.hashtag
        if (tag.isNotBlank()) {
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
                when (val result = searchPostsByHashtagUseCase(tag)) {
                    is AppResult.Success -> {
                        _uiState.update {
                            it.copy(isLoading = false, posts = result.data, errorMessage = null)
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
    }
}

@Composable
fun HashtagExploreRoute(
    hashtag: String,
    onPostClick: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HashtagExploreViewModel = hiltViewModel(),
) {
    LaunchedEffect(hashtag) {
        viewModel.loadHashtag(hashtag)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        TimeHopTopBar(
            title = "#${uiState.hashtag.ifBlank { PostValidator.normalizeHashtag(hashtag) }}",
            onNavigateBack = onNavigateBack,
        )

        when {
            uiState.isLoading && uiState.posts.isEmpty() -> {
                LinearProgressIndicator(
                    color = TimeHopCoral,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            uiState.errorMessage != null && uiState.posts.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(onClick = viewModel::retry) {
                        Text(text = "Retry", color = TimeHopCoral)
                    }
                }
            }
            uiState.posts.isEmpty() -> {
                EmptyTabPlaceholder(
                    icon = Icons.Outlined.Tag,
                    title = "No matching posts",
                    subtitle = "No posts found with #${uiState.hashtag} yet.",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    PostMediaGrid(
                        posts = uiState.posts,
                        onPostClick = onPostClick,
                    )
                }
            }
        }
    }
}
