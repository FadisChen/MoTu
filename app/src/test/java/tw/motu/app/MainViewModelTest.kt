package tw.motu.app

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import tw.motu.app.data.FileRepository
import tw.motu.app.data.IncomingFileRequest
import tw.motu.app.data.MarkdownFileReader
import tw.motu.app.data.OpenSource
import tw.motu.app.data.RecentFilesRepository
import tw.motu.app.data.UriPermissionManager
import tw.motu.app.data.local.MoTuDatabase
import tw.motu.app.data.settings.SettingsRepository

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MainViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: MoTuDatabase
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        ShadowContentResolver.reset()
        database = Room.inMemoryDatabaseBuilder(context, MoTuDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        viewModel = MainViewModel(
            savedStateHandle = SavedStateHandle(),
            fileRepository = FileRepository(
                reader = MarkdownFileReader(context),
                permissionManager = UriPermissionManager(context),
                recentFilesRepository = RecentFilesRepository(database),
            ),
            settingsRepository = SettingsRepository(context),
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun cancelledOpenNeitherShowsUpNorClearsTheLoadingStateOfTheNewerOne() {
        val uriA = Uri.parse("content://motu.test/docs/a.md")
        val uriB = Uri.parse("content://motu.test/docs/b.md")
        val releaseA = CountDownLatch(1)
        val releaseB = CountDownLatch(1)
        val resolver = Shadows.shadowOf(context.contentResolver)
        resolver.registerInputStream(uriA, GatedStream("# A", releaseA))
        resolver.registerInputStream(uriB, GatedStream("# B", releaseB))

        viewModel.open(IncomingFileRequest(uriA, OpenSource.RECENT))
        viewModel.open(IncomingFileRequest(uriB, OpenSource.RECENT))
        assertTrue(viewModel.isOpening.value)

        // A finishes while B is still loading: it must neither show up nor end the loading state.
        releaseA.countDown()
        Thread.sleep(300)
        assertTrue(viewModel.isOpening.value)
        assertNull(viewModel.document.value)

        releaseB.countDown()
        waitUntil { viewModel.document.value != null }
        Thread.sleep(300)
        assertEquals(uriB, viewModel.document.value?.uri)
        assertFalse(viewModel.isOpening.value)
    }

    @Test
    fun slowEarlierOpenDoesNotOverwriteTheNewerResult() {
        val uriA = Uri.parse("content://motu.test/docs/a.md")
        val uriB = Uri.parse("content://motu.test/docs/b.md")
        val releaseA = CountDownLatch(1)
        val resolver = Shadows.shadowOf(context.contentResolver)
        resolver.registerInputStream(uriA, GatedStream("# A", releaseA))
        resolver.registerInputStream(uriB, ByteArrayInputStream("# B".toByteArray()))

        viewModel.open(IncomingFileRequest(uriA, OpenSource.RECENT))
        viewModel.open(IncomingFileRequest(uriB, OpenSource.RECENT))
        waitUntil { viewModel.document.value != null }
        assertEquals(uriB, viewModel.document.value?.uri)

        releaseA.countDown()
        Thread.sleep(300)
        assertEquals(uriB, viewModel.document.value?.uri)
        assertFalse(viewModel.isOpening.value)
    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!condition()) {
            check(System.nanoTime() < deadline) { "condition not met within 5s" }
            Thread.sleep(10)
        }
    }

    /** Blocks reads until [gate] opens, simulating a slow content provider. */
    private class GatedStream(text: String, private val gate: CountDownLatch) : InputStream() {
        private val delegate = ByteArrayInputStream(text.toByteArray())

        override fun read(): Int {
            gate.await()
            return delegate.read()
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            gate.await()
            return delegate.read(buffer, offset, length)
        }
    }
}
