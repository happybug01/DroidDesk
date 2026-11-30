package com.droiddesk.settings

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.droiddesk.R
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

        lifecycleScope.launch {
            autoStart.isChecked = settings.autoStartOnConnect.first()
            boot.isChecked = settings.startOnBoot.first()
            clock.isChecked = settings.showClock.first()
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

        WALLPAPER_COLORS.forEachIndexed { index, color ->
            val button = findViewById<Button>(WALLPAPER_BUTTON_IDS[index])
            button.setBackgroundColor(Color.parseColor(color))
            button.setOnClickListener {
                lifecycleScope.launch { settings.setWallpaperColor(color) }
            }
            button.tag = color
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
