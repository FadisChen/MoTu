package tw.motu.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.motuPreferences by preferencesDataStore(name = "motu_settings")

data class ReaderSettings(
    val contentScalePercent: Int = 100,
    val diagramZoomEnabled: Boolean = true,
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val contentScalePercent = intPreferencesKey("content_scale_percent")
        val diagramZoomEnabled = booleanPreferencesKey("diagram_zoom_enabled")
    }

    val settings: Flow<ReaderSettings> = context.motuPreferences.data.map { preferences ->
        ReaderSettings(
            contentScalePercent = preferences[Keys.contentScalePercent]
                ?.takeIf { it in SCALE_STEPS }
                ?: 100,
            diagramZoomEnabled = preferences[Keys.diagramZoomEnabled] ?: true,
        )
    }

    suspend fun setContentScalePercent(value: Int) {
        context.motuPreferences.edit { preferences ->
            preferences[Keys.contentScalePercent] = value.takeIf { it in SCALE_STEPS } ?: 100
        }
    }

    suspend fun setDiagramZoomEnabled(value: Boolean) {
        context.motuPreferences.edit { preferences ->
            preferences[Keys.diagramZoomEnabled] = value
        }
    }

    companion object {
        val SCALE_STEPS = listOf(85, 100, 115, 130)
    }
}
