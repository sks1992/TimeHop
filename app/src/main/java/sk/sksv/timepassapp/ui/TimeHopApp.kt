package sk.sksv.timepassapp.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import sk.sksv.timepassapp.core.model.AuthSessionState
import sk.sksv.timepassapp.core.model.DeepLinkTarget
import sk.sksv.timepassapp.feature.auth.ui.AuthNavHost
import sk.sksv.timepassapp.feature.auth.ui.ProfileSetupRoute
import sk.sksv.timepassapp.navigation.AppRoutes
import sk.sksv.timepassapp.navigation.TimeHopNavHost
import sk.sksv.timepassapp.navigation.TopLevelDestination

/** Root app composable wired to [TimeHopSessionViewModel] for auth gating and offline banner. */
@Composable
fun TimeHopApp(
    modifier: Modifier = Modifier,
    sessionViewModel: TimeHopSessionViewModel = hiltViewModel(),
) {
    val sessionState by sessionViewModel.sessionState.collectAsStateWithLifecycle()
    val isOnline by sessionViewModel.isOnline.collectAsStateWithLifecycle()
    val pendingDeepLink by sessionViewModel.pendingDeepLink.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var promptedPushForUid by rememberSaveable { mutableStateOf<String?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        sessionViewModel.onPushPermissionChanged(granted)
    }

    LaunchedEffect(sessionState) {
        val authedUid = (sessionState as? AuthSessionState.Authenticated)?.uid ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && promptedPushForUid != authedUid) {
            promptedPushForUid = authedUid
            val alreadyGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!alreadyGranted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    TimeHopRoot(
        sessionState = sessionState,
        isOnline = isOnline,
        pendingDeepLink = pendingDeepLink,
        onDeepLinkConsumed = sessionViewModel::consumePendingDeepLink,
        onScreenViewed = sessionViewModel::onScreenViewed,
        onSignOut = sessionViewModel::onSignOut,
        modifier = modifier,
    )
}

/** Stateless root gate switching between loading, auth flow, and the signed-in main shell. */
@Composable
fun TimeHopRoot(
    sessionState: AuthSessionState,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    isOnline: Boolean = true,
    pendingDeepLink: DeepLinkTarget? = null,
    onDeepLinkConsumed: () -> Unit = {},
    onScreenViewed: (String) -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        AnimatedVisibility(
            visible = !isOnline,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            OfflineConnectivityBanner(
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when (sessionState) {
                AuthSessionState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                AuthSessionState.Unauthenticated -> {
                    AuthNavHost(modifier = Modifier.fillMaxSize())
                }
                is AuthSessionState.NeedsProfileSetup -> {
                    ProfileSetupRoute(
                        suggestedDisplayName = sessionState.suggestedDisplayName,
                        onSignOut = onSignOut,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                is AuthSessionState.Authenticated -> {
                    TimeHopMainShell(
                        currentUserId = sessionState.uid,
                        pendingDeepLink = pendingDeepLink,
                        onDeepLinkConsumed = onDeepLinkConsumed,
                        onScreenViewed = onScreenViewed,
                        onSignOut = onSignOut,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineConnectivityBanner(
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "You're offline · Showing cached content",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

/** Signed-in shell providing the 4-tab bottom navigation bar and tab host. */
@Composable
fun TimeHopMainShell(
    currentUserId: String = "preview",
    pendingDeepLink: DeepLinkTarget? = null,
    onDeepLinkConsumed: () -> Unit = {},
    onScreenViewed: (String) -> Unit = {},
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    LaunchedEffect(pendingDeepLink, currentUserId) {
        when (pendingDeepLink) {
            is DeepLinkTarget.PostDetail -> {
                navController.navigate(AppRoutes.postDetail(pendingDeepLink.postId)) {
                    launchSingleTop = true
                }
                onDeepLinkConsumed()
            }
            is DeepLinkTarget.UserProfile -> {
                navController.navigate(AppRoutes.userProfile(pendingDeepLink.userId)) {
                    launchSingleTop = true
                }
                onDeepLinkConsumed()
            }
            is DeepLinkTarget.UserMention -> {
                navController.navigate(AppRoutes.userProfileByMention(pendingDeepLink.username)) {
                    launchSingleTop = true
                }
                onDeepLinkConsumed()
            }
            null -> Unit
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route
    val showBottomBar = TopLevelDestination.entries.any { it.route == currentRoute }

    LaunchedEffect(currentRoute) {
        val route = currentRoute ?: return@LaunchedEffect
        onScreenViewed(route)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                TimeHopBottomBar(
                    currentRouteHierarchy = currentDestination?.hierarchy?.mapNotNull { it.route }.orEmpty().toSet(),
                    onNavigate = { destination ->
                        navController.navigate(destination.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        TimeHopNavHost(
            navController = navController,
            currentUserId = currentUserId,
            onSignOut = onSignOut,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

@Composable
private fun TimeHopBottomBar(
    currentRouteHierarchy: Set<String>,
    onNavigate: (TopLevelDestination) -> Unit,
) {
    Column {
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = destination.route in currentRouteHierarchy
                val label = stringResource(id = destination.labelResId)
                NavigationBarItem(
                    selected = selected,
                    onClick = { onNavigate(destination) },
                    icon = {
                        Icon(
                            imageVector = if (selected) {
                                destination.selectedIcon
                            } else {
                                destination.unselectedIcon
                            },
                            contentDescription = label,
                        )
                    },
                    label = { Text(text = label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}
