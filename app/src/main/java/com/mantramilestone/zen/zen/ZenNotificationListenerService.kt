package com.mantramilestone.zen.zen

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.mantramilestone.zen.MantraZenApp

/**
 * Filters WhatsApp / WhatsApp Business incoming calls and suppresses distracting notifications
 * ONLY while Zen Mode is active.
 */
class ZenNotificationListenerService : NotificationListenerService() {

    private var activeEmergencyWhatsAppKey: String? = null

    private val policyController: ZenPolicyController
        get() = (application as MantraZenApp).zenPolicyController

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!ZenSessionState.isZenActive) return
        if (sbn.packageName == packageName) return

        val pkg = sbn.packageName
        if (pkg in WHATSAPP_PACKAGES) {
            handleWhatsAppNotification(sbn)
            return
        }

        if (!sbn.isOngoing && sbn.isClearable) {
            try {
                cancelNotification(sbn.key)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to cancel notification from $pkg", e)
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.key == activeEmergencyWhatsAppKey) {
            activeEmergencyWhatsAppKey = null
            if (ZenSessionState.state.value.lastBypassSource == SOURCE_WHATSAPP) {
                policyController.endEmergencyCallBypass()
            }
        }
    }

    private fun handleWhatsAppNotification(sbn: StatusBarNotification) {
        val notification = sbn.notification
        val extras = notification.extras ?: return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val bigTitle = extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()

        val isIncomingCall = isWhatsAppIncomingCall(notification, text, bigText)
        val allowedContact = ZenSessionState.activeContact

        if (isIncomingCall && ContactMatcher.matchesWhatsAppCaller(
                fields = listOf(title, bigTitle, text, bigText, subText),
                allowedContact = allowedContact
            )
        ) {
            Log.i(TAG, "Allowed emergency WhatsApp call detected; lifting Zen DND.")
            activeEmergencyWhatsAppKey = sbn.key
            policyController.temporarilyAllowEmergencyCall(
                source = SOURCE_WHATSAPP,
                playFallbackRingtone = true
            )
            return
        }

        try {
            cancelNotification(sbn.key)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to cancel WhatsApp notification", e)
        }
    }

    private fun isWhatsAppIncomingCall(
        notification: Notification,
        text: String?,
        bigText: String?
    ): Boolean {
        if (notification.category == Notification.CATEGORY_CALL) return true
        if (notification.fullScreenIntent != null) return true

        val actionTitles = notification.actions?.mapNotNull { it.title?.toString()?.lowercase() }.orEmpty()
        if (actionTitles.any { it.contains("answer") || it.contains("accept") || it.contains("decline") }) {
            return true
        }

        val body = "${text.orEmpty()} ${bigText.orEmpty()}".lowercase()
        return body.contains("incoming voice call") ||
            body.contains("incoming video call") ||
            body.contains("whatsapp voice call") ||
            body.contains("whatsapp video call")
    }

    companion object {
        private const val TAG = "ZenNotifListener"
        private const val SOURCE_WHATSAPP = "whatsapp"
        private val WHATSAPP_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b"
        )
    }
}
