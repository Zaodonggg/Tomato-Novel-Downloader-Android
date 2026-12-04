package com.caspion.tomato

import android.content.Context
import java.io.File

/**
 * 快取清理策略（按用途分開，不做「每次全砍」）。
 *
 * 上游在 App 快取目錄下會產生：
 *   cache/tomato-novel-downloader/webui_preview_cover/  預覽封面縮圖（重抓很快）
 *   cache/tomato-novel-downloader/dir_cache/            章節目錄快取（重建很貴）
 *
 * 規則：
 *   1. 離開下載頁：只清預覽縮圖
 *   2. 任務下載完成：清掉那次的預覽縮圖
 *   3. 開 App（後端沒在跑）：7 天沒動的檔案先刪；總量超過 200 MB 才砍 dir_cache
 *   4. 下載中永遠不動 dir_cache
 */
object CacheCleaner {
    private const val ROOT = "tomato-novel-downloader"
    private const val PREVIEW_DIR = "webui_preview_cover"
    private const val DIR_CACHE = "dir_cache"

    private const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
    private const val WORK_MAX_AGE_MS = 24L * 60 * 60 * 1000
    private const val MAX_BYTES = 200L * 1024 * 1024

    /** 預覽封面縮圖：離開下載頁就清 */
    fun cleanPreviews(ctx: Context) {
        runCatching { File(File(ctx.cacheDir, ROOT), PREVIEW_DIR).deleteRecursively() }
    }

    /** 開 App 時的保守清理：先過期、再容量 */
    fun prune(ctx: Context) {
        val root = File(ctx.cacheDir, ROOT)
        if (root.exists()) {
            val now = System.currentTimeMillis()
            root.walkBottomUp().forEach { entry ->
                if (entry.isFile && now - entry.lastModified() > MAX_AGE_MS) {
                    runCatching { entry.delete() }
                }
            }
            if (totalSize(root) > MAX_BYTES) {
                // 目錄快取可以重建，最肥的就是它
                runCatching { File(root, DIR_CACHE).deleteRecursively() }
                runCatching { File(root, PREVIEW_DIR).deleteRecursively() }
            }
            // 收掉空資料夾
            root.walkBottomUp().forEach { entry ->
                if (entry != root && entry.isDirectory && entry.list()?.isEmpty() == true) {
                    runCatching { entry.delete() }
                }
            }
        }

        // 工作目錄裡殘留的預覽資料夾：一天沒動就清
        val work = File(ctx.filesDir, "work")
        val now = System.currentTimeMillis()
        work.listFiles()?.forEach { entry ->
            if (entry.isDirectory && now - entry.lastModified() > WORK_MAX_AGE_MS) {
                runCatching { entry.deleteRecursively() }
            }
        }
    }

    /** 真的需要全部重來時（例如除錯）才用 */
    fun cleanAll(ctx: Context) {
        runCatching { File(ctx.cacheDir, ROOT).deleteRecursively() }
        runCatching { File(ctx.filesDir, "work").deleteRecursively() }
    }

    private fun totalSize(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}
