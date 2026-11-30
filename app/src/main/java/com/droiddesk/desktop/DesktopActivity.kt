package com.droiddesk.desktop

import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Point
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Display
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.GridView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.droiddesk.R
import com.droiddesk.display.DisplayMonitor
import com.droiddesk.model.AppInfo
import com.droiddesk.model.TaskInfo
import com.droiddesk.settings.SettingsRepository
import com.droiddesk.util.AppList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DesktopActivity : AppCompatActivity() {

    private var displayId: Int = Display.DEFAULT_DISPLAY
    private lateinit var displayManager: DisplayManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var wallpaperView: View
    private lateinit var hintView: TextView
    private lateinit var drawerView: View
    private lateinit var searchBox: EditText
    private lateinit var appGrid: GridView
    private lateinit var taskList: RecyclerView
    private lateinit var clockView: TextView
    private lateinit var appAdapter: AppAdapter

    private var apps: List<AppInfo> = emptyList()
    private var cascadeIndex = 0

    private val handler = Handler(Looper.getMainLooper())
    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClock()
            handler.postDelayed(this, 1000)
        }
    }
    private val tasksRunnable = object : Runnable {
        override fun run() {
            refreshTasks()
            handler.postDelayed(this, 2000)
        }
    }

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
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_desktop)

        displayManager = getSystemService(DisplayManager::class.java)
        bindViews()
        loadApps()
        scope.launch {
            val color = SettingsRepository(this@DesktopActivity).wallpaperColor.first()
            try {
                wallpaperView.setBackgroundColor(Color.parseColor(color))
            } catch (_: IllegalArgumentException) {
            }
        }

        displayManager.registerDisplayListener(displayListener, handler)
        refreshTasks()
        handler.post(clockRunnable)
        handler.post(tasksRunnable)

        val existing = currentInstance
        if (existing != null && existing !== this && existing.isOnDisplay(displayId)) {
            existing.finish()
        }
        currentInstance = this
    }

    override fun onDestroy() {
        displayManager.unregisterDisplayListener(displayListener)
        handler.removeCallbacks(clockRunnable)
        handler.removeCallbacks(tasksRunnable)
        if (currentInstance === this) currentInstance = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onBackPressed() {
        if (drawerView.visibility == View.VISIBLE) {
            drawerView.visibility = View.GONE
        } else {
            super.onBackPressed()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_TAB -> {
                    if (event.isAltPressed || event.isMetaPressed) {
                        cycleTask()
                        return true
                    }
                }
                KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_META_RIGHT -> {
                    toggleDrawer()
                    return true
                }
                KeyEvent.KEYCODE_ESCAPE -> {
                    if (drawerView.visibility == View.VISIBLE) {
                        drawerView.visibility = View.GONE
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun bindViews() {
        wallpaperView = findViewById(R.id.wallpaper)
        hintView = findViewById(R.id.hint)
        drawerView = findViewById(R.id.drawer)
        searchBox = findViewById(R.id.search_box)
        appGrid = findViewById(R.id.app_grid)
        taskList = findViewById(R.id.task_list)
        clockView = findViewById(R.id.clock)

        appAdapter = AppAdapter(this, emptyList())
        appGrid.adapter = appAdapter
        appGrid.setOnItemClickListener { _, _, position, _ ->
            launchApp(appAdapter.getItem(position))
        }

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterApps(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        taskList.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        taskList.adapter = TaskAdapter { task -> focusTask(task.taskId) }

        findViewById<View>(R.id.start_button).setOnClickListener { toggleDrawer() }

        scope.launch {
            clockView.visibility =
                if (SettingsRepository(this@DesktopActivity).showClock.first()) View.VISIBLE else View.GONE
        }
    }

    private fun loadApps() {
        apps = AppList.launchableApps(this, excludePackage = packageName)
        appAdapter.submit(apps)
    }

    private fun filterApps(query: String) {
        val q = query.trim().lowercase()
        appAdapter.submit(if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) })
    }

    private fun toggleDrawer() {
        if (drawerView.visibility == View.VISIBLE) {
            drawerView.visibility = View.GONE
        } else {
            searchBox.text.clear()
            appAdapter.submit(apps)
            drawerView.visibility = View.VISIBLE
            searchBox.requestFocus()
        }
    }

    private fun launchApp(app: AppInfo) {
        val intent = packageManager.getLaunchIntentForPackage(app.packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        val options = ActivityOptions.makeBasic()
        options.launchDisplayId = displayId
        options.setLaunchBounds(nextBounds())
        startActivity(intent, options.toBundle())
        drawerView.visibility = View.GONE
        scope.launch {
            delay(600)
            refreshTasks()
        }
    }

    private fun nextBounds(): Rect {
        val size = Point()
        val display = displayManager.getDisplay(displayId) ?: windowManager.defaultDisplay
        display.getRealSize(size)
        val width = size.x * 7 / 10
        val height = size.y * 7 / 10
        val offset = (cascadeIndex++ % 6) * 48
        val left = (size.x - width) / 2 + offset - 96
        val top = (size.y - height) / 2 + offset - 96
        return Rect(left, top, left + width, top + height)
    }

    private fun refreshTasks() {
        val am = getSystemService(ActivityManager::class.java)
        val pm = packageManager
        val tasks = am.appTasks.mapNotNull { appTask ->
            val info = appTask.taskInfo
            val component = info.baseActivity ?: return@mapNotNull null
            val pkg = component.packageName
            if (pkg == packageName) return@mapNotNull null
            val label = try {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            } catch (_: Exception) {
                component.flattenToShortString()
            }
            val icon = try {
                pm.getApplicationIcon(pkg)
            } catch (_: Exception) {
                null
            }
            TaskInfo(info.taskId, label, pkg, icon)
        }.sortedBy { it.label.lowercase() }

        (taskList.adapter as? TaskAdapter)?.submit(tasks)
        hintView.visibility = if (tasks.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun focusTask(taskId: Int) {
        val am = getSystemService(ActivityManager::class.java)
        am.moveTaskToFront(taskId, 0)
    }

    private fun cycleTask() {
        val am = getSystemService(ActivityManager::class.java)
        val ids = am.appTasks
            .map { it.taskInfo }
            .filter { it.baseActivity?.packageName != packageName }
            .map { it.taskId }
        if (ids.size >= 2) {
            am.moveTaskToFront(ids[1], 0)
        }
    }

    private fun updateClock() {
        clockView.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    private fun isOnDisplay(id: Int): Boolean = displayId == id

    companion object {
        private var currentInstance: DesktopActivity? = null

        fun launch(context: Context, displayId: Int) {
            val intent = Intent(context, DesktopActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(DisplayMonitor.EXTRA_DISPLAY_ID, displayId)
            val options = ActivityOptions.makeBasic()
            options.launchDisplayId = displayId
            context.startActivity(intent, options.toBundle())
        }

        fun finishIfOnDisplay(displayId: Int) {
            val instance = currentInstance
            if (instance != null && instance.isOnDisplay(displayId)) {
                instance.finish()
            }
        }

        fun finishCurrent() {
            currentInstance?.finish()
        }
    }
}
