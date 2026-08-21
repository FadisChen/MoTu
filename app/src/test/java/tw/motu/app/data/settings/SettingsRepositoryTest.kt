package tw.motu.app.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsRepositoryTest {
    @Test
    fun defaultsAndPersistsSupportedValues() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = SettingsRepository(context)
        val initial = repository.settings.first()
        assertEquals(100, initial.contentScalePercent)
        assertTrue(initial.diagramZoomEnabled)

        repository.setContentScalePercent(130)
        repository.setDiagramZoomEnabled(false)
        val updated = repository.settings.first()
        assertEquals(130, updated.contentScalePercent)
        assertFalse(updated.diagramZoomEnabled)

        repository.setContentScalePercent(99)
        assertEquals(100, repository.settings.first().contentScalePercent)

        // Leave the shared Robolectric DataStore in its documented defaults for reruns.
        repository.setContentScalePercent(100)
        repository.setDiagramZoomEnabled(true)
    }
}
