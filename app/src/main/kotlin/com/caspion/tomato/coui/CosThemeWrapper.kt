package com.caspion.tomato.coui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.remember
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** COS 頁面統一的 COUI 主題包裹：依目前 App 深淺色決定 COUI 色彩模式 */
@Composable
fun CosTheme(content: @Composable () -> Unit) {
    val dark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val controller = remember(dark) {
        ThemeController(if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
    }
    COUITheme(controller = controller) {
        content()
    }
}
