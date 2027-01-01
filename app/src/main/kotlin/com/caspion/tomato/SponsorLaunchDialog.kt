package com.caspion.tomato

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * 首次安裝、或更新到新版本後第一次開啟時，顯示一次贊助彈窗。
 *
 * 直接複用既有的彈窗元件，不另做一套：
 * - HyperOS 樣式 → [SponsorDialog]（Miuix `OverlayDialog`）
 * - ColorOS 17 样式 → `CosSponsorDialog`（COUI `OverlayDialog` + `DialogButtonBar`）
 */
@Composable
fun SponsorLaunchDialog(ctx: Context, isCos: Boolean) {
    val code = remember { AppInfo.versionCode(ctx) }
    var show by remember { mutableStateOf(Prefs.sponsorShownCode(ctx) != code) }
    val dismiss: () -> Unit = {
        show = false
        Prefs.setSponsorShownCode(ctx, code)
    }

    if (isCos) {
        // Keep composed so COUI can finish the dialog's exit transition.
        com.caspion.tomato.coui.CosSponsorDialog(show = show, onDismiss = dismiss)
    } else {
        SponsorDialog(show = show, onDismiss = dismiss)
    }
}
