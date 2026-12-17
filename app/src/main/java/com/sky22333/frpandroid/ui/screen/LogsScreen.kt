package com.sky22333.frpandroid.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sky22333.frpandroid.R
import com.sky22333.frpandroid.data.AppGraph
import com.sky22333.frpandroid.frp.FrpLog
import com.sky22333.frpandroid.ui.CouiPageScaffold
import com.sky22333.frpandroid.ui.couiPageScroll
import com.sky22333.frpandroid.ui.isWideWindow
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.FloatingNavigationBarScrim
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.SegmentButton
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchBar
import io.github.suqi8.coui.kmp.basic.rememberTopAppBarSearchState
import io.github.suqi8.coui.kmp.basic.topAppBarSearchContent
import io.github.suqi8.coui.kmp.basic.topAppBarSearchResults
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Clear
import io.github.suqi8.coui.kmp.icon.extended.Copy
import io.github.suqi8.coui.kmp.icon.extended.Pause
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.rememberCOUIFlingBehavior
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val LEVEL_INFO = "info"
private const val LEVEL_WARN = "warn"
private const val LEVEL_ERROR = "error"

private val LevelOptions = listOf(null, LEVEL_INFO, LEVEL_WARN, LEVEL_ERROR)
private val TimeColumn = 62.dp

private data class LogLine(
    val time: String,
    val level: String,
    val message: String,
)

