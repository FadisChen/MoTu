package tw.motu.app.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayInputStream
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
}
