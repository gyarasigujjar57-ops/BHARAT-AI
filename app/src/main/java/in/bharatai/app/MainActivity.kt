package `in`.bharatai.app

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject

/** BHARAT AI remains the sole Android app and hosts Mika internally. */
class MainActivity : Activity() {
    private var web: WebView? = null
    private var agentBrowser: WebView? = null
    private var readOnlyWebPort: MikaReadOnlyWebPort? = null
    private var agentBridge: BharatAgentJsBridge? = null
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
        root.addView(agentPage, FrameLayout.LayoutParams(-1, -1))
        agentPage.visibility = View.GONE
        val readOnlyPort = MikaReadOnlyWebPort(agentPage, MikaAgentRuntime.BlockedScreen()) { visible ->
            runOnUiThread {
                agentPage.visibility = if (visible) View.VISIBLE else View.GONE
                browser.visibility = if (visible) View.GONE else View.VISIBLE
            }
        }
        readOnlyWebPort = readOnlyPort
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
        browser.webChromeClient = WebChromeClient()

        val bridge = BharatAgentJsBridge(
            tasks = BharatAgentRuntime(),
            mika = MikaAgentRuntime(readOnlyPort)
        ) { requestId, success, answer ->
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
    override fun onBackPressed() {
        val agentPage = agentBrowser
        if (agentPage?.visibility == View.VISIBLE) {
            agentPage.stopLoading()
            agentPage.loadUrl("about:blank")
            agentPage.visibility = View.GONE
            web?.visibility = View.VISIBLE
        } else {
            val browser = web
            if (browser != null && browser.canGoBack()) browser.goBack() else super.onBackPressed()
        }
    }

    override fun onDestroy() {
        agentBridge?.shutdown()
        agentBridge = null
        web?.destroy()
        web = null
        agentBrowser?.destroy()
        agentBrowser = null
        readOnlyWebPort = null
        super.onDestroy()
    }
}
