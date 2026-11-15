package tw.motu.app.data

import kotlinx.coroutines.flow.Flow
import tw.motu.app.data.local.RecentFileEntity

class FileRepository(
    private val reader: MarkdownFileReader,
    private val permissionManager: UriPermissionManager,
    private val recentFilesRepository: RecentFilesRepository,
) {
    val recentFiles: Flow<List<RecentFileEntity>> = recentFilesRepository.observe()

    suspend fun open(request: IncomingFileRequest): OpenFileResult {
        if (request.source != OpenSource.RECENT) {
            permissionManager.takeReadPermission(request.uri, request.grantFlags)
        }
        val result = reader.read(request)
        if (result is OpenFileResult.Success) {
            recentFilesRepository.save(result.document)
        } else if (request.source == OpenSource.RECENT && result is OpenFileResult.Failure) {
            if (result.reason == OpenFailureReason.NotFound) {
                recentFilesRepository.delete(request.uri.toString())
            } else if (result.reason == OpenFailureReason.PermissionDenied ||
                result.reason == OpenFailureReason.IoError
            ) {
                recentFilesRepository.markUnavailable(request.uri.toString())
            }
        }
        return result
    }

    suspend fun delete(uri: String) = recentFilesRepository.delete(uri)
}
