package com.caspion.tomato.coui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.caspion.tomato.AppInfo
import com.caspion.tomato.Avatar
import com.caspion.tomato.Prefs
import com.caspion.tomato.R
import com.caspion.tomato.ReleaseInfo
import com.caspion.tomato.Updater
import com.caspion.tomato.changelogLines
import com.caspion.tomato.isNewerRelease
import com.caspion.tomato.openUrl
import com.caspion.tomato.performUpdateDownload
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.blur.MaterialBlurDefaults
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** ColorOS 17 版設定/關於頁 */
@Composable
fun CosAboutScreen(
    onOpenTheme: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var channel by remember { mutableStateOf(Prefs.updateChannel(ctx)) }
    var statusLine by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var lastRelease by remember { mutableStateOf<ReleaseInfo?>(null) }

    fun checkUpdate(showDialog: Boolean) {
        if (checking) return
        scope.launch {
            checking = true
            statusLine = runCatching {
                val info = withContext(Dispatchers.IO) { Updater.latest(channel) }
                release = info
                val newer = info != null && isNewerRelease(
                    info.code, info.tag, AppInfo.versionCode(ctx), AppInfo.version(ctx),
                )
                if (newer) {
                    lastRelease = info
                    if (showDialog) showUpdateDialog = true
                }
                when {
                    info == null -> ctx.getString(R.string.about_no_release)
                    newer -> ctx.getString(R.string.about_update_available, info.tag)
                    else -> ctx.getString(R.string.about_up_to_date)
                }
            }.getOrElse { ctx.getString(R.string.about_check_failed) }
            checking = false
        }
    }

    fun directUpdate() {
        if (downloading) return
        scope.launch {
            downloading = true
            statusLine = null
            val info = withContext(Dispatchers.IO) { Updater.latest(channel) }
            release = info
            if (info == null) {
                statusLine = ctx.getString(R.string.about_no_release)
                downloading = false
                return@launch
            }
            if (!isNewerRelease(info.code, info.tag, AppInfo.versionCode(ctx), AppInfo.version(ctx))) {
                statusLine = ctx.getString(R.string.about_up_to_date)
                downloading = false
                return@launch
            }
            val ok = info.apkUrl?.let { performUpdateDownload(ctx, it) } ?: false
            statusLine = ctx.getString(if (ok) R.string.about_install_started else R.string.about_install_failed)
            downloading = false
        }
    }

    LaunchedEffect(Unit) { checkUpdate(false) }

    CouiPage(
        title = stringResource(R.string.tab_about),
        topBarStyle = CouiTopBarStyle.Large,
        wide = isWideWindow(),
        overlays = {
            val dialogInfo = release ?: lastRelease
            if (dialogInfo != null) {
                CosUpdateInfoDialog(
                    show = showUpdateDialog,
                    info = dialogInfo,
                    downloading = downloading,
                    onDismiss = { if (!downloading) showUpdateDialog = false },
                    onDownload = {
                        if (!downloading) {
                            val url = dialogInfo.apkUrl
                            if (url != null) {
                                scope.launch {
                                    downloading = true
                                    performUpdateDownload(ctx, url)
                                    downloading = false
                                    showUpdateDialog = false
                                }
                            }
                        }
                    },
                )
            }
        },
    ) {
        item(key = "app_info") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = COUITheme.textStyles.headlineXS,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = AppInfo.version(ctx),
                                style = COUITheme.textStyles.bodyS,
                                color = COUITheme.colorScheme.labelSecondary,
                            )
                            statusLine?.let {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = it,
                                    style = COUITheme.textStyles.bodyS,
                                    color = COUITheme.colorScheme.labelSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "theme") {
            PreferenceCategory(title = stringResource(R.string.section_theme))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.theme_title),
                            summary = stringResource(R.string.theme_entry_summary),
                            onClick = onOpenTheme,
                        )
                    }
                }
            }
        }

        item(key = "language") {
            PreferenceCategory(title = stringResource(R.string.section_language))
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
                                stringResource(R.string.lang_system),
                                stringResource(R.string.lang_zh_cn),
                                stringResource(R.string.lang_zh_tw),
                                stringResource(R.string.lang_en),
                            ),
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
            }
        }

        item(key = "update") {
            PreferenceCategory(title = stringResource(R.string.section_update))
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
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.about_check_update),
                            summary = when {
                                checking -> stringResource(R.string.about_checking)
                                else -> stringResource(R.string.about_check_update_summary)
                            },
                            onClick = { checkUpdate(true) },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.about_direct_update),
                            summary = stringResource(R.string.about_direct_update_summary),
                            onClick = { directUpdate() },
                        )
                    }
                }
            }
        }

        item(key = "author") {
            PreferenceCategory(title = stringResource(R.string.section_author))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        ArrowPreference(
                            title = "Caspion",
                            summary = "@${AppInfo.GITHUB_USER}",
                            startAction = {
                                Avatar(
                                    ctx = ctx,
                                    url = AppInfo.avatarUrl,
                                    modifier = Modifier.size(40.dp).clip(CircleShape),
                                )
                            },
                            onClick = { openUrl(ctx, AppInfo.profileUrl) },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = "Caspion",
                            summary = stringResource(R.string.about_coolapk),
                            startAction = {
                                Image(
                                    painter = painterResource(R.drawable.coolapk_avatar),
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp).clip(CircleShape),
                                    contentScale = ContentScale.Crop,
                                )
                            },
                            onClick = { openUrl(ctx, AppInfo.COOLAPK_URL) },
                        )
                    }
                }
            }
        }

        item(key = "project") {
            PreferenceCategory(title = stringResource(R.string.section_project))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.about_project),
                            summary = AppInfo.repoUrl,
                            onClick = { openUrl(ctx, AppInfo.repoUrl) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CosUpdateInfoDialog(
    show: Boolean,
    info: ReleaseInfo,
    downloading: Boolean,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    val ctx = LocalContext.current
    val blur = panelBlur(MaterialBlurDefaults::dialog)
    OverlayDialog(
        show = show,
        title = stringResource(R.string.about_new_version),
        backgroundModifier = blur?.backgroundModifier ?: Modifier,
        backgroundColor = blur?.backgroundColor ?: DialogDefaults.backgroundColor(),
        materialStroke = blur != null,
        onDismissRequest = { if (!downloading) onDismiss() },
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Text(
                text = stringResource(R.string.about_current_version, AppInfo.version(ctx)),
                style = COUITheme.textStyles.bodyM,
            )
            Text(
                text = stringResource(R.string.about_latest_version, info.tag),
                style = COUITheme.textStyles.bodyM,
            )
            val lines = changelogLines(info.body)
            if (lines.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.about_changelog),
                    style = COUITheme.textStyles.bodyM,
                    fontWeight = FontWeight.Medium,
                )
                lines.forEach { line ->
                    Text(
                        text = "•  $line",
                        style = COUITheme.textStyles.bodyS,
                        color = COUITheme.colorScheme.labelSecondary,
                    )
                }
            }
        }
        DialogButtonBar(
            negative = DialogButtonBarAction(stringResource(R.string.btn_cancel)) {
                if (!downloading) onDismiss()
            },
            positive = DialogButtonBarAction(
                text = stringResource(R.string.dl_download),
                recommended = true,
            ) {
                if (!downloading) onDownload()
            },
        )
    }
}
