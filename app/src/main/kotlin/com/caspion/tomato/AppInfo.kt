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

    fun version(ctx: Context): String = runCatching {
        @Suppress("DEPRECATION")
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty()
    }.getOrDefault("")
}
