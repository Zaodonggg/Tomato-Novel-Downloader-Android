package com.caspion.tomato

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 下載器後端的管理：檢查、下載、驗證。
 *
 * 下載流程做成「先抓暫存檔 → 驗證 ELF 標頭 → 才改名」，
 * 這樣斷網或抓到 HTML 錯誤頁時不會留下一個看起來像程式的壞檔。
 */
object Downloader {
    const val NAME = "TomatoNovelDownloader-Android_arm64"
    private const val REPO = "zhongbai2333/Tomato-Novel-Downloader"
    private const val API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val LATEST_PAGE = "https://github.com/$REPO/releases/latest"
    private const val MIRROR = "https://dl.zhongbai233.com/release"
    private const val MIN_SIZE = 1_000_000L

    fun binary(ctx: Context): File = File(ctx.filesDir, NAME)

    /** 預設小說目錄：App 專屬外部目錄（檔案管理器看得到，而且不用額外權限） */
    fun defaultDataDir(ctx: Context): File =
        ctx.getExternalFilesDir("Tomato") ?: File(ctx.filesDir, "data")

    /** 私有保存目錄（App 內部儲存，存一份原始輸出） */
    fun privateDir(ctx: Context): File = File(ctx.filesDir, "novels").apply { mkdirs() }

    /** 外部 App 目錄（Android/data/<pkg>/files/novels），與私有目錄同步一份 */
    fun externalDir(ctx: Context): File =
        File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "novels").apply { mkdirs() }

    /** 使用者設定過就照他設的，否則用預設 */
    fun dataDir(ctx: Context): File {
        val custom = Prefs.dataDirPath(ctx)
        return if (custom.isNotEmpty()) File(custom) else defaultDataDir(ctx)
    }

    /** 能不能在這個資料夾建檔並寫入（順便建目錄） */
    fun ensureWritable(dir: File): Boolean = try {
        if (!dir.exists() && !dir.mkdirs()) {
            false
        } else {
            val probe = File(dir, ".write_probe")
            probe.writeText("ok")
            probe.delete()
            true
        }
    } catch (t: Throwable) {
        false
    }

    /** 大小合理、而且開頭是 ELF（0x7F "ELF"）才算可用 */
    fun isValid(file: File): Boolean {
        if (!file.isFile || file.length() < MIN_SIZE) return false
        return try {
            file.inputStream().use { input ->
                val b = ByteArray(4)
                if (input.read(b) != 4) return false
                b[0] == 0x7F.toByte() && b[1] == 'E'.code.toByte() &&
                    b[2] == 'L'.code.toByte() && b[3] == 'F'.code.toByte()
            }
        } catch (t: Throwable) {
            false
        }
    }

    fun latestTag(): String {
        // 先問 GitHub API，被限流或沒有網路時再從 releases/latest 的轉址拿版本號
        runCatching {
            val body = open(API).inputStream.bufferedReader().use { it.readText() }
            val tag = Regex("\"tag_name\"\\s*:\\s*\"([^\"]+)\"").find(body)
                ?.groupValues?.get(1)?.trim()
            if (!tag.isNullOrEmpty() && tag.matches(Regex("[0-9A-Za-z._-]+"))) return tag
        }
        runCatching {
            val conn = open(LATEST_PAGE).apply { instanceFollowRedirects = false }
            val location = conn.headerFields[null].orEmpty()
                .firstOrNull { it.startsWith("http") && it.contains("/releases/tag/") }
                ?: conn.getHeaderField("Location")
            conn.disconnect()
            val tag = location?.substringAfterLast("/releases/tag/", "")
                ?.substringBefore('?')?.substringBefore('/')?.trim()
            if (!tag.isNullOrEmpty() && tag.matches(Regex("[0-9A-Za-z._-]+"))) return tag
        }
        throw IOException("Cannot reach GitHub")
    }

    /**
     * 確保本體存在（force = true 時一律重新抓）。
     * onProgress(已下載位元組, 總位元組)；總位元組未知時給 -1。
     */
    fun ensure(ctx: Context, force: Boolean, onProgress: (Long, Long) -> Unit): File {
        val dest = binary(ctx)
        if (!force && isValid(dest)) return dest

        val tag = latestTag()
        val part = File(dest.parentFile, "$NAME.part")
        part.delete()
        dest.parentFile?.mkdirs()

        val urls = listOf(
            "https://github.com/$REPO/releases/download/$tag/$NAME-$tag",
            "$MIRROR/$tag/$NAME-$tag",
        )
        var lastError = "download failed"
        for (url in urls) {
            try {
                fetch(url, part, onProgress)
                if (!isValid(part)) {
                    part.delete()
                    lastError = "downloaded file is not a valid Android binary"
                    continue
                }
                if (dest.exists()) dest.delete()
                if (!part.renameTo(dest)) {
                    part.inputStream().use { input -> dest.outputStream().use { input.copyTo(it) } }
                    part.delete()
                }
                dest.setExecutable(true, false)
                Prefs.setBinaryTag(ctx, tag)
                return dest
            } catch (t: Throwable) {
                part.delete()
                lastError = t.message ?: t.toString()
            }
        }
        throw IOException(lastError)
    }

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 20_000
        conn.readTimeout = 30_000
        conn.setRequestProperty("User-Agent", "TomatoDownloader/1.0 (Android)")
        conn.setRequestProperty("Accept", "*/*")
        return conn
    }

    private fun fetch(url: String, out: File, onProgress: (Long, Long) -> Unit) {
        val conn = open(url)
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            val total = conn.contentLengthLong
            var done = 0L
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        onProgress(done, if (total > 0) total else -1L)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }
}
