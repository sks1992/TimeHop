package sk.sksv.timepassapp.feature.search.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.sksv.timepassapp.core.designsystem.component.EmptyTabPlaceholder
import sk.sksv.timepassapp.core.designsystem.component.PostMediaGrid
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.component.UserListItemRow
import sk.sksv.timepassapp.core.designsystem.component.UserListSkeleton
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopBorder
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.feature.create.domain.validation.PostValidator
import sk.sksv.timepassapp.feature.search.domain.usecase.SearchUsersUseCase

@Composable
fun SearchRoute(
    viewerUid: String = "",
    onUserClick: (String) -> Unit,
    onPostClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewerUid) {
        viewModel.onViewerChanged(viewerUid)
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SearchScreen(
        uiState = uiState,
        onQueryChanged = viewModel::onQueryChanged,
        onSearchSubmit = viewModel::onSearchSubmit,
        onClearQuery = viewModel::onClearQuery,
        onRetryExplore = viewModel::loadExplore,
        onUserClick = onUserClick,
        onPostClick = onPostClick,
        modifier = modifier,
    )
}

/** Search & Explore tab supporting user search, `#hashtag` search, and a 3-column Explore Grid. */
@Composable
fun SearchScreen(
    uiState: SearchUiState = SearchUiState(),
    onQueryChanged: (String) -> Unit = {},
    onSearchSubmit: () -> Unit = {},
    onClearQuery: () -> Unit = {},
    onRetryExplore: () -> Unit = {},
    onUserClick: (String) -> Unit = {},
    onPostClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val trimmedQuery = uiState.query.trim()
    val hasActiveQuery = if (uiState.isHashtagQuery) {
        PostValidator.normalizeHashtag(trimmedQuery).isNotEmpty()
    } else {
        SearchUsersUseCase.normalizeQuery(trimmedQuery).isNotEmpty()
    }

    Column(modifier = modifier.fillMaxSize()) {
        TimeHopTopBar(title = "Search & Explore")

        OutlinedTextField(
            value = uiState.query,
            onValueChange = onQueryChanged,
            placeholder = { Text(text = "Search @users or #hashtags") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Search",
                )
            },
            trailingIcon = {
                if (uiState.query.isNotEmpty()) {
                    IconButton(onClick = onClearQuery) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear search",
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )

        if (uiState.isSearching && (uiState.results.isNotEmpty() || uiState.hashtagResults.isNotEmpty())) {
            LinearProgressIndicator(
                color = TimeHopCoral,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                !hasActiveQuery -> {
                    when {
                        uiState.isLoadingExplore && uiState.explorePosts.isEmpty() -> {
                            LinearProgressIndicator(
                                color = TimeHopCoral,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        uiState.exploreError != null && uiState.explorePosts.isEmpty() -> {
                            SearchErrorColumn(
                                message = uiState.exploreError,
                                onRetry = onRetryExplore,
                            )
                        }
                        uiState.explorePosts.isEmpty() -> {
                            EmptyTabPlaceholder(
                                icon = Icons.Outlined.Search,
                                title = "Explore TimeHop",
                                subtitle = "Search by name, @username, or #hashtag to discover posts.",
                            )
                        }
                        else -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                Text(
                                    text = "Explore",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                                PostMediaGrid(
                                    posts = uiState.explorePosts,
                                    onPostClick = onPostClick,
                                )
                            }
                        }
                    }
                }
                uiState.isSearching && uiState.results.isEmpty() && uiState.hashtagResults.isEmpty() -> {
                    UserListSkeleton()
                }
                uiState.errorMessage != null && uiState.results.isEmpty() && uiState.hashtagResults.isEmpty() -> {
                    SearchErrorColumn(
                        message = uiState.errorMessage,
                        onRetry = onSearchSubmit,
                    )
                }
                uiState.isHashtagQuery -> {
                    if (uiState.hasSearched && uiState.hashtagResults.isEmpty()) {
                        val tagLabel = PostValidator.normalizeHashtag(trimmedQuery)
                        EmptyTabPlaceholder(
                            icon = Icons.Outlined.Tag,
                            title = "No posts for #$tagLabel",
                            subtitle = "Be the first to share a post with #$tagLabel in its caption.",
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                        ) {
                            PostMediaGrid(
                                posts = uiState.hashtagResults,
                                onPostClick = onPostClick,
                            )
                        }
                    }
                }
                uiState.hasSearched && uiState.results.isEmpty() -> {
                    EmptyTabPlaceholder(
                        icon = Icons.Outlined.Search,
                        title = "No users found",
                        subtitle = "No profiles matched \"$trimmedQuery\".",
                    )
                }
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(
                            items = uiState.results,
                            key = { it.uid },
                        ) { user ->
                            UserListItemRow(
                                photoUrl = user.photoUrl,
                                displayName = user.displayName,
                                username = user.username,
                                onClick = { onUserClick(user.uid) },
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = TimeHopBorder)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchErrorColumn(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        TextButton(onClick = onRetry) {
            Text(text = "Retry", color = TimeHopCoral)
        }
    }
}
