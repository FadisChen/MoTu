package tw.motu.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [RecentFileEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class MoTuDatabase : RoomDatabase() {
    abstract fun recentFilesDao(): RecentFilesDao
}
