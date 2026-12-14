package com.caspion.tomato.coui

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import io.github.suqi8.coui.kmp.basic.BasicComponentDefaults
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.LinearProgressIndicator
import io.github.suqi8.coui.kmp.basic.RotatingProgressIndicator
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchBar
import io.github.suqi8.coui.kmp.basic.rememberTopAppBarSearchState
import io.github.suqi8.coui.kmp.basic.topAppBarSearchContent
import io.github.suqi8.coui.kmp.basic.topAppBarSearchResults
import io.github.suqi8.coui.kmp.blur.MaterialBlurDefaults
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Recent
import io.github.suqi8.coui.kmp.icon.extended.Search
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    var searchError by remember { mutableStateOf<String?>(null) }
    var submittedQuery by remember { mutableStateOf("") }
    var searched by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<BookResult>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var searchRequestJob by remember { mutableStateOf<Job?>(null) }
    var searchGeneration by remember { mutableStateOf(0) }
    var format by remember { mutableStateOf(Prefs.dlFormat(ctx).ifBlank { "epub" }) }
    var job by remember { mutableStateOf<DownloadJob?>(null) }
    var privateSnapshot by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBook by remember { mutableStateOf<BookResult?>(null) }
    var lastConfirmBook by remember { mutableStateOf<BookResult?>(null) }

    val searchState = rememberTopAppBarSearchState(active = searchingMode)
    val pageListState = rememberLazyListState()
    val resultsListState = rememberLazyListState()
    val backendMutex = remember { Mutex() }

    // 直接搜尋時也要確保後端已啟動；與頁面初始化共用同一把鎖，避免重複啟動互相停止。
    suspend fun ensureBackend(): String? = backendMutex.withLock {
        val current = base
        if (current != null && Server.isAlive) return@withLock current
        if (!Server.isAlive) {
            // 首次直接搜尋時，主程式可能還沒下載；先確保主程式就緒再啟動後端。
            if (!Downloader.isValid(Downloader.binary(ctx))) {
                try {
                    withContext(Dispatchers.IO) {
                        Downloader.ensure(ctx, false) { _, _ -> }
                    }
                } catch (t: Throwable) {
                    error = t.message ?: t.toString()
                    return@withLock null
                }
            }
            val err = withContext(Dispatchers.IO) {
                Server.start(ctx, Prefs.port(ctx), Prefs.password(ctx), Downloader.privateDir(ctx))
            }
            if (err != null) {
                error = err
                return@withLock null
            }
        }
        val port = Server.currentPort
        if (port == 0) {
            error = ctx.getString(R.string.dl_server_offline)
            return@withLock null
        }
        val url = "http://127.0.0.1:$port"
        base = url
        withContext(Dispatchers.IO) {
            runCatching { Api.setSavePath(url, Downloader.privateDir(ctx).absolutePath) }
        }
        url
    }

    LaunchedEffect(resultsListState.isScrollInProgress, pageListState.isScrollInProgress) {
        if (resultsListState.isScrollInProgress || pageListState.isScrollInProgress) {
            focusManager.clearFocus()
        }
    }

    LaunchedEffect(searchGeneration, searched) {
        if (searchGeneration > 0 && searched) {
            resultsListState.scrollToItem(0)
        }
    }

    LaunchedEffect(Unit) {
        ensureBackend()
    }

    fun doSearch(submitted: String = query) {
        val raw = submitted.trim()
        if (raw.isEmpty()) return
        if (searching && raw == submittedQuery) return
        submittedQuery = raw
        searchRequestJob?.cancel()
        val generation = searchGeneration + 1
        searchGeneration = generation
        searching = true
        searchError = null
        searched = false
        searchRequestJob = scope.launch {
            resultsListState.scrollToItem(0)
            try {
                val url = ensureBackend() ?: throw IllegalStateException(error ?: ctx.getString(R.string.dl_server_offline))
                val bookId = extractBookId(raw)
                val found = withContext(Dispatchers.IO) {
                    if (bookId != null) listOf(Api.preview(url, bookId)) else Api.search(url, raw)
                }
                if (generation == searchGeneration) {
                    results = found
                    searched = true
                }
            } catch (t: Throwable) {
                if (generation == searchGeneration && t !is kotlinx.coroutines.CancellationException) {
                    results = emptyList()
                    searched = true
                    searchError = t.message ?: t.toString()
                }
            } finally {
                if (generation == searchGeneration) searching = false
            }
        }
    }

    fun submitSearch(value: String) {
        val submitted = value.trim()
        if (submitted.isEmpty()) return
        query = value
        searchingMode = true
        if (submitted != submittedQuery || !searched || searchError != null) doSearch(submitted)
        focusManager.clearFocus()
    }

    LaunchedEffect(query, searchingMode, base) {
        if (searchingMode && query.isNotBlank()) {
            delay(450)
            if (query.trim() != submittedQuery.trim()) doSearch(query)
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
                onQueryChange = { value ->
                    query = value
                    searchGeneration += 1
                    searchRequestJob?.cancel()
                    searching = false
                    searched = false
                    searchError = null
                    results = emptyList()
                    submittedQuery = ""
                },
                expanded = searchingMode,
                onExpandedChange = { active ->
                    val wasActive = searchingMode
                    searchingMode = active
                    if (!active && wasActive) {
                        searchGeneration += 1
                        searchRequestJob?.cancel()
                        searching = false
                        searched = false
                        searchError = null
                        query = ""
                        submittedQuery = ""
                        results = emptyList()
                        focusManager.clearFocus()
                    }
                },
                onSearch = { submitted -> submitSearch(submitted) },
                cancelText = stringResource(R.string.btn_cancel),
                label = stringResource(R.string.dl_search_hint),
            )
        },
    ) { pageScope ->
        Box(Modifier.fillMaxSize()) {
            if (searchState.isContentVisible) {
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = pageListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .couiPageScroll(pageScope)
                            .topAppBarSearchContent(searchState),
                        contentPadding = pageScope.contentPadding,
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
                                            BasicComponent(
                                                title = currentJob.title.ifBlank { currentJob.bookId },
                                                summary = stateLabel(currentJob.state) + " · " + stringResource(
                                                    R.string.dl_progress,
                                                    currentJob.savedChapters,
                                                    currentJob.totalChapters,
                                                ),
                                                bottomAction = if (currentJob.totalChapters > 0 || currentJob.message.isNotBlank()) {
                                                    {
                                                        Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                                            if (currentJob.totalChapters > 0) {
                                                                LinearProgressIndicator(
                                                                    progress = currentJob.fraction,
                                                                    modifier = Modifier.fillMaxWidth(),
                                                                )
                                                            }
                                                            if (currentJob.message.isNotBlank()) {
                                                                Spacer(Modifier.height(6.dp))
                                                                Text(
                                                                    text = currentJob.message,
                                                                    style = COUITheme.textStyles.bodyXS,
                                                                    color = COUITheme.colorScheme.error,
                                                                )
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    null
                                                },
                                            )
                                        }
                                        if (!currentJob.isFinished) {
                                            item {
                                                BasicComponent(
                                                    title = stringResource(R.string.dl_cancel),
                                                    titleColor = BasicComponentDefaults.titleColor(
                                                        color = COUITheme.colorScheme.error,
                                                    ),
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
                                            BasicComponent(
                                                title = message,
                                                titleColor = BasicComponentDefaults.titleColor(
                                                    color = COUITheme.colorScheme.error,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "bottom_bar_clearance") {
                            Spacer(Modifier.height(88.dp))
                        }
                    }
                }
            }

            if (searchState.isResultsVisible) {
                LazyColumn(
                    state = resultsListState,
                    modifier = Modifier
                        .couiPageScroll(pageScope)
                        .topAppBarSearchResults(searchState),
                    contentPadding = pageScope.contentPadding,
                    flingBehavior = rememberCOUIFlingBehavior(),
                ) {
                    when {
                        searching -> item(key = "search_loading") {
                            Card(
                                modifier = Modifier.fillMaxWidth()
                                    .padding(horizontal = 16.dp).padding(bottom = 16.dp),
                            ) {
                                CardListGroup {
                                    item {
                                        BasicComponent(
                                            title = stringResource(R.string.dl_searching),
                                            endActions = { RotatingProgressIndicator() },
                                        )
                                    }
                                }
                            }
                        }
                        searchError != null -> item(key = "search_error") {
                            EmptyState(
                                title = searchError.orEmpty(),
                                actionText = stringResource(R.string.btn_retry),
                                onActionClick = { doSearch(submittedQuery) },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                            )
                        }
                        !searched -> item(key = "search_prompt") {
                            EmptyState(
                                title = stringResource(R.string.dl_search_hint),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                                illustration = {
                                    Icon(
                                        imageVector = COUIIcons.Search,
                                        contentDescription = null,
                                        tint = COUITheme.colorScheme.labelTertiary,
                                    )
                                },
                            )
                        }
                        searched && results.isEmpty() -> item(key = "search_empty") {
                            EmptyState(
                                title = stringResource(R.string.dl_no_results),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                            )
                        }
                        searched -> items(results, key = { it.bookId }) { book ->
                            CosBookCard(book = book) {
                                focusManager.clearFocus()
                                lastConfirmBook = book
                                confirmBook = book
                            }
                        }
                    }
                    item(key = "search_bottom_clearance") {
                        Spacer(Modifier.height(88.dp))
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
}

@Composable
private fun CosBookCard(book: BookResult, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BookCover(
                url = book.coverUrl,
                placeholder = COUITheme.colorScheme.container4,
                modifier = Modifier.size(width = 72.dp, height = 96.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = book.title,
                    style = COUITheme.textStyles.bodyL,
                    color = COUITheme.colorScheme.labelPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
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
