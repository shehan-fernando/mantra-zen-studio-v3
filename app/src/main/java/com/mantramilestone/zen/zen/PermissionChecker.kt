package com.mantramilestone.zen.zen

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat

@Immutable
data class ZenPermissionStatus(
    val dndAccess: Boolean = false,
    val notificationListener: Boolean = false,
    val phoneAndCallLog: Boolean = false,
    val contacts: Boolean = false,
    val postNotifications: Boolean = true
) {
    val allCoreGranted: Boolean
        get() = dndAccess && notificationListener && phoneAndCallLog

    val grantedCoreCount: Int
        get() = listOf(dndAccess, notificationListener, phoneAndCallLog).count { it }
}

object PermissionChecker {

    fun hasDndPermission(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.isNotificationPolicyAccessGranted
    }

    fun hasNotificationListenerPermission(context: Context): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        val expectedComponent = ComponentName(context, ZenNotificationListenerService::class.java)
            .flattenToString()
        return enabledListeners.split(":").any { it.equals(expectedComponent, ignoreCase = true) }
    }

    fun hasPhoneAndCallLogPermissions(context: Context): Boolean {
        val phone = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        val callLog = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
        return phone && callLog
    }

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasPostNotificationsPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun getStatus(context: Context): ZenPermissionStatus {
        return ZenPermissionStatus(
            dndAccess = hasDndPermission(context),
            notificationListener = hasNotificationListenerPermission(context),
            phoneAndCallLog = hasPhoneAndCallLogPermissions(context),
            contacts = hasContactsPermission(context),
            postNotifications = hasPostNotificationsPermission(context)
        )
    }
}
