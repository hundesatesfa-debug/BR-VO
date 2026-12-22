package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalExamColors
import com.example.ui.theme.MonoFontFamily
import com.example.update.UpdateStatus
import com.example.update.UpdateUiState
import java.util.Locale

@Composable
fun AppUpdateDialog(
    state: UpdateUiState,
    onUpdateNow: () -> Unit,
    onInstallNow: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onCancelDownload: () -> Unit,
    onLater: () -> Unit,
) {
    val release = state.activeRelease ?: return
    val status = state.status
    val examColors = LocalExamColors.current

    val title = when (status) {
        is UpdateStatus.UpdateAvailable -> "Update Available"
        is UpdateStatus.Downloading -> "Downloading Update..."
        is UpdateStatus.Verifying -> "Verifying APK..."
        is UpdateStatus.ReadyToInstall -> "Ready to Install"
        is UpdateStatus.PermissionRequired -> "Allow App Installs"
        is UpdateStatus.Installing -> "Opening Installer..."
        is UpdateStatus.Error -> "Update Error"
        else -> "App Update"
    }

    val headerIcon = when (status) {
        is UpdateStatus.PermissionRequired -> Icons.Rounded.Security
        is UpdateStatus.ReadyToInstall, is UpdateStatus.Installing -> Icons.Rounded.InstallMobile
        is UpdateStatus.Error -> Icons.Rounded.ErrorOutline
        is UpdateStatus.Downloading -> Icons.Rounded.Download
        else -> Icons.Rounded.SystemUpdate
    }

    AlertDialog(
        onDismissRequest = {
            if (status !is UpdateStatus.Verifying && status !is UpdateStatus.Downloading) {
                onLater()
            }
        },
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            val isErr = status is UpdateStatus.Error
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        if (isErr) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = headerIcon,
                    contentDescription = null,
                    tint = if (isErr) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Version pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "New version: v${release.versionName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Installed: v${state.currentVersionName} (${state.currentVersionCode}) → Build ${release.versionCode}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (release.apkSizeBytes > 0L) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = formatMegabytes(release.apkSizeBytes),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                when (status) {
                    is UpdateStatus.UpdateAvailable -> {
                        Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ReleaseNotesCard(notes = release.releaseNotes)
                        Text(
                            text = "Your account, exam progress, bookmarks, and saved PDFs will be kept safely.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    is UpdateStatus.Downloading -> {
                        LinearProgressIndicator(
                            progress = { status.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .testTag("update_download_progress"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${formatMegabytes(status.bytesDownloaded)} / ${formatMegabytes(status.totalBytes)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${status.progressPercent}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    is UpdateStatus.Verifying -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = "Checking APK integrity and signing certificate...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is UpdateStatus.ReadyToInstall -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = examColors.correctBg,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = examColors.correct,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = status.statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = examColors.correct,
                                )
                            }
                        }
                        Text(
                            text = "Tap Install Update to open Android's official installer. Your data will stay untouched.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    is UpdateStatus.PermissionRequired -> {
                        Text(
                            text = "Android requires your permission once before BR@VO can launch the update installer:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text("1. Tap \"Open Settings\" below.", style = MaterialTheme.typography.bodySmall)
                                Text("2. Turn on \"Allow from this source\".", style = MaterialTheme.typography.bodySmall)
                                Text("3. Press Back to return to BR@VO and tap \"Install Update\".", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    is UpdateStatus.Installing -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = "Approve the update in Android's package installer window.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is UpdateStatus.Error -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = status.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    else -> Unit
                }
            }
        },
        confirmButton = {
            when (status) {
                is UpdateStatus.UpdateAvailable -> {
                    Button(
                        onClick = onUpdateNow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_now_button"),
                    ) {
                        Text("Update Now")
                    }
                }

                is UpdateStatus.Error -> {
                    if (status.canRetry) {
                        Button(
                            onClick = onUpdateNow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("update_retry_button"),
                        ) {
                            Text("Try Again")
                        }
                    }
                }

                is UpdateStatus.ReadyToInstall -> {
                    Button(
                        onClick = onInstallNow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_install_button"),
                    ) {
                        Text("Install Update")
                    }
                }

                is UpdateStatus.PermissionRequired -> {
                    Button(
                        onClick = onOpenInstallPermission,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_open_settings_button"),
                    ) {
                        Text("Open Settings")
                    }
                }

                else -> Unit
            }
        },
        dismissButton = {
            when (status) {
                is UpdateStatus.Downloading -> {
                    TextButton(
                        onClick = onCancelDownload,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_cancel_download_button"),
                    ) {
                        Text("Cancel")
                    }
                }

                is UpdateStatus.Verifying -> Unit

                else -> {
                    TextButton(
                        onClick = onLater,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_later_button"),
                    ) {
                        Text("Later")
                    }
                }
            }
        },
    )
}

@Composable
private fun ReleaseNotesCard(notes: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "What's New",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun AppUpdateSettingsSection(
    state: UpdateUiState,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
) {
    val examColors = LocalExamColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "App Updates",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "BR@VO v${state.currentVersionName} • Build ${state.currentVersionCode}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            val statusText = when (val s = state.status) {
                is UpdateStatus.Checking -> "Checking GitHub for the latest version..."
                is UpdateStatus.UpToDate -> s.message
                is UpdateStatus.UpdateAvailable -> "${s.message} (v${s.release.versionName})"
                is UpdateStatus.Downloading -> "Downloading v${s.release.versionName}... ${s.progressPercent}%"
                is UpdateStatus.Verifying -> "Verifying downloaded update..."
                is UpdateStatus.ReadyToInstall -> "v${s.release.versionName} is ready to install."
                is UpdateStatus.PermissionRequired -> "Permission needed to install v${s.release.versionName}."
                is UpdateStatus.Installing -> "Installer open for v${s.release.versionName}."
                is UpdateStatus.Error -> s.message
                UpdateStatus.Idle -> state.lastCheckMessage
            }

            if (!statusText.isNullOrBlank()) {
                val color = when (state.status) {
                    is UpdateStatus.UpToDate -> examColors.correct
                    is UpdateStatus.Error -> MaterialTheme.colorScheme.error
                    is UpdateStatus.UpdateAvailable, is UpdateStatus.ReadyToInstall -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = color,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onCheckForUpdates,
                    enabled = !state.isChecking && !state.isDownloading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_check_updates_button"),
                ) {
                    if (state.isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text("Checking...")
                    } else {
                        Text("Check for Updates")
                    }
                }

                if (state.activeRelease != null && !state.isExamActive) {
                    Button(
                        onClick = onOpenUpdateDialog,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_view_update_button"),
                    ) {
                        Text(
                            if (state.status is UpdateStatus.ReadyToInstall) "Install" else "View",
                        )
                    }
                }
            }
        }
    }
}

private fun formatMegabytes(bytes: Long): String {
    if (bytes <= 0L) return "0.0 MB"
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
