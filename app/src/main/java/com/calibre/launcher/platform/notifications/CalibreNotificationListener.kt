package com.calibre.launcher.platform.notifications

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Opt-in, 100% offline NotificationListenerService.
 * Exposes unread counts ([2]) and active media playback packages (PLAYING)
 * strictly in-memory for inline typographic indicators on the dial.
 */
class CalibreNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        recompute()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        recompute()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        recompute()
    }

    private fun recompute() {
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        val counts = mutableMapOf<String, Int>()
        val mediaPkgs = mutableSetOf<String>()

        for (sbn in active) {
            val pkg = sbn.packageName ?: continue
            val notification = sbn.notification ?: continue
            val isMedia = notification.category == Notification.CATEGORY_TRANSPORT ||
                notification.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
            if (isMedia) {
                mediaPkgs += pkg
            } else if (!sbn.isOngoing) {
                counts[pkg] = (counts[pkg] ?: 0) + 1
            }
        }
        _unreadCounts.value = counts
        _playingPackages.value = mediaPkgs
    }

    companion object {
        private val _unreadCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
        val unreadCounts: StateFlow<Map<String, Int>> = _unreadCounts.asStateFlow()

        private val _playingPackages = MutableStateFlow<Set<String>>(emptySet())
        val playingPackages: StateFlow<Set<String>> = _playingPackages.asStateFlow()

        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            val target = ComponentName(context, CalibreNotificationListener::class.java).flattenToString()
            return flat.contains(target)
        }
    }
}
