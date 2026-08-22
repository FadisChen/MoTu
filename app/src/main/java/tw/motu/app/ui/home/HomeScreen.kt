@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package tw.motu.app.ui.home

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tw.motu.app.data.local.RecentFileEntity
import tw.motu.app.ui.theme.MoTuAccent
import tw.motu.app.ui.theme.MoTuBackground
import tw.motu.app.ui.theme.MoTuBorder
import tw.motu.app.ui.theme.MoTuCard
import tw.motu.app.ui.theme.MoTuMuted
import tw.motu.app.ui.theme.MoTuSurface

@Composable
fun HomeScreen(
    recentFiles: List<RecentFileEntity>,
    isOpening: Boolean,
    onOpenFile: () -> Unit,
    onOpenRecent: (RecentFileEntity) -> Unit,
    onRemoveRecent: (RecentFileEntity) -> Unit,
    onSettings: () -> Unit,
) {
    Scaffold(
        containerColor = MoTuBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MoTuBackground),
                title = {
                    Column {
                        Text(
                            text = "墨圖",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = "RECENT · 最近開啟",
                            style = MaterialTheme.typography.labelSmall,
                            color = MoTuMuted,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onSettings,
                        modifier = Modifier.semantics { contentDescription = "設定" },
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOpenFile,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("開啟檔案") },
                containerColor = MoTuAccent,
                contentColor = Color.White,
            )
        },
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            if (recentFiles.isEmpty()) {
                EmptyRecentState(onOpenFile)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp,
                        top = 8.dp,
                        end = 16.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(recentFiles, key = { it.uri }) { file ->
                        RecentFileCard(
                            file = file,
                            onClick = { onOpenRecent(file) },
                            onLongClick = { onRemoveRecent(file) },
                        )
                    }
                }
            }
            if (isOpening) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(32.dp),
                    color = MoTuAccent,
                )
            }
        }
    }
}

@Composable
private fun EmptyRecentState(onOpenFile: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.size(72.dp),
            shape = MaterialTheme.shapes.large,
            color = MoTuCard,
            contentColor = MoTuAccent,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.InsertDriveFile, contentDescription = null, modifier = Modifier.size(34.dp))
            }
        }
        Spacer(Modifier.size(18.dp))
        Text("尚未開啟任何 Markdown 文件", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.size(6.dp))
        Text(
            "選擇一份 .md 或 .markdown 檔案開始閱讀",
            style = MaterialTheme.typography.bodyMedium,
            color = MoTuMuted,
        )
        Spacer(Modifier.size(18.dp))
        Text(
            text = "選擇檔案",
            modifier = Modifier
                .clip(MaterialTheme.shapes.extraLarge)
                .clickable(onClick = onOpenFile)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            color = MoTuAccent,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun RecentFileCard(
    file: RecentFileEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClickLabel = "從最近開啟移除",
                onLongClick = onLongClick,
            ),
        colors = CardDefaults.cardColors(containerColor = MoTuSurface),
        border = BorderStroke(1.dp, MoTuBorder),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = MaterialTheme.shapes.medium,
                color = MoTuCard,
                contentColor = MoTuAccent,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.InsertDriveFile, contentDescription = null, modifier = Modifier.size(21.dp))
                }
            }
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!file.sourceLabel.isNullOrBlank()) {
                    Text(
                        text = file.sourceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MoTuMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (file.preview.isNotBlank()) {
                    Text(
                        text = file.preview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MoTuMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!file.persistedAccess) {
                    Spacer(Modifier.size(5.dp))
                    Text(
                        text = "可能無法再次存取",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Spacer(Modifier.size(8.dp))
            Text(
                text = DateUtils.getRelativeTimeSpanString(
                    file.lastOpenedAt,
                    System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS,
                ).toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MoTuMuted,
                maxLines = 1,
            )
        }
    }
}
