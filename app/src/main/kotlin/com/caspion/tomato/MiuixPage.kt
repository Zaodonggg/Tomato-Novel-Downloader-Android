package com.caspion.tomato

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

internal val LocalMiuixPageBackdrop = staticCompositionLocalOf<top.yukonga.miuix.kmp.blur.Backdrop?> { null }

/**
 * Miuix 統一頁面殼（對照 miuix-guidelines）：
 * - 頂欄：預設/OS3 用 TopAppBar（OS3 疊模糊底層），OS4 疊玻璃質感模糊底層
 * - 內容錄製 backdrop，頂欄模糊取樣這個 backdrop
 * - 統一的滾動鏈（scrollEndHaptic + overScrollVertical + nestedScroll）
 */
@Composable
fun MiuixPageScaffold(
    title: String,
    modifier: Modifier = Modifier,
    barStyle: Int,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    backdrop: com.kyant.backdrop.Backdrop? = null,
    overlays: @Composable (top.yukonga.miuix.kmp.blur.Backdrop?) -> Unit = {},
    content: @Composable (scrollBehavior: ScrollBehavior, contentPadding: PaddingValues) -> Unit,
) {
    val scrollBehavior = top.yukonga.miuix.kmp.basic.MiuixScrollBehavior()
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val blurred = barStyle == 1 || barStyle == 2

    Scaffold(
        modifier = modifier,
        topBar = {
            Box {
                if (blurred && barStyle != 2) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .textureBlur(pageBackdrop, RectangleShape)
                            .background(MiuixTheme.colorScheme.surface.copy(alpha = if (barStyle == 2) 0.6f else 0.8f)),
                    )
                }
                if (barStyle == 2) {
                    GlassTopAppBar(
                        title = title,
                        scrollBehavior = scrollBehavior,
                        backdrop = pageBackdrop,
                        navigationIcon = {
                            if (onBack != null) {
                                GlassIconButton(onClick = onBack) {
                                    Symbol(
                                        symbol = MiuixIcons.Symbol.ChevronBackward,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                        },
                        actions = actions,
                    )
                } else {
                TopAppBar(
                    title = title,
                    color = if (blurred) Color.Transparent else MiuixTheme.colorScheme.surface,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Symbol(
                                    symbol = MiuixIcons.Symbol.ChevronBackward,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    },
                    actions = actions,
                )
                }
            }
        },
        bottomBar = bottomBar,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop)
                .background(MiuixTheme.colorScheme.surface),
        ) {
            CompositionLocalProvider(LocalMiuixPageBackdrop provides pageBackdrop) {
            content(
                scrollBehavior,
                PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
            )
            }
            overlays(pageBackdrop)
        }
    }
}

/** 標準 Miuix 頁面滾動鏈（套在 LazyColumn/Column.verticalScroll 上） */
fun Modifier.miuixPageScroll(scrollBehavior: ScrollBehavior): Modifier = this
    .scrollEndHaptic()
    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
    .nestedScroll(scrollBehavior.nestedScrollConnection)
