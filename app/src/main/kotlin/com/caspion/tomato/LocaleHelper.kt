package com.caspion.tomato

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * 語言切換：直接把 Activity 的 Context 換成指定語言的設定，
 * 變更後呼叫 recreate() 讓整個畫面用新語言重畫。
 */
object LocaleHelper {
    /** 回傳 "zh-CN" / "zh-TW" / "en" / ""（空字串＝跟隨系統） */
    fun current(base: Context): String = Prefs.lang(base)

    fun wrap(base: Context): Context {
        val tag = Prefs.lang(base)
        if (tag.isEmpty()) return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }

    /** 目前語言在設定清單裡對應的顯示名稱資源 */
    fun currentLabel(context: Context): String {
        return when (Prefs.lang(context)) {
            "zh-CN" -> context.getString(R.string.lang_zh_cn)
            "zh-TW" -> context.getString(R.string.lang_zh_tw)
            "en" -> context.getString(R.string.lang_en)
            else -> Locale.getDefault().displayName
        }
    }
}
