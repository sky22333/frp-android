@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.sky22333.frpandroid.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sky22333.frpandroid.R
import com.sky22333.frpandroid.data.AppGraph
import com.sky22333.frpandroid.frp.FrpLog
import com.sky22333.frpandroid.ui.component.EmptyState
import com.sky22333.frpandroid.ui.component.FrpTextField
import com.sky22333.frpandroid.ui.component.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val LEVEL_INFO = "info"
private const val LEVEL_WARN = "warn"
private const val LEVEL_ERROR = "error"

/** 时间列固定宽度：短于消息首行的缩进，换行后仍与消息列对齐。 */
private val TimeColumn = 62.dp

@Composable
fun LogsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repository = remember(context) { AppGraph.repository(context) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var level by remember { mutableStateOf<String?>(null) }
    var keywordInput by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var paused by remember { mutableStateOf(false) }

    LaunchedEffect(keywordInput) {
        delay(300)
        keyword = keywordInput
    }

    val logsFlow = remember(level, keyword) {
        repository.observeLogs(level = level, keyword = keyword, limit = 150)
    }
    val logs by logsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    // 跟随 Composition 生命周期：语言切换会重建 Activity，格式化器随之更新。
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LaunchedEffect(logs.firstOrNull()?.uid, paused) {
        // 日志洪峰时用瞬时定位：每次来一行都起一个滚动动画会互相打断、白占一帧。
        if (!paused && logs.isNotEmpty()) listState.scrollToItem(0)
    }

    // 文案在 Compose 作用域内解析，跟随语言/配置变化，避免拿 LocalContext 取到过期字符串。
    val copiedToast = pluralStringResource(R.plurals.logs_copied, logs.size, logs.size)

    fun copyLogs() {
        if (logs.isEmpty()) {
            Toast.makeText(context, R.string.logs_nothing_to_copy, Toast.LENGTH_SHORT).show()
            return
        }
        val text = logs.joinToString("\n") { log ->
            "${timeFormatter.format(Date(log.time))} [${log.level}] ${log.instanceId.ifBlank { "frp" }} ${log.message}"
        }
        context.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("frp logs", text))
        Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
    }

    Column(modifier = modifier.fillMaxSize()) {
        // 页面级操作放应用栏右上角，扁平图标按钮：日志是全屏文本流，
        // 底部再压一个浮起胶囊等于在正文上盖一块色板，视线每次都要绕开它。
        TopAppBar(
            title = { Text(stringResource(R.string.logs_title)) },
            actions = {
                IconButton(onClick = { paused = !paused }) {
                    Icon(
                        imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = stringResource(
                            if (paused) R.string.logs_resume else R.string.logs_pause,
                        ),
                        // 暂停是"停在这里了"的状态，扁平样式没有容器可染色，用图标色标出。
                        tint = if (paused) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                IconButton(onClick = ::copyLogs) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.logs_copy),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { scope.launch { repository.clearLogs() } }) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.logs_clear),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            },
        )

        Column(
            modifier = Modifier.padding(horizontal = Spacing.Screen),
            verticalArrangement = Arrangement.spacedBy(Spacing.CardGap),
        ) {
            LevelFilter(
                selected = level,
                onSelect = { level = it },
            )

            FrpTextField(
                value = keywordInput,
                onValueChange = { keywordInput = it },
                placeholder = stringResource(R.string.logs_keyword),
                leadingIcon = Icons.Rounded.Search,
                trailingIcon = if (keywordInput.isBlank()) {
                    null
                } else {
                    {
                        IconButton(onClick = { keywordInput = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.logs_clear),
                            )
                        }
                    }
                },
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (logs.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.Inbox,
                    title = stringResource(R.string.logs_empty_title),
                    body = stringResource(R.string.logs_empty_body),
                    modifier = Modifier.padding(horizontal = Spacing.Screen),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                    contentPadding = PaddingValues(
                        start = Spacing.Screen,
                        end = Spacing.Screen,
                        top = Spacing.CardGap,
                        // 操作已移到应用栏，底部不再有浮层，只留分组间距即可。
                        bottom = Spacing.SectionGap,
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(items = logs, key = FrpLog::uid, contentType = { "log" }) { log ->
                        // 高频追加时不做逐条位移动画，避免每来一行都触发一次布局动画。
                        LogRow(log = log, formatter = timeFormatter)
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelFilter(
    selected: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allLabel = stringResource(R.string.logs_all)
    val options = remember(allLabel) {
        listOf(
            null to allLabel,
            LEVEL_INFO to "INFO",
            LEVEL_WARN to "WARN",
            LEVEL_ERROR to "ERROR",
        )
    }
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = selected == value,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                // 关掉默认的对勾：四段等宽、文字居中，选中态只靠填充色表达，
                // 否则只有第一段带图标、其余居中，整行会显得参差。
                icon = {},
            ) {
                Text(text = label, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun LogRow(log: FrpLog, formatter: SimpleDateFormat, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(6.dp)
                .background(log.levelColor(), CircleShape),
        )
        Text(
            text = formatter.format(Date(log.time)),
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .width(TimeColumn)
                .align(Alignment.Top),
        )
        Text(
            text = log.message,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = if (log.level == LEVEL_ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FrpLog.levelColor(): Color = when (level.lowercase()) {
    LEVEL_ERROR -> MaterialTheme.colorScheme.error
    LEVEL_WARN -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.outline
}
