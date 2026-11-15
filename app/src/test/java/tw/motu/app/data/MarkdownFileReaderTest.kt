package tw.motu.app.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MarkdownFileReaderTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val uri = Uri.parse("content://motu.test/docs/readme.MD")

    @Before
    fun resetResolver() {
        ShadowContentResolver.reset()
    }

    @Test
    fun readsUtf8RemovesBomAndBuildsPreview() = runBlocking {
        Shadows.shadowOf(context.contentResolver).registerInputStream(
            uri,
            ByteArrayInputStream("\uFEFF# 標題\n\n這是一段 *預覽* 文字".toByteArray(StandardCharsets.UTF_8)),
        )

        val result = MarkdownFileReader(context).read(IncomingFileRequest(uri, OpenSource.SAF))

        assertTrue(result is OpenFileResult.Success)
        val document = (result as OpenFileResult.Success).document
        assertEquals("# 標題\n\n這是一段 *預覽* 文字", document.markdown)
        assertEquals("標題 這是一段 預覽 文字", document.preview)
    }

    @Test
    fun rejectsInvalidUtf8AndUnsupportedName() = runBlocking {
        val invalid = Uri.parse("content://motu.test/docs/bad.md")
        Shadows.shadowOf(context.contentResolver).registerInputStream(
            invalid,
            ByteArrayInputStream(byteArrayOf(0xC3.toByte(), 0x28)),
        )
        val invalidResult = MarkdownFileReader(context).read(IncomingFileRequest(invalid, OpenSource.VIEW))
        assertEquals(OpenFailureReason.InvalidUtf8, (invalidResult as OpenFileResult.Failure).reason)

        val unsupported = Uri.parse("content://motu.test/docs/readme.txt")
        Shadows.shadowOf(context.contentResolver).registerInputStream(
            unsupported,
            ByteArrayInputStream("plain".toByteArray()),
        )
        val unsupportedResult = MarkdownFileReader(context).read(
            IncomingFileRequest(unsupported, OpenSource.VIEW),
        )
        assertEquals(OpenFailureReason.UnsupportedExtension, (unsupportedResult as OpenFileResult.Failure).reason)
    }

    @Test
    fun rejectsFilesOverTheSizeLimitButReadsOneExactlyAtIt() = runBlocking {
        val atLimit = Uri.parse("content://motu.test/docs/at-limit.md")
        val overLimit = Uri.parse("content://motu.test/docs/over-limit.md")
        val resolver = Shadows.shadowOf(context.contentResolver)
        resolver.registerInputStream(atLimit, ByteArrayInputStream(ByteArray(MAX_MARKDOWN_BYTES) { 'a'.code.toByte() }))
        resolver.registerInputStream(overLimit, ByteArrayInputStream(ByteArray(MAX_MARKDOWN_BYTES + 1) { 'a'.code.toByte() }))

        val okResult = MarkdownFileReader(context).read(IncomingFileRequest(atLimit, OpenSource.SAF))
        assertEquals(MAX_MARKDOWN_BYTES, (okResult as OpenFileResult.Success).document.markdown.length)

        val tooLarge = MarkdownFileReader(context).read(IncomingFileRequest(overLimit, OpenSource.SAF))
        assertEquals(OpenFailureReason.TooLarge, (tooLarge as OpenFileResult.Failure).reason)
    }

    @Test
    fun stopsReadingAnEndlessStreamAtTheSizeLimit() = runBlocking {
        val endless = Uri.parse("content://motu.test/docs/endless.md")
        var bytesServed = 0L
        Shadows.shadowOf(context.contentResolver).registerInputStream(
            endless,
            object : InputStream() {
                override fun read(): Int {
                    bytesServed += 1
                    return 'a'.code
                }

                override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                    buffer.fill('a'.code.toByte(), offset, offset + length)
                    bytesServed += length
                    return length
                }
            },
        )

        val result = MarkdownFileReader(context).read(IncomingFileRequest(endless, OpenSource.SAF))

        assertEquals(OpenFailureReason.TooLarge, (result as OpenFileResult.Failure).reason)
        assertTrue("read $bytesServed bytes", bytesServed <= MAX_MARKDOWN_BYTES + 64 * 1024)
    }
}
