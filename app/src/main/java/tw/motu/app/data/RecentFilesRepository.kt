package tw.motu.app.data

import kotlinx.coroutines.flow.Flow
import tw.motu.app.data.local.MoTuDatabase
import tw.motu.app.data.local.RecentFileEntity

class RecentFilesRepository(private val database: MoTuDatabase) {
    private val dao = database.recentFilesDao()

    fun observe(): Flow<List<RecentFileEntity>> = dao.observeRecent()

    suspend fun save(document: MarkdownDocument) {
        dao.upsertAndTrim(
            RecentFileEntity(
                uri = document.uri.toString(),
                displayName = document.displayName,
                sourceLabel = document.sourceLabel,
                preview = document.preview,
                lastOpenedAt = System.currentTimeMillis(),
                persistedAccess = document.persistedAccess,
            ),
        )
    }

    suspend fun markUnavailable(uri: String) = dao.markUnavailable(uri)

    suspend fun delete(uri: String) = dao.delete(uri)
}
