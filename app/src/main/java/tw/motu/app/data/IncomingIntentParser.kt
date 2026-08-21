package tw.motu.app.data

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build

class IncomingIntentParser {
    fun parse(intent: Intent?): IncomingFileRequest? {
        intent ?: return null
        val flags = intent.flags and
            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)

        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.let {
                IncomingFileRequest(it, OpenSource.VIEW, flags)
            }

            Intent.ACTION_SEND -> {
                val uri = streamUri(intent) ?: return null
                IncomingFileRequest(uri, OpenSource.SEND, flags)
            }

            else -> null
        }
    }

    private fun streamUri(intent: Intent): Uri? {
        val extra = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        if (extra != null) return extra

        val clipData: ClipData = intent.clipData ?: return null
        return clipData.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
    }
}
