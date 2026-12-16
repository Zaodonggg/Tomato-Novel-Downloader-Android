package com.caspion.tomato

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 主題設定：色彩模式、液態玻璃底欄、外觀（Theme Style / 預測性返回） */
@Composable
fun ThemeScreen(
    topPadding: Dp = 0.dp,
    themeMode: Int,
    onThemeModeChange: (Int) -> Unit,
    barStyle: Int,
    onBarStyleChange: (Int) -> Unit,
    liquidBar: Boolean,
    onLiquidBarChange: (Boolean) -> Unit,
    predictiveBack: Boolean,
    onPredictiveBackChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    MiuixPageScaffold(
        title = stringResource(R.string.theme_title),
        barStyle = barStyle,
        onBack = onBack,
    ) { scrollBehavior, contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().miuixPageScroll(scrollBehavior),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding(),
            ),
        ) {
            item { SmallTitle(stringResource(R.string.theme_mode)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    if (barStyle == 2) {
                        GlassDropdownPreference(
                            backdrop = LocalMiuixPageBackdrop.current,
                            items = listOf(
                                stringResource(R.string.theme_follow_system),
                                stringResource(R.string.theme_light),
                                stringResource(R.string.theme_dark),
                            ),
                            selectedIndex = when (themeMode) {
                                Prefs.THEME_LIGHT -> 1
                                Prefs.THEME_DARK -> 2
                                else -> 0
                            },
                            title = stringResource(R.string.theme_mode),
                            onSelectedIndexChange = { index ->
                                onThemeModeChange(
                                    when (index) {
                                        1 -> Prefs.THEME_LIGHT
                                        2 -> Prefs.THEME_DARK
                                        else -> Prefs.THEME_SYSTEM
                                    },
                                )
                            },
                        )
                    } else {
                        OverlayDropdownPreference(
                            items = listOf(
                                stringResource(R.string.theme_follow_system),
                                stringResource(R.string.theme_light),
                                stringResource(R.string.theme_dark),
                            ),
                            selectedIndex = when (themeMode) {
                                Prefs.THEME_LIGHT -> 1
                                Prefs.THEME_DARK -> 2
                                else -> 0
                            },
                            title = stringResource(R.string.theme_mode),
                            onSelectedIndexChange = { index ->
                                onThemeModeChange(
                                    when (index) {
                                        1 -> Prefs.THEME_LIGHT
                                        2 -> Prefs.THEME_DARK
                                        else -> Prefs.THEME_SYSTEM
                                    },
                                )
                            },
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    SwitchPreference(
                        checked = liquidBar,
                        onCheckedChange = onLiquidBarChange,
                        title = stringResource(R.string.theme_liquid_bar),
                        summary = stringResource(R.string.theme_liquid_bar_summary),
                    )
                }
            }

            item { SmallTitle(stringResource(R.string.section_appearance)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    if (barStyle == 2) {
                        GlassDropdownPreference(
                            backdrop = LocalMiuixPageBackdrop.current,
                            items = listOf(
                                stringResource(R.string.ui_default),
                                stringResource(R.string.ui_hyperos3),
                                stringResource(R.string.ui_hyperos4),
                                stringResource(R.string.ui_coloros17),
                            ),
                            selectedIndex = barStyle.coerceIn(0, 3),
                            title = stringResource(R.string.theme_bar_style),
                            onSelectedIndexChange = onBarStyleChange,
                        )
                    } else {
                        OverlayDropdownPreference(
                            items = listOf(
                                stringResource(R.string.ui_default),
                                stringResource(R.string.ui_hyperos3),
                                stringResource(R.string.ui_hyperos4),
                                stringResource(R.string.ui_coloros17),
                            ),
                            selectedIndex = barStyle.coerceIn(0, 3),
                            title = stringResource(R.string.theme_bar_style),
                            onSelectedIndexChange = onBarStyleChange,
                        )
                    }
                    SwitchPreference(
                        checked = predictiveBack,
                        onCheckedChange = onPredictiveBackChange,
                        title = stringResource(R.string.theme_predictive),
                        summary = stringResource(R.string.theme_predictive_summary),
                    )
                }
            }

            item {
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                    Text(
                        text = stringResource(R.string.theme_note),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}
