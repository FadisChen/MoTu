package tw.motu.app.data

import android.net.Uri

enum class OpenSource {
    VIEW,
    SEND,
    SAF,
    RECENT,
}

data class IncomingFileRequest(
    val uri: Uri,
    val source: OpenSource,
    val grantFlags: Int = 0,
)

data class MarkdownDocument(
    val uri: Uri,
    val displayName: String,
    val sourceLabel: String?,
    val markdown: String,
    val preview: String,
    val persistedAccess: Boolean,
)

enum class OpenFailureReason {
    UnsupportedExtension,
    PermissionDenied,
    NotFound,
    InvalidUtf8,
    TooLarge,
    IoError,
}

sealed interface OpenFileResult {
    data class Success(val document: MarkdownDocument) : OpenFileResult

    data class Failure(
        val reason: OpenFailureReason,
        val displayName: String?,
    ) : OpenFileResult
}

fun isSupportedMarkdownName(name: String?): Boolean {
    val value = name?.trim()?.lowercase() ?: return false
    return value.endsWith(".md") || value.endsWith(".markdown")
}
