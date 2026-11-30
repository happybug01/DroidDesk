package com.droiddesk

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.droiddesk.desktop.DesktopActivity
import com.droiddesk.display.DisplayMonitor
import com.droiddesk.service.DesktopService
import com.droiddesk.settings.SettingsActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var actionButton: Button
    private lateinit var serviceButton: Button

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshStatus()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.status_text)
        actionButton = findViewById(R.id.action_button)
        serviceButton = findViewById(R.id.service_button)

        actionButton.setOnClickListener { launchDesktopOnFirstDisplay() }
        serviceButton.setOnClickListener { toggleService() }
        findViewById<Button>(R.id.settings_button).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    REQUEST_NOTIFICATIONS
                )
            }
        }

        DesktopService.start(this)
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(DesktopService.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(stateReceiver, filter)
        }
        refreshStatus()
    }

    override fun onPause() {
        unregisterReceiver(stateReceiver)
        super.onPause()
    }

    private fun refreshStatus() {
        val displayManager = getSystemService(DisplayManager::class.java)
        val displays = DisplayMonitor.presentationDisplays(displayManager)
        val running = DesktopService.isRunning(this)

        statusText.text = if (displays.isEmpty()) {
            getString(R.string.status_no_display)
        } else {
            val names = displays.joinToString { it.name ?: "Display ${it.displayId}" }
            getString(R.string.status_display_detected, names)
        }

        actionButton.isEnabled = displays.isNotEmpty()
        actionButton.text = if (displays.isNotEmpty()) {
            getString(R.string.action_launch_desktop)
        } else {
            getString(R.string.action_waiting)
        }

        serviceButton.text = if (running) {
            getString(R.string.service_stop)
        } else {
            getString(R.string.service_start)
        }
    }

    private fun launchDesktopOnFirstDisplay() {
        val displayManager = getSystemService(DisplayManager::class.java)
        val display = DisplayMonitor.presentationDisplays(displayManager).firstOrNull() ?: return
        DesktopActivity.launch(this, display.displayId)
    }

    private fun toggleService() {
        if (DesktopService.isRunning(this)) {
            DesktopService.stop(this)
        } else {
            DesktopService.start(this)
        }
        refreshStatus()
    }

    companion object {
        private const val REQUEST_NOTIFICATIONS = 42
    }
}
