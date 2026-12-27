package sk.sksv.timepassapp.feature.profile.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.sksv.timepassapp.BuildConfig
import sk.sksv.timepassapp.core.designsystem.component.TimeHopTopBar
import sk.sksv.timepassapp.core.designsystem.component.UserAvatar
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopCoral
import sk.sksv.timepassapp.core.model.ThemePreference
import sk.sksv.timepassapp.feature.auth.domain.usecase.DeleteAccountUseCase

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsRoute(
    currentUid: String,
    onEditProfileClick: () -> Unit,
    onSignOut: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    LaunchedEffect(currentUid) {
        viewModel.load(currentUid)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showLogOutDialog by rememberSaveable { mutableStateOf(false) }
    var showBlockedSheet by rememberSaveable { mutableStateOf(false) }

    fun checkPushPermissionGranted(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
    }

    var isPushPermissionGranted by rememberSaveable { mutableStateOf(checkPushPermissionGranted()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isPushPermissionGranted = checkPushPermissionGranted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        isPushPermissionGranted = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        if (granted) {
            viewModel.onSyncPushNotifications()
        } else {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            context.startActivity(intent)
        }
    }

    SettingsScreen(
        uiState = uiState,
        isPushPermissionGranted = isPushPermissionGranted,
        onEditProfileClick = onEditProfileClick,
        onSelectThemePreference = viewModel::onSelectThemePreference,
        onBlockedAccountsClick = { showBlockedSheet = true },
        onSendVerificationClick = viewModel::onSendVerificationEmail,
        onRefreshVerificationClick = viewModel::onRefreshVerificationStatus,
        onChangePasswordClick = viewModel::onOpenChangePassword,
        onPushNotificationsClick = {
            if (isPushPermissionGranted) {
                viewModel.onSyncPushNotifications()
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onDeleteAccountClick = viewModel::onOpenDeleteAccount,
        onDismissFeedback = viewModel::onDismissFeedback,
        onLogOutClick = { showLogOutDialog = true },
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )

    if (showBlockedSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBlockedSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = "Blocked accounts",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (uiState.blockedUsers.isEmpty()) {
                    Text(
                        text = "You have not blocked any accounts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(
                            items = uiState.blockedUsers,
                            key = { it.uid },
                        ) { blocked ->
                            val isUnblocking = blocked.uid in uiState.unblockingUids
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(
                                    photoUrl = blocked.photoUrl,
                                    displayName = blocked.displayName.ifBlank { blocked.username },
                                    size = 40.dp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = blocked.displayName.ifBlank { blocked.username.ifBlank { "User" } },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (blocked.username.isNotBlank()) {
                                        Text(
                                            text = "@${blocked.username}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { viewModel.onUnblockUser(blocked.uid) },
                                    enabled = !isUnblocking,
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp),
                                ) {
                                    if (isUnblocking) {
                                        CircularProgressIndicator(
                                            color = TimeHopCoral,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    } else {
                                        Text(text = "Unblock")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogOutDialog) {
        AlertDialog(
            onDismissRequest = { showLogOutDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(text = "Log out of TimeHop?") },
            text = { Text(text = "You can sign back in anytime with your email or Google account.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogOutDialog = false
                        onSignOut()
                    },
                ) {
                    Text(
                        text = "Log out",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogOutDialog = false }) {
                    Text(text = "Cancel")
                }
            },
        )
    }

    if (uiState.isChangePasswordOpen) {
        ChangePasswordDialog(
            isSubmitting = uiState.isChangingPassword,
            errorMessage = uiState.changePasswordError,
            onSubmit = viewModel::onSubmitChangePassword,
            onDismiss = viewModel::onDismissChangePassword,
        )
    }

    if (uiState.isDeleteAccountOpen) {
        DeleteAccountDialog(
            requiresPassword = uiState.securityStatus.hasPasswordProvider,
            isDeleting = uiState.isDeletingAccount,
            errorMessage = uiState.deleteAccountError,
            onConfirm = viewModel::onConfirmDeleteAccount,
            onDismiss = viewModel::onDismissDeleteAccount,
        )
    }
}

/** Dedicated Settings screen exposing Edit Profile, Appearance, Push Notifications, and Account Security. */
@Composable
fun SettingsScreen(
    uiState: SettingsUiState = SettingsUiState(),
    isPushPermissionGranted: Boolean = true,
    onEditProfileClick: () -> Unit = {},
    onSelectThemePreference: (ThemePreference) -> Unit = {},
    onBlockedAccountsClick: () -> Unit = {},
    onSendVerificationClick: () -> Unit = {},
    onRefreshVerificationClick: () -> Unit = {},
    onChangePasswordClick: () -> Unit = {},
    onPushNotificationsClick: () -> Unit = {},
    onDeleteAccountClick: () -> Unit = {},
    onDismissFeedback: () -> Unit = {},
    onLogOutClick: () -> Unit = {},
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TimeHopTopBar(
            title = "Settings",
            onNavigateBack = onNavigateBack,
        )

        val feedback = uiState.feedbackMessage
        if (feedback != null) {
            Surface(
                color = if (uiState.isFeedbackError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDismissFeedback),
            ) {
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (uiState.isFeedbackError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            val user = uiState.user
            if (user != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UserAvatar(
                        photoUrl = user.photoUrl,
                        displayName = user.displayName.ifBlank { user.username },
                        size = 56.dp,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        if (user.displayName.isNotBlank()) {
                            Text(
                                text = user.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (user.username.isNotBlank()) {
                            Text(
                                text = "@${user.username}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (user.email.isNotBlank()) {
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }

            SettingsSectionLabel(text = "Appearance")
            AppearanceSelectorRow(
                selected = uiState.themePreference,
                onSelect = onSelectThemePreference,
            )

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(top = 14.dp),
            )

            SettingsSectionLabel(text = "Account")

            SettingsActionRow(
                icon = Icons.Outlined.Edit,
                title = "Edit profile",
                subtitle = "Update profile photo, display name, and bio",
                showChevron = true,
                onClick = onEditProfileClick,
            )

            SettingsActionRow(
                icon = Icons.Outlined.PhotoLibrary,
                title = "Your posts",
                subtitle = "Open any post on your profile to view details or delete it",
                showChevron = false,
                onClick = null,
            )

            SettingsActionRow(
                icon = Icons.Outlined.Block,
                title = "Blocked accounts",
                subtitle = if (uiState.blockedUsers.isEmpty()) {
                    "Manage users you have blocked"
                } else {
                    "${uiState.blockedUsers.size} blocked"
                },
                showChevron = true,
                onClick = onBlockedAccountsClick,
            )

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(top = 8.dp),
            )

            SettingsSectionLabel(text = "Security & Notifications")

            val verified = uiState.securityStatus.isEmailVerified
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        enabled = !verified && !uiState.isSendingVerification,
                        onClick = onSendVerificationClick,
                    )
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (verified) Icons.Outlined.VerifiedUser else Icons.Outlined.MarkEmailRead,
                    contentDescription = null,
                    tint = if (verified) TimeHopCoral else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (verified) "Email verified" else "Verify email address",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = when {
                            verified -> uiState.securityStatus.email.ifBlank { "Verified" }
                            uiState.isSendingVerification -> "Sending verification email..."
                            else -> "Tap to send verification link"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!verified) {
                    TextButton(
                        onClick = onRefreshVerificationClick,
                        enabled = !uiState.isRefreshingVerification,
                    ) {
                        if (uiState.isRefreshingVerification) {
                            CircularProgressIndicator(
                                color = TimeHopCoral,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Text(text = "Refresh", color = TimeHopCoral)
                        }
                    }
                }
            }

            if (uiState.securityStatus.hasPasswordProvider) {
                SettingsActionRow(
                    icon = Icons.Outlined.LockReset,
                    title = "Change password",
                    subtitle = "Re-authenticate and set a new password",
                    showChevron = true,
                    onClick = onChangePasswordClick,
                )
            }

            SettingsActionRow(
                icon = Icons.Outlined.NotificationsActive,
                title = "Push notifications",
                subtitle = when {
                    uiState.isSyncingPushToken -> "Registering device for push alerts..."
                    isPushPermissionGranted -> "Enabled · Tap to refresh device push token"
                    else -> "Permission required · Tap to enable push alerts"
                },
                showChevron = !uiState.isSyncingPushToken,
                onClick = if (uiState.isSyncingPushToken) null else onPushNotificationsClick,
            )

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )

            SettingsActionRow(
                icon = Icons.AutoMirrored.Outlined.Logout,
                title = "Log out",
                subtitle = "Sign out of this device",
                tint = MaterialTheme.colorScheme.error,
                showChevron = false,
                onClick = onLogOutClick,
            )

            SettingsActionRow(
                icon = Icons.Outlined.DeleteForever,
                title = "Delete account",
                subtitle = "Permanently delete your account and handle",
                tint = MaterialTheme.colorScheme.error,
                showChevron = false,
                onClick = onDeleteAccountClick,
            )

            Spacer(modifier = Modifier.weight(1f, fill = true))
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "TimeHop · Version ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            )
        }
    }
}

@Composable
private fun AppearanceSelectorRow(
    selected: ThemePreference,
    onSelect: (ThemePreference) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ThemePreference.entries.forEach { option ->
            val isSelected = option == selected
            val icon = when (option) {
                ThemePreference.SYSTEM -> Icons.Outlined.BrightnessAuto
                ThemePreference.LIGHT -> Icons.Outlined.LightMode
                ThemePreference.DARK -> Icons.Outlined.DarkMode
            }
            Surface(
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
                modifier = Modifier
                    .weight(1f)
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) },
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    showChevron: Boolean,
    onClick: (() -> Unit)?,
    tint: Color = MaterialTheme.colorScheme.onBackground,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = tint,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChangePasswordDialog(
    isSubmitting: Boolean,
    errorMessage: String?,
    onSubmit: (currentPassword: String, newPassword: String, confirmPassword: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var currentPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var showPasswords by rememberSaveable { mutableStateOf(false) }

    val visualTransformation = if (showPasswords) {
        VisualTransformation.None
    } else {
        PasswordVisualTransformation()
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(text = "Change password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it },
                    label = { Text(text = "Current password") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    visualTransformation = visualTransformation,
                    trailingIcon = {
                        IconButton(onClick = { showPasswords = !showPasswords }) {
                            Icon(
                                imageVector = if (showPasswords) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = if (showPasswords) "Hide passwords" else "Show passwords",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text(text = "New password") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    visualTransformation = visualTransformation,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text(text = "Confirm new password") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    visualTransformation = visualTransformation,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(currentPassword, newPassword, confirmPassword) },
                enabled = !isSubmitting,
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = TimeHopCoral,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Text(text = "Update", color = TimeHopCoral, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(text = "Cancel")
            }
        },
    )
}

@Composable
private fun DeleteAccountDialog(
    requiresPassword: Boolean,
    isDeleting: Boolean,
    errorMessage: String?,
    onConfirm: (currentPassword: String, confirmationText: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var confirmationInput by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(text = "Delete account?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (requiresPassword) {
                        "This permanently removes your account, username reservation, and device push tokens. Enter your password to confirm."
                    } else {
                        "This permanently removes your account, username reservation, and device push tokens. Type ${DeleteAccountUseCase.REQUIRED_CONFIRMATION_WORD} to confirm."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (requiresPassword) {
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text(text = "Current password") },
                        singleLine = true,
                        enabled = !isDeleting,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = confirmationInput,
                        onValueChange = { confirmationInput = it },
                        label = { Text(text = "Type ${DeleteAccountUseCase.REQUIRED_CONFIRMATION_WORD}") },
                        singleLine = true,
                        enabled = !isDeleting,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(passwordInput, confirmationInput) },
                enabled = !isDeleting,
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.error,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Text(
                        text = "Delete account",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text(text = "Cancel")
            }
        },
    )
}
