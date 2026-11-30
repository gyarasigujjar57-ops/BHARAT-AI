package `in`.bharatai.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.ValueCallback
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject

/** BHARAT AI remains the sole Android app and hosts Mika internally. */
class MainActivity : Activity() {
    private var web: WebView? = null
    private var agentBrowser: WebView? = null
    private var browserPopup: View? = null
    private var readOnlyWebPort: MikaReadOnlyWebPort? = null
    private var agentBridge: BharatAgentJsBridge? = null
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private lateinit var assetLoader: WebViewAssetLoader

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = Color.WHITE
        window.navigationBarColor = Color.WHITE
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        val browser = WebView(this)
        web = browser
        val agentPage = WebView(this)
        agentBrowser = agentPage
        val root = FrameLayout(this)
        root.addView(browser, FrameLayout.LayoutParams(-1, -1))

        // Embedded, movable browser popup: the BHARAT AI chat stays visible behind it.
        val popup = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.rgb(205, 215, 226))
            }
            elevation = dp(12).toFloat()
            visibility = View.GONE
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(4), dp(6), dp(4))
            setBackgroundColor(Color.rgb(246, 248, 251))
        }
        val browserTitle = TextView(this).apply {
            text = "BHARAT AI · LIVE BROWSER"
            textSize = 12f
            setTextColor(Color.rgb(25, 40, 58))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(dp(8), 0, dp(8), 0)
        }
        val backButton = Button(this).apply { text = "←"; isAllCaps = false }
        val reloadButton = Button(this).apply { text = "↻"; isAllCaps = false }
        val minimizeButton = Button(this).apply { text = "−"; isAllCaps = false }
        val closeButton = Button(this).apply { text = "×"; isAllCaps = false }
        toolbar.addView(browserTitle, LinearLayout.LayoutParams(0, dp(44), 1f))
        toolbar.addView(backButton, LinearLayout.LayoutParams(dp(42), dp(44)))
        toolbar.addView(reloadButton, LinearLayout.LayoutParams(dp(42), dp(44)))
        toolbar.addView(minimizeButton, LinearLayout.LayoutParams(dp(42), dp(44)))
        toolbar.addView(closeButton, LinearLayout.LayoutParams(dp(42), dp(44)))

        val addressBar = EditText(this).apply {
            singleLine = true
            textSize = 12f
            hint = "https:// सरकारी वेबसाइट"
            setTextColor(Color.rgb(35, 48, 64))
            setPadding(dp(10), 0, dp(10), 0)
        }
        val goButton = Button(this).apply {
            text = "खोलें"
            isAllCaps = false
        }
        val addressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), 0, dp(6), dp(4))
            addView(addressBar, LinearLayout.LayoutParams(0, dp(42), 1f))
            addView(goButton, LinearLayout.LayoutParams(dp(68), dp(42)))
        }
        val resizeHandle = TextView(this).apply {
            text = "◢"
            textSize = 18f
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setTextColor(Color.rgb(95, 110, 128))
            setPadding(0, 0, dp(12), 0)
        }
        popup.addView(toolbar)
        popup.addView(addressRow)
        popup.addView(agentPage, LinearLayout.LayoutParams(-1, 0, 1f))
        popup.addView(resizeHandle, LinearLayout.LayoutParams(-1, dp(28)))
        val popupParams = FrameLayout.LayoutParams(dp(340), dp(470), Gravity.TOP or Gravity.END).apply {
            topMargin = dp(92)
            rightMargin = dp(10)
        }
        root.addView(popup, popupParams)
        browserPopup = popup

        var popupMinimized = false
        browserTitle.setOnClickListener {
            popupMinimized = !popupMinimized
            addressRow.visibility = if (popupMinimized) View.GONE else View.VISIBLE
            agentPage.visibility = if (popupMinimized) View.GONE else View.VISIBLE
            resizeHandle.visibility = if (popupMinimized) View.GONE else View.VISIBLE
            popup.layoutParams = popup.layoutParams.apply {
                height = if (popupMinimized) dp(54) else dp(470)
            }
            browserTitle.text = if (popupMinimized) "BHARAT AI · Browser (वापस खोलें)" else "BHARAT AI · LIVE BROWSER"
        }
        backButton.setOnClickListener { if (agentPage.canGoBack()) agentPage.goBack() }
        reloadButton.setOnClickListener { agentPage.reload() }
        closeButton.setOnClickListener {
            agentPage.stopLoading()
            popup.visibility = View.GONE
        }
        goButton.setOnClickListener {
            val entered = addressBar.text?.toString()?.trim().orEmpty()
            val uri = runCatching { Uri.parse(entered) }.getOrNull()
            if (uri?.scheme.equals("https", true) && !uri?.host.isNullOrBlank()) {
                agentPage.loadUrl(uri.toString())
            } else {
                addressBar.error = "केवल पूरा HTTPS लिंक खोलें"
            }
        }
        browserTitle.setOnTouchListener(object : View.OnTouchListener {
            var downX = 0f
            var downY = 0f
            var startLeft = 0
            var startTop = 0
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        startLeft = popupParams.leftMargin
                        startTop = popupParams.topMargin
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        popupParams.gravity = Gravity.TOP or Gravity.START
                        popupParams.leftMargin = (startLeft + event.rawX - downX).toInt().coerceIn(0, (root.width - popup.width).coerceAtLeast(0))
                        popupParams.topMargin = (startTop + event.rawY - downY).toInt().coerceIn(0, (root.height - popup.height).coerceAtLeast(0))
                        popup.layoutParams = popupParams
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (kotlin.math.abs(event.rawX - downX) < dp(6) && kotlin.math.abs(event.rawY - downY) < dp(6)) {
                            popupMinimized = !popupMinimized
                            addressRow.visibility = if (popupMinimized) View.GONE else View.VISIBLE
                            agentPage.visibility = if (popupMinimized) View.GONE else View.VISIBLE
                            resizeHandle.visibility = if (popupMinimized) View.GONE else View.VISIBLE
                            popup.layoutParams = popup.layoutParams.apply { height = if (popupMinimized) dp(54) else dp(470) }
                            browserTitle.text = if (popupMinimized) "BHARAT AI · Browser (वापस खोलें)" else "BHARAT AI · LIVE BROWSER"
                        }
                        return true
                    }
                }
                return false
            }
        })
        resizeHandle.setOnTouchListener(object : View.OnTouchListener {
            var downX = 0f
            var downY = 0f
            var startWidth = 0
            var startHeight = 0
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        startWidth = popup.width
                        startHeight = popup.height
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        popupParams.width = (startWidth + event.rawX - downX).toInt().coerceIn(dp(260), (root.width - popupParams.leftMargin).coerceAtLeast(dp(260)))
                        popupParams.height = (startHeight + event.rawY - downY).toInt().coerceIn(dp(250), (root.height - popupParams.topMargin).coerceAtLeast(dp(250)))
                        popup.layoutParams = popupParams
                        return true
                    }
                    MotionEvent.ACTION_UP -> return true
                }
                return false
            }
        })

        val readOnlyPort = MikaReadOnlyWebPort(agentPage, MikaAgentRuntime.BlockedScreen()) { visible ->
            runOnUiThread {
                popup.visibility = if (visible) View.VISIBLE else View.GONE
                if (visible) {
                    popupMinimized = false
                    addressRow.visibility = View.VISIBLE
                    agentPage.visibility = View.VISIBLE
                    resizeHandle.visibility = View.VISIBLE
                    browserTitle.text = "BHARAT AI · LIVE BROWSER"
                    popup.layoutParams = popup.layoutParams.apply { height = dp(470) }
                }
            }
        }
        readOnlyWebPort = readOnlyPort
        agentPage.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: WebChromeClient.FileChooserParams?
            ): Boolean {
                this@MainActivity.fileChooserCallback?.onReceiveValue(null)
                this@MainActivity.fileChooserCallback = filePathCallback ?: return false
                return try {
                    val chooser = fileChooserParams?.createIntent()
                        ?: Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                        }
                    chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    startActivityForResult(chooser, REQUEST_FILE_CHOOSER)
                    true
                } catch (_: Exception) {
                    this@MainActivity.fileChooserCallback?.onReceiveValue(null)
                    this@MainActivity.fileChooserCallback = null
                    false
                }
            }
        }
        browser.setBackgroundColor(Color.WHITE)
        browser.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            loadsImagesAutomatically = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        browser.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val requestUrl = request?.url ?: return null
                return assetLoader.shouldInterceptRequest(requestUrl)
            }
        }
        browser.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.fileChooserCallback?.onReceiveValue(null)
                this@MainActivity.fileChooserCallback = filePathCallback ?: return false
                return try {
                    val chooser = fileChooserParams?.createIntent()
                        ?: Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                        }
                    chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    startActivityForResult(chooser, REQUEST_FILE_CHOOSER)
                    true
                } catch (_: Exception) {
                    this@MainActivity.fileChooserCallback?.onReceiveValue(null)
                    this@MainActivity.fileChooserCallback = null
                    false
                }
            }
        }

        val bridge = BharatAgentJsBridge(
            tasks = BharatAgentRuntime(),
            mika = MikaAgentRuntime(readOnlyPort),
            onOpenAccessibilitySettings = {
                runOnUiThread { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            },
            onOpenChromeUrl = { url ->
                runOnUiThread {
                    val uri = Uri.parse(url)
                    if (uri.scheme.equals("https", true) && !uri.host.isNullOrBlank()) {
                        popup.visibility = View.VISIBLE
                        popupMinimized = false
                        addressRow.visibility = View.VISIBLE
                        agentPage.visibility = View.VISIBLE
                        resizeHandle.visibility = View.VISIBLE
                        browserTitle.text = "BHARAT AI · LIVE BROWSER"
                        addressBar.setText(uri.toString())
                        agentPage.loadUrl(uri.toString())
                    }
                }
            }) { requestId, success, answer ->
            runOnUiThread {
                val id = JSONObject.quote(requestId)
                val result = JSONObject.quote(answer)
                browser.evaluateJavascript("window.onMikaReply && window.onMikaReply($id,$success,$result);", null)
            }
        }
        agentBridge = bridge
        browser.addJavascriptInterface(bridge, "BharatAgent")

        setContentView(root)
        browser.loadUrl("https://appassets.androidplatform.net/assets/www/index.html")
    }

    @Deprecated("Deprecated in Android; retained for compatibility with the current Activity shell")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQUEST_FILE_CHOOSER) {
            val callback = fileChooserCallback
            fileChooserCallback = null
            val results = if (resultCode == RESULT_OK) {
                WebChromeClient.FileChooserParams.parseResult(resultCode, data)
            } else null
            callback?.onReceiveValue(results)
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    @Deprecated("Deprecated in Android; retained for compatibility with the current Activity shell")
    override fun onBackPressed() {
        val agentPage = agentBrowser
        if (agentPage?.visibility == View.VISIBLE && agentPage.canGoBack()) {
            agentPage.goBack()
        } else if (agentPage?.visibility == View.VISIBLE) {
            agentPage.stopLoading()
            agentPage.loadUrl("about:blank")
            agentPage.visibility = View.GONE
            browserPopup?.visibility = View.GONE
            web?.visibility = View.VISIBLE
        } else {
            val browser = web
            if (browser != null && browser.canGoBack()) browser.goBack() else super.onBackPressed()
        }
    }

    override fun onDestroy() {
        fileChooserCallback?.onReceiveValue(null)
        fileChooserCallback = null
        agentBridge?.shutdown()
        agentBridge = null
        web?.destroy()
        web = null
        agentBrowser?.destroy()
        agentBrowser = null
        browserPopup = null
        readOnlyWebPort = null
        super.onDestroy()
    }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object { private const val REQUEST_FILE_CHOOSER = 4107 }
}
