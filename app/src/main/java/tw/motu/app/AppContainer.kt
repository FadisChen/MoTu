package tw.motu.app

import android.content.Context
import androidx.room.Room
import tw.motu.app.data.FileRepository
import tw.motu.app.data.MarkdownFileReader
import tw.motu.app.data.RecentFilesRepository
import tw.motu.app.data.UriPermissionManager
import tw.motu.app.data.local.MoTuDatabase
import tw.motu.app.data.settings.SettingsRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: MoTuDatabase by lazy {
        Room.databaseBuilder(appContext, MoTuDatabase::class.java, "motu.db").build()
    }

    val recentFilesRepository: RecentFilesRepository by lazy {
        RecentFilesRepository(database)
    }

    val fileRepository: FileRepository by lazy {
        FileRepository(
            reader = MarkdownFileReader(appContext),
            permissionManager = UriPermissionManager(appContext),
            recentFilesRepository = recentFilesRepository,
        )
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(appContext)
    }
}
