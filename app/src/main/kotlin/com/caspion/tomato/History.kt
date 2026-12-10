package com.caspion.tomato

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** 一筆下載紀錄：實際檔案在三個根目錄下，以相同名稱存放 */
data class HistoryEntry(
    val id: String,
    val title: String,
    val format: String,
    val time: Long,
    val items: List<String>,
) {
    val subtitle: String
        get() {
            val date = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                .format(java.util.Date(time))
            return "$format · $date"
        }
}

object History {
    private const val KEY = "download_history"

    fun list(ctx: Context): List<HistoryEntry> {
        val raw = Prefs.historyJson(ctx)
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        HistoryEntry(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            format = o.optString("format"),
                            time = o.optLong("time"),
                            items = o.optJSONArray("items")?.let { a ->
                                buildList { for (j in 0 until a.length()) add(a.getString(j)) }
                            } ?: emptyList(),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun add(ctx: Context, entry: HistoryEntry) {
        val all = list(ctx).filterNot { it.id == entry.id } + entry
        save(ctx, all)
    }

    fun remove(ctx: Context, id: String) {
        save(ctx, list(ctx).filterNot { it.id == id })
    }

    private fun save(ctx: Context, entries: List<HistoryEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("format", e.format)
                    put("time", e.time)
                    put("items", JSONArray(e.items))
                },
            )
        }
        Prefs.setHistoryJson(ctx, arr.toString())
    }

    /** 三個根目錄 */
    fun internalRoot(ctx: Context): File = Downloader.privateDir(ctx)
    fun externalRoot(ctx: Context): File = Downloader.externalDir(ctx)
    fun customRoot(ctx: Context): File = Downloader.dataDir(ctx)

    private val BOOK_EXTS = setOf("txt", "epub")

    /** 只有真正的成品（或包含成品的資料夾）才需要複製、記錄 */
    fun isBookOutput(file: File): Boolean {
        if (!file.exists()) return false
        if (file.isDirectory) {
            return file.listFiles()?.any { isBookOutput(it) } == true
        }
        val ext = file.extension.lowercase()
        return ext in BOOK_EXTS
    }

    /** 清掉私有目錄裡的封面／圖片快取（不屬於成品） */
    fun cleanImages(root: File) {
        root.listFiles()?.forEach { f ->
            if (f.isFile && f.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif")) {
                runCatching { f.delete() }
            }
        }
    }

    /** 把新產生的檔案複製到另一個根目錄 */
    fun copyItems(srcRoot: File, names: List<String>, dstRoot: File) {
        names.forEach { name ->
            val src = File(srcRoot, name)
            if (!src.exists()) return@forEach
            val dst = File(dstRoot, name)
            runCatching {
                if (src.isDirectory) {
                    src.copyRecursively(dst, overwrite = true)
                } else {
                    dst.parentFile?.mkdirs()
                    src.copyTo(dst, overwrite = true)
                }
            }
        }
    }

    /** 刪除某筆紀錄在指定根目錄下的檔案 */
    fun deleteFrom(root: File, entry: HistoryEntry) {
        entry.items.forEach { name ->
            runCatching {
                val f = File(root, name)
                if (f.isDirectory) f.deleteRecursively() else f.delete()
            }
        }
    }
}
