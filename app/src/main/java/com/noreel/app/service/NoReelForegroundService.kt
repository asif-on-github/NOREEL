package com.noreel.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.noreel.app.MainActivity
import com.noreel.app.R

class NoReelForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "noreel_protection_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_PAUSE = "com.noreel.app.ACTION_PAUSE"
        const val ACTION_RESUME = "com.noreel.app.ACTION_RESUME"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                setProtectionEnabled(false)
                updateNotification()
            }
            ACTION_RESUME -> {
                setProtectionEnabled(true)
                updateNotification()
            }
        }
        return START_STICKY  // Restart if killed
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "NOREEL Protection",
                NotificationManager.IMPORTANCE_LOW  // Silent, no sound
            ).apply {
                description = "Shows NOREEL protection status"
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val isActive = isProtectionEnabled()
        val blockedToday = getBlockedToday()
        val timeSaved = blockedToday * 45 / 60  // avg 45s per reel

        // Main tap action - open app
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Pause for 1 hour action
        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, NoReelForegroundService::class.java).apply { action = ACTION_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resumeIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, NoReelForegroundService::class.java).apply { action = ACTION_RESUME },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle(if (isActive) "NOREEL is protecting you" else "NOREEL is paused")
            .setContentText(
                if (isActive)
                    "$blockedToday reels blocked today · ${timeSaved}min saved"
                else
                    "Tap to resume protection"
            )
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setColor(0xFF2563EB.toInt())
            .addAction(
                if (isActive) R.drawable.ic_pause else R.drawable.ic_shield_notification,
                if (isActive) "Pause 1hr" else "Resume",
                if (isActive) pauseIntent else resumeIntent
            )
            .build()
    }

    fun updateNotification() {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun isProtectionEnabled(): Boolean {
        val prefs = getSharedPreferences("noreel_prefs", MODE_PRIVATE)
        return prefs.getBoolean("protection_enabled", true)
    }

    private fun setProtectionEnabled(enabled: Boolean) {
        val prefs = getSharedPreferences("noreel_prefs", MODE_PRIVATE)
        prefs.edit().putBoolean("protection_enabled", enabled).apply()
    }

    private fun getBlockedToday(): Int {
        val prefs = getSharedPreferences("noreel_stats", MODE_PRIVATE)
        return prefs.getInt("blocked_today", 0)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        // Restart service if destroyed
        val restartIntent = Intent(this, NoReelForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(restartIntent)
        } else {
            startService(restartIntent)
        }
    }
}
