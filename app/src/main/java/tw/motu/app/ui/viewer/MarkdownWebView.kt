package tw.motu.app.ui.viewer

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import tw.motu.app.data.MarkdownDocument
import tw.motu.app.data.settings.ReaderSettings

/**
 * Owns the viewer WebView so it survives leaving and re-entering the viewer composable (for
 * example a round trip to settings). It is created lazily on first attach and only destroyed by
 * [release] (once detached) or [destroy].
 */
class ViewerWebViewHolder(
    private val context: Context,
    private val onZoomStateChanged: (Boolean) -> Unit,
    onFatalRenderError: (String) -> Unit,
) {
    private val bridge = NativeBridge(
        initialMarkdown = "",
        onZoomChanged = { if (webView != null) onZoomStateChanged(it) },
        onRenderFinished = { _ -> },
        onFatalRenderError = { if (webView != null) onFatalRenderError(it) },
    )
    private var webView: WebView? = null
    private var pageReady = false
    private var releaseRequested = false
    private var desiredDocument: MarkdownDocument? = null
    private var desiredSettings: ReaderSettings? = null
    private var renderedUri: Uri? = null
    private var renderedMarkdown: String? = null
    private var appliedSettings: ReaderSettings? = null

    fun attachTo(container: FrameLayout) {
        releaseRequested = false
        val view = webView ?: createConfiguredWebView(context, bridge) { loaded ->
            if (loaded === webView) {
                pageReady = true
                sync()
            }
        }.also { webView = it }
        (view.parent as? ViewGroup)?.removeView(view)
        container.addView(
            view,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    fun detachFrom(container: ViewGroup) {
        val view = webView ?: return
        if (view.parent === container) container.removeView(view)
        if (releaseRequested && view.parent == null) destroy()
    }

    fun update(document: MarkdownDocument, settings: ReaderSettings) {
        desiredDocument = document
        desiredSettings = settings
        sync()
    }

    fun closeZoom() {
        webView?.evaluateJavascript("window.MoTu && window.MoTu.closeZoom();", null)
    }

    /** Destroys the WebView as soon as it is not attached to any screen. */
    fun release() {
        releaseRequested = true
        if (webView?.parent == null) destroy()
    }

    fun destroy() {
        val view = webView ?: return
        webView = null
        pageReady = false
        releaseRequested = false
        desiredDocument = null
        desiredSettings = null
        renderedUri = null
        renderedMarkdown = null
        appliedSettings = null
        (view.parent as? ViewGroup)?.removeView(view)
        view.removeJavascriptInterface("NativeBridge")
        view.stopLoading()
        view.destroy()
        onZoomStateChanged(false)
    }

    private fun sync() {
        val view = webView ?: return
        if (!pageReady) return
        val document = desiredDocument ?: return
        val settings = desiredSettings ?: return
        val script = StringBuilder()
        if (settings != appliedSettings) {
            appliedSettings = settings
            script.append(
                "window.MoTu && window.MoTu.applySettings(${settings.contentScalePercent}, ${settings.diagramZoomEnabled});",
            )
        }
        if (document.uri != renderedUri || document.markdown != renderedMarkdown) {
            val preserveScroll = document.uri == renderedUri
            bridge.markdown = document.markdown
            renderedUri = document.uri
            renderedMarkdown = document.markdown
            script.append("window.MoTu && window.MoTu.renderDocument($preserveScroll);")
        }
        if (script.isNotEmpty()) view.evaluateJavascript(script.toString(), null)
    }
}

@Composable
fun MarkdownWebView(
    holder: ViewerWebViewHolder,
    document: MarkdownDocument,
    settings: ReaderSettings,
) {
    AndroidView(
        factory = { context -> FrameLayout(context).also(holder::attachTo) },
        modifier = Modifier.fillMaxSize(),
        onRelease = holder::detachFrom,
    )

    LaunchedEffect(holder, document.uri, document.markdown, settings) {
        holder.update(document, settings)
    }
}

private fun createConfiguredWebView(
    context: Context,
    bridge: NativeBridge,
    onPageReady: (WebView) -> Unit,
): WebView {
    val assetLoader = WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
        .build()

    return WebView(context).apply {
        setBackgroundColor(Color.TRANSPARENT)
        settings.apply {
            javaScriptEnabled = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            domStorageEnabled = false
            allowFileAccess = false
            allowContentAccess = false
            allowUniversalAccessFromFileURLs = false
            allowFileAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            builtInZoomControls = false
            displayZoomControls = false
            setSupportZoom(false)
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        addJavascriptInterface(bridge, "NativeBridge")
        webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest,
            ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

            @Suppress("DEPRECATION")
            override fun shouldInterceptRequest(view: WebView, url: String): WebResourceResponse? =
                assetLoader.shouldInterceptRequest(Uri.parse(url))

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                return handleExternalUrl(context, request.url)
            }

            @Suppress("DEPRECATION")
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                return handleExternalUrl(context, Uri.parse(url))
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                onPageReady(view)
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: androidx.webkit.WebResourceErrorCompat,
            ) {
                if (request.isForMainFrame) {
                    bridge.onFatalRenderError("WebView 主頁載入失敗")
                }
            }
        }
        loadUrl("https://appassets.androidplatform.net/assets/viewer/viewer.html")
    }
}

private fun handleExternalUrl(context: Context, uri: Uri): Boolean {
    val scheme = uri.scheme?.lowercase()
    if (scheme == "https" || scheme == "http" || scheme == "mailto") {
        return try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            true
        } catch (_: Exception) {
            true
        }
    }
    return !uri.toString().startsWith("https://appassets.androidplatform.net/", ignoreCase = true)
}
