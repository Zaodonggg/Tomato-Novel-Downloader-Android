package com.caspion.tomato.coui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.caspion.tomato.AppInfo
import com.caspion.tomato.Prefs
import com.caspion.tomato.R
import com.caspion.tomato.Updater
import com.caspion.tomato.isNewerRelease
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** ColorOS 17 版設定/關於頁 */
@Composable
fun CosAboutScreen(
    isDark: Boolean,
    onOpenTheme: () -> Unit,
    onBack: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var channel by remember { mutableStateOf(Prefs.updateChannel(ctx)) }
    var statusLine by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    val controller = remember(isDark) {
        ThemeController(if (isDark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
    }
    val langItems = listOf(
        stringResource(R.string.lang_system),
        stringResource(R.string.lang_zh_cn),
        stringResource(R.string.lang_zh_tw),
        stringResource(R.string.lang_en),
    )

    COUITheme(controller = controller) {
        CouiPageScaffold(
            title = stringResource(R.string.tab_about),
            topBarStyle = CouiTopBarStyle.Small,
            onBack = onBack,
        ) { scopePadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(scopePadding.contentPadding),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                item { SmallTitle(stringResource(R.string.section_theme)) }
                item {
                    Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                        ArrowPreference(
                            title = stringResource(R.string.theme_title),
                            summary = stringResource(R.string.theme_entry_summary),
                            onClick = onOpenTheme,
                        )
                    }
                }

                item { SmallTitle(stringResource(R.string.section_language)) }
                item {
                    Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                        OverlayDropdownPreference(
                            items = langItems,
                            selectedIndex = when (Prefs.lang(ctx)) {
                                "zh-CN" -> 1
                                "zh-TW" -> 2
                                "en" -> 3
                                else -> 0
                            },
                            title = stringResource(R.string.lang_row),
                            onSelectedIndexChange = { index ->
                                Prefs.setLang(
                                    ctx,
                                    when (index) {
                                        1 -> "zh-CN"
                                        2 -> "zh-TW"
                                        3 -> "en"
                                        else -> ""
                                    },
                                )
                                (ctx as? android.app.Activity)?.recreate()
                            },
                        )
                    }
                }

                item { SmallTitle(stringResource(R.string.section_update)) }
                item {
                    Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                        OverlayDropdownPreference(
                            items = listOf(
                                stringResource(R.string.channel_release),
                                stringResource(R.string.channel_canary),
                            ),
                            selectedIndex = if (channel == "canary") 1 else 0,
                            title = stringResource(R.string.update_channel),
                            onSelectedIndexChange = { index ->
                                channel = if (index == 1) "canary" else "release"
                                Prefs.setUpdateChannel(ctx, channel)
                                statusLine = null
                            },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.about_direct_update),
                            summary = if (downloading) {
                                stringResource(R.string.about_downloading, 0)
                            } else {
                                stringResource(R.string.about_direct_update_summary)
                            },
                            onClick = {
                                if (!downloading) {
                                    scope.launch {
                                        downloading = true
                                        val info = withContext(Dispatchers.IO) { Updater.latest(channel) }
                                        val url = info?.apkUrl
                                        if (url != null) {
                                            withContext(Dispatchers.IO) {
                                                com.caspion.tomato.performUpdateDownload(ctx, url) {}
                                            }
                                        }
                                        downloading = false
                                    }
                                }
                            },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.about_check_update),
                            summary = when {
                                checking -> stringResource(R.string.about_checking)
                                statusLine != null -> statusLine
                                else -> stringResource(R.string.about_check_update_summary)
                            },
                            onClick = {
                                if (!checking) {
                                scope.launch {
                                    checking = true
                                    statusLine = runCatching {
                                        val info = withContext(Dispatchers.IO) { Updater.latest(channel) }
                                        if (info == null) {
                                            ctx.getString(R.string.about_no_release)
                                        } else if (
                                            isNewerRelease(
                                                info.code,
                                                info.tag,
                                                AppInfo.versionCode(ctx),
                                                AppInfo.version(ctx),
                                            )
                                        ) {
                                            ctx.getString(R.string.about_update_available, info.tag)
                                        } else {
                                            ctx.getString(R.string.about_up_to_date)
                                        }
                                    }.getOrElse { ctx.getString(R.string.about_check_failed) }
                                    checking = false
                                }
                                }
                            },
                        )
                    }
                }

                item { SmallTitle(stringResource(R.string.section_project)) }
                item {
                    Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                        ArrowPreference(
                            title = stringResource(R.string.about_project),
                            summary = AppInfo.repoUrl,
                            onClick = { runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(AppInfo.repoUrl))) } },
                        )
                        ArrowPreference(
                            title = "@${AppInfo.GITHUB_USER}",
                            summary = AppInfo.profileUrl,
                            onClick = { runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(AppInfo.profileUrl))) } },
                        )
                    }
                }
            }
        }
    }
}
