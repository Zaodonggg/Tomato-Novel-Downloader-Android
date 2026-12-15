package com.caspion.tomato

import android.content.Context
import java.nio.file.Files
import java.util.Comparator
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 下載與匯出由應用行程持有，畫面只訂閱進度。後端儲存路徑為全域設定。 */
internal object DownloadSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val busy = AtomicBoolean()
    private val active = MutableStateFlow<DownloadJob?>(null)
    val job = active.asStateFlow()
    private val problem = MutableStateFlow<String?>(null)
    val failure = problem.asStateFlow()

    private val stateLock = Any()
    private var cancelRequested = false
    private var cancellableId: Long? = null

    fun cancel(id: Long): Boolean = synchronized(stateLock) {
        if (cancellableId != id) return@synchronized false
        cancelRequested = true
        active.value = null
        true
    }

    fun start(ctx: Context, url: String, book: BookResult, format: String) {
        if (!busy.compareAndSet(false, true)) {
            problem.value = ctx.getString(R.string.book_download_busy)
            return
        }
        problem.value = null
        synchronized(stateLock) {
            active.value = null
            cancelRequested = false
            cancellableId = null
        }
        scope.launch {
            try {
                runTask(ctx, url, book, format)
            } catch (e: Exception) {
                problem.value = ctx.getString(R.string.book_save_failed, e.message.orEmpty())
                active.value = active.value?.copy(state = "failed")
            } finally {
                synchronized(stateLock) { cancellableId = null }
                busy.set(false)
            }
        }
    }

    private suspend fun runTask(ctx: Context, url: String, book: BookResult, format: String) {
        val port = Server.currentPort
        val destination = Downloader.dataDir(ctx)
        val privateDir = Downloader.privateDir(ctx)
        // 每個任務有自己的私人輸出目錄，取消時不碰其他任務或已匯出的書籍。
        val staging = Files.createTempDirectory(privateDir.toPath(), "download-").toFile()
        var safeToDelete = false
        var configured = false
        try {
            Api.setSavePath(url, staging.absolutePath)
            configured = true
            Api.setFormat(url, format)
            val id = Api.startJob(url, book.bookId)
            check(id >= 0) { ctx.getString(R.string.dl_server_offline) }
            synchronized(stateLock) {
                cancellableId = id
                active.value = DownloadJob(id = id, bookId = book.bookId, title = book.title,
                    state = "queued", savedChapters = 0, totalChapters = book.chapters,
                    message = "", formatOptions = emptyList(), nameOptions = emptyList())
            }
            DownloadNotificationService.start(ctx, port, id, book.title)
            var cancelSent = false
            var cancelPolls = 0
            var misses = 0
            val answered = mutableSetOf<String>()
            while (true) {
                delay(1500)
                val cancelling = synchronized(stateLock) { cancelRequested }
                val online = Server.isAlive && Server.currentPort == port
                if (cancelling && !Server.isAlive && !Server.isStarting) {
                    safeToDelete = true
                    break
                }
                check(online) { ctx.getString(R.string.dl_server_offline) }
                if (cancelling) {
                    check(++cancelPolls <= 30) { ctx.getString(R.string.book_cancel_unconfirmed) }
                    if (!cancelSent) cancelSent = runCatching { Api.cancel(url, id) }.isSuccess
                }
                val list = runCatching {
                    withContext(Dispatchers.IO) { Api.jobs(url) }
                }.getOrNull().orEmpty()
                val latest = list.firstOrNull { it.id == id }
                if (latest == null) {
                    check(++misses < 20) { ctx.getString(if (cancelling) R.string.book_cancel_unconfirmed else R.string.dl_server_offline) }
                    continue
                }
                misses = 0

                if (!cancelling) {
                (latest.formatOptions.firstOrNull { it.value.toString().equals(format, true) } ?: latest.formatOptions.firstOrNull())?.let { option ->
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

                }
                val terminal = latest.isFinished && (cancelling ||
                    (latest.formatOptions.isEmpty() && latest.nameOptions.isEmpty()))
                val discard = synchronized(stateLock) {
                    if (terminal) cancellableId = null
                    if (!cancelRequested) {
                        val previousTitle = active.value?.title.orEmpty()
                        active.value = if (latest.title.isBlank() || latest.title == latest.bookId) {
                            latest.copy(title = previousTitle.ifBlank { latest.bookId })
                        } else latest
                    }
                    cancelRequested
                }
                if (terminal) {
                    if (discard) {
                        safeToDelete = true
                    } else if (latest.state == "done") {
                        val outputs = BookExport.changed(staging, emptyMap())
                        check(outputs.isNotEmpty()) { ctx.getString(R.string.book_output_missing) }
                        val saved = BookExport.publish(staging, outputs, destination)
                        val originals = outputs.map { "${staging.name}/$it" }
                        History.add(ctx, HistoryEntry("$id-${System.currentTimeMillis()}",
                            latest.title.ifBlank { book.title }, format.uppercase(), System.currentTimeMillis(), originals, saved, destination.absolutePath))
                    } else if (latest.state in setOf("canceled", "cancelled")) {
                        safeToDelete = true
                        active.value = null
                    }
                    break
                }
            }
        } finally {
            try {
                if (safeToDelete) {
                    check(staging.canonicalFile.parentFile == privateDir.canonicalFile)
                    Files.walk(staging.toPath()).use { entries ->
                        entries.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
                    }
                }
            } finally {
                if (configured && Server.isAlive && Server.currentPort == port) {
                    runCatching { Api.setSavePath(url, privateDir.absolutePath) }.getOrNull()
                }
            }
        }
    }
}