@Composable
fun LogsScreen(
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val repository = remember(context) { AppGraph.repository(context) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val pageListState = rememberLazyListState()
    val resultsListState = rememberLazyListState()

    var level by rememberSaveable { mutableStateOf<String?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var paused by rememberSaveable { mutableStateOf(false) }
    var clearConfirm by remember { mutableStateOf(false) }

    val searchState = rememberTopAppBarSearchState(active = searching)

    val pageLogs by repository.observeLogs(level = level, limit = 150)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    // The keyword query stays idle outside search; this avoids a second live Room query.
    val resultLogs by remember(level, query, searching) {
        if (searching) repository.observeLogs(level = level, keyword = query, limit = 150)
        else emptyFlow<List<FrpLog>>()
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LaunchedEffect(pageLogs.firstOrNull()?.uid, paused) {
        if (!paused && !searching && pageLogs.isNotEmpty()) pageListState.scrollToItem(0)
    }
    LaunchedEffect(resultLogs.firstOrNull()?.uid, paused, searching) {
        if (!paused && searching && resultLogs.isNotEmpty()) resultsListState.scrollToItem(0)
    }

    val activeLogs = if (searching) resultLogs else pageLogs
    val copiedMessage = pluralStringResource(R.plurals.logs_copied, activeLogs.size, activeLogs.size)
    val nothingToCopy = stringResource(R.string.logs_nothing_to_copy)

    fun copyLogs() {
        val logs = activeLogs
        if (logs.isEmpty()) {
            scope.launch { snackbarHostState.showSnackbar(nothingToCopy) }
            return
        }
        val text = logs.joinToString("\n") { log ->
            "${timeFormatter.format(Date(log.time))} [${log.level}] ${log.instanceId.ifBlank { "frp" }} ${log.message}"
        }
        context.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("frp logs", text))
        scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
    }

    CouiPageScaffold(
        title = stringResource(R.string.logs_title),
        modifier = modifier,
        wide = isWideWindow(),
        actions = {
            val colors = COUITheme.colorScheme
            IconButton(onClick = { paused = !paused }) {
                Icon(
                    imageVector = if (paused) COUIIcons.Play else COUIIcons.Pause,
                    contentDescription = stringResource(
                        if (paused) R.string.logs_resume else R.string.logs_pause,
                    ),
                    tint = if (paused) colors.primary else colors.labelSecondary,
                    modifier = Modifier.size(24.dp),
                )
            }
            IconButton(onClick = ::copyLogs) {
                Icon(
                    imageVector = COUIIcons.Copy,
                    contentDescription = stringResource(R.string.logs_copy),
                    tint = colors.labelSecondary,
                    modifier = Modifier.size(24.dp),
                )
            }
            IconButton(onClick = { clearConfirm = true }) {
                Icon(
                    imageVector = COUIIcons.Clear,
                    contentDescription = stringResource(R.string.logs_clear),
                    tint = colors.error,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        topBarSearchState = searchState,
        topBarBottomContent = {
            TopAppBarSearchBar(
                query = query,
                onQueryChange = { query = it },
                expanded = searching,
                onExpandedChange = { active ->
                    searching = active
                    if (!active) query = ""
                },
                cancelText = stringResource(R.string.action_cancel),
                label = stringResource(R.string.logs_keyword),
            )
        },
        snackbarHostState = snackbarHostState,
        bottomBar = bottomBar,
    ) { contentScope ->
        Box(modifier = Modifier.fillMaxSize()) {
            if (searchState.isContentVisible) {
                LazyColumn(
                    state = pageListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .couiPageScroll(contentScope)
                        .topAppBarSearchContent(searchState),
                    contentPadding = contentScope.contentPadding,
                    flingBehavior = rememberCOUIFlingBehavior(),
                ) {
                    logsList(
                        level = level,
                        logs = pageLogs,
                        formatter = timeFormatter,
                        emptyTitle = R.string.logs_empty_title,
                        emptyBody = R.string.logs_empty_body,
                        onLevelSelect = { level = it },
                    )
                }
            }

            if (searchState.isResultsVisible) {
                LazyColumn(
                    state = resultsListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .couiPageScroll(contentScope)
                        .topAppBarSearchResults(searchState),
                    contentPadding = contentScope.contentPadding,
                    flingBehavior = rememberCOUIFlingBehavior(),
                ) {
                    logsList(
                        level = level,
                        logs = resultLogs,
                        formatter = timeFormatter,
                        emptyTitle = R.string.logs_no_matches_title,
                        emptyBody = R.string.logs_no_matches_body,
                        onLevelSelect = { level = it },
                    )
                }
            }

            FloatingNavigationBarScrim(modifier = Modifier.align(Alignment.BottomCenter))

            if (clearConfirm) {
                OverlayDialog(
                    show = true,
                    title = stringResource(R.string.logs_clear_title),
                    summary = stringResource(R.string.logs_clear_message),
                    onDismissRequest = { clearConfirm = false },
                ) {
                    DialogButtonBar(
                        negative = DialogButtonBarAction(
                            text = stringResource(R.string.action_cancel),
                            onClick = { clearConfirm = false },
                        ),
                        positive = null,
                        neutral = DialogButtonBarAction(
                            text = stringResource(R.string.logs_clear),
                            onClick = {
                                clearConfirm = false
                                scope.launch { repository.clearLogs() }
                            },
                        ),
                    )
                }
            }
        }
    }
}

private fun LazyListScope.logsList(
    level: String?,
    logs: List<FrpLog>,
    formatter: SimpleDateFormat,
    emptyTitle: Int,
    emptyBody: Int,
    onLevelSelect: (String?) -> Unit,
) {
    item(key = "filter") {
        LogLevelFilter(selected = level, onSelect = onLevelSelect)
    }
    if (logs.isEmpty()) {
        item(key = "empty") {
            EmptyState(
                title = stringResource(emptyTitle),
                subtitle = stringResource(emptyBody),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(vertical = 32.dp),
            )
        }
    } else {
        item(key = "logs") {
            LogsCard(logs = logs, formatter = formatter)
        }
    }
    item(key = "tail") { Spacer(Modifier.height(32.dp)) }
}

@Composable
private fun LogLevelFilter(
    selected: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allLabel = stringResource(R.string.logs_all)
    val labels = listOf(allLabel, "INFO", "WARN", "ERROR")
    SegmentButton(
        items = labels,
        selectedIndex = LevelOptions.indexOf(selected).takeIf { it >= 0 } ?: 0,
        onSelectedIndexChange = { index -> onSelect(LevelOptions[index]) },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp),
    )
}

@Composable
private fun LogsCard(
    logs: List<FrpLog>,
    formatter: SimpleDateFormat,
    modifier: Modifier = Modifier,
) {
    // Format once per data change instead of on every recomposition of every row.
    val lines = remember(logs, formatter) {
        logs.map { log ->
            LogLine(
                time = formatter.format(Date(log.time)),
                level = log.level,
                message = log.message,
            )
        }
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
        insideMargin = PaddingValues(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            lines.forEach { line -> LogRow(line = line) }
        }
    }
}

@Composable
private fun LogRow(
    line: LogLine,
    modifier: Modifier = Modifier,
) {
    val colors = COUITheme.colorScheme
    val isError = line.level.equals(LEVEL_ERROR, ignoreCase = true)
    val levelColor = when {
        isError -> colors.error
        line.level.equals(LEVEL_WARN, ignoreCase = true) -> colors.yellow
        else -> colors.labelTertiary
    }
    val monoStyle = COUITheme.textStyles.bodyXS.copy(fontFamily = FontFamily.Monospace)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = line.time,
            style = monoStyle,
            color = levelColor,
            modifier = Modifier.width(TimeColumn),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = line.message,
            style = monoStyle,
            color = if (isError) colors.error else colors.labelPrimary,
            modifier = Modifier.weight(1f),
        )
    }
}
