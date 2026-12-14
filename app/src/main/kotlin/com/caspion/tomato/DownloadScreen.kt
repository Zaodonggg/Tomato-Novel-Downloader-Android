package com.caspion.tomato

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.layout.DialogMotion
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/** 離開畫面後還要能跑完的小工作（清理快取用） */
private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** 書封記憶體快取，避免列表滾動重複請求與解碼 */
private val coverBitmapCache = LruCache<String, ImageBitmap>(32)

/**
 * 原生下載頁（Miuix 預設 / HyperOS 3 / HyperOS 4）：
 * 不開網頁，直接打本機服務的 API 搜尋書、建立下載任務、看進度。
 */
@Composable
fun DownloaderTab(
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    barStyle: Int = 0,
    onOpenHistory: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val hintColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val accent = MiuixTheme.colorScheme.primary

    var base by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<BookResult>>(emptyList()) }
    var job by remember { mutableStateOf<DownloadJob?>(null) }
    var privateSnapshot by remember { mutableStateOf<Set<String>>(emptySet()) }
    var starting by remember { mutableStateOf(false) }
    var format by remember { mutableStateOf(Prefs.dlFormat(ctx).ifBlank { "epub" }) }
    var confirmBook by remember { mutableStateOf<BookResult?>(null) }
    var lastConfirmBook by remember { mutableStateOf<BookResult?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    val previewed = remember { mutableSetOf<String>() }
    val listState = rememberLazyListState()
    val backendMutex = remember { Mutex() }

    // 直接搜尋或下拉刷新時也要確保後端已啟動；與頁面初始化共用同一把鎖。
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

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            focusManager.clearFocus()
        }
    }

    LaunchedEffect(Unit) {
        ensureBackend()
    }

    fun cleanup() {
        val url = base
        val jobRunning = job?.isFinished == false
        val activeBook = job?.bookId
        val ids = (previewed + results.map { it.bookId }).distinct()
            .filter { it.isNotBlank() && it != activeBook }
        backgroundScope.launch {
            if (url != null) ids.forEach { id -> runCatching { Api.cleanupPreview(url, id) } }
            CacheCleaner.cleanPreviews(ctx)
            if (!jobRunning) {
                if (Server.isAlive) CacheCleaner.cleanCache(ctx) else CacheCleaner.cleanAll(ctx)
            }
        }
    }

    fun doSearch() {
        val raw = query.trim()
        if (raw.isEmpty() || searching) return
        focusManager.clearFocus()
        searchExpanded = false
        scope.launch {
            searching = true
            error = null
            try {
                val url = ensureBackend() ?: throw IllegalStateException(error ?: ctx.getString(R.string.dl_server_offline))
                val bookId = extractBookId(raw)
                if (bookId != null) {
                    previewed.add(bookId)
                    results = listOf(withContext(Dispatchers.IO) { Api.preview(url, bookId) })
                } else {
                    results = withContext(Dispatchers.IO) { Api.search(url, raw) }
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

    fun refresh() {
        val raw = query.trim()
        if (raw.isEmpty() || refreshing || searching) return
        scope.launch {
            refreshing = true
            error = null
            try {
                val url = ensureBackend() ?: throw IllegalStateException(error ?: ctx.getString(R.string.dl_server_offline))
                val bookId = extractBookId(raw)
                results = withContext(Dispatchers.IO) {
                    if (bookId != null) {
                        previewed.add(bookId)
                        listOf(Api.preview(url, bookId))
                    } else {
                        Api.search(url, raw)
                    }
                }
                searched = true
            } catch (t: Throwable) {
                error = t.message ?: t.toString()
            } finally {
                refreshing = false
            }
        }
    }

    fun startDownload(book: BookResult) {
        val url = base ?: return
        if (starting) return
        scope.launch {
            starting = true
            error = null
            try {
                val id = withContext(Dispatchers.IO) {
                    val privateDir = Downloader.privateDir(ctx)
                    privateSnapshot = privateDir.list()?.toSet().orEmpty()
                    runCatching { Api.setSavePath(url, privateDir.absolutePath) }
                    runCatching { Api.setFormat(url, format) }
                    Api.startJob(url, book.bookId)
                }
                DownloadNotificationService.start(
                    ctx = ctx,
                    port = Server.currentPort,
                    jobId = id,
                    title = book.title,
                )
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
            } finally {
                starting = false
            }
        }
    }

    LaunchedEffect(job?.id, base) {
        val id = job?.id ?: return@LaunchedEffect
        val url = base ?: return@LaunchedEffect
        val answered = mutableSetOf<String>()
        while (true) {
            delay(1500)
            val list = runCatching {
                withContext(Dispatchers.IO) { Api.jobs(url) }
            }.getOrNull() ?: continue
            val latest = list.firstOrNull { it.id == id } ?: continue

            latest.formatOptions.firstOrNull()?.let { option ->
                if (answered.add("format:${option.value}")) {
                    withContext(Dispatchers.IO) {
                        runCatching { Api.chooseFormat(url, id, option.value) }
                    }
                }
            }
            latest.nameOptions.firstOrNull()?.let { option ->
                if (answered.add("name:${option.value}")) {
                    withContext(Dispatchers.IO) {
                        runCatching { Api.chooseName(url, id, option.value) }
                    }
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
                                    title = latest.title.ifBlank { job?.title.orEmpty() },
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
        onDispose { cleanup() }
    }

    // 搜尋與下拉刷新共用官方刷新動畫；不顯示狀態文字。
    val stateTexts = listOf("", "", "", "")

    MiuixPageScaffold(
        title = stringResource(R.string.dl_page_title),
        barStyle = barStyle,
        actions = {
            if (barStyle == 2) {
                GlassIconButton(onClick = onOpenHistory) {
                    Symbol(
                        symbol = MiuixIcons.Symbol.Recent,
                        contentDescription = stringResource(R.string.history_title),
                        tint = MiuixTheme.colorScheme.onBackground,
                        modifier = Modifier.size(28.dp),
                    )
                }
            } else {
                IconButton(onClick = onOpenHistory) {
                    Symbol(
                        symbol = MiuixIcons.Symbol.Recent,
                        contentDescription = stringResource(R.string.history_title),
                        tint = MiuixTheme.colorScheme.onBackground,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
        overlays = {
            val picked = confirmBook ?: lastConfirmBook
            OverlayDialog(
                show = confirmBook != null,
                title = picked?.title.orEmpty(),
                summary = picked?.let {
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
                onDismissRequest = { confirmBook = null },
                renderInRootScaffold = true,
                motion = if (barStyle == 2) DialogMotion.Glass else DialogMotion.Default,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    TextButton(
                        text = stringResource(R.string.dl_cancel),
                        onClick = { confirmBook = null },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = stringResource(R.string.dl_download),
                        onClick = {
                            val book = confirmBook
                            confirmBook = null
                            if (book != null) startDownload(book)
                        },
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    ) { scrollBehavior, pagePadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = pagePadding.calculateTopPadding() + 8.dp),
        ) {
            InputField(
                query = query,
                onQueryChange = { query = it },
                onSearch = { doSearch() },
                expanded = searchExpanded,
                onExpandedChange = { searchExpanded = it },
                label = stringResource(R.string.dl_search_hint),
                leadingIcon = {
                    Symbol(
                        symbol = MiuixIcons.Symbol.Search,
                        contentDescription = null,
                        tint = hintColor,
                        modifier = Modifier
                            .padding(start = 16.dp, end = 8.dp)
                            .size(20.dp),
                    )
                },
                trailingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        if (query.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { query = "" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Symbol(
                                    symbol = MiuixIcons.Symbol.Close1,
                                    contentDescription = null,
                                    tint = hintColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable(enabled = query.isNotBlank() && !searching) { doSearch() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Symbol(
                                symbol = MiuixIcons.Symbol.Search,
                                contentDescription = stringResource(R.string.dl_search_btn),
                                tint = if (query.isBlank()) hintColor else accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            )

            SmallTitle(stringResource(R.string.dl_format))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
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

            PullToRefresh(
                isRefreshing = refreshing || searching,
                onRefresh = { refresh() },
                refreshTexts = stateTexts,
                modifier = Modifier.weight(1f),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .miuixPageScroll(scrollBehavior),
                    contentPadding = PaddingValues(
                        bottom = pagePadding.calculateBottomPadding() + bottomPadding,
                    ),
                ) {

                val currentJob = job
                if (currentJob != null) {
                    item(key = "job_title") {
                        SmallTitle(stringResource(R.string.section_status))
                    }
                    item(key = "job_card") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = currentJob.title.ifBlank { currentJob.bookId },
                                style = MiuixTheme.textStyles.body1,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stateLabel(currentJob.state) + " · " + stringResource(
                                    R.string.dl_progress,
                                    currentJob.savedChapters,
                                    currentJob.totalChapters,
                                ),
                                style = MiuixTheme.textStyles.footnote2,
                                color = hintColor,
                            )
                            if (currentJob.totalChapters > 0) {
                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    progress = currentJob.fraction,
                                )
                            }
                            if (currentJob.message.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = currentJob.message,
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.error,
                                )
                            }
                            if (!currentJob.isFinished) {
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        text = stringResource(R.string.dl_cancel),
                                        onClick = {
                                            val url = base ?: return@TextButton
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

                val currentError = error
                if (currentError != null) {
                    item(key = "error_card") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = currentError,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.error,
                            )
                        }
                    }
                }

                if (results.isEmpty()) {
                    if (searched && !searching) {
                        item(key = "no_results") {
                            SmallTitle(stringResource(R.string.dl_results))
                            Text(
                                text = stringResource(R.string.dl_no_results),
                                style = MiuixTheme.textStyles.footnote2,
                                color = hintColor,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                            )
                        }
                    }
                } else {
                    item(key = "results_title") {
                        SmallTitle(stringResource(R.string.dl_results))
                    }
                    items(results, key = { it.bookId }) { book ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp),
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            pressFeedbackType = PressFeedbackType.Sink,
                            onClick = {
                                focusManager.clearFocus()
                                lastConfirmBook = book
                                confirmBook = book
                            },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BookCover(
                                    url = book.coverUrl,
                                    modifier = Modifier.size(width = 72.dp, height = 96.dp),
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = book.title,
                                        style = MiuixTheme.textStyles.body1,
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
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = hintColor,
                                    )
                                    if (book.author.isNotBlank()) {
                                        Text(
                                            text = book.author,
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = hintColor,
                                        )
                                    }
                                    Text(
                                        text = book.bookId,
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = hintColor,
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

}

/** 書封；含 LruCache 記憶體快取，抓不到就顯示底色塊 */
@Composable
internal fun BookCover(
    url: String?,
    modifier: Modifier = Modifier,
    placeholder: Color = MiuixTheme.colorScheme.surfaceVariant,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(placeholder),
    ) {
        if (url != null) {
            var bitmap by remember(url) { mutableStateOf(coverBitmapCache.get(url)) }
            LaunchedEffect(url) {
                if (bitmap == null) {
                    val loaded = withContext(Dispatchers.IO) {
                        runCatching {
                            val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection)
                            conn.connectTimeout = 8_000
                            conn.readTimeout = 12_000
                            conn.inputStream.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                        }.getOrNull()
                    }
                    if (loaded != null) {
                        coverBitmapCache.put(url, loaded)
                        bitmap = loaded
                    }
                }
            }
            bitmap?.let { image ->
                Image(
                    bitmap = image,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

internal fun extractBookId(input: String): String? {
    val s = input.trim()
    Regex("[?&]book_id=(\\d{6,})").find(s)?.let { return it.groupValues[1] }
    Regex("/book/(\\d{6,})").find(s)?.let { return it.groupValues[1] }
    if (s.matches(Regex("\\d{6,}"))) return s
    return null
}

@Composable
internal fun stateLabel(state: String): String = when (state) {
    "queued" -> stringResource(R.string.job_queued)
    "running" -> stringResource(R.string.job_running)
    "done" -> stringResource(R.string.job_done)
    "failed" -> stringResource(R.string.job_failed)
    "partial" -> stringResource(R.string.job_partial)
    "canceled" -> stringResource(R.string.job_canceled)
    else -> state
}
