package com.mantramilestone.zen.bridge

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.webkit.JavascriptInterface
import com.mantramilestone.zen.zen.PermissionChecker
import com.mantramilestone.zen.zen.ZenSessionState
import org.json.JSONObject

/**
 * Bidirectional bridge exposed to the hosted web app as `window.AndroidBridge`.
 */
class ZenBridge(
    private val context: Context,
    private val onEnterZenRequested: (phoneNumber: String?, contactName: String?) -> Unit,
    private val onExitZenRequested: () -> Unit,
    private val onSaveContactRequested: (name: String, phoneNumber: String) -> Unit,
    private val onOpenNativeSettings: () -> Unit,
    private val onOpenPermissions: () -> Unit,
    private val onPickContactRequested: () -> Unit
) {

    @JavascriptInterface
    fun enterZenMode(allowedNumber: String?) {
        onEnterZenRequested(allowedNumber, null)
    }

    @JavascriptInterface
    fun enterZenModeWithContact(allowedNumber: String?, allowedName: String?) {
        onEnterZenRequested(allowedNumber, allowedName)
    }

    @JavascriptInterface
    fun exitZenMode() {
        onExitZenRequested()
    }

    @JavascriptInterface
    fun setAllowedContact(name: String?, phoneNumber: String?) {
        onSaveContactRequested(name.orEmpty(), phoneNumber.orEmpty())
    }

    @JavascriptInterface
    fun pickEmergencyContact() {
        onPickContactRequested()
    }

    @JavascriptInterface
    fun isNativeApp(): Boolean = true

    @JavascriptInterface
    fun hasDndPermission(): Boolean = PermissionChecker.hasDndPermission(context)

    @JavascriptInterface
    fun hasNotificationListenerPermission(): Boolean =
        PermissionChecker.hasNotificationListenerPermission(context)

    @JavascriptInterface
    fun hasAllZenPermissions(): Boolean = PermissionChecker.getStatus(context).allCoreGranted

    @JavascriptInterface
    fun requestDndPermission() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    @JavascriptInterface
    fun openNativeZenSettings() {
        onOpenNativeSettings()
    }

    @JavascriptInterface
    fun openNativePermissions() {
        onOpenPermissions()
    }

    @JavascriptInterface
    fun getNativeStateJson(): String {
        val contact = ZenSessionState.activeContact
        val perms = PermissionChecker.getStatus(context)
        return JSONObject().apply {
            put("isNativeApp", true)
            put("isZenActive", ZenSessionState.isZenActive)
            put("contactName", contact.name)
            put("contactPhone", contact.phoneNumber)
            put("hasDndPermission", perms.dndAccess)
            put("hasNotificationListener", perms.notificationListener)
            put("hasPhonePermissions", perms.phoneAndCallLog)
            put("allCorePermissionsGranted", perms.allCoreGranted)
        }.toString()
    }

    @JavascriptInterface
    fun getAllowedContactJson(): String = getNativeStateJson()
}
