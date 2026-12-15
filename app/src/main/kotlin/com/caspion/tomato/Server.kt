package com.caspion.tomato

import android.content.Context
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ServerState(
    val alive: Boolean = false,
    val port: Int = 0,
    val starting: Boolean = false,
    val error: String? = null,
)

/**
 * 管理 TomatoNovelDownloader 的子行程。
 *
 * 兩個重點：
 *  1. 端口是透過環境變數 TOMATO_WEB_ADDR 傳給程式的（它不吃 --port 參數）
 *  2. 新版 Android 不允許 App 直接執行自己資料夾裡的檔案，
 *     這時改用 /system/bin/linker64 載入，跟原本 shell 腳本的做法一致
 */
object Server {
    private const val LINKER64 = "/system/bin/linker64"

    private var process: Process? = null
    private val output = ArrayDeque<String>()
    private val lifecycle = Any()

    @Volatile
    var currentPort: Int = 0
        private set

    private val _state = MutableStateFlow(ServerState())
    val state: StateFlow<ServerState> = _state.asStateFlow()

    val isAlive: Boolean get() = process?.isAlive == true
    val isStarting: Boolean get() = _state.value.starting

    /** 已啟動時直接沿用，不停止正在跑的任務；啟動期間的呼叫會等同一把鎖。 */
    fun ensureStarted(ctx: Context, port: Int, password: String, savePath: File): String? =
        synchronized(lifecycle) {
            if (isAlive && currentPort > 0) return null
            if (!Downloader.isValid(Downloader.binary(ctx))) {
                _state.value = ServerState(starting = true)
                try {
                    Downloader.ensure(ctx, false) { _, _ -> }
                } catch (t: Throwable) {
                    val message = t.message ?: t.toString()
                    _state.value = ServerState(error = message)
                    return message
                }
            }
            startLocked(ctx, port, password, savePath)
        }

    /** 成功回傳 null，失敗回傳可直接顯示的訊息 */
    fun start(ctx: Context, port: Int, password: String, savePath: File): String? =
        synchronized(lifecycle) {
            startLocked(ctx, port, password, savePath)
        }

    private fun startLocked(ctx: Context, port: Int, password: String, savePath: File): String? {
        stopLocked()
        _state.value = ServerState(starting = true)

        val bin = Downloader.binary(ctx)
        if (!Downloader.isValid(bin)) {
            val message = "backend binary is missing or broken"
            _state.value = ServerState(error = message)
            return message
        }
        bin.setExecutable(true, false)
        if (!Downloader.ensureWritable(savePath)) {
            val message = "novel folder is not writable: ${savePath.absolutePath}"
            _state.value = ServerState(error = message)
            return message
        }

        // 設定、日誌、下載歷史放 App 私有目錄（--data-dir）
        val configDir = File(ctx.filesDir, "backend").apply { mkdirs() }
        // 封面／預覽快取跟著「行程工作目錄」跑，也放私有目錄；
        // 小說本體則由 save_path 指到使用者選的資料夾
        val workDir = File(ctx.filesDir, "work").apply { mkdirs() }

        val args = listOf(bin.absolutePath, "--server", "--data-dir", configDir.absolutePath)
        val env = mutableMapOf("TOMATO_WEB_ADDR" to "127.0.0.1:$port")
        if (password.isNotEmpty()) env["TOMATO_WEB_PASSWORD"] = password

        // 先試直接執行，被系統擋下（EACCES）再改用動態連結器
        val candidates = mutableListOf<List<String>>(args)
        if (File(LINKER64).exists()) candidates += listOf(LINKER64) + args

        var started: Process? = null
        val failures = StringBuilder()
        for (cmd in candidates) {
            try {
                started = spawn(cmd, workDir, env)
                break
            } catch (t: Throwable) {
                failures.append(cmd.first()).append(": ").append(t.message).append('\n')
            }
        }
        if (started == null) {
            val message = "cannot execute backend\n${failures.toString().trim()}"
            _state.value = ServerState(error = message)
            return message
        }

        process = started
        currentPort = port
        _state.value = ServerState(alive = true, port = port, starting = true)
        synchronized(output) { output.clear() }

        val running = started
        Thread {
            runCatching {
                running.inputStream.bufferedReader().forEachLine { line ->
                    synchronized(output) {
                        if (output.size >= 300) output.removeFirst()
                        output.addLast(line)
                    }
                }
            }
        }.apply { isDaemon = true }.start()

        if (waitForHttp(port, 25_000)) {
            // 啟動後立刻把儲存路徑寫進上游設定，避免輸出落到行程工作目錄
            runCatching { Api.setSavePath("http://127.0.0.1:$port", savePath.absolutePath) }
            _state.value = ServerState(alive = true, port = port, starting = false)
            return null
        }

        val tailText = tail().joinToString("\n")
        val stillAlive = running.isAlive
        stopLocked()
        val message = buildString {
            append("backend did not respond on 127.0.0.1:$port within 25s")
            if (!stillAlive) append("\nprocess exited")
            if (tailText.isNotBlank()) {
                append("\n--- output ---\n")
                append(tailText)
            }
        }
        _state.value = ServerState(error = message)
        return message
    }

    fun stop() = synchronized(lifecycle) {
        stopLocked()
    }

    private fun stopLocked() {
        val p = process
        process = null
        currentPort = 0
        if (p != null) {
            runCatching {
                p.destroy()
                if (!p.waitFor(2, TimeUnit.SECONDS)) p.destroyForcibly()
            }
        }
        _state.value = ServerState()
    }

    fun tail(count: Int = 12): List<String> = synchronized(output) {
        if (output.isEmpty()) emptyList() else output.toList().takeLast(count)
    }

    private fun spawn(cmd: List<String>, dir: File, env: Map<String, String>): Process {
        val builder = ProcessBuilder(cmd)
        builder.directory(dir)
        builder.redirectErrorStream(true)
        for ((key, value) in env) builder.environment()[key] = value
        return builder.start()
    }

    private fun waitForHttp(port: Int, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (process?.isAlive != true) return false
            if (probe(port)) return true
            Thread.sleep(250)
        }
        return probe(port)
    }

    /** 真的送一個 HTTP 請求確認是網頁服務，而不是別的程式剛好占著端口 */
    private fun probe(port: Int): Boolean = try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress("127.0.0.1", port), 400)
            socket.soTimeout = 1200
            socket.getOutputStream().apply {
                write("GET / HTTP/1.0\r\nHost: 127.0.0.1\r\n\r\n".toByteArray())
                flush()
            }
            val statusLine = socket.getInputStream().bufferedReader().readLine()
            statusLine != null && statusLine.startsWith("HTTP/")
        }
    } catch (t: Throwable) {
        false
    }
}
