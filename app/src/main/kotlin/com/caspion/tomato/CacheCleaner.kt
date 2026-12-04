package com.caspion.tomato

import android.content.Context
import java.io.File

/**
 * 快取清理：用完就清，不保留。
 *
 * 上游會在 App 快取目錄下產生：
 *   cache/tomato-novel-downloader/webui_preview_cover/  預覽封面縮圖
 *   cache/tomato-novel-downloader/dir_cache/            章節目錄快取
 * 工作目錄（CWD）也可能留下 <book_id> 的預覽資料夾。
 *
 * 規則：
 *   1. 離開下載頁：先清預覽縮圖；沒有任務在跑就整個清掉（含 dir_cache 與 work）
 *   2. 任務下載完成：清該次預覽縮圖
 *   3. 每次開 App（後端沒在跑）：全部清掉
 *   4. 有任務在跑時不動 dir_cache，避免影響下載
 */
object CacheCleaner {
    private const val ROOT = "tomato-novel-downloader"
    private const val PREVIEW_DIR = "webui_preview_cover"

    /** 只清預覽封面縮圖（隨時可呼叫） */
    fun cleanPreviews(ctx: Context) {
        runCatching { File(File(ctx.cacheDir, ROOT), PREVIEW_DIR).deleteRecursively() }
    }

    /** 只清快取目錄（後端還在跑時用，不動它的工作目錄） */
    fun cleanCache(ctx: Context) {
        runCatching { File(ctx.cacheDir, ROOT).deleteRecursively() }
    }

    /** 全部清掉：快取目錄 + 工作目錄殘留（後端沒在跑時才用） */
    fun cleanAll(ctx: Context) {
        runCatching { File(ctx.cacheDir, ROOT).deleteRecursively() }
        runCatching { File(ctx.filesDir, "work").deleteRecursively() }
    }
}
