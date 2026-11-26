package com.mantramilestone.zen.zen

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Monitors incoming cellular calls ONLY while Zen Mode is active.
 * Truecaller remains the permanent default Call Screening app; non-allowed calls are silenced only.
 */
class ZenCallMonitor(
    private val context: Context,
    private val policyController: ZenPolicyController
) {
    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager

    private var isRegistered = false
    private var telephonyCallback: TelephonyCallback? = null

    private val phoneStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
            if (!ZenSessionState.isZenActive) return

            val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
            when (state) {
                TelephonyManager.EXTRA_STATE_RINGING -> {
                    @Suppress("DEPRECATION")
                    val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                    if (incomingNumber.isNullOrBlank()) return
                    handleIncomingNumber(incomingNumber)
                }

                TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                    policyController.stopFallbackRingtone()
                }

                TelephonyManager.EXTRA_STATE_IDLE -> {
                    if (ZenSessionState.state.value.isEmergencyBypassActive &&
                        ZenSessionState.state.value.lastBypassSource == SOURCE_CELLULAR
                    ) {
                        policyController.endEmergencyCallBypass()
                    } else {
                        policyController.stopFallbackRingtone()
                    }
                }
            }
        }
    }

    fun start() {
        if (isRegistered) return
        if (!hasPhonePermissions()) {
            Log.w(TAG, "READ_PHONE_STATE not granted; cellular emergency bypass inactive.")
            return
        }

        val filter = IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
        ContextCompat.registerReceiver(
            context,
            phoneStateReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    if (state == TelephonyManager.CALL_STATE_OFFHOOK) {
                        policyController.stopFallbackRingtone()
                    } else if (state == TelephonyManager.CALL_STATE_IDLE) {
                        if (ZenSessionState.state.value.isEmergencyBypassActive &&
                            ZenSessionState.state.value.lastBypassSource == SOURCE_CELLULAR
                        ) {
                            policyController.endEmergencyCallBypass()
                        }
                    }
                }
            }
            try {
                telephonyManager.registerTelephonyCallback(context.mainExecutor, callback)
                telephonyCallback = callback
            } catch (e: SecurityException) {
                Log.w(TAG, "Could not register TelephonyCallback", e)
            }
        }

        isRegistered = true
    }

    fun stop() {
        if (!isRegistered) return
        try {
            context.unregisterReceiver(phoneStateReceiver)
        } catch (_: IllegalArgumentException) {
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            telephonyCallback?.let {
                try {
                    telephonyManager.unregisterTelephonyCallback(it)
                } catch (_: Exception) {
                }
            }
            telephonyCallback = null
        }

        isRegistered = false
    }

    private fun handleIncomingNumber(incomingNumber: String) {
        val allowed = ZenSessionState.activeContact
        if (ContactMatcher.isAllowedPhoneNumber(context, incomingNumber, allowed)) {
            Log.i(TAG, "Allowed emergency cellular caller detected; lifting Zen DND.")
            policyController.temporarilyAllowEmergencyCall(
                source = SOURCE_CELLULAR,
                playFallbackRingtone = true
            )
        } else {
            Log.d(TAG, "Non-allowed cellular call silenced by Zen DND.")
        }
    }

    private fun hasPhonePermissions(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        private const val TAG = "ZenCallMonitor"
        private const val SOURCE_CELLULAR = "cellular"
    }
}
