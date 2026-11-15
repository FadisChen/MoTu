package tw.motu.app.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

const val MAX_MARKDOWN_BYTES = 5 * 1024 * 1024

private class FileTooLargeException : IOException()

class MarkdownFileReader(
    private val context: Context,
) {
    private val resolver: ContentResolver = context.contentResolver

    suspend fun read(request: IncomingFileRequest): OpenFileResult = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(request.uri)
        if (!isSupportedMarkdownName(displayName)) {
            return@withContext OpenFileResult.Failure(
                OpenFailureReason.UnsupportedExtension,
                displayName,
            )
        }

        val bytes = try {
            resolver.openInputStream(request.uri)?.use { it.readAtMost(MAX_MARKDOWN_BYTES) }
                ?: return@withContext OpenFileResult.Failure(
                    OpenFailureReason.NotFound,
                    displayName,
                )
        } catch (_: SecurityException) {
            return@withContext OpenFileResult.Failure(
                OpenFailureReason.PermissionDenied,
                displayName,
            )
        } catch (_: FileNotFoundException) {
            return@withContext OpenFileResult.Failure(
                OpenFailureReason.NotFound,
                displayName,
            )
        } catch (_: FileTooLargeException) {
            return@withContext OpenFileResult.Failure(
                OpenFailureReason.TooLarge,
                displayName,
            )
        } catch (_: Exception) {
            return@withContext OpenFileResult.Failure(
                OpenFailureReason.IoError,
                displayName,
            )
        }

        val markdown = try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
                .removePrefix("\uFEFF")
        } catch (_: CharacterCodingException) {
            return@withContext OpenFileResult.Failure(
                OpenFailureReason.InvalidUtf8,
                displayName,
            )
        }

        OpenFileResult.Success(
            MarkdownDocument(
                uri = request.uri,
                displayName = displayName ?: request.uri.lastPathSegment.orEmpty(),
                sourceLabel = querySourceLabel(request.uri),
                markdown = markdown,
                preview = createPreview(markdown),
                persistedAccess = hasPersistedReadPermission(request.uri),
            ),
        )
    }

    private fun InputStream.readAtMost(limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) throw FileTooLargeException()
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun queryDisplayName(uri: Uri): String? {
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            try {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (index >= 0) return cursor.getString(index)
                        }
                    }
            } catch (_: Exception) {
                // openInputStream below provides the more specific permission error.
            }
        }
        return uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
    }

    private fun querySourceLabel(uri: Uri): String? {
        val authority = uri.authority ?: return null
        val provider = try {
            context.packageManager.resolveContentProvider(authority, 0)
        } catch (_: Exception) {
            null
        }
        return provider?.applicationInfo?.let {
            context.packageManager.getApplicationLabel(it).toString()
        }?.takeIf { it.isNotBlank() } ?: authority
    }

    private fun hasPersistedReadPermission(uri: Uri): Boolean {
        return uri.scheme == ContentResolver.SCHEME_CONTENT &&
            resolver.persistedUriPermissions.any {
                it.uri == uri && it.isReadPermission
            }
    }

    private fun createPreview(markdown: String): String {
        val preview = markdown.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { it.startsWith("```") || it.startsWith("~~~") }
            .map { it.replace(Regex("^#{1,6}\\s+"), "") }
            .map { it.replace(Regex("[*_`~]"), "") }
            .joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (preview.length > 160) preview.take(159).trimEnd() + "…" else preview
    }
}

class UriPermissionManager(private val context: Context) {
    private val resolver = context.contentResolver

    fun takeReadPermission(uri: Uri, incomingFlags: Int): Boolean {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return false
        val requested = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            (incomingFlags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        return try {
            resolver.takePersistableUriPermission(uri, requested)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: UnsupportedOperationException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }
}
