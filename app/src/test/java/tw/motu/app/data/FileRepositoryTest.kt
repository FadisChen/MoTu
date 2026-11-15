package tw.motu.app.data

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.FileNotFoundException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import tw.motu.app.data.local.MoTuDatabase
import tw.motu.app.data.local.RecentFileEntity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FileRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: MoTuDatabase

    @Before
    fun setUp() {
        ShadowContentResolver.reset()
        database = Room.inMemoryDatabaseBuilder(
            context,
            MoTuDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun removesRecentFileWhenProviderReportsNotFound() = runBlocking {
        val uri = Uri.parse("content://motu.test/docs/missing.md")
        // Robolectric hands out a stream that throws UnsupportedOperationException for unregistered
        // URIs; a real provider reports a missing document with FileNotFoundException.
        Shadows.shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            throw FileNotFoundException("missing")
        }
        database.recentFilesDao().upsert(
            RecentFileEntity(uri.toString(), "missing.md", null, "preview", 1L, false),
        )
        val repository = FileRepository(
            reader = MarkdownFileReader(context),
            permissionManager = UriPermissionManager(context),
            recentFilesRepository = RecentFilesRepository(database),
        )

        val result = repository.open(IncomingFileRequest(uri, OpenSource.RECENT))

        assertEquals(OpenFailureReason.NotFound, (result as OpenFileResult.Failure).reason)
        assertTrue(database.recentFilesDao().observeRecent().first().isEmpty())
    }
}
