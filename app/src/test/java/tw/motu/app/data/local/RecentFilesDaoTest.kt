package tw.motu.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RecentFilesDaoTest {
    private lateinit var database: MoTuDatabase
    private lateinit var dao: RecentFilesDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            MoTuDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = database.recentFilesDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun upsertOrdersAndTrimsToTwenty() = runBlocking {
        repeat(21) { index ->
            dao.upsertAndTrim(
                RecentFileEntity(
                    uri = "content://docs/$index.md",
                    displayName = "$index.md",
                    sourceLabel = "測試供應者",
                    preview = "preview $index",
                    lastOpenedAt = index.toLong(),
                    persistedAccess = true,
                ),
            )
        }

        val recent = dao.observeRecent().first()

        assertEquals(20, recent.size)
        assertEquals("content://docs/20.md", recent.first().uri)
        assertEquals("content://docs/1.md", recent.last().uri)
    }

    @Test
    fun marksPermissionUnavailableAndReplacesExistingRow() = runBlocking {
        val uri = "content://docs/readme.md"
        dao.upsert(
            RecentFileEntity(uri, "readme.md", null, "old", 1L, true),
        )
        dao.upsert(
            RecentFileEntity(uri, "readme.md", "Files", "new", 2L, true),
        )
        dao.markUnavailable(uri)

        val item = dao.observeRecent().first().single()
        assertEquals("new", item.preview)
        assertFalse(item.persistedAccess)
    }
}
