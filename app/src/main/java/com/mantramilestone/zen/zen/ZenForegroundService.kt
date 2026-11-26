package com.mantramilestone.zen.zen

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mantramilestone.zen.MainActivity
import com.mantramilestone.zen.MantraZenApp
import com.mantramilestone.zen.R
import com.mantramilestone.zen.data.EmergencyContact

class ZenForegroundService : Service() {

    private lateinit var callMonitor: ZenCallMonitor

    private val policyController: ZenPolicyController
        get() = (application as MantraZenApp).zenPolicyController

    override fun onCreate() {
        super.onCreate()
        callMonitor = ZenCallMonitor(applicationContext, policyController)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ZEN -> {
                stopZenSession()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_ZEN, null -> {
                val contactName = intent?.getStringExtra(EXTRA_CONTACT_NAME).orEmpty()
                val contactPhone = intent?.getStringExtra(EXTRA_CONTACT_PHONE).orEmpty()
                val contact = EmergencyContact(name = contactName, phoneNumber = contactPhone)

                val notification = buildNotification(contact)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }

                policyController.enterZenMode(contact)
                callMonitor.start()
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        stopZenSession()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopZenSession()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopZenSession() {
        callMonitor.stop()
        policyController.exitZenMode()
    }

    private fun buildNotification(contact: EmergencyContact): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val exitZenIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ZenForegroundService::class.java).apply {
                action = ACTION_STOP_ZEN
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val subtitle = when {
            contact.name.isNotBlank() -> "Only ${contact.name} can ring through (cellular & WhatsApp)"
            contact.phoneNumber.isNotBlank() -> "Only ${contact.phoneNumber} can ring through"
            else -> "All calls and notifications are silenced"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Zen Mode Active")
            .setContentText(subtitle)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(0, "Exit Zen Mode", exitZenIntent)
            .build()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.zen_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.zen_channel_description)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "mantra_zen_protection_channel"
        private const val NOTIFICATION_ID = 10801

        const val ACTION_START_ZEN = "com.mantramilestone.zen.action.START_ZEN"
        const val ACTION_STOP_ZEN = "com.mantramilestone.zen.action.STOP_ZEN"
        const val EXTRA_CONTACT_NAME = "extra_contact_name"
        const val EXTRA_CONTACT_PHONE = "extra_contact_phone"

        fun start(context: Context, contact: EmergencyContact) {
            val intent = Intent(context, ZenForegroundService::class.java).apply {
                action = ACTION_START_ZEN
                putExtra(EXTRA_CONTACT_NAME, contact.name)
                putExtra(EXTRA_CONTACT_PHONE, contact.phoneNumber)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, ZenForegroundService::class.java).apply {
                action = ACTION_STOP_ZEN
            }
            context.startService(intent)
        }
    }
}
