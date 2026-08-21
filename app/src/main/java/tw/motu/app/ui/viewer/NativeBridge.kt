package tw.motu.app.ui.viewer

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface

class NativeBridge(
    initialMarkdown: String,
    private val onZoomChanged: (Boolean) -> Unit,
    private val onRenderFinished: (Int) -> Unit,
    private val onFatalRenderError: (String) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var markdown: String = initialMarkdown

    @JavascriptInterface
    fun getMarkdownContent(): String = markdown

    @JavascriptInterface
    fun onZoomStateChanged(open: Boolean) {
        mainHandler.post { onZoomChanged(open) }
    }

    @JavascriptInterface
    fun onRenderFinished(diagramErrorCount: Int) {
        mainHandler.post { onRenderFinished(diagramErrorCount) }
    }

    @JavascriptInterface
    fun onFatalRenderError(message: String) {
        mainHandler.post { onFatalRenderError(message) }
    }
}
