package com.caspion.tomato

import android.content.Context
import android.content.res.Configuration

/** 記住使用者填的端口、密碼、小說存放位置、主題與語言 */
object Prefs {
    private const val NAME = "tomato"

    const val THEME_SYSTEM = -1
    const val THEME_LIGHT = 0
    const val THEME_DARK = 1

    private fun sp(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun port(ctx: Context): Int = sp(ctx).getInt("port", Ports.DEFAULT)

    fun setPort(ctx: Context, port: Int) = sp(ctx).edit().putInt("port", port).apply()

    fun password(ctx: Context): String = sp(ctx).getString("password", "").orEmpty()

    fun setPassword(ctx: Context, password: String) =
        sp(ctx).edit().putString("password", password).apply()

    /** 深色模式：-1 跟隨系統、0 淺色、1 深色 */
    fun themeMode(ctx: Context): Int = sp(ctx).getInt("theme_mode", THEME_SYSTEM)

    fun setThemeMode(ctx: Context, mode: Int) =
        sp(ctx).edit().putInt("theme_mode", mode).apply()

    /** 語言標籤："" 跟隨系統，或 "zh-CN" / "zh-TW" / "en" */
    fun lang(ctx: Context): String = sp(ctx).getString("lang", "").orEmpty()

    fun setLang(ctx: Context, tag: String) = sp(ctx).edit().putString("lang", tag).apply()

    /** 小說存放位置：空字串＝用 App 專屬目錄 */
    fun dataDirPath(ctx: Context): String = sp(ctx).getString("data_dir", "").orEmpty()

    fun setDataDirPath(ctx: Context, path: String) =
        sp(ctx).edit().putString("data_dir", path).apply()

    /** 預測性返回手勢 */
    fun predictiveBack(ctx: Context): Boolean = sp(ctx).getBoolean("predictive_back", true)

    fun setPredictiveBack(ctx: Context, value: Boolean) =
        sp(ctx).edit().putBoolean("predictive_back", value).apply()

    /** 液態玻璃底欄（獨立開關，可在任何樣式上開啟） */
    fun liquidBar(ctx: Context): Boolean = sp(ctx).getBoolean("liquid_bar", false)

    fun setLiquidBar(ctx: Context, value: Boolean) =
        sp(ctx).edit().putBoolean("liquid_bar", value).apply()

    /** 底欄樣式：0 默认、1 OS3、2 OS4、3 COS */
    fun barStyle(ctx: Context): Int = sp(ctx).getInt("bar_style", 0)

    fun setBarStyle(ctx: Context, value: Int) =
        sp(ctx).edit().putInt("bar_style", value).apply()

    /** 下載歷史（JSON 陣列） */
    fun historyJson(ctx: Context): String = sp(ctx).getString("download_history", "").orEmpty()

    fun setHistoryJson(ctx: Context, value: String) =
        sp(ctx).edit().putString("download_history", value).apply()

    /** 目前已安裝的主程式版本（上游 tag） */
    fun binaryTag(ctx: Context): String = sp(ctx).getString("binary_tag", "").orEmpty()

    fun setBinaryTag(ctx: Context, tag: String) =
        sp(ctx).edit().putString("binary_tag", tag).apply()

    /** 更新頻道：release 正式版、canary 測試版 */
    fun updateChannel(ctx: Context): String = sp(ctx).getString("update_channel", "release").orEmpty()

    fun setUpdateChannel(ctx: Context, value: String) =
        sp(ctx).edit().putString("update_channel", value).apply()

    /** 輸出格式：txt 或 epub */
    fun dlFormat(ctx: Context): String = sp(ctx).getString("dl_format", "epub").orEmpty()

    fun setDlFormat(ctx: Context, value: String) =
        sp(ctx).edit().putString("dl_format", value).apply()

    /** 沒有手動選語言時，跟系統的深色狀態 */
    fun systemDark(ctx: Context): Boolean =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    /** 已經對哪個 versionCode 顯示過贊助彈窗（首次安裝 / 更新後第一次開啟會再顯示一次） */
    fun sponsorShownCode(ctx: Context): Long = sp(ctx).getLong("sponsor_shown_code", 0L)

    fun setSponsorShownCode(ctx: Context, code: Long) =
        sp(ctx).edit().putLong("sponsor_shown_code", code).apply()
}
