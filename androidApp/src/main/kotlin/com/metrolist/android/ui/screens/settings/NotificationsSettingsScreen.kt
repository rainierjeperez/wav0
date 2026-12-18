package com.metrolist.android.ui.screens.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.settings_notification_access_summary
import com.metrolist.shared.generated.resources.updates_notification_settings
import com.metrolist.shared.generated.resources.updates_notifications
import com.metrolist.shared.generated.resources.wav0_notifications_title
import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.settings.Settings as AppSettings

/** WAV0: the app's notifications in one place, apart from Updates. */
@Composable
fun NotificationsSettingsScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    var notificationsAllowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var updateNotifications by remember { mutableStateOf(AppSettings.shared.updateNotifications) }
    LifecycleResumeEffect(context) {
        notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            AppSettings.shared.updateNotifications = granted
            updateNotifications = granted
            notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

    SettingsSubScreen(
        title = stringResource(Res.string.wav0_notifications_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            items =
                listOf(
                    switchSettingsItem(
                        title = stringResource(Res.string.updates_notifications),
                        wrapTitle = true,
                        checked = updateNotifications && notificationsAllowed,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else if (enabled && !notificationsAllowed) {
                                AppSettings.shared.updateNotifications = true
                                updateNotifications = true
                                context.startActivitySafely(appNotificationSettingsIntent(context))
                            } else {
                                AppSettings.shared.updateNotifications = enabled
                                updateNotifications = enabled
                            }
                        },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.updates_notification_settings),
                        onClick = { context.startActivitySafely(appNotificationSettingsIntent(context)) },
                        description = stringResource(Res.string.settings_notification_access_summary),
                    ),
                ),
        )
    }
}

// Per-app notification settings only exist from Android 8; older versions manage them on the app details page.
internal fun appNotificationSettingsIntent(context: Context): Intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
    }
