package com.caspion.tomato

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 下載並安裝更新（含實況通知）；回傳是否成功 */
suspend fun performUpdateDownload(
    ctx: Context,
    url: String,
    onProgress: (Float?) -> Unit = {},
): Boolean {
    val title = ctx.getString(R.string.notif_update_title)
    ProgressNotificationService.start(ctx, title)
    return try {
        val file = withContext(Dispatchers.IO) {
            Updater.download(ctx, url) { p ->
                onProgress(p)
                p?.let { ProgressNotificationService.update(ctx, (it * 100).toInt(), title) }
            }
        }
        Updater.install(ctx, file)
        true
    } catch (t: Throwable) {
        Logger.e("update download failed", t)
        false
    } finally {
        ProgressNotificationService.stop(ctx)
    }
}

/** 更新資訊對話框：目前版本／最新版本／changelog／取消＋Download */
@Composable
fun UpdateInfoDialog(
    info: ReleaseInfo,
    downloading: Boolean,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    val ctx = LocalContext.current
    val hintColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    OverlayDialog(
        show = true,
        title = stringResource(R.string.about_new_version),
        onDismissRequest = { if (!downloading) onDismiss() },
        renderInRootScaffold = true,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.about_current_version, AppInfo.version(ctx)),
                style = MiuixTheme.textStyles.body2,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.about_latest_version, info.tag),
                style = MiuixTheme.textStyles.body2,
            )
            val lines = changelogLines(info.body)
            if (lines.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.about_changelog),
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(6.dp))
                lines.forEach { line ->
                    Text(
                        text = "•  $line",
                        style = MiuixTheme.textStyles.footnote1,
                        color = hintColor,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.btn_cancel),
                    onClick = { if (!downloading) onDismiss() },
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { if (!downloading) onDownload() },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.dl_download))
                }
            }
        }
    }
}
