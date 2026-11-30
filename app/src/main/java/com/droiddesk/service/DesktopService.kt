package com.droiddesk.service

import android.app.ActivityManager
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.droiddesk.DroidDeskApp
import com.droiddesk.MainActivity
import com.droiddesk.R
import com.droiddesk.desktop.DesktopActivity
import com.droiddesk.display.DisplayMonitor
import com.droiddesk.settings.SettingsRepository
import kotlinx.coroutines.launch

class DesktopService : LifecycleService() {

    private lateinit var displayManager: DisplayManager
    private var displayListener: DisplayManager.DisplayListener? = null

    override fun onCreate() {
        super.onCreate()
        displayManager = getSystemService(DisplayManager::class.java)
        startForeground(NOTIFICATION_ID, buildNotification())
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = onExternalDisplayAdded(displayId)
            override fun onDisplayRemoved(displayId: Int) = onExternalDisplayRemoved(displayId)
            override fun onDisplayChanged(displayId: Int) {}
        }
        displayListener = listener
        displayManager.registerDisplayListener(listener, null)
        lifecycleScope.launch {
            for (display in DisplayMonitor.presentationDisplays(displayManager)) {
                onExternalDisplayAdded(display.displayId)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) {
            DesktopActivity.finishCurrent()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        displayListener?.let { displayManager.unregisterDisplayListener(it) }
        displayListener = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun onExternalDisplayAdded(displayId: Int) {
        lifecycleScope.launch {
            if (!SettingsRepository(this@DesktopService).autoStartEnabled()) return@launch
            if (DisplayMonitor.find(displayManager, displayId) != null) {
                DesktopActivity.launch(this@DesktopService, displayId)
                broadcastState()
            }
        }
    }

    private fun onExternalDisplayRemoved(displayId: Int) {
        DesktopActivity.finishIfOnDisplay(displayId)
        broadcastState()
    }

    private fun broadcastState() {
        sendBroadcast(Intent(ACTION_STATE_CHANGED).setPackage(packageName))
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DesktopService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, DroidDeskApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_desktop)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.notification_stop), stopIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.droiddesk.action.STOP"
        const val ACTION_STATE_CHANGED = "com.droiddesk.action.STATE_CHANGED"
        const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, DesktopService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DesktopService::class.java))
        }

        fun isRunning(context: Context): Boolean {
            val am = context.getSystemService(ActivityManager::class.java)
            @Suppress("DEPRECATION")
            return am.getRunningServices(Integer.MAX_VALUE)
                .any { it.service.className == DesktopService::class.java.name }
        }
    }
}
