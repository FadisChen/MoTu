package tw.motu.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentFilesDao {
    @Query("SELECT * FROM recent_files ORDER BY last_opened_at DESC LIMIT 20")
    fun observeRecent(): Flow<List<RecentFileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(file: RecentFileEntity)

    @Query("DELETE FROM recent_files WHERE uri = :uri")
    suspend fun delete(uri: String)

    @Query("UPDATE recent_files SET persisted_access = 0 WHERE uri = :uri")
    suspend fun markUnavailable(uri: String)

    @Query(
        "DELETE FROM recent_files WHERE uri NOT IN " +
            "(SELECT uri FROM recent_files ORDER BY last_opened_at DESC LIMIT 20)",
    )
    suspend fun trimToTwenty()

    @Transaction
    suspend fun upsertAndTrim(file: RecentFileEntity) {
        upsert(file)
        trimToTwenty()
    }
}
