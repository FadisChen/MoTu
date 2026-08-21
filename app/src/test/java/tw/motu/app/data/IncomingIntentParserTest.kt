package tw.motu.app.data

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class IncomingIntentParserTest {
    private val parser = IncomingIntentParser()

    @Test
    fun parsesViewUriAndGrantFlags() {
        val uri = Uri.parse("content://provider/docs/readme.md")
        val intent = Intent(Intent.ACTION_VIEW, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        val request = parser.parse(intent)

        assertEquals(uri, request?.uri)
        assertEquals(OpenSource.VIEW, request?.source)
        assertTrue(request!!.grantFlags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun parsesSendStreamAndClipDataFallback() {
        val streamUri = Uri.parse("content://provider/docs/share.markdown")
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, streamUri)
        assertEquals(streamUri, parser.parse(send)?.uri)
        assertEquals(OpenSource.SEND, parser.parse(send)?.source)

        val clipUri = Uri.parse("content://provider/docs/clip.md")
        val clipSend = Intent(Intent.ACTION_SEND).apply {
            clipData = ClipData.newRawUri("document", clipUri)
        }
        assertEquals(clipUri, parser.parse(clipSend)?.uri)
    }

    @Test
    fun ignoresUnsupportedActionsAndUsesCaseInsensitiveExtensionCheck() {
        assertNull(parser.parse(Intent("tw.motu.OTHER")))
        assertTrue(isSupportedMarkdownName("README.MD"))
        assertTrue(isSupportedMarkdownName("notes.MarkDown"))
        assertTrue(!isSupportedMarkdownName("notes.txt"))
        assertTrue(!isSupportedMarkdownName(null))
    }
}
