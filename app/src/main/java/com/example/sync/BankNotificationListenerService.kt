package com.example.sync

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/**
 * Local-only Android NotificationListenerService for FINOVA Bank Sync.
 *
 * - Processes notifications strictly from bank packages explicitly configured by the user.
 * - Never posts transactions automatically: detected operations are queued as PENDING.
 */
class BankNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null || sbn.isOngoing) return
        val pkg = sbn.packageName ?: return
        val ctx = applicationContext

        runCatching {
            val state = BankSyncHub.ensureLoaded(ctx)
            val matchedBank = state.bankConfigs.firstOrNull {
                it.enabled && it.packageName.isNotBlank() && it.packageName.equals(pkg, ignoreCase = true)
            } ?: return

            val extras = sbn.notification?.extras ?: return
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
            val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty().trim()
            val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
            val body = bigText.ifBlank { normalText }

            if (title.isBlank() && body.isBlank()) return

            val adapter = BankAdapterRegistry.forBank(matchedBank.bankId)
            val parsed = adapter.parseNotification(
                title = title,
                body = body,
                packageName = pkg,
                timestampMillis = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
            ) ?: return

            BankSyncHub.enqueueDetection(
                context = ctx,
                candidate = parsed,
                markRealNotification = true
            )
        }.onFailure { err ->
            Log.w(TAG, "Notification parse error for $pkg", err)
            BankSyncHub.logError(ctx, pkg, err.localizedMessage ?: "Error al procesar notificación.")
        }
    }

    companion object {
        private const val TAG = "FinovaBankListener"

        fun isListenerEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                .orEmpty()
            val cn = ComponentName(context, BankNotificationListenerService::class.java).flattenToString()
            return flat.split(":").any { it.equals(cn, ignoreCase = true) }
        }

        fun openNotificationListenerSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
