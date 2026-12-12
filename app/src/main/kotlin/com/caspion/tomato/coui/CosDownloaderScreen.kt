package com.caspion.tomato.coui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.caspion.tomato.Api
import com.caspion.tomato.BookCover
import com.caspion.tomato.BookResult
import com.caspion.tomato.CacheCleaner
import com.caspion.tomato.DownloadJob
import com.caspion.tomato.DownloadNotificationService
import com.caspion.tomato.Downloader
import com.caspion.tomato.History
import com.caspion.tomato.HistoryEntry
import com.caspion.tomato.Prefs
import com.caspion.tomato.R
import com.caspion.tomato.Server
import com.caspion.tomato.extractBookId
import com.caspion.tomato.stateLabel
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.LinearProgressIndicator
import io.github.suqi8.coui.kmp.basic.PullToRefresh
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchBar
import io.github.suqi8.coui.kmp.basic.rememberTopAppBarSearchState
import io.github.suqi8.coui.kmp.basic.topAppBarSearchContent
import io.github.suqi8.coui.kmp.blur.MaterialBlurDefaults
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Recent
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.rememberCOUIFlingBehavior
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** ColorOS 17 版下載器 */
@Composable
fun CosDownloaderScreen(onOpenHistory: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var base by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var searchingMode by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<BookResult>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var format by remember { mutableStateOf(Prefs.dlFormat(ctx).ifBlank { "epub" }) }
    var job by remember { mutableStateOf<DownloadJob?>(null) }
    var privateSnapshot by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBook by remember { mutableStateOf<BookResult?>(null) }
    var lastConfirmBook by remember { mutableStateOf<BookResult?>(null) }

    val searchState = rememberTopAppBarSearchState(active = searchingMode)
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        if (!Server.isAlive) {
            val err = withContext(Dispatchers.IO) {
                Server.start(ctx, Prefs.port(ctx), Prefs.password(ctx), Downloader.privateDir(ctx))
            }
            if (err != null) {
                error = err
                return@LaunchedEffect
            }
        }
        val url = "http://127.0.0.1:${Server.currentPort}"
        base = url
        withContext(Dispatchers.IO) {
            runCatching { Api.setSavePath(url, Downloader.dataDir(ctx).absolutePath) }
        }
    }

    fun doSearch() {
        val url = base ?: return
        val raw = query.trim()
        if (raw.isEmpty() || searching) return
        scope.launch {
            searching = true
            error = null
            try {
                val bookId = extractBookId(raw)
                results = withContext(Dispatchers.IO) {
                    if (bookId != null) listOf(Api.preview(url, bookId)) else Api.search(url, raw)
                }
                searched = true
            } catch (t: Throwable) {
                results = emptyList()
                searched = true
                error = t.message ?: t.toString()
            } finally {
                searching = false
            }
        }
    }

    LaunchedEffect(query) {
        if (searchingMode && query.isNotBlank()) {
            delay(450)
            doSearch()
        }
    }

    fun startDownload(book: BookResult) {
        val url = base ?: return
        scope.launch {
            error = null
            try {
                val id = withContext(Dispatchers.IO) {
                    val privateDir = Downloader.privateDir(ctx)
                    privateSnapshot = privateDir.list()?.toSet().orEmpty()
                    runCatching { Api.setSavePath(url, privateDir.absolutePath) }
                    runCatching { Api.setFormat(url, format) }
                    Api.startJob(url, book.bookId)
                }
                DownloadNotificationService.start(ctx, Server.currentPort, id, book.title)
                job = DownloadJob(
                    id = id,
                    bookId = book.bookId,
                    title = book.title,
                    state = "queued",
                    savedChapters = 0,
                    totalChapters = book.chapters,
                    message = "",
                    formatOptions = emptyList(),
                    nameOptions = emptyList(),
                )
            } catch (t: Throwable) {
                error = t.message ?: t.toString()
            }
        }
    }

    LaunchedEffect(job?.id, base) {
        val id = job?.id ?: return@LaunchedEffect
        val url = base ?: return@LaunchedEffect
        val answered = mutableSetOf<String>()
        while (true) {
            delay(1500)
            val latest = runCatching {
                withContext(Dispatchers.IO) { Api.jobs(url) }
            }.getOrNull()?.firstOrNull { it.id == id } ?: continue

            latest.formatOptions.firstOrNull()?.let { option ->
                if (answered.add("format:${option.value}")) {
                    withContext(Dispatchers.IO) { runCatching { Api.chooseFormat(url, id, option.value) } }
                }
            }
            latest.nameOptions.firstOrNull()?.let { option ->
                if (answered.add("name:${option.value}")) {
                    withContext(Dispatchers.IO) { runCatching { Api.chooseName(url, id, option.value) } }
                }
            }

            val previousTitle = job?.title.orEmpty()
            job = if (latest.title.isBlank() || latest.title == latest.bookId) {
                latest.copy(title = previousTitle.ifBlank { latest.bookId })
            } else {
                latest
            }

            if (latest.isFinished && latest.formatOptions.isEmpty() && latest.nameOptions.isEmpty()) {
                CacheCleaner.cleanPreviews(ctx)
                if (latest.state == "done") {
                    withContext(Dispatchers.IO) {
                        val priv = Downloader.privateDir(ctx)
                        History.cleanImages(priv)
                        val names = priv.list()
                            ?.filter { it !in privateSnapshot }
                            ?.filter { History.isBookOutput(File(priv, it)) }
                            .orEmpty()
                        if (names.isNotEmpty()) {
                            History.copyItems(priv, names, Downloader.externalDir(ctx))
                            History.copyItems(priv, names, Downloader.dataDir(ctx))
                            History.add(
                                ctx,
                                HistoryEntry(
                                    id = id.toString() + "-" + System.currentTimeMillis(),
                                    title = latest.title.ifBlank { previousTitle },
                                    format = format.uppercase(),
                                    time = System.currentTimeMillis(),
                                    items = names,
                                ),
                            )
                        }
                    }
                }
                break
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            scope.launch(Dispatchers.IO) { CacheCleaner.cleanPreviews(ctx) }
        }
    }

    CouiPageScaffold(
        title = stringResource(R.string.dl_page_title),
        topBarStyle = CouiTopBarStyle.Large,
        wide = isWideWindow(),
        topBarSearchState = searchState,
        actions = {
            IconButton(onClick = onOpenHistory) {
                Icon(
                    imageVector = COUIIcons.Recent,
                    contentDescription = stringResource(R.string.history_title),
                    tint = COUITheme.colorScheme.labelPrimary,
                )
            }
        },
        topBarBottomContent = {
            TopAppBarSearchBar(
                query = query,
                onQueryChange = { query = it },
                expanded = searchingMode,
                onExpandedChange = { active ->
                    searchingMode = active
                    if (!active) {
                        focusManager.clearFocus()
                        query = ""
                    }
                },
                cancelText = stringResource(R.string.btn_cancel),
                label = stringResource(R.string.dl_search_hint),
            )
        },
    ) { pageScope ->
        PullToRefresh(
            isRefreshing = refreshing || searching,
            onRefresh = { doSearch() },
            topAppBarScrollBehavior = pageScope.scrollBehavior,
            contentPadding = pageScope.contentPadding,
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(pageScope.contentPadding)
                .topAppBarSearchContent(searchState),
            contentPadding = PaddingValues(bottom = 120.dp),
            flingBehavior = rememberCOUIFlingBehavior(),
        ) {
            item(key = "format") {
                PreferenceCategory(title = stringResource(R.string.dl_format))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                ) {
                    CardListGroup {
                        item {
                            OverlayDropdownPreference(
                                items = listOf("TXT", "EPUB"),
                                selectedIndex = if (format == "txt") 0 else 1,
                                title = stringResource(R.string.dl_format),
                                onSelectedIndexChange = { index ->
                                    format = if (index == 0) "txt" else "epub"
                                    Prefs.setDlFormat(ctx, format)
                                },
                            )
                        }
                    }
                }
            }

            job?.let { currentJob ->
                item(key = "job") {
                    PreferenceCategory(title = stringResource(R.string.dl_job_title))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 16.dp),
                    ) {
                        CardListGroup {
                            item {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    Text(
                                        text = currentJob.title.ifBlank { currentJob.bookId },
                                        style = COUITheme.textStyles.bodyL,
                                        color = COUITheme.colorScheme.labelPrimary,
                                    )
                                    Text(
                                        text = stateLabel(currentJob.state) + " · " + stringResource(
                                            R.string.dl_progress,
                                            currentJob.savedChapters,
                                            currentJob.totalChapters,
                                        ),
                                        style = COUITheme.textStyles.bodyS,
                                        color = COUITheme.colorScheme.labelSecondary,
                                    )
                                    if (currentJob.totalChapters > 0) {
                                        Spacer(Modifier.height(8.dp))
                                        LinearProgressIndicator(
                                            progress = currentJob.fraction,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            if (!currentJob.isFinished) {
                                item {
                                    BasicComponent(
                                        title = stringResource(R.string.dl_cancel),
                                        onClick = {
                                            val url = base ?: return@BasicComponent
                                            scope.launch {
                                                withContext(Dispatchers.IO) { Api.cancel(url, currentJob.id) }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            error?.let { message ->
                item(key = "error") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 16.dp),
                    ) {
                        CardListGroup {
                            item {
                                Text(
                                    text = message,
                                    style = COUITheme.textStyles.bodyS,
                                    color = COUITheme.colorScheme.error,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (results.isEmpty()) {
                if (searched && !searching) {
                    item(key = "empty") {
                        EmptyState(
                            title = stringResource(R.string.dl_no_results),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                        )
                    }
                }
            } else {
                item(key = "results_title") {
                    PreferenceCategory(title = stringResource(R.string.dl_results))
                }
                items(results, key = { it.bookId }) { book ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 12.dp),
                        onClick = {
                            lastConfirmBook = book
                            confirmBook = book
                        },
                    ) {
                        CardListGroup {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    BookCover(
                                        url = book.coverUrl,
                                        modifier = Modifier.size(width = 72.dp, height = 96.dp),
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = book.title,
                                            style = COUITheme.textStyles.bodyL,
                                            color = COUITheme.colorScheme.labelPrimary,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = buildString {
                                                if (book.chapters > 0) {
                                                    append(stringResource(R.string.dl_chapters, book.chapters))
                                                    append(" · ")
                                                }
                                                append(
                                                    stringResource(
                                                        if (book.finished) R.string.dl_finished else R.string.dl_ongoing,
                                                    ),
                                                )
                                            },
                                            style = COUITheme.textStyles.bodyS,
                                            color = COUITheme.colorScheme.labelSecondary,
                                        )
                                        if (book.author.isNotBlank()) {
                                            Text(
                                                text = book.author,
                                                style = COUITheme.textStyles.bodyS,
                                                color = COUITheme.colorScheme.labelSecondary,
                                            )
                                        }
                                        Text(
                                            text = book.bookId,
                                            style = COUITheme.textStyles.bodyXS,
                                            color = COUITheme.colorScheme.labelTertiary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        val dialogBook = confirmBook ?: lastConfirmBook
        val blur = panelBlur(MaterialBlurDefaults::dialog)
        OverlayDialog(
            show = confirmBook != null,
            title = dialogBook?.title.orEmpty(),
            summary = dialogBook?.let {
                buildString {
                    append(format.uppercase())
                    if (it.chapters > 0) {
                        append(" · ")
                        append(stringResource(R.string.dl_chapters, it.chapters))
                    }
                    if (it.author.isNotBlank()) {
                        append(" · ")
                        append(it.author)
                    }
                }
            }.orEmpty(),
            backgroundModifier = blur?.backgroundModifier ?: Modifier,
            backgroundColor = blur?.backgroundColor ?: DialogDefaults.backgroundColor(),
            materialStroke = blur != null,
            onDismissRequest = { confirmBook = null },
        ) {
            DialogButtonBar(
                negative = DialogButtonBarAction(stringResource(R.string.dl_cancel)) {
                    confirmBook = null
                },
                positive = DialogButtonBarAction(
                    text = stringResource(R.string.dl_download),
                    recommended = true,
                ) {
                    val target = confirmBook
                    confirmBook = null
                    if (target != null) startDownload(target)
                },
            )
        }
    }
}
