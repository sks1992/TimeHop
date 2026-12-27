package sk.sksv.timepassapp.feature.profile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.HorizontalDivider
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.sksv.timepassapp.core.designsystem.component.EmptyTabPlaceholder
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.component.UserListItemRow
import sk.sksv.timepassapp.core.designsystem.component.UserListSkeleton
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopBorder
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral

@Composable
fun FollowListRoute(
    targetUid: String,
    listType: FollowListType,
    onUserClick: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FollowListViewModel = hiltViewModel(),
) {
    LaunchedEffect(targetUid, listType) {
        viewModel.load(uid = targetUid, type = listType)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    FollowListScreen(
        listType = listType,
        uiState = uiState,
        onUserClick = onUserClick,
        onRetry = viewModel::retry,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

@Composable
fun FollowListScreen(
    listType: FollowListType,
    uiState: FollowListUiState,
    onUserClick: (String) -> Unit,
    onRetry: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TimeHopTopBar(
            title = listType.title,
            onNavigateBack = onNavigateBack,
        )

        when {
            uiState.isLoading -> {
                UserListSkeleton()
            }
            uiState.errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = uiState.errorMessage,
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
            uiState.users.isEmpty() -> {
                EmptyTabPlaceholder(
                    icon = Icons.Outlined.Group,
                    title = listType.emptyTitle,
                    subtitle = listType.emptySubtitle,
                )
            }
            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(items = uiState.users, key = { it.uid }) { user ->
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
