package com.caspion.tomato

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

/** 搜尋結果的一本書 */
data class BookResult(
    val bookId: String,
    val title: String,
    val author: String,
    val chapters: Int,
    val finished: Boolean,
    val coverUrl: String? = null,
)

/** 下載任務需要的選項（格式／書名） */
data class JobOption(val label: String, val value: String)

/** 下載任務狀態 */
data class DownloadJob(
    val id: Long,
    val bookId: String,
    val title: String,
    val state: String,
    val savedChapters: Int,
    val totalChapters: Int,
    val message: String,
    val formatOptions: List<JobOption>,
    val nameOptions: List<JobOption>,
) {
    val isFinished: Boolean
        get() = state in setOf("done", "failed", "partial", "canceled")

    val fraction: Float
        get() = if (totalChapters > 0) {
            (savedChapters.toFloat() / totalChapters.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

/**
 * 直接呼叫番茄下載器自己的 HTTP API（跟網頁用的是同一套），
 * 這樣 App 不用開 WebView 也能搜尋、建立下載任務、看進度。
 */
object Api {
    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
        }

    private fun request(url: String, method: String, body: String?): String {
        val conn = open(url)
        return try {
            conn.requestMethod = method
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("HTTP $code ${text.take(180)}".trim())
            }
            text
        } finally {
            conn.disconnect()
        }
    }

    private fun items(body: String): JSONArray = JSONObject(body).optJSONArray("items") ?: JSONArray()

    private fun str(json: JSONObject, key: String): String =
        if (json.isNull(key)) "" else json.optString(key)

    fun search(base: String, query: String): List<BookResult> {
        val body = request("$base/api/search?q=${java.net.URLEncoder.encode(query, "UTF-8")}", "GET", null)
        val array = items(body)
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val raw = item.optJSONObject("raw") ?: JSONObject()
                add(
                    BookResult(
                        bookId = str(item, "book_id"),
                        title = str(item, "title").ifBlank { str(item, "book_id") },
                        author = str(item, "author").ifBlank { str(raw, "author") },
                        chapters = raw.optInt("serial_count", 0),
                        // 0 = 已完結，1 = 連載中
                        finished = raw.optInt("creation_status", -1) == 0,
                        // 不用 CDN 的 HEIC 連結（BitmapFactory 不一定解得到），
                        // 改用本機服務轉好的 JPEG
                        coverUrl = "$base/api/preview-cover-by-book/${
                            str(item, "book_id")
                        }",
                    ),
                )
            }
        }
    }

    /** 指定小說本體的輸出資料夾 */
    /**
     * 設定小說輸出目錄。
     *
     * 注意：上游的 POST /api/config 只接受 novel_format 等欄位，**不含 save_path**
     * （未知欄位會被忽略、仍回 200），所以不能只用它。
     * 這裡改成 GET /api/config/full 取完整設定 → 改 save_path → POST 回去。
     */
    fun setSavePath(base: String, path: String) {
        val full = JSONObject(request("$base/api/config/full", "GET", null))
        full.put("save_path", path)
        request("$base/api/config/full", "POST", full.toString())
    }

    /** 刪掉某本書的預覽封面快取資料夾 */
    fun cleanupPreview(base: String, bookId: String) {
        request("$base/api/preview/$bookId/cleanup", "POST", "")
    }

    /** 改上游的輸出格式（novel_format：txt / epub） */
    fun setFormat(base: String, format: String) {
        request("$base/api/config", "POST", JSONObject().put("novel_format", format).toString())
    }

    /** 直接用 book_id 查一本書（貼連結或 ID 時用這條，不走模糊搜尋） */
    fun preview(base: String, bookId: String): BookResult {
        val body = request("$base/api/preview/$bookId", "GET", null)
        val o = JSONObject(body)
        return BookResult(
            bookId = str(o, "book_id").ifBlank { bookId },
            title = str(o, "book_name").ifBlank { bookId },
            author = str(o, "author"),
            chapters = o.optInt("chapter_count", 0),
            finished = o.optBoolean("finished", false),
            coverUrl = str(o, "cover_url").let { path ->
                when {
                    path.isEmpty() -> null
                    path.startsWith("http") -> path
                    else -> base + path
                }
            },
        )
    }

    fun startJob(base: String, bookId: String): Long {
        val payload = JSONObject().put("book_id", bookId)
        val body = request("$base/api/jobs", "POST", payload.toString())
        return JSONObject(body).optLong("id", -1L)
    }

    fun jobs(base: String): List<DownloadJob> {
        val array = items(request("$base/api/jobs", "GET", null))
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val progress = item.optJSONObject("progress")
                add(
                    DownloadJob(
                        id = item.optLong("id", -1L),
                        bookId = str(item, "book_id"),
                        title = str(item, "title").ifBlank { str(item, "book_id") },
                        state = str(item, "state"),
                        savedChapters = progress?.optInt("saved_chapters", 0) ?: 0,
                        totalChapters = progress?.optInt("chapter_total", 0) ?: 0,
                        message = str(item, "message"),
                        formatOptions = options(item.optJSONArray("format_options")),
                        nameOptions = options(item.optJSONArray("book_name_options")),
                    ),
                )
            }
        }
    }

    private fun options(array: JSONArray?): List<JobOption> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                add(JobOption(label = str(o, "label"), value = str(o, "value")))
            }
        }
    }

    fun chooseFormat(base: String, id: Long, value: String) {
        request("$base/api/jobs/$id/format", "POST", JSONObject().put("value", value).toString())
    }

    fun chooseName(base: String, id: Long, value: String) {
        request("$base/api/jobs/$id/book_name", "POST", JSONObject().put("value", value).toString())
    }

    fun cancel(base: String, id: Long) {
        runCatching { request("$base/api/jobs/$id/cancel", "POST", "") }
    }
}
