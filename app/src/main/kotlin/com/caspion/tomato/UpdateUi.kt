package com.caspion.tomato

import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.glass.GlassDialogButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 更新工作由應用持有，關閉彈窗或切頁不取消下載。 */
internal object AppUpdateTask {
    data class State(val running: Boolean = false, val progress: Float? = null)
    val state = kotlinx.coroutines.flow.MutableStateFlow(State())
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main.immediate)
    private var task: kotlinx.coroutines.Deferred<Boolean>? = null

    fun start(ctx: Context, url: String): kotlinx.coroutines.Deferred<Boolean> {
        task?.takeIf { it.isActive }?.let { return it }
        val app = ctx.applicationContext
        state.value = State(running = true)
        return scope.async {
            val title = app.getString(R.string.notif_update_title)
            ProgressNotificationService.start(app, title)
            try {
                val file = withContext(Dispatchers.IO) {
                    var previous = -1
                    var lastUpdate = 0L
                    Updater.download(app, url) { p ->
                        val percent = p?.let { (it * 100).toInt().coerceIn(0, 100) } ?: -1
                        val now = android.os.SystemClock.elapsedRealtime()
                        if ((percent != previous && now - lastUpdate >= 150) || (percent == 100 && previous != 100)) {
                            state.value = State(true, p)
                            if (percent >= 0 && percent != previous) ProgressNotificationService.update(app, percent, title)
                            previous = percent
                            lastUpdate = now
                        }
                    }
                }
                state.value = State(true, 1f)
                Updater.install(app, file)
                true
            } catch (e: Exception) {
                false
            } finally {
                state.value = State()
                ProgressNotificationService.stop(app)
            }
        }.also { task = it }
    }
}

suspend fun performUpdateDownload(ctx: Context, url: String): Boolean =
    withContext(Dispatchers.Main.immediate) { AppUpdateTask.start(ctx, url).await() }

/** 更新資訊對話框：目前版本／最新版本／changelog／關閉＋下載進度 */
@Composable
fun UpdateInfoDialog(
    info: ReleaseInfo,
    show: Boolean,
    downloading: Boolean,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    val transfer by AppUpdateTask.state.collectAsState()
    val busy = downloading || transfer.running
    val ctx = LocalContext.current
    val hintColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val windowHeight = LocalWindowInfo.current.containerDpSize.height
    val changelogMaxHeight = (windowHeight * 0.38f).coerceIn(96.dp, 300.dp)
    val changelogScroll = rememberScrollState()
    val downloadLabel = if (busy) {
        transfer.progress?.let { stringResource(R.string.about_downloading, (it * 100).toInt()) }
            ?: stringResource(R.string.about_downloading_unknown)
    } else {
        stringResource(R.string.dl_download)
    }
    OverlayDialog(
        show = show,
        title = stringResource(R.string.about_new_version),
        onDismissRequest = onDismiss,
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = changelogMaxHeight)
                        .verticalScroll(changelogScroll),
                ) {
                    lines.forEach { line ->
                        Text(
                            text = "•  $line",
                            style = MiuixTheme.textStyles.footnote1,
                            color = hintColor,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.btn_close),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                if (busy) {
                    // 依 InstallerX 的整面填色方式；外形與載入動畫沿用官方 Miuix。
                    val progress by animateFloatAsState(
                        targetValue = transfer.progress?.coerceIn(0f, 1f) ?: 0f,
                        animationSpec = tween(300),
                        label = "UpdateProgress",
                    )
                    val tonalColors = GlassDialogButtonDefaults.buttonColors(GlassDialogButtonRole.Normal)
                    val contentColor = if (progress < 0.45f) tonalColors.contentColor else MiuixTheme.colorScheme.onPrimary
                    val fillColor = MiuixTheme.colorScheme.primary
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.weight(1f).semantics { stateDescription = downloadLabel },
                        insideMargin = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(
                            disabledColor = tonalColors.color,
                            disabledContentColor = contentColor,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = ButtonDefaults.MinHeight)
                                .drawWithContent {
                                    drawRect(color = fillColor, size = Size(size.width * progress, size.height))
                                    drawContent()
                                }
                                .padding(ButtonDefaults.InsideMargin),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InfiniteProgressIndicator(color = contentColor)
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = transfer.progress?.let { stringResource(R.string.progress_percent, (it.coerceIn(0f, 1f) * 100).toInt()) } ?: "…",
                                style = MiuixTheme.textStyles.button,
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                            )
                        }
                    }
                } else {
                    TextButton(
                        text = downloadLabel,
                        onClick = onDownload,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
