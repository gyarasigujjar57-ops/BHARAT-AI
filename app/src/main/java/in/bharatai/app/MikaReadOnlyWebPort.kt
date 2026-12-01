package `in`.bharatai.app

import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import com.wangzan101.mika.core.cap.web.*
import com.wangzan101.mika.core.screen.uistate.ActionResult
import com.wangzan101.mika.core.screen.uistate.ScreenPort
import com.wangzan101.mika.core.screen.uistate.ScreenSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.JsonObject
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * User-visible, read-only WebView adapter for Mika.
 * Navigation is HTTPS-only. Page interaction, form entry, uploads, downloads,
 * JavaScript execution and submissions remain disabled until separately reviewed.
 */
internal class MikaReadOnlyWebPort(
    private val view: WebView,
    private val blockedScreen: ScreenPort,
    private val onBrowserVisibility: (Boolean) -> Unit,
) : WebPort, ScreenPort by blockedScreen {
    private var currentUrl: String = ""
    private var currentTitle: String = ""
    private var loadingContinuation: kotlinx.coroutines.CancellableContinuation<Boolean>? = null
    private val tabId = "bharat-readonly-tab"

    init {
        view.settings.javaScriptEnabled = true
        view.settings.domStorageEnabled = true
        view.settings.allowFileAccess = false
        view.settings.allowContentAccess = false
        view.settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        view.settings.javaScriptCanOpenWindowsAutomatically = false
        view.settings.setSupportMultipleWindows(false)
        view.webChromeClient = android.webkit.WebChromeClient()
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, request: android.webkit.WebResourceRequest): Boolean {
                val uri = request.url
                return uri.scheme != "https"
            }
            override fun onPageStarted(v: WebView, url: String?, favicon: Bitmap?) {
                currentUrl = url.orEmpty()
            }
            override fun onPageFinished(v: WebView, url: String?) {
                currentUrl = url.orEmpty()
                currentTitle = v.title.orEmpty()
                loadingContinuation?.let { if (it.isActive) it.resume(true) }
                loadingContinuation = null
            }
            override fun onReceivedError(
                v: WebView,
                request: android.webkit.WebResourceRequest,
                error: android.webkit.WebResourceError
            ) {
                if (request.isForMainFrame) {
                    loadingContinuation?.let { if (it.isActive) it.resume(false) }
                    loadingContinuation = null
                }
            }
        }
    }

    override suspend fun navigate(url: String, newTab: Boolean): NavResult {
        val uri = runCatching { Uri.parse(url) }.getOrNull()
        require(uri?.scheme == "https" && !uri.host.isNullOrBlank()) { "Only public HTTPS pages are allowed." }
        val loaded = withContext(Dispatchers.Main) {
            onBrowserVisibility(true)
            suspendCancellableCoroutine<Boolean> { continuation ->
                loadingContinuation?.let { if (it.isActive) it.resume(false) }
                loadingContinuation = continuation
                continuation.invokeOnCancellation { if (loadingContinuation === continuation) loadingContinuation = null }
                view.loadUrl(uri.toString())
            }
        }
        val tab = TabInfo(tabId, currentUrl, currentTitle, true)
        return NavResult(tab, loaded, null, false, null, settled = null,
            netError = if (loaded) null else "webview_load_failed")
    }

    override suspend fun readPage(maxChars: Int, offset: Int, scrollLazy: Boolean): PageText {
        val raw = withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<String> { continuation ->
                val script = "(function(){return JSON.stringify({title:document.title,url:location.href,text:(document.body&&document.body.innerText)||''});})()"
                view.evaluateJavascript(script) { value -> if (continuation.isActive) continuation.resume(value.orEmpty()) }
            }
        }
        val decoded = runCatching {
            val json = org.json.JSONObject(org.json.JSONTokener(raw).nextValue() as String)
            Triple(json.optString("title"), json.optString("url"), json.optString("text"))
        }.getOrElse { Triple(currentTitle, currentUrl, "") }
        val text = decoded.third
        val safeOffset = offset.coerceAtLeast(0).coerceAtMost(text.length)
        val end = (safeOffset + maxChars.coerceIn(1, 12000)).coerceAtMost(text.length)
        return PageText(decoded.second, decoded.first, text.substring(safeOffset, end),
            emptyList(), emptyList(), end < text.length,
            if (end < text.length) end else null)
    }

    override suspend fun evaluate(script: String, timeoutMs: Long, args: JsonObject?): EvalJs =
        EvalJs.Failed("read_only", "Page scripts are disabled in BHARAT AI's read-only browser.")

    override suspend fun tabs(): List<TabInfo> =
        if (currentUrl.isBlank()) emptyList() else listOf(TabInfo(tabId, currentUrl, currentTitle, true))

    override suspend fun switchTab(tabId: String): TabInfo? =
        tabs().firstOrNull { it.tabId == tabId }

    override suspend fun closeTab(tabId: String): Boolean {
        if (tabId != this.tabId) return false
        withContext(Dispatchers.Main) {
            view.stopLoading()
            view.loadUrl("about:blank")
            currentUrl = ""
            currentTitle = ""
            onBrowserVisibility(false)
        }
        return true
    }

    override suspend fun downloads(): List<DownloadInfo> = emptyList()

    override suspend fun upload(ref: String, snapshotId: String, paths: List<String>): ActionResult =
        ActionResult.Failed("uploads_disabled")

    override suspend fun historyBack(): ActionResult = withContext(Dispatchers.Main) {
        if (view.canGoBack()) {
            view.goBack()
            ActionResult.Ok(changed = true)
        } else ActionResult.Failed("no_history")
    }

    override suspend fun setSiteMode(mobile: Boolean): SiteModeResult? = null
    override suspend fun siteMode(): String? = "mobile"
}
