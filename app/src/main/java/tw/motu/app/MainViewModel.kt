package tw.motu.app

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import tw.motu.app.data.FileRepository
import tw.motu.app.data.IncomingFileRequest
import tw.motu.app.data.MarkdownDocument
import tw.motu.app.data.OpenFailureReason
import tw.motu.app.data.OpenFileResult
import tw.motu.app.data.OpenSource
import tw.motu.app.data.local.RecentFileEntity
import tw.motu.app.data.settings.ReaderSettings
import tw.motu.app.data.settings.SettingsRepository

enum class AppDestination {
    VIEWER,
    ERROR,
}

data class FileErrorState(
    val reason: OpenFailureReason,
    val displayName: String?,
    val renderMessage: String? = null,
)

class MainViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val fileRepository: FileRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val recentFiles: StateFlow<List<RecentFileEntity>> = fileRepository.recentFiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<ReaderSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReaderSettings())

    private val _document = MutableStateFlow<MarkdownDocument?>(null)
    val document: StateFlow<MarkdownDocument?> = _document.asStateFlow()

    private val _error = MutableStateFlow<FileErrorState?>(null)
    val error: StateFlow<FileErrorState?> = _error.asStateFlow()

    private val _destination = MutableStateFlow<AppDestination?>(null)
    val destination: StateFlow<AppDestination?> = _destination.asStateFlow()

    private val _isOpening = MutableStateFlow(false)
    val isOpening: StateFlow<Boolean> = _isOpening.asStateFlow()

    private val _zoomOpen = MutableStateFlow(false)
    val zoomOpen: StateFlow<Boolean> = _zoomOpen.asStateFlow()

    private var openJob: Job? = null

    init {
        savedStateHandle.get<String>(KEY_URI)?.let { uriString ->
            open(
                IncomingFileRequest(
                    uri = Uri.parse(uriString),
                    source = OpenSource.RECENT,
                ),
            )
        }
    }

    fun open(request: IncomingFileRequest) {
        openJob?.cancel()
        openJob = viewModelScope.launch {
            _isOpening.value = true
            val result = try {
                fileRepository.open(request)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                OpenFileResult.Failure(
                    reason = OpenFailureReason.PermissionDenied,
                    displayName = request.uri.lastPathSegment,
                )
            } catch (_: Exception) {
                OpenFileResult.Failure(
                    reason = OpenFailureReason.IoError,
                    displayName = request.uri.lastPathSegment,
                )
            }
            _isOpening.value = false
            when (result) {
                is OpenFileResult.Success -> {
                    _document.value = result.document
                    _error.value = null
                    savedStateHandle[KEY_URI] = result.document.uri.toString()
                    _destination.value = AppDestination.VIEWER
                }

                is OpenFileResult.Failure -> {
                    _document.value = null
                    _error.value = FileErrorState(result.reason, result.displayName)
                    _destination.value = AppDestination.ERROR
                }
            }
        }
    }

    fun openRecent(file: RecentFileEntity) {
        open(
            IncomingFileRequest(
                uri = Uri.parse(file.uri),
                source = OpenSource.RECENT,
            ),
        )
    }

    fun removeRecent(file: RecentFileEntity) {
        viewModelScope.launch { fileRepository.delete(file.uri) }
    }

    fun refresh() {
        val uri = _document.value?.uri ?: savedStateHandle.get<String>(KEY_URI)?.let(Uri::parse)
            ?: return
        open(IncomingFileRequest(uri, OpenSource.RECENT))
    }

    fun clearDestination() {
        _destination.value = null
    }

    fun setZoomOpen(open: Boolean) {
        _zoomOpen.value = open
    }

    fun setContentScale(value: Int) {
        viewModelScope.launch { settingsRepository.setContentScalePercent(value) }
    }

    fun setDiagramZoomEnabled(value: Boolean) {
        viewModelScope.launch { settingsRepository.setDiagramZoomEnabled(value) }
    }

    fun onViewerFatalError(message: String) {
        _error.value = FileErrorState(
            reason = OpenFailureReason.IoError,
            displayName = _document.value?.displayName,
            renderMessage = message.take(240).ifBlank { "未知渲染錯誤" },
        )
        _destination.value = AppDestination.ERROR
    }

    companion object {
        private const val KEY_URI = "active_uri"

        fun factory(
            fileRepository: FileRepository,
            settingsRepository: SettingsRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(
                modelClass: Class<T>,
                extras: androidx.lifecycle.viewmodel.CreationExtras,
            ): T {
                return MainViewModel(
                    savedStateHandle = extras.createSavedStateHandle(),
                    fileRepository = fileRepository,
                    settingsRepository = settingsRepository,
                ) as T
            }
        }
    }
}
