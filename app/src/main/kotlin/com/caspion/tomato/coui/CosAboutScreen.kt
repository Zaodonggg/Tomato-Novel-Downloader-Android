package com.caspion.tomato.coui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import com.caspion.tomato.AppUpdateTask
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.AppInfoPreference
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
    val updateTransfer by AppUpdateTask.state.collectAsState()
    val progress = updateTransfer.progress
    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showSponsorDialog by remember { mutableStateOf(false) }
    var lastRelease by remember { mutableStateOf<ReleaseInfo?>(null) }

    fun checkUpdate(showDialog: Boolean) {
        if (checking) return
        scope.launch {
            checking = true
            statusLine = runCatching {
                val info = withContext(Dispatchers.IO) { Updater.latest(channel) }
                release = info
                if (info != null) {
                    lastRelease = info
                }
                val newer = info != null && isNewerRelease(
                    info.code, info.tag, AppInfo.versionCode(ctx), AppInfo.version(ctx),
                )
                if (showDialog && newer) {
                    showUpdateDialog = true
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

    fun directUpdate(forceDownload: Boolean = false) {
        if (downloading) return
        scope.launch {
            downloading = true
            statusLine = null
            try {
                val info = if (forceDownload) release else withContext(Dispatchers.IO) { Updater.latest(channel) }
                release = info
                if (info == null) {
                    statusLine = ctx.getString(R.string.about_no_release)
                    return@launch
                }
                lastRelease = info
                val newer = isNewerRelease(info.code, info.tag, AppInfo.versionCode(ctx), AppInfo.version(ctx))
                if (!forceDownload && !newer) {
                    statusLine = ctx.getString(R.string.about_up_to_date)
                    return@launch
                }
                val url = info.apkUrl
                if (url.isNullOrBlank()) {
                    statusLine = ctx.getString(R.string.about_no_release)
                    return@launch
                }
                val ok = performUpdateDownload(ctx, url)
                statusLine = ctx.getString(if (ok) R.string.about_install_started else R.string.about_install_failed)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                statusLine = ctx.getString(R.string.about_check_failed)
            } finally {
                downloading = false
            }
        }
    }

    LaunchedEffect(Unit) { checkUpdate(false) }

    CouiPage(
        title = stringResource(R.string.tab_about),
        topBarStyle = CouiTopBarStyle.Large,
        wide = isWideWindow(),
        overlays = {
            val dialogInfo = release ?: lastRelease
            CosUpdateInfoDialog(
                show = showUpdateDialog && dialogInfo != null,
                info = dialogInfo,
                downloading = downloading,
                onDismiss = { showUpdateDialog = false },
                onDownload = {
                    val target = dialogInfo
                    if (!downloading && target != null) {
                        if (!AppUpdateTask.state.value.running) directUpdate(forceDownload = true)
                    }
                },
            )
            CosSponsorDialog(
                show = showSponsorDialog,
                onDismiss = { showSponsorDialog = false },
            )
        },
    ) {
        item(key = "app_header") {
            AppInfoPreference(
                appName = stringResource(R.string.app_name),
                appVersion = AppInfo.version(ctx),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp),
                icon = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(COUITheme.colorScheme.cardBackground),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.mipmap.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                },
            )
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
                                release = null
                                statusLine = null
                            },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.about_check_update),
                            summary = when {
                                checking -> stringResource(R.string.about_checking)
                                statusLine != null -> statusLine
                                else -> stringResource(R.string.about_check_update_summary)
                            },
                            onClick = { checkUpdate(showDialog = true) },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.about_direct_update),
                            summary = when {
                                downloading -> progress?.let {
                                    stringResource(R.string.about_downloading, (it * 100).toInt())
                                } ?: stringResource(R.string.about_downloading, 0)
                                else -> stringResource(R.string.about_direct_update_summary)
                            },
                            onClick = { directUpdate(forceDownload = false) },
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
                                    modifier = Modifier.size(36.dp).clip(CircleShape),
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
                                    modifier = Modifier.size(36.dp).clip(CircleShape),
                                    contentScale = ContentScale.Crop,
                                )
                            },
                            onClick = { openUrl(ctx, AppInfo.COOLAPK_URL) },
                        )
                    }
                }
            }
        }

        item(key = "sponsor") {
            PreferenceCategory(title = stringResource(R.string.section_sponsor))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.about_sponsor),
                            summary = stringResource(R.string.about_sponsor_summary),
                            onClick = { showSponsorDialog = true },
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

        item(key = "bottom_bar_clearance") {
            Spacer(Modifier.height(72.dp))
        }
    }
}

@Composable
fun CosUpdateInfoDialog(
    show: Boolean,
    info: ReleaseInfo?,
    downloading: Boolean,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    val transfer by AppUpdateTask.state.collectAsState()
    val busy = downloading || transfer.running
    val ctx = LocalContext.current
    OverlayDialog(
        show = show,
        title = stringResource(R.string.about_new_version),
        onDismissRequest = onDismiss,
        customContent = {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.about_current_version, AppInfo.version(ctx)),
                    style = COUITheme.textStyles.bodyM,
                    color = COUITheme.colorScheme.labelPrimary,
                )
                Text(
                    text = stringResource(R.string.about_latest_version, info?.tag.orEmpty()),
                    style = COUITheme.textStyles.bodyM,
                    color = COUITheme.colorScheme.labelPrimary,
                )
                val lines = changelogLines(info?.body.orEmpty())
                if (lines.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.about_changelog),
                        style = COUITheme.textStyles.bodyM,
                        color = COUITheme.colorScheme.labelPrimary,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(2.dp))
                    lines.forEach { line ->
                        Text(
                            text = "•  $line",
                            style = COUITheme.textStyles.bodyS,
                            color = COUITheme.colorScheme.labelSecondary,
                        )
                    }
                }
            }
        },
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            io.github.suqi8.coui.kmp.basic.TextButton(
                text = stringResource(R.string.btn_close),
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            io.github.suqi8.coui.kmp.basic.InstallLoadProgress(
                text = if (busy) transfer.progress?.let {
                    stringResource(R.string.progress_percent, (it.coerceIn(0f, 1f) * 100).toInt())
                } ?: stringResource(R.string.about_downloading_unknown) else stringResource(R.string.dl_download),
                onClick = { if (!busy) onDownload() },
                modifier = Modifier.weight(1f),
                state = if (busy) io.github.suqi8.coui.kmp.basic.InstallLoadState.Loading else io.github.suqi8.coui.kmp.basic.InstallLoadState.Idle,
                progress = transfer.progress?.coerceIn(0f, 1f) ?: 0f,
                enabled = busy || !info?.apkUrl.isNullOrBlank(),
                style = io.github.suqi8.coui.kmp.basic.InstallLoadStyle.Large,
            )
        }
    }
}

@Composable
fun CosSponsorDialog(
    show: Boolean,
    onDismiss: () -> Unit,
) {
    OverlayDialog(
        show = show,
        title = stringResource(R.string.about_sponsor_dialog_title),
        onDismissRequest = onDismiss,
        customContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(R.drawable.sponsor_qr),
                    contentDescription = stringResource(R.string.about_sponsor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.FillWidth,
                )
            }
        },
    ) {
        DialogButtonBar(
            negative = null,
            positive = DialogButtonBarAction(
                text = stringResource(R.string.btn_close),
                recommended = true,
            ) {
                onDismiss()
            },
        )
    }
}
