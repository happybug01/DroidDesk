package com.droiddesk.browser

import android.content.Intent
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ProgressBar
import androidx.appcompat.app.AppCompatActivity
import com.droiddesk.R
import com.droiddesk.display.DisplayMonitor

class BrowserActivity : AppCompatActivity() {

    private var displayId: Int = Display.DEFAULT_DISPLAY
    private lateinit var displayManager: DisplayManager
    private lateinit var webView: WebView
    private lateinit var urlBox: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var backButton: ImageButton
    private lateinit var forwardButton: ImageButton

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
        setContentView(R.layout.activity_browser)

        displayManager = getSystemService(DisplayManager::class.java)
        webView = findViewById(R.id.web_view)
        urlBox = findViewById(R.id.url_box)
        progressBar = findViewById(R.id.progress_bar)
        backButton = findViewById(R.id.browser_back)
        forwardButton = findViewById(R.id.browser_forward)

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme.orEmpty()
                if (scheme == "http" || scheme == "https") return false
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (_: Exception) {
                }
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                urlBox.setText(url)
                progressBar.visibility = View.VISIBLE
                updateNavButtons()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                progressBar.visibility = View.GONE
                urlBox.setText(url)
                updateNavButtons()
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.progress = newProgress
            }
        }

        backButton.setOnClickListener {
            if (webView.canGoBack()) webView.goBack()
        }
        forwardButton.setOnClickListener {
            if (webView.canGoForward()) webView.goForward()
        }
        findViewById<ImageButton>(R.id.browser_reload).setOnClickListener {
            webView.reload()
        }
        findViewById<ImageButton>(R.id.browser_home).setOnClickListener {
            load(HOME_URL)
        }
        urlBox.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                actionId == EditorInfo.IME_ACTION_SEARCH
            ) {
                load(normalizeUrl(urlBox.text.toString()))
                true
            } else {
                false
            }
        }

        displayManager.registerDisplayListener(displayListener, handler)
        if (savedInstanceState == null) {
            load(HOME_URL)
        } else {
            webView.restoreState(savedInstanceState)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onDestroy() {
        displayManager.unregisterDisplayListener(displayListener)
        webView.destroy()
        super.onDestroy()
    }

    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    private fun updateNavButtons() {
        backButton.isEnabled = webView.canGoBack()
        forwardButton.isEnabled = webView.canGoForward()
    }

    private fun load(url: String) {
        urlBox.setText(url)
        webView.loadUrl(url)
    }

    private fun normalizeUrl(input: String): String {
        val url = input.trim()
        if (url.isEmpty()) return HOME_URL
        return if (url.contains("://")) url else "https://$url"
    }

    companion object {
        const val HOME_URL = "https://duckduckgo.com/"
    }
}
