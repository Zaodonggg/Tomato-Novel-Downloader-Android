package com.caspion.tomato

import android.graphics.BitmapFactory
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/** 離開畫面後還要能跑完的小工作（清理快取用） */
private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 * 原生下載頁：不開網頁，直接打本機服務的 API 搜尋書、建立下載任務、看進度。
 *
 * 輸入可以是書名／作者，也可以直接貼番茄的分享連結或 book_id，
 * 後兩者會抽出 book_id 直接查那本書，不走模糊搜尋。
 */
@Composable
fun DownloaderTab(topPadding: Dp = 0.dp, bottomPadding: Dp = 0.dp, onOpenHistory: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val hintColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val accent = MiuixTheme.colorScheme.primary

    var base by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<BookResult>>(emptyList()) }
    var job by remember { mutableStateOf<DownloadJob?>(null) }
    var privateSnapshot by remember { mutableStateOf<Set<String>>(emptySet()) }
    var starting by remember { mutableStateOf(false) }
    var format by remember { mutableStateOf(Prefs.dlFormat(ctx).ifBlank { "epub" }) }
    var confirmBook by remember { mutableStateOf<BookResult?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    val previewed = remember { mutableSetOf<String>() }

    // 服務沒跑就先起來（用使用者設定好的端口／密碼／目錄）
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

    // 離開分頁時把快取清乾淨（有任務在跑就只清縮圖）
    fun cleanup() {
        val url = base
        val jobRunning = job?.isFinished == false
        val activeBook = job?.bookId
        val ids = (previewed + results.map { it.bookId }).distinct()
            .filter { it.isNotBlank() && it != activeBook }
        // 只清快取，不動後端（後端要不要關由使用者自己決定）
        backgroundScope.launch {
            if (url != null) ids.forEach { id -> runCatching { Api.cleanupPreview(url, id) } }
            CacheCleaner.cleanPreviews(ctx)
            if (!jobRunning) {
                if (Server.isAlive) CacheCleaner.cleanCache(ctx) else CacheCleaner.cleanAll(ctx)
            }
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
                if (bookId != null) {
                    // 貼的是連結或 ID：直接查這一本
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

    // 下拉刷新：只重抓結果，不動上面
    fun refresh() {
        val url = base ?: return
        val raw = query.trim()
        if (raw.isEmpty() || refreshing || searching) return
        scope.launch {
            refreshing = true
            error = null
            try {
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

    // 輪詢任務；需要選格式／書名時自動挑第一個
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

            // 伺服器回的 title 常是 null，保留搜尋時拿到的書名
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
                        // 先清掉封面快取，避免圖片被當成新成品複製出去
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

    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(top = topPadding),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 16.dp, top = 28.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.dl_page_title),
                        style = MiuixTheme.textStyles.title1,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { onOpenHistory() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Symbol(
                            symbol = MiuixIcons.Symbol.Recent,
                            contentDescription = stringResource(R.string.history_title),
                            tint = MiuixTheme.colorScheme.onBackground,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                // 搜尋列：輸入框自己的底與框就是外觀
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    label = stringResource(R.string.dl_search_hint),
                    singleLine = true,
                    trailingIcon = {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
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
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { doSearch() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )

                // 輸出格式
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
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

                val currentJob = job
                if (currentJob != null) {
                    SmallTitle(stringResource(R.string.section_status))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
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
                        Spacer(Modifier.height(8.dp))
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
                                enabled = !currentJob.isFinished,
                            )
                        }
                    }
                }

                val currentError = error
                if (currentError != null) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = currentError,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                }

                SmallTitle(stringResource(R.string.dl_results))

                // 只有結果這一塊可以下拉刷新
                val stateTexts = if (searching) {
                    listOf("", "", stringResource(R.string.dl_searching), "")
                } else {
                    listOf(
                        stringResource(R.string.refresh_pull),
                        stringResource(R.string.refresh_release),
                        stringResource(R.string.refresh_refreshing),
                        stringResource(R.string.refresh_done),
                    )
                }
                PullToRefresh(
                    isRefreshing = refreshing || searching,
                    onRefresh = { refresh() },
                    refreshTexts = stateTexts,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    when {
                        results.isEmpty() -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp + bottomPadding),
                        ) {
                            // 還沒搜尋過就什麼都不顯示；搜過沒結果才提示
                            if (searched && !searching) {
                                item {
                                    Text(
                                        text = stringResource(R.string.dl_no_results),
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = hintColor,
                                        modifier = Modifier.padding(
                                            horizontal = 24.dp,
                                            vertical = 16.dp,
                                        ),
                                    )
                                }
                            }
                        }

                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp + bottomPadding),
                        ) {
                            items(results, key = { it.bookId }) { book ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                    pressFeedbackType = PressFeedbackType.Sink,
                                    onClick = { confirmBook = book },
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        BookCover(
                                            url = book.coverUrl,
                                            modifier = Modifier.size(width = 72.dp, height = 96.dp),
                                        )
                                        Spacer(Modifier.width(14.dp))
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .align(Alignment.CenterVertically),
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
                                                        append(
                                                            stringResource(
                                                                R.string.dl_chapters,
                                                                book.chapters,
                                                            ),
                                                        )
                                                        append(" · ")
                                                    }
                                                    append(
                                                        stringResource(
                                                            if (book.finished) {
                                                                R.string.dl_finished
                                                            } else {
                                                                R.string.dl_ongoing
                                                            },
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

            // 點書先確認，不要立刻下載
            val picked = confirmBook
            OverlayDialog(
                show = picked != null,
                title = picked?.title ?: "",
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
                } ?: "",
                onDismissRequest = { confirmBook = null },
                renderInRootScaffold = true,
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TextButton(
                            text = stringResource(R.string.dl_cancel),
                            onClick = { confirmBook = null },
                            modifier = Modifier.weight(1f),
                        )
                        top.yukonga.miuix.kmp.basic.Button(
                            onClick = {
                                val book = confirmBook
                                confirmBook = null
                                if (book != null) startDownload(book)
                            },
                            colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.dl_download))
                        }
                    }
                }
            }
        }
    }
}

/** 書封；抓不到就顯示底色塊 */
@Composable
private fun BookCover(url: String?, modifier: Modifier = Modifier) {
    val placeholder = MiuixTheme.colorScheme.surfaceVariant
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(placeholder),
    ) {
        if (url != null) {
            var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(url) {
                bitmap = withContext(Dispatchers.IO) {
                    runCatching {
                        val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection)
                        conn.connectTimeout = 8_000
                        conn.readTimeout = 12_000
                        conn.inputStream.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                    }.getOrNull()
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

/**
 * 從輸入裡抽出 book_id：
 *  - 分享連結裡的 book_id=123
 *  - /book/123
 *  - 純數字
 * 抽不到就回 null（當成書名／作者去搜尋）
 */
private fun extractBookId(input: String): String? {
    val s = input.trim()
    Regex("[?&]book_id=(\\d{6,})").find(s)?.let { return it.groupValues[1] }
    Regex("/book/(\\d{6,})").find(s)?.let { return it.groupValues[1] }
    if (s.matches(Regex("\\d{6,}"))) return s
    return null
}

@Composable
private fun stateLabel(state: String): String = when (state) {
    "queued" -> stringResource(R.string.job_queued)
    "running" -> stringResource(R.string.job_running)
    "done" -> stringResource(R.string.job_done)
    "failed" -> stringResource(R.string.job_failed)
    "partial" -> stringResource(R.string.job_partial)
    "canceled" -> stringResource(R.string.job_canceled)
    else -> state
}
