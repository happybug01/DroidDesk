package com.droiddesk.settings

import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.droiddesk.R
import com.droiddesk.session.SessionRepository
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SettingsActivity : AppCompatActivity() {

    private lateinit var settings: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        settings = SettingsRepository(this)

        val autoStart = findViewById<SwitchMaterial>(R.id.switch_auto_start)
        val boot = findViewById<SwitchMaterial>(R.id.switch_boot)
        val clock = findViewById<SwitchMaterial>(R.id.switch_clock)
        val restoreSession = findViewById<SwitchMaterial>(R.id.switch_restore_session)

        lifecycleScope.launch {
            autoStart.isChecked = settings.autoStartOnConnect.first()
            boot.isChecked = settings.startOnBoot.first()
            clock.isChecked = settings.showClock.first()
            restoreSession.isChecked = settings.restoreSession.first()
        }

        autoStart.setOnCheckedChangeListener { _, value ->
            lifecycleScope.launch { settings.setAutoStartOnConnect(value) }
        }
        boot.setOnCheckedChangeListener { _, value ->
            lifecycleScope.launch { settings.setStartOnBoot(value) }
        }
        clock.setOnCheckedChangeListener { _, value ->
            lifecycleScope.launch { settings.setShowClock(value) }
        }
        restoreSession.setOnCheckedChangeListener { _, value ->
            lifecycleScope.launch { settings.setRestoreSession(value) }
        }

        findViewById<Button>(R.id.clear_session).setOnClickListener {
            lifecycleScope.launch {
                SessionRepository(this@SettingsActivity).clear()
                Toast.makeText(
                    this@SettingsActivity,
                    getString(R.string.session_cleared),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        WALLPAPER_COLORS.forEachIndexed { index, color ->
            val button = findViewById<Button>(WALLPAPER_BUTTON_IDS[index])
            button.setBackgroundColor(Color.parseColor(color))
            button.setOnClickListener {
                lifecycleScope.launch { settings.setWallpaperColor(color) }
            }
        }
    }

    companion object {
        val WALLPAPER_COLORS = listOf("#1A237E", "#4A148C", "#0D47A1", "#1B5E20", "#212121")
        val WALLPAPER_BUTTON_IDS = listOf(
            R.id.color_1, R.id.color_2, R.id.color_3, R.id.color_4, R.id.color_5
        )
        init {
            require(WALLPAPER_COLORS.size == WALLPAPER_BUTTON_IDS.size)
        }
    }
}
