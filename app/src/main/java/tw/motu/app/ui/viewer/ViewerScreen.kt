@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package tw.motu.app.ui.viewer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tw.motu.app.data.MarkdownDocument
import tw.motu.app.data.settings.ReaderSettings
import tw.motu.app.ui.theme.MoTuBackground
import tw.motu.app.ui.theme.MoTuMuted

@Composable
fun ViewerScreen(
    document: MarkdownDocument?,
    settings: ReaderSettings,
    isOpening: Boolean,
    zoomOpen: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
    onZoomStateChanged: (Boolean) -> Unit,
    onFatalRenderError: (String) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var controller by remember { mutableStateOf<MarkdownWebViewController?>(null) }

    if (zoomOpen) {
        BackHandler { controller?.closeZoom() }
    }

    Scaffold(
        containerColor = MoTuBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MoTuBackground),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.semantics { contentDescription = "返回" },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                title = {
                    Text(
                        text = document?.displayName ?: "文件檢視",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.semantics { contentDescription = "重新整理" },
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.semantics { contentDescription = "更多" },
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("設定") },
                                onClick = {
                                    menuExpanded = false
                                    onSettings()
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val currentDocument = document
            if (currentDocument != null) {
                MarkdownWebView(
                    document = currentDocument,
                    settings = settings,
                    onControllerReady = { controller = it },
                    onZoomStateChanged = onZoomStateChanged,
                    onFatalRenderError = onFatalRenderError,
                )
            } else {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            if (isOpening) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (currentDocument == null && !isOpening) {
                Text(
                    text = "正在載入文件…",
                    modifier = Modifier.align(Alignment.Center),
                    color = MoTuMuted,
                )
            }
        }
    }
}
