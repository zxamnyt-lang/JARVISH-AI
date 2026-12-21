package com.example.service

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
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

private const val TAG = "BackgroundVoiceService"

/**
 * Foreground service keeping an explicit, user-started live voice session alive
 * when the user switches apps (subject to Android OS lifecycle limits).
 *
 * Privacy guarantee:
 * - Never starts on boot or silently in the background.
 * - Always displays a persistent notification with an explicit STOP button.
 * - If the user force-stops the app or the OS terminates the process, Android stops this service.
 */
class BackgroundVoiceService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                Log.d(TAG, "Stop action tapped from persistent notification")
                _stopRequestedEvents.tryEmit(Unit)
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_UPDATE_STATUS -> {
                val persona = intent.getStringExtra(EXTRA_PERSONA) ?: "JARVIS"
                val status = intent.getStringExtra(EXTRA_STATUS) ?: "Listening"
                updateNotification(persona, status)
                return START_NOT_STICKY
            }

            ACTION_START -> {
                val persona = intent.getStringExtra(EXTRA_PERSONA) ?: "JARVIS"
                val status = intent.getStringExtra(EXTRA_STATUS) ?: "Listening"
                val notification = buildNotification(persona, status)
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    0
                }
                try {
                    ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
                } catch (e: Exception) {
                    Log.e(TAG, "Unable to enter microphone foreground mode", e)
                    _stopRequestedEvents.tryEmit(Unit)
                    stopSelf()
                }
                return START_NOT_STICKY
            }

            else -> return START_NOT_STICKY
        }
    }

    override fun onDestroy() {
        stopForegroundCompat()
        super.onDestroy()
    }

    private fun stopForegroundCompat() {
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.bg_voice_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = getString(R.string.bg_voice_channel_desc)
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun updateNotification(persona: String, status: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(persona, status))
    }

    private fun buildNotification(persona: String, status: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, BackgroundVoiceService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            REQ_STOP_SERVICE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.bg_voice_notif_title, persona))
            .setContentText(getString(R.string.bg_voice_notif_body, status))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.bg_voice_action_stop),
                stopPendingIntent,
            )
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "jarvis_live_voice"
        private const val NOTIFICATION_ID = 4108
        private const val REQ_OPEN_APP = 100
        private const val REQ_STOP_SERVICE = 101

        const val ACTION_START = "com.example.action.START_BG_VOICE"
        const val ACTION_UPDATE_STATUS = "com.example.action.UPDATE_BG_VOICE"
        const val ACTION_STOP = "com.example.action.STOP_BG_VOICE"
        const val EXTRA_PERSONA = "extra_persona"
        const val EXTRA_STATUS = "extra_status"

        private val _stopRequestedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val stopRequestedEvents: SharedFlow<Unit> = _stopRequestedEvents.asSharedFlow()

        fun start(context: Context, personaName: String, statusLabel: String): Boolean {
            val intent = Intent(context, BackgroundVoiceService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PERSONA, personaName)
                putExtra(EXTRA_STATUS, statusLabel)
            }
            return try {
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start BackgroundVoiceService", e)
                false
            }
        }

        fun updateStatus(context: Context, personaName: String, statusLabel: String) {
            val intent = Intent(context, BackgroundVoiceService::class.java).apply {
                action = ACTION_UPDATE_STATUS
                putExtra(EXTRA_PERSONA, personaName)
                putExtra(EXTRA_STATUS, statusLabel)
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, BackgroundVoiceService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
