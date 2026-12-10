package com.caspion.tomato.coui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.caspion.tomato.Prefs
import com.caspion.tomato.R
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController

/** ColorOS 17 版主題頁（COS 樣式專用） */
@Composable
fun CosThemeScreen(
    isDark: Boolean,
    themeMode: Int,
    onThemeModeChange: (Int) -> Unit,
    barStyle: Int,
    onBarStyleChange: (Int) -> Unit,
    liquidBar: Boolean,
    onLiquidBarChange: (Boolean) -> Unit,
    predictiveBack: Boolean,
    onPredictiveBackChange: (Boolean) -> Unit,
    topPadding: Dp = 0.dp,
    onBack: () -> Unit = {},
) {
    val controller = remember(isDark) {
        ThemeController(if (isDark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
    }
    COUITheme(controller = controller) {
        CouiPageScaffold(
            title = stringResource(R.string.theme_title),
            topBarStyle = CouiTopBarStyle.Small,
            onBack = onBack,
        ) { scope ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(scope.contentPadding),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                item {
                    SmallTitle(stringResource(R.string.theme_mode))
                }
                item {
                    Card(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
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
                item { Spacer(Modifier.height(8.dp)) }
                item {
                    Card(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        SwitchPreference(
                            checked = liquidBar,
                            onCheckedChange = onLiquidBarChange,
                            title = stringResource(R.string.theme_liquid_bar),
                            summary = stringResource(R.string.theme_liquid_bar_summary),
                        )
                    }
                }
                item {
                    SmallTitle(stringResource(R.string.section_appearance))
                }
                item {
                    Card(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Column {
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
                            SwitchPreference(
                                checked = predictiveBack,
                                onCheckedChange = onPredictiveBackChange,
                                title = stringResource(R.string.theme_predictive),
                            )
                        }
                    }
                }
            }
        }
    }
}
