package tw.motu.app.ui.viewer

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import tw.motu.app.data.MarkdownDocument
import tw.motu.app.data.settings.ReaderSettings

class MarkdownWebViewController(private val webView: WebView) {
    fun closeZoom() {
        webView.evaluateJavascript("window.MoTu && window.MoTu.closeZoom();", null)
    }
}

@Composable
fun MarkdownWebView(
    document: MarkdownDocument,
    settings: ReaderSettings,
    onControllerReady: (MarkdownWebViewController) -> Unit,
    onZoomStateChanged: (Boolean) -> Unit,
    onFatalRenderError: (String) -> Unit,
) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    val latestSettings = rememberUpdatedState(settings)
    val bridge = remember {
        NativeBridge(
            initialMarkdown = document.markdown,
            onZoomChanged = onZoomStateChanged,
            onRenderFinished = { _ -> },
            onFatalRenderError = onFatalRenderError,
        )
    }

    AndroidView(
        factory = {
            createConfiguredWebView(context, bridge) { view ->
                val current = latestSettings.value
                view.evaluateJavascript(
                    "window.MoTu && window.MoTu.applySettings(${current.contentScalePercent}, ${current.diagramZoomEnabled}); window.MoTu && window.MoTu.renderDocument();",
                    null,
                )
            }.also {
                webView = it
                onControllerReady(MarkdownWebViewController(it))
            }
        },
        update = { view ->
            webView = view
            bridge.markdown = document.markdown
            view.evaluateJavascript(
                "window.MoTu && window.MoTu.applySettings(${settings.contentScalePercent}, ${settings.diagramZoomEnabled});",
                null,
            )
        },
    )

    LaunchedEffect(document.uri, document.markdown) {
        bridge.markdown = document.markdown
        webView?.evaluateJavascript("window.MoTu && window.MoTu.renderDocument();", null)
    }

    LaunchedEffect(settings) {
        webView?.evaluateJavascript(
            "window.MoTu && window.MoTu.applySettings(${settings.contentScalePercent}, ${settings.diagramZoomEnabled});",
            null,
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.removeJavascriptInterface("NativeBridge")
            webView?.stopLoading()
            webView?.destroy()
        }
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
