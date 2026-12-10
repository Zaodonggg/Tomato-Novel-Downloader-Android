package com.caspion.tomato

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 主題設定：深淺色、底欄樣式、頁面動畫、預測性返回 */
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
    val hintColor = MiuixTheme.colorScheme.onSurfaceVariantSummary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding, bottom = 24.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 24.dp, top = 20.dp, bottom = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Symbol(
                        symbol = MiuixIcons.Symbol.ChevronBackward,
                        contentDescription = stringResource(R.string.web_back),
                        tint = MiuixTheme.colorScheme.onBackground,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.theme_title),
                    style = MiuixTheme.textStyles.title1,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
                )
            }
        }

        item { SmallTitle(stringResource(R.string.theme_mode)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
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

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                BasicComponent(
                    title = stringResource(R.string.theme_liquid_bar),
                    summary = stringResource(R.string.theme_liquid_bar_summary),
                    endActions = {
                        Switch(
                            checked = liquidBar,
                            onCheckedChange = onLiquidBarChange,
                        )
                    },
                )
            }
        }

        item { SmallTitle(stringResource(R.string.section_appearance)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                OverlayDropdownPreference(
                    items = listOf(
                        stringResource(R.string.ui_default),
                        stringResource(R.string.ui_hyperos3),
                        stringResource(R.string.ui_hyperos4),
                        stringResource(R.string.ui_coloros17),
                    ),
                    selectedIndex = barStyle.coerceIn(0, 3),
                    title = stringResource(R.string.theme_bar_style),
                    onSelectedIndexChange = { index -> onBarStyleChange(index) },
                )
                BasicComponent(
                    title = stringResource(R.string.theme_predictive),
                    summary = stringResource(R.string.theme_predictive_summary),
                    endActions = {
                        Switch(
                            checked = predictiveBack,
                            onCheckedChange = onPredictiveBackChange,
                        )
                    },
                )
            }
        }
        item {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                Text(
                    text = stringResource(R.string.theme_note),
                    style = MiuixTheme.textStyles.footnote2,
                    color = hintColor,
                )
            }
        }
    }
    }
}
