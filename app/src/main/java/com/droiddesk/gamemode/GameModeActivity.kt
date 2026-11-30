package com.droiddesk.gamemode

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.droiddesk.R
import com.droiddesk.display.DisplayMonitor
import com.droiddesk.model.AppInfo
import com.droiddesk.util.AppList

class GameModeActivity : AppCompatActivity() {

    private var displayId: Int = Display.DEFAULT_DISPLAY
    private lateinit var displayManager: DisplayManager
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: GameAdapter

    private var games: List<AppInfo> = emptyList()
    private var selected = 0
    private var lastStickMove = 0L

    private val handler = Handler(Looper.getMainLooper())

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) {}
        override fun onDisplayChanged(id: Int) {}
        override fun onDisplayRemoved(id: Int) {
            if (id == displayId) finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        displayId = intent.getIntExtra(DisplayMonitor.EXTRA_DISPLAY_ID, Display.DEFAULT_DISPLAY)
        setContentView(R.layout.activity_game_mode)
        displayManager = getSystemService(DisplayManager::class.java)
        recyclerView = findViewById(R.id.game_list)
        recyclerView.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        adapter = GameAdapter(
            onClick = { app -> launchGame(app) },
            isSelected = { index -> index == selected }
        )
        recyclerView.adapter = adapter
        loadGames()
        displayManager.registerDisplayListener(displayListener, handler)
    }

    override fun onDestroy() {
        displayManager.unregisterDisplayListener(displayListener)
        super.onDestroy()
    }

    private fun loadGames() {
        val pm = packageManager
        val gamePkgs = pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.category == ApplicationInfo.CATEGORY_GAME }
            .map { it.packageName }
            .toSet()
        val all = AppList.launchableApps(this, excludePackage = packageName)
        games = if (gamePkgs.isNotEmpty()) {
            all.filter { it.packageName in gamePkgs }.ifEmpty { all }
        } else {
            all
        }
        adapter.submit(games)
        updateSelection(0)
    }

    private fun updateSelection(index: Int) {
        if (games.isEmpty()) return
        selected = index.coerceIn(0, games.size - 1)
        adapter.setSelected(selected)
        recyclerView.smoothScrollToPosition(selected)
    }

    private fun moveSelection(delta: Int) {
        if (games.isEmpty() || delta == 0) return
        val next = (selected + delta).coerceIn(0, games.size - 1)
        if (next != selected) updateSelection(next)
    }

    private fun launchGame(app: AppInfo) {
        val intent = packageManager.getLaunchIntentForPackage(app.packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val options = ActivityOptions.makeBasic()
        options.launchDisplayId = displayId
        startActivity(intent, options.toBundle())
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP -> {
                moveSelection(-1)
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN -> {
                moveSelection(1)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_SPACE -> {
                if (games.isNotEmpty()) launchGame(games[selected])
                return true
            }
            KeyEvent.KEYCODE_BUTTON_B -> {
                finish()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_MOVE) {
            val now = SystemClock.uptimeMillis()
            if (now - lastStickMove > 180) {
                val x = event.getAxisValue(MotionEvent.AXIS_X)
                val y = event.getAxisValue(MotionEvent.AXIS_Y)
                val hx = event.getAxisValue(MotionEvent.AXIS_HAT_X)
                val hy = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
                val dx = when {
                    x < -0.5f || hx < -0.5f -> -1
                    x > 0.5f || hx > 0.5f -> 1
                    else -> 0
                }
                val dy = when {
                    y < -0.5f || hy < -0.5f -> -1
                    y > 0.5f || hy > 0.5f -> 1
                    else -> 0
                }
                if (dx != 0 || dy != 0) {
                    moveSelection(dx + dy)
                    lastStickMove = now
                }
            }
        }
        return super.onGenericMotionEvent(event)
    }

    companion object {
        fun launch(context: Context) {
            val dm = context.getSystemService(DisplayManager::class.java)
            val displayId = DisplayMonitor.presentationDisplays(dm).firstOrNull()?.displayId
                ?: Display.DEFAULT_DISPLAY
            val intent = Intent(context, GameModeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(DisplayMonitor.EXTRA_DISPLAY_ID, displayId)
            val options = ActivityOptions.makeBasic()
            options.launchDisplayId = displayId
            context.startActivity(intent, options.toBundle())
        }
    }
}
