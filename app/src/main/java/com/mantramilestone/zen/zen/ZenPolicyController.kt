package com.mantramilestone.zen.zen

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import com.mantramilestone.zen.data.EmergencyContact
import com.mantramilestone.zen.data.SavedDndSnapshot
import com.mantramilestone.zen.data.ZenPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manages Android Do Not Disturb (DND) policies during Zen Mode without ever touching
 * RoleManager.ROLE_CALL_SCREENING — keeping Truecaller permanently as the default caller ID app.
 */
class ZenPolicyController(
    private val context: Context,
    private val preferencesRepository: ZenPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Volatile
    private var activeEmergencyRingtone: Ringtone? = null

    fun hasDndPermission(): Boolean = notificationManager.isNotificationPolicyAccessGranted

    fun enterZenMode(contact: EmergencyContact) {
        ZenSessionState.setZenActive(active = true, contact = contact)
        if (!hasDndPermission()) {
            Log.w(TAG, "DND permission missing; Zen Mode running without system DND.")
            return
        }

        scope.launch {
            try {
                val existingSnapshot = preferencesRepository.getDndSnapshot()
                if (!existingSnapshot.hasSnapshot) {
                    val currentPolicy = notificationManager.notificationPolicy
                    preferencesRepository.saveDndSnapshot(
                        SavedDndSnapshot(
                            hasSnapshot = true,
                            interruptionFilter = notificationManager.currentInterruptionFilter,
                            priorityCategories = currentPolicy.priorityCategories,
                            priorityCallSenders = currentPolicy.priorityCallSenders,
                            priorityMessageSenders = currentPolicy.priorityMessageSenders,
                            suppressedVisualEffects = currentPolicy.suppressedVisualEffects
                        )
                    )
                }
                applySilentZenPolicy()
            } catch (e: SecurityException) {
                Log.e(TAG, "Failed to engage Zen DND policy", e)
            }
        }
    }

    fun temporarilyAllowEmergencyCall(source: String, playFallbackRingtone: Boolean = false) {
        if (!ZenSessionState.isZenActive) return
        ZenSessionState.setEmergencyBypass(active = true, source = source)

        if (hasDndPermission()) {
            try {
                notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            } catch (e: SecurityException) {
                Log.e(TAG, "Unable to lift DND for emergency call", e)
            }
        }

        if (playFallbackRingtone) {
            startAlarmChannelFallbackRing()
        }
    }

    fun endEmergencyCallBypass() {
        stopFallbackRingtone()
        ZenSessionState.setEmergencyBypass(active = false)
        if (ZenSessionState.isZenActive && hasDndPermission()) {
            try {
                applySilentZenPolicy()
            } catch (e: SecurityException) {
                Log.e(TAG, "Unable to re-apply Zen DND after emergency call", e)
            }
        }
    }

    fun exitZenMode() {
        stopFallbackRingtone()
        ZenSessionState.setZenActive(active = false, contact = ZenSessionState.activeContact)

        if (!hasDndPermission()) return

        scope.launch {
            try {
                val snapshot = preferencesRepository.getDndSnapshot()
                if (snapshot.hasSnapshot) {
                    val restoredPolicy = NotificationManager.Policy(
                        snapshot.priorityCategories,
                        snapshot.priorityCallSenders,
                        snapshot.priorityMessageSenders,
                        snapshot.suppressedVisualEffects
                    )
                    notificationManager.notificationPolicy = restoredPolicy
                    if (snapshot.interruptionFilter != -1) {
                        notificationManager.setInterruptionFilter(snapshot.interruptionFilter)
                    } else {
                        notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                    }
                    preferencesRepository.clearDndSnapshot()
                } else {
                    notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                }
            } catch (e: SecurityException) {
                Log.e(TAG, "Failed to restore pre-Zen DND policy", e)
            }
        }
    }

    fun restoreDndIfOrphaned() {
        if (ZenSessionState.isZenActive || !hasDndPermission()) return
        scope.launch {
            val snapshot = preferencesRepository.getDndSnapshot()
            if (snapshot.hasSnapshot) {
                exitZenMode()
            }
        }
    }

    private fun applySilentZenPolicy() {
        val suppressedVisuals = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            NotificationManager.Policy.SUPPRESSED_EFFECT_FULL_SCREEN_INTENT or
                NotificationManager.Policy.SUPPRESSED_EFFECT_PEEK or
                NotificationManager.Policy.SUPPRESSED_EFFECT_LIGHTS or
                NotificationManager.Policy.SUPPRESSED_EFFECT_AMBIENT
        } else {
            @Suppress("DEPRECATION")
            NotificationManager.Policy.SUPPRESSED_EFFECT_SCREEN_ON or
                NotificationManager.Policy.SUPPRESSED_EFFECT_SCREEN_OFF
        }

        val zenPolicy = NotificationManager.Policy(
            NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS,
            NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
            NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
            suppressedVisuals
        )
        notificationManager.notificationPolicy = zenPolicy
        notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
    }

    private fun startAlarmChannelFallbackRing() {
        try {
            stopFallbackRingtone()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = true
            }
            ringtone.play()
            activeEmergencyRingtone = ringtone
        } catch (e: Exception) {
            Log.w(TAG, "Fallback ringtone skipped", e)
        }
    }

    fun stopFallbackRingtone() {
        try {
            activeEmergencyRingtone?.stop()
        } catch (_: Exception) {
        } finally {
            activeEmergencyRingtone = null
        }
    }

    companion object {
        private const val TAG = "ZenPolicyController"
    }
}
