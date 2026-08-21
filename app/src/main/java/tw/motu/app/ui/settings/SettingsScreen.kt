@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package tw.motu.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tw.motu.app.BuildConfig
import tw.motu.app.data.settings.ReaderSettings
import tw.motu.app.data.settings.SettingsRepository
import tw.motu.app.ui.theme.MoTuAccent
import tw.motu.app.ui.theme.MoTuBackground
import tw.motu.app.ui.theme.MoTuBorder
import tw.motu.app.ui.theme.MoTuCard
import tw.motu.app.ui.theme.MoTuMuted
import tw.motu.app.ui.theme.MoTuSurface

@Composable
fun SettingsScreen(
    settings: ReaderSettings,
    onBack: () -> Unit,
    onScaleChanged: (Int) -> Unit,
    onZoomChanged: (Boolean) -> Unit,
) {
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
                title = { Text("設定") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            SettingsGroup(title = "外觀") {
                SettingsRow(label = "內文字級") {
                    FontSizeControl(settings.contentScalePercent, onScaleChanged)
                }
            }
            SettingsGroup(title = "圖表") {
                SettingsRow(
                    label = "點擊圖表放大",
                    sublabel = "開啟可拖曳縮放的全螢幕檢視",
                ) {
                    ChoicePill(
                        first = "開啟",
                        second = "關閉",
                        firstSelected = settings.diagramZoomEnabled,
                        onFirst = { onZoomChanged(true) },
                        onSecond = { onZoomChanged(false) },
                    )
                }
            }
            SettingsGroup(title = "關於") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MoTuSurface),
                    border = BorderStroke(1.dp, MoTuBorder),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        BrandMark()
                        Spacer(Modifier.size(10.dp))
                        Text("墨圖 MoTu", fontWeight = FontWeight.Bold)
                        Text(
                            "版本 ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MoTuMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MoTuMuted,
            modifier = Modifier.padding(start = 4.dp),
        )
        content()
    }
}

@Composable
private fun SettingsRow(
    label: String,
    sublabel: String? = null,
    control: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MoTuSurface),
        border = BorderStroke(1.dp, MoTuBorder),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium)
                if (sublabel != null) {
                    Text(sublabel, style = MaterialTheme.typography.labelSmall, color = MoTuMuted)
                }
            }
            control()
        }
    }
}

@Composable
private fun FontSizeControl(value: Int, onChanged: (Int) -> Unit) {
    val index = SettingsRepository.SCALE_STEPS.indexOf(value).coerceAtLeast(0)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SmallControlButton(
            label = "A-",
            description = "縮小字級",
            enabled = index > 0,
            onClick = { onChanged(SettingsRepository.SCALE_STEPS[index - 1]) },
        )
        Text("$value%", style = MaterialTheme.typography.labelSmall, color = MoTuMuted)
        SmallControlButton(
            label = "A+",
            description = "放大字級",
            enabled = index < SettingsRepository.SCALE_STEPS.lastIndex,
            onClick = { onChanged(SettingsRepository.SCALE_STEPS[index + 1]) },
        )
    }
}

@Composable
private fun SmallControlButton(label: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .size(34.dp)
            .semantics { contentDescription = description }
            .clickable(enabled = enabled, onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = if (enabled) MoTuCard else MoTuBackground,
        border = BorderStroke(1.dp, MoTuBorder),
        contentColor = if (enabled) MaterialTheme.colorScheme.onSurface else MoTuMuted,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ChoicePill(
    first: String,
    second: String,
    firstSelected: Boolean,
    onFirst: () -> Unit,
    onSecond: () -> Unit,
) {
    Surface(shape = CircleShape, color = MoTuCard) {
        Row(modifier = Modifier.padding(3.dp)) {
            PillChoice(first, firstSelected, onFirst)
            PillChoice(second, !firstSelected, onSecond)
        }
    }
}

@Composable
private fun PillChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) MoTuAccent else Color.Transparent,
        contentColor = if (selected) Color.White else MoTuMuted,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
    }
}

@Composable
private fun BrandMark() {
    Surface(
        modifier = Modifier.size(54.dp),
        shape = MaterialTheme.shapes.large,
        color = MoTuAccent,
        contentColor = Color.White,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("墨", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}
