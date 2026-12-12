package com.caspion.tomato.coui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.caspion.tomato.Api
import com.caspion.tomato.BookResult
import com.caspion.tomato.CacheCleaner
import com.caspion.tomato.DownloadJob
import com.caspion.tomato.Downloader
import com.caspion.tomato.Prefs
import com.caspion.tomato.R
import com.caspion.tomato.Server
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Button
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** ColorOS 17 版下載器 */
@Composable
fun CosDownloaderScreen(
    isDark: Boolean,
    onOpenHistory: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(TextFieldValue("")) }
    var results by remember { mutableStateOf<List<BookResult>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<DownloadJob?>(null) }
    var startingId by remember { mutableStateOf<String?>(null) }
    val controller = remember(isDark) {
        ThemeController(if (isDark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
    }
    fun base(): String? = Server.currentPort.takeIf { it > 0 }?.let { "http://127.0.0.1:$it" }

    fun search() {
        val b = base() ?: run { error = ctx.getString(R.string.dl_server_offline); return }
        val q = text.text.trim()
        if (q.isEmpty()) return
        scope.launch {
            searching = true
            error = null
            runCatching { withContext(Dispatchers.IO) { Api.search(b, q) } }
                .onSuccess { results = it }
                .onFailure { error = it.message ?: it.toString() }
            searching = false
        }
    }

    fun download(book: BookResult) {
        val b = base() ?: return
        scope.launch {
            startingId = book.bookId
            runCatching {
                withContext(Dispatchers.IO) {
                    runCatching { Api.setSavePath(b, Downloader.privateDir(ctx).absolutePath) }
                    runCatching { Api.setFormat(b, Prefs.dlFormat(ctx)) }
                    Api.startJob(b, book.bookId)
                }
            }.onSuccess { id ->
                job = DownloadJob(id, book.bookId, book.title, "queued", 0, book.chapters, "", emptyList(), emptyList())
            }.onFailure { error = it.message ?: it.toString() }
            startingId = null
        }
    }

    LaunchedEffect(job?.id) {
        val id = job?.id ?: return@LaunchedEffect
        val b = base() ?: return@LaunchedEffect
        while (true) {
            delay(1500)
            val list = runCatching { withContext(Dispatchers.IO) { Api.jobs(b) } }.getOrNull() ?: continue
            val latest = list.firstOrNull { it.id == id } ?: continue
            job = if (latest.title.isBlank()) latest.copy(title = job?.title.orEmpty()) else latest
            if (latest.isFinished) {
                CacheCleaner.cleanPreviews(ctx)
                break
            }
        }
    }

    COUITheme(controller = controller) {
        CouiPageScaffold(
            title = stringResource(R.string.dl_page_title),
            topBarStyle = CouiTopBarStyle.Small,
        ) { scopePadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(scopePadding.contentPadding),
                contentPadding = PaddingValues(bottom = 140.dp),
            ) {
                item {
                    Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                        ArrowPreference(
                            title = stringResource(R.string.history_title),
                            onClick = onOpenHistory,
                        )
                    }
                }
                item {
                    TextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        label = stringResource(R.string.dl_search_hint),
                        backgroundMode = io.github.suqi8.coui.kmp.basic.TextFieldMode.Rectangle,
                    )
                }
                item {
                    Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                        Button(
                            onClick = { search() },
                            enabled = !searching,
                            modifier = Modifier.fillMaxWidth().padding(4.dp),
                        ) {
                            Text(if (searching) stringResource(R.string.dl_searching) else stringResource(R.string.dl_search_btn))
                        }
                    }
                }
                if (error != null) {
                    item { SmallTitle(stringResource(R.string.section_error)) }
                    item {
                        Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                            BasicComponent(title = error.orEmpty())
                        }
                    }
                }
                job?.let { j ->
                    item { SmallTitle(stringResource(R.string.dl_job_title)) }
                    item {
                        Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                            BasicComponent(
                                title = j.title.ifBlank { j.bookId },
                                summary = buildString {
                                    append(j.state)
                                    if (j.totalChapters > 0) {
                                        append(" · ")
                                        append(j.savedChapters)
                                        append("/")
                                        append(j.totalChapters)
                                    }
                                },
                            )
                        }
                    }
                }
                if (results.isNotEmpty()) {
                    item { SmallTitle(stringResource(R.string.dl_results)) }
                    items(results.size) { index ->
                        val book = results[index]
                        Card(modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)) {
                            BasicComponent(
                                title = book.title,
                                summary = "${book.author} · ${book.chapters}",
                                onClick = { download(book) },
                            )
                        }
                    }
                }
            }
        }
    }
}
