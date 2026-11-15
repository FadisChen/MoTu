@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package tw.motu.app.ui.error

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tw.motu.app.FileErrorState
import tw.motu.app.data.OpenFailureReason
import tw.motu.app.ui.theme.MoTuAccent
import tw.motu.app.ui.theme.MoTuBackground
import tw.motu.app.ui.theme.MoTuBorder
import tw.motu.app.ui.theme.MoTuCard
import tw.motu.app.ui.theme.MoTuDanger
import tw.motu.app.ui.theme.MoTuMuted

@Composable
fun ErrorScreen(
    error: FileErrorState,
    onBack: () -> Unit,
    onChooseAgain: () -> Unit,
) {
    val renderFailure = error.renderMessage != null
    val unsupported = error.reason == OpenFailureReason.UnsupportedExtension
    val title = when {
        renderFailure -> "文件渲染失敗"
        unsupported -> "不支援的檔案類型"
        else -> "無法開啟這個檔案"
    }
    val description = when {
        renderFailure -> "Markdown 或 Mermaid 內容無法完成離線渲染，請修正內容後再試一次。"
        error.reason == OpenFailureReason.UnsupportedExtension -> "墨圖目前只支援 .md 與 .markdown 檔案。"
        error.reason == OpenFailureReason.InvalidUtf8 -> "檔案不是有效的 UTF-8 編碼，請轉換編碼後再試一次。"
        error.reason == OpenFailureReason.TooLarge -> "檔案超過 5 MB，墨圖無法開啟。請縮小檔案後再試一次。"
        error.reason == OpenFailureReason.PermissionDenied ||
            error.reason == OpenFailureReason.NotFound -> "檔案可能已被移動、刪除，或目前沒有存取權限。請確認檔案仍存在後再試一次。"
        else -> "讀取檔案時發生錯誤，請確認檔案仍可存取後再試一次。"
    }
    Scaffold(
        containerColor = MoTuBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MoTuBackground),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.Close, contentDescription = "返回")
                    }
                },
                title = { Text("開啟檔案") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 30.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                modifier = Modifier.size(72.dp),
                shape = MaterialTheme.shapes.large,
                color = MoTuCard,
                contentColor = MoTuDanger,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(34.dp))
                }
            }
            Spacer(Modifier.size(18.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.size(7.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MoTuMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 310.dp),
            )
            if (!error.displayName.isNullOrBlank()) {
                Spacer(Modifier.size(12.dp))
                Surface(
                    color = MoTuCard,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MoTuBorder),
                ) {
                    Text(
                        error.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MoTuMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
            Spacer(Modifier.size(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onBack) { Text("返回首頁") }
                Button(
                    onClick = onChooseAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = MoTuAccent, contentColor = Color.White),
                ) { Text("重新選擇檔案") }
            }
        }
    }
}
