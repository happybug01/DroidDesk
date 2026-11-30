package com.droiddesk.files

import android.content.Intent
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.droiddesk.R
import com.droiddesk.display.DisplayMonitor
import com.droiddesk.util.PhoneFiles
import kotlinx.coroutines.launch

class FilesActivity : AppCompatActivity() {

    private var displayId: Int = Display.DEFAULT_DISPLAY
    private lateinit var displayManager: DisplayManager
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: FileAdapter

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
        setContentView(R.layout.activity_files)
        displayManager = getSystemService(DisplayManager::class.java)
        recyclerView = findViewById(R.id.file_list)
        recyclerView.layoutManager = GridLayoutManager(this, 3)
        adapter = FileAdapter(
            onClick = { entry -> openFile(entry) },
            onLongClick = { _, entry -> shareFile(entry) }
        )
        recyclerView.adapter = adapter
        lifecycleScope.launch {
            adapter.submit(PhoneFiles.list(this@FilesActivity))
        }
        displayManager.registerDisplayListener(displayListener, handler)
    }

    override fun onDestroy() {
        displayManager.unregisterDisplayListener(displayListener)
        super.onDestroy()
    }

    private fun openFile(entry: PhoneFiles.FileEntry) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(entry.uri), entry.mime ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.files_open_error), Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareFile(entry: PhoneFiles.FileEntry) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = entry.mime ?: "*/*"
                putExtra(Intent.EXTRA_STREAM, Uri.parse(entry.uri))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, getString(R.string.files_share)))
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.files_open_error), Toast.LENGTH_SHORT).show()
        }
    }
}
