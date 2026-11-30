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
import android.view.Display
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.droiddesk.desktop.DesktopActivity
import com.droiddesk.display.DisplayMonitor
import com.droiddesk.gamemode.GameModeActivity
import com.droiddesk.server.WebServer
import com.droiddesk.service.DesktopService
import com.droiddesk.settings.SettingsActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var actionButton: Button
    private lateinit var serviceButton: Button
    private lateinit var webToggleButton: Button
    private lateinit var webUrlText: TextView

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
        webToggleButton = findViewById(R.id.web_toggle_button)
        webUrlText = findViewById(R.id.web_url_text)

        actionButton.setOnClickListener { launchDesktopOnFirstDisplay() }
        findViewById<Button>(R.id.local_desktop_button).setOnClickListener {
            DesktopActivity.launch(this, Display.DEFAULT_DISPLAY)
        }
        findViewById<Button>(R.id.game_mode_button).setOnClickListener {
            GameModeActivity.launch(this)
        }
        serviceButton.setOnClickListener { toggleService() }
        webToggleButton.setOnClickListener { toggleWebAccess() }
        findViewById<Button>(R.id.settings_button).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        requestNeededPermissions()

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

    private fun requestNeededPermissions() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed += Manifest.permission.POST_NOTIFICATIONS
            needed += Manifest.permission.READ_MEDIA_IMAGES
            needed += Manifest.permission.READ_MEDIA_VIDEO
            needed += Manifest.permission.READ_MEDIA_AUDIO
        } else {
            needed += Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), REQUEST_PERMISSIONS)
        }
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

        if (WebServer.running) {
            webToggleButton.text = getString(R.string.web_stop)
            webUrlText.text = WebServer.url
        } else {
            webToggleButton.text = getString(R.string.web_start)
            webUrlText.text = getString(R.string.web_disabled)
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

    private fun toggleWebAccess() {
        DesktopService.setWebAccess(this, !WebServer.running)
        lifecycleScope.launch {
            delay(400)
            refreshStatus()
        }
    }

    companion object {
        private const val REQUEST_PERMISSIONS = 42
    }
}
