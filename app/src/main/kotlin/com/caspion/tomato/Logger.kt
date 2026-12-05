package com.caspion.tomato

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 簡單的檔案日誌：
 *  - 一般日誌：只記重要事件（啟動、下載、錯誤）
 *  - 除錯日誌：連 API 請求、狀態輪詢都記
 * 檔案放在私有的 logs/app.log，超過 1 MB 會輪替成 app.log.1
 */
object Logger {

    private const val TAG = "Tomato"
    private const val MAX_BYTES = 1_000_000L

    @Volatile
    private var appContext: Context? = null

    private var writeCount = 0

    /** 日誌只保留 24 小時 */
    private const val MAX_AGE_MS = 24L * 60 * 60 * 1000
    private val fmt = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    fun init(context: Context) {
        appContext = context.applicationContext
        val dir = logDir() ?: return
        if (!dir.exists()) dir.mkdirs()
        prune()
    }

    /** 刪掉超過 24 小時的日誌行（舊格式無法解析的一併清掉） */
    fun prune() {
        val dir = logDir() ?: return
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        runCatching {
            listOf("app.log", "app.log.1").forEach { name ->
                val f = File(dir, name)
                if (!f.exists()) return@forEach
                val kept = f.readLines().filter { line ->
                    val ts = line.substringBefore(' ').toLongOrNull()
                    ts != null && ts >= cutoff
                }
                if (kept.isEmpty()) f.delete() else f.writeText(kept.joinToString("\n") + "\n")
            }
        }
    }

    fun i(message: String) = write('I', message)

    fun w(message: String) = write('W', message)

    fun d(message: String) {
        if (Prefs.logLevel(appContext ?: return) >= 1) write('D', message)
    }

    fun e(message: String, tr: Throwable? = null) {
        Log.e(TAG, message, tr)
        write('E', message + (tr?.let { ": ${it.message}" } ?: ""))
    }

    private fun write(level: Char, message: String) {
        val ctx = appContext ?: return
        when (level) {
            'D' -> Log.d(TAG, message)
            'W' -> Log.w(TAG, message)
            'E' -> Log.e(TAG, message)
            else -> Log.i(TAG, message)
        }
        val dir = logDir() ?: return
        runCatching {
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "app.log")
            if (file.length() > MAX_BYTES) {
                val old = File(dir, "app.log.1")
                if (old.exists()) old.delete()
                file.renameTo(old)
            }
            file.appendText("${System.currentTimeMillis()} $level $message\n")
            writeCount++
            // 每 200 筆順手清一次超過 24 小時的舊日誌
            if (writeCount % 200 == 0) prune()
        }
    }

    private fun logDir(): File? = appContext?.let { File(it.filesDir, "logs") }

    fun readAll(): String {
        val dir = logDir() ?: return ""
        val sb = StringBuilder()
        runCatching {
            val old = File(dir, "app.log.1")
            if (old.exists()) sb.append(old.readText())
            val cur = File(dir, "app.log")
            if (cur.exists()) sb.append(cur.readText())
        }
        return sb.toString()
    }

    data class Entry(val time: String, val level: Char, val message: String)

    /** 解析日誌檔為結構化條目（新到舊） */
    fun entries(): List<Entry> {
        prune()
        val dir = logDir() ?: return emptyList()
        val lines = buildList {
            runCatching {
                val old = File(dir, "app.log.1")
                if (old.exists()) addAll(old.readLines())
                val cur = File(dir, "app.log")
                if (cur.exists()) addAll(cur.readLines())
            }
        }
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        return lines.mapNotNull { line ->
            // 格式：epochMillis L message
            val parts = line.split(" ", limit = 3)
            if (parts.size < 3) return@mapNotNull null
            val ts = parts[0].toLongOrNull() ?: return@mapNotNull null
            if (ts < cutoff) return@mapNotNull null
            val level = parts[1].firstOrNull() ?: 'I'
            val msg = parts[2]
            Entry(fmt.format(Date(ts)), level, msg)
        }.asReversed().take(800)
    }

    fun logFile(): File? {
        val dir = logDir() ?: return null
        val f = File(dir, "app.log")
        return if (f.exists()) f else null
    }

    fun clear() {
        val dir = logDir() ?: return
        runCatching {
            File(dir, "app.log").delete()
            File(dir, "app.log.1").delete()
        }
    }
}
