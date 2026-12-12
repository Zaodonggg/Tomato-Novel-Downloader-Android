package com.caspion.tomato.coui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.caspion.tomato.Prefs
import com.caspion.tomato.R
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.preference.SwitchPreference

/** ColorOS 17 版主題頁 */
@Composable
fun CosThemeScreen(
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
    CouiPage(
        title = stringResource(R.string.theme_title),
        onBack = onBack,
        topBarStyle = CouiTopBarStyle.Large,
        wide = isWideWindow(),
    ) {
        item(key = "color_mode") {
            PreferenceCategory(title = stringResource(R.string.theme_mode))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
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
        }

        item(key = "liquid_bar") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        SwitchPreference(
                            checked = liquidBar,
                            onCheckedChange = onLiquidBarChange,
                            title = stringResource(R.string.theme_liquid_bar),
                            summary = stringResource(R.string.theme_liquid_bar_summary),
                        )
                    }
                }
            }
        }

        item(key = "appearance") {
            PreferenceCategory(title = stringResource(R.string.section_appearance))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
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
                    item {
                        SwitchPreference(
                            checked = predictiveBack,
                            onCheckedChange = onPredictiveBackChange,
                            title = stringResource(R.string.theme_predictive),
                            summary = stringResource(R.string.theme_predictive_summary),
                        )
                    }
                }
            }
        }
    }
}
