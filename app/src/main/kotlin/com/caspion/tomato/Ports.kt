package com.caspion.tomato

import androidx.annotation.StringRes
import java.net.InetSocketAddress
import java.net.ServerSocket

/**
 * 端口的校驗與可用性檢查。
 *
 * 規則（刻意訂得嚴一點，寧可擋下來也不要讓程式跑起來才失敗）：
 *  1. 只能是純數字，不接受小數、負號、空白以外的符號
 *  2. 不能以 0 開頭（避免 "052778" 這種寫法被誤解成八進位）
 *  3. 範圍 1024–65535：Android 應用以普通 uid 無法綁 1024 以下（需要 root）
 *  4. 啟動前實測 127.0.0.1 能不能綁，被占用就報錯
 */
object Ports {
    const val DEFAULT = 52778
    const val MIN = 1024
    const val MAX = 65535

    /** 不合格的原因，對應到要顯示的字串資源 */
    enum class Issue(@StringRes val message: Int) {
        EMPTY(R.string.port_err_empty),
        NOT_NUMBER(R.string.port_err_not_number),
        TOO_LONG(R.string.port_err_too_long),
        LEADING_ZERO(R.string.port_err_leading_zero),
        TOO_SMALL(R.string.port_err_too_small),
        TOO_LARGE(R.string.port_err_too_large),
    }

    fun validate(raw: String): Issue? {
        val s = raw.trim()
        if (s.isEmpty()) return Issue.EMPTY
        if (!s.all { it in '0'..'9' }) return Issue.NOT_NUMBER
        if (s.length > 5) return Issue.TOO_LONG
        if (s.startsWith("0")) return Issue.LEADING_ZERO
        val n = s.toIntOrNull() ?: return Issue.NOT_NUMBER
        if (n < MIN) return Issue.TOO_SMALL
        if (n > MAX) return Issue.TOO_LARGE
        return null
    }

    fun toInt(raw: String): Int = raw.trim().toIntOrNull() ?: DEFAULT

    /** 這個端口現在在 127.0.0.1 上能不能綁（綁得到＝沒有人占用） */
    fun isFree(port: Int): Boolean = try {
        ServerSocket().use { socket ->
            socket.reuseAddress = true
            socket.bind(InetSocketAddress("127.0.0.1", port))
        }
        true
    } catch (t: Throwable) {
        false
    }
}
