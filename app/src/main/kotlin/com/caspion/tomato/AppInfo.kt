package com.caspion.tomato

import android.content.Context

/** 專案資訊集中在這裡，About 頁與頁尾共用 */
object AppInfo {
    const val GITHUB_USER = "Zaodonggg"
    const val REPO = "Zaodonggg/Tomato-Novel-Downloader-Android"

    val repoUrl: String get() = "https://github.com/$REPO"
    const val COOLAPK_URL = "https://www.coolapk.com/u/33704335"
    val profileUrl: String get() = "https://github.com/$GITHUB_USER"
    val avatarUrl: String get() = "https://github.com/$GITHUB_USER.png"
    val releasesApi: String get() = "https://api.github.com/repos/$REPO/releases/latest"

    /** 真正用來比較新舊的版本號（遞增整數） */
    fun versionCode(ctx: Context): Long = runCatching {
        @Suppress("DEPRECATION")
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).let { info ->
            if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode
            else @Suppress("DEPRECATION") info.versionCode.toLong()
        }
    }.getOrDefault(0L)

    fun version(ctx: Context): String = runCatching {
        @Suppress("DEPRECATION")
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty()
    }.getOrDefault("")
}
