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
import android.widget.PopupMenu
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.droiddesk.R
import com.droiddesk.browser.BrowserActivity
import com.droiddesk.display.DisplayMonitor
import com.droiddesk.files.FilesActivity
import com.droiddesk.model.AppInfo
import com.droiddesk.model.TaskInfo
import com.droiddesk.session.SessionRepository
import com.droiddesk.session.WindowState
import com.droiddesk.settings.SettingsRepository
import com.droiddesk.util.AppList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DesktopActivity : AppCompatActivity() {

    private var displayId: Int = Display.DEFAULT_DISPLAY
    private lateinit var displayManager: DisplayManager
    private lateinit var settings: SettingsRepository
    private lateinit var sessionRepository: SessionRepository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var wallpaperView: View
    private lateinit var hintContainer: View
    private lateinit var drawerView: View
    private lateinit var searchBox: EditText
    private lateinit var appGrid: GridView
    private lateinit var taskList: RecyclerView
    private lateinit var clockView: TextView
    private lateinit var appAdapter: AppAdapter

    private var apps: List<AppInfo> = emptyList()
    private var cascadeIndex = 0
    private val focusOrder = mutableListOf<Int>()
    private val launchBounds = mutableMapOf<String, Rect>()
    private var sessionDirty = false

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
    private val sessionRunnable = object : Runnable {
        override fun run() {
            if (sessionDirty) {
                sessionDirty = false
                val windows = currentWindowStates()
                scope.launch { sessionRepository.save(displayId, windows) }
            }
            handler.postDelayed(this, 3000)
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
        settings = SettingsRepository(this)
        sessionRepository = SessionRepository(this)

        bindViews()
        loadApps()
        scope.launch {
            val color = settings.wallpaperColor.first()
            try {
                wallpaperView.setBackgroundColor(Color.parseColor(color))
            } catch (_: IllegalArgumentException) {
            }
        }

        displayManager.registerDisplayListener(displayListener, handler)
        refreshTasks()
        handler.post(clockRunnable)
        handler.post(tasksRunnable)
        handler.post(sessionRunnable)

        val existing = currentInstance
        if (existing != null && existing !== this && existing.isOnDisplay(displayId)) {
            existing.finish()
        }
        currentInstance = this

        scope.launch { restoreSessionIfEnabled() }
    }

    override fun onPause() {
        saveSession()
        super.onPause()
    }

    override fun onDestroy() {
        saveSession()
        displayManager.unregisterDisplayListener(displayListener)
        handler.removeCallbacks(clockRunnable)
        handler.removeCallbacks(tasksRunnable)
        handler.removeCallbacks(sessionRunnable)
        if (currentInstance === this) currentInstance = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onBackPressed() {
        if (drawerView.visibility == View.VISIBLE) {
            closeDrawerAnimated()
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
                        closeDrawerAnimated()
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun bindViews() {
        wallpaperView = findViewById(R.id.wallpaper)
        hintContainer = findViewById(R.id.hint_container)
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
        taskList.adapter = TaskAdapter(
            onClick = { task -> focusTask(task.taskId) },
            onLongClick = { anchor, task -> showTaskMenu(anchor, task) }
        )

        findViewById<View>(R.id.start_button).setOnClickListener { toggleDrawer() }

        scope.launch {
            clockView.visibility =
                if (settings.showClock.first()) View.VISIBLE else View.GONE
        }
    }

    private fun loadApps() {
        val internalApps = listOf(
            AppInfo(
                label = getString(R.string.browser_name),
                packageName = packageName,
                icon = getDrawable(R.drawable.ic_browser)!!,
                componentClass = BrowserActivity::class.java.name
            ),
            AppInfo(
                label = getString(R.string.files_name),
                packageName = packageName,
                icon = getDrawable(R.drawable.ic_file)!!,
                componentClass = FilesActivity::class.java.name
            )
        )
        apps = internalApps + AppList.launchableApps(this, excludePackage = packageName)
        appAdapter.submit(apps)
    }

    private fun filterApps(query: String) {
        val q = query.trim().lowercase()
        appAdapter.submit(if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) })
    }

    private fun toggleDrawer() {
        if (drawerView.visibility == View.VISIBLE) closeDrawerAnimated() else openDrawer()
    }

    private fun openDrawer() {
        searchBox.text.clear()
        appAdapter.submit(apps)
        drawerView.visibility = View.VISIBLE
        drawerView.post {
            drawerView.translationY = drawerView.height.toFloat()
            drawerView.alpha = 0f
            drawerView.animate().translationY(0f).alpha(1f).setDuration(220).start()
        }
        searchBox.requestFocus()
    }

    private fun closeDrawerAnimated() {
        if (drawerView.visibility != View.VISIBLE) return
        drawerView.animate()
            .translationY(drawerView.height.toFloat())
            .alpha(0f)
            .setDuration(180)
            .withEndAction {
                drawerView.visibility = View.GONE
                drawerView.translationY = 0f
                drawerView.alpha = 1f
            }
            .start()
    }

    private fun launchApp(app: AppInfo) {
        val intent = packageManager.getLaunchIntentForPackage(app.packageName)
        val key = app.componentClass
            ?: intent?.component?.className
            ?: app.packageName
        val bounds = launchBounds[key] ?: nextBounds()
        launchWindow(app.packageName, app.componentClass, bounds)
        closeDrawerAnimated()
        scope.launch {
            delay(600)
            refreshTasks()
        }
    }

    private fun launchWindow(packageName: String, componentClass: String?, bounds: Rect) {
        val key = componentClass ?: packageName
        launchBounds[key] = bounds
        val intent = if (componentClass != null) {
            Intent(this, Class.forName(componentClass))
        } else {
            packageManager.getLaunchIntentForPackage(packageName) ?: return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        val options = ActivityOptions.makeBasic()
        options.launchDisplayId = displayId
        options.setLaunchBounds(bounds)
        startActivity(intent, options.toBundle())
        markSessionDirty()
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
        val raw = am.appTasks.mapNotNull { appTask ->
            val info = appTask.taskInfo
            val component = info.baseActivity ?: return@mapNotNull null
            if (component.className == DesktopActivity::class.java.name) {
                return@mapNotNull null
            }
            TaskInfo(info.taskId, labelFor(component), component.packageName, iconFor(component))
        }
        val ids = raw.map { it.taskId }.toSet()
        focusOrder.removeAll { it !in ids }
        raw.forEach { if (it.taskId !in focusOrder) focusOrder.add(0, it.taskId) }
        val tasks = raw.sortedBy {
            val i = focusOrder.indexOf(it.taskId)
            if (i < 0) Int.MAX_VALUE else i
        }

        (taskList.adapter as? TaskAdapter)?.submit(tasks)
        hintContainer.visibility = if (tasks.isEmpty()) View.VISIBLE else View.GONE
        markSessionDirty()
    }

    private fun labelFor(component: android.content.ComponentName): String {
        return if (component.packageName == packageName) {
            when (component.className) {
                BrowserActivity::class.java.name -> getString(R.string.browser_name)
                FilesActivity::class.java.name -> getString(R.string.files_name)
                else -> getString(R.string.app_name)
            }
        } else {
            try {
                packageManager.getApplicationLabel(
                    packageManager.getApplicationInfo(component.packageName, 0)
                ).toString()
            } catch (_: Exception) {
                component.flattenToShortString()
            }
        }
    }

    private fun iconFor(component: android.content.ComponentName): android.graphics.drawable.Drawable? {
        return try {
            if (component.packageName == packageName) {
                when (component.className) {
                    BrowserActivity::class.java.name -> getDrawable(R.drawable.ic_browser)
                    FilesActivity::class.java.name -> getDrawable(R.drawable.ic_file)
                    else -> getDrawable(R.drawable.ic_desktop)
                }
            } else {
                packageManager.getApplicationIcon(component.packageName)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun focusTask(taskId: Int) {
        val am = getSystemService(ActivityManager::class.java)
        am.moveTaskToFront(taskId, 0)
        focusOrder.remove(taskId)
        focusOrder.add(0, taskId)
        markSessionDirty()
    }

    private fun cycleTask() {
        val am = getSystemService(ActivityManager::class.java)
        val current = am.appTasks.map { it.taskInfo.taskId }.toSet()
        val candidates = focusOrder.filter { it in current }
        if (candidates.size >= 2) {
            val target = candidates[1]
            am.moveTaskToFront(target, 0)
            focusOrder.remove(target)
            focusOrder.add(0, target)
        }
    }

    private fun minimizeTask(taskId: Int) {
        val next = focusOrder.firstOrNull { it != taskId }
        if (next != null) focusTask(next)
    }

    private fun closeTask(taskId: Int) {
        val am = getSystemService(ActivityManager::class.java)
        am.appTasks.firstOrNull { it.taskInfo.taskId == taskId }?.finishAndRemoveTask()
        focusOrder.remove(taskId)
        refreshTasks()
    }

    private fun showTaskMenu(anchor: View, task: TaskInfo) {
        PopupMenu(this, anchor).apply {
            menu.add(getString(R.string.task_bring_front))
            menu.add(getString(R.string.task_minimize))
            menu.add(getString(R.string.task_close))
            setOnMenuItemClickListener { item ->
                when (item.title.toString()) {
                    getString(R.string.task_bring_front) -> focusTask(task.taskId)
                    getString(R.string.task_minimize) -> minimizeTask(task.taskId)
                    getString(R.string.task_close) -> closeTask(task.taskId)
                }
                true
            }
            show()
        }
    }

    private fun currentWindowStates(): List<WindowState> {
        val am = getSystemService(ActivityManager::class.java)
        return am.appTasks.mapNotNull { appTask ->
            val info = appTask.taskInfo
            val component = info.baseActivity ?: return@mapNotNull null
            if (component.className == DesktopActivity::class.java.name) {
                return@mapNotNull null
            }
            WindowState(
                packageName = component.packageName,
                label = labelFor(component),
                componentClass = if (component.packageName == packageName) component.className else null,
                bounds = launchBounds[component.className],
                order = focusOrder.indexOf(info.taskId).let { if (it < 0) Int.MAX_VALUE else it }
            )
        }
    }

    private fun saveSession() {
        try {
            runBlocking { sessionRepository.save(displayId, currentWindowStates()) }
        } catch (_: Exception) {
        }
    }

    private fun restoreSessionIfEnabled() = scope.launch {
        if (!settings.restoreSessionEnabled()) return@launch
        val windows = sessionRepository.load(displayId)
        if (windows.isEmpty()) return@launch
        val am = getSystemService(ActivityManager::class.java)
        for (w in windows.sortedBy { it.order }) {
            if (w.componentClass == null &&
                packageManager.getLaunchIntentForPackage(w.packageName) == null
            ) {
                continue
            }
            val key = w.componentClass ?: w.packageName
            val alreadyOpen = am.appTasks.any { it.taskInfo.baseActivity?.className == key }
            if (alreadyOpen) continue
            launchWindow(w.packageName, w.componentClass, w.bounds ?: nextBounds())
        }
        refreshTasks()
    }

    private fun markSessionDirty() {
        sessionDirty = true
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
