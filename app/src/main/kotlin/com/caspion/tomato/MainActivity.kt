package com.caspion.tomato

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import java.io.File
import java.util.Locale
import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 每次開 App：後端沒在跑就清掉上次留下的快取（封面、目錄快取、工作目錄）
        if (!Server.isAlive) {
            val appContext = applicationContext
            Thread { CacheCleaner.cleanAll(appContext) }.start()
        }
        setContent {
            val systemDark = Prefs.systemDark(this)
            var themeMode by remember { mutableStateOf(Prefs.themeMode(this)) }
            val dark = when (themeMode) {
                Prefs.THEME_LIGHT -> false
                Prefs.THEME_DARK -> true
                else -> systemDark
            }
            val controller = remember(dark) {
                ThemeController(
                    colorSchemeMode = if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light,
                )
            }
            LaunchedEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MiuixTheme(controller = controller) {
                TomatoApp(
                    isDark = dark,
                    onToggleDark = {
                        themeMode = if (dark) Prefs.THEME_LIGHT else Prefs.THEME_DARK
                        Prefs.setThemeMode(this, themeMode)
                    },
                )
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) Server.stop()
        super.onDestroy()
    }
}

/** 首頁狀態機 */
private sealed interface Status {
    data object Missing : Status
    data object Preparing : Status
    data object Downloading : Status
    data class Checking(val port: Int) : Status
    data object Starting : Status
    data class Running(val port: Int) : Status
    data object StartFailed : Status
    data object Failed : Status
    data object Stopped : Status
    data object DownloadFailed : Status
    data object Ready : Status
}

@Composable
private fun statusLabel(status: Status): String = when (status) {
    Status.Missing -> stringResource(R.string.status_missing)
    Status.Preparing -> stringResource(R.string.status_preparing)
    Status.Downloading -> stringResource(R.string.status_downloading)
    is Status.Checking -> stringResource(R.string.status_checking_port, status.port)
    Status.Starting -> stringResource(R.string.status_starting)
    is Status.Running -> stringResource(R.string.status_running, status.port)
    Status.StartFailed -> stringResource(R.string.status_start_failed)
    Status.Failed -> stringResource(R.string.status_failed)
    Status.Stopped -> stringResource(R.string.status_stopped)
    Status.DownloadFailed -> stringResource(R.string.status_download_failed)
    Status.Ready -> stringResource(R.string.status_ready)
}

@Composable
private fun TomatoApp(isDark: Boolean, onToggleDark: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val scope = rememberCoroutineScope()

    var portText by remember { mutableStateOf(Prefs.port(ctx).toString()) }
    var password by remember { mutableStateOf(Prefs.password(ctx)) }
    var dataDirPath by remember { mutableStateOf(Downloader.dataDir(ctx).absolutePath) }
    var busy by remember { mutableStateOf(false) }
    var status by remember {
        mutableStateOf<Status>(
            when {
                Server.isAlive -> Status.Running(Server.currentPort)
                Downloader.isValid(Downloader.binary(ctx)) -> Status.Ready
                else -> Status.Missing
            },
        )
    }
    var progress by remember { mutableStateOf<Float?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var binaryLine by remember { mutableStateOf("") }
    var hasBinary by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(Server.isAlive) }
    var showWeb by remember { mutableStateOf(false) }
    var showDownload by remember { mutableStateOf(false) }
    var webUrl by remember { mutableStateOf("") }
    var showPortDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showDataDirDialog by remember { mutableStateOf(false) }

    val portIssue = remember(portText) { Ports.validate(portText) }
    val hintColor = MiuixTheme.colorScheme.onSurfaceVariantSummary

    fun refreshInfo(): Boolean {
        val file = Downloader.binary(ctx)
        hasBinary = Downloader.isValid(file)
        binaryLine = if (hasBinary) {
            ctx.getString(R.string.binary_downloaded, fmtSize(file.length()))
        } else {
            ctx.getString(R.string.binary_missing)
        }
        return hasBinary
    }

    /** 不在跑的時候應該顯示的狀態：有本體＝待啟動，沒有＝未安裝 */
    fun restingStatus(): Status = if (hasBinary) Status.Ready else Status.Missing

    fun downloadBinary(force: Boolean) {
        if (busy) return
        scope.launch {
            busy = true
            errorText = null
            progress = null
            status = Status.Downloading
            try {
                withContext(Dispatchers.IO) {
                    Downloader.ensure(ctx, force) { done, total ->
                        progress = if (total > 0) {
                            (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        } else {
                            null
                        }
                    }
                }
                refreshInfo()
                if (Server.isAlive) {
                    // 換了新主程式：重啟後端讓新版本生效
                    status = Status.Preparing
                    Server.stop()
                    running = false
                    val port = Prefs.port(ctx)
                    val restartError = withContext(Dispatchers.IO) {
                        Server.start(ctx, port, Prefs.password(ctx), Downloader.dataDir(ctx))
                            .also { err ->
                                if (err == null) {
                                    runCatching {
                                        Api.setSavePath(
                                            "http://127.0.0.1:$port",
                                            Downloader.dataDir(ctx).absolutePath,
                                        )
                                    }
                                }
                            }
                    }
                    if (restartError != null) {
                        errorText = restartError
                        status = Status.StartFailed
                    } else {
                        running = true
                        status = Status.Running(port)
                    }
                } else {
                    status = Status.Ready
                }
            } catch (t: Throwable) {
                errorText = t.message ?: t.toString()
                status = Status.DownloadFailed
            } finally {
                progress = null
                busy = false
            }
        }
    }

    fun launchServer() {
        if (busy) return
        val issue = Ports.validate(portText)
        if (issue != null) {
            errorText = ctx.getString(issue.message)
            return
        }
        val targetPort = Ports.toInt(portText)
        val dir = File(dataDirPath)
        Prefs.setPort(ctx, targetPort)
        Prefs.setPassword(ctx, password)

        scope.launch {
            busy = true
            errorText = null
            progress = null
            try {
                status = if (hasBinary) Status.Preparing else Status.Downloading
                withContext(Dispatchers.IO) {
                    Downloader.ensure(ctx, false) { done, total ->
                        progress = if (total > 0) {
                            (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        } else {
                            null
                        }
                    }
                }
                progress = null
                refreshInfo()

                status = Status.Checking(targetPort)
                if (!withContext(Dispatchers.IO) { Ports.isFree(targetPort) }) {
                    errorText = ctx.getString(R.string.error_port_in_use, targetPort)
                    status = restingStatus()
                    return@launch
                }

                status = Status.Starting
                val error = withContext(Dispatchers.IO) {
                    Server.start(ctx, targetPort, password, dir)
                }
                if (error != null) {
                    errorText = error
                    status = Status.StartFailed
                    running = false
                } else {
                    running = true
                    // 讓下載器把小說輸出到使用者選的資料夾（快取在工作目錄）
                    withContext(Dispatchers.IO) {
                        runCatching {
                            Api.setSavePath("http://127.0.0.1:$targetPort", dir.absolutePath)
                        }
                    }
                    status = Status.Running(targetPort)
                    webUrl = "http://127.0.0.1:$targetPort/"
                    showWeb = true
                }
            } catch (t: Throwable) {
                progress = null
                errorText = t.message ?: t.toString()
                status = Status.Failed
            } finally {
                busy = false
            }
        }
    }

    fun stopServer() {
        Server.stop()
        running = false
        refreshInfo()
        status = restingStatus()
    }

    fun openWeb() {
        webUrl = "http://127.0.0.1:${Server.currentPort}/"
        showWeb = true
    }

    LaunchedEffect(Unit) {
        refreshInfo()
        status = when {
            Server.isAlive -> Status.Running(Server.currentPort)
            hasBinary -> Status.Ready
            else -> Status.Missing
        }
    }

    if (showDownload) {
        BackHandler { showDownload = false }
        DownloadScreen(
            onBack = {
                showDownload = false
                running = Server.isAlive
                refreshInfo()
                status = if (Server.isAlive) {
                    Status.Running(Server.currentPort)
                } else {
                    restingStatus()
                }
            },
        )
        return
    }

    if (showWeb) {
        BackHandler { showWeb = false }
        WebScreen(
            url = webUrl,
            onBack = { showWeb = false },
            onStop = {
                stopServer()
                showWeb = false
            },
        )
        return
    }

    Scaffold { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 36.dp),
            ) {
                // 大標題 + 深/淺色切換
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 8.dp, top = 16.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MiuixTheme.textStyles.title1,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.header_subtitle),
                                style = MiuixTheme.textStyles.footnote1,
                                color = hintColor,
                            )
                        }
                        ThemeToggle(
                            dark = isDark,
                            description = stringResource(
                                if (isDark) R.string.theme_dark_desc else R.string.theme_light_desc,
                            ),
                            onClick = onToggleDark,
                        )
                    }
                }

                item { SmallTitle(stringResource(R.string.section_status)) }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(statusLabel(status), style = MiuixTheme.textStyles.headline2)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = binaryLine,
                            style = MiuixTheme.textStyles.footnote1,
                            color = hintColor,
                        )
                        if (busy || progress != null) {
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                progress = progress,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = progress?.let {
                                    stringResource(R.string.progress_percent, (it * 100).toInt())
                                } ?: stringResource(R.string.progress_working),
                                style = MiuixTheme.textStyles.footnote2,
                                color = hintColor,
                            )
                        }
                    }
                }

                item { SmallTitle(stringResource(R.string.section_connection)) }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        BasicComponent(
                            title = stringResource(R.string.row_port),
                            summary = stringResource(R.string.row_port_value, portText),
                            onClick = { showPortDialog = true },
                            endActions = { Chevron() },
                        )
                        BasicComponent(
                            title = stringResource(R.string.row_password),
                            summary = if (password.isEmpty()) {
                                stringResource(R.string.password_unset)
                            } else {
                                stringResource(R.string.password_set)
                            },
                            onClick = { showPasswordDialog = true },
                            endActions = { Chevron() },
                        )
                        BasicComponent(
                            title = stringResource(R.string.row_data_dir),
                            summary = dataDirPath,
                            onClick = { showDataDirDialog = true },
                            endActions = { Chevron() },
                        )
                    }
                }

                item { SmallTitle(stringResource(R.string.section_actions)) }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Button(
                            onClick = {
                                if (running) openWeb() else launchServer()
                            },
                            enabled = !busy && portIssue == null,
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                if (running) {
                                    stringResource(R.string.btn_open)
                                } else {
                                    stringResource(R.string.btn_start)
                                },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { stopServer() },
                            enabled = running && !busy,
                            colors = ButtonDefaults.buttonColors(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.btn_stop))
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { downloadBinary(hasBinary) },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.btn_update_backend))
                        }
                    }
                }

                // 獨立入口：搜尋下載
                item { SmallTitle(stringResource(R.string.section_download)) }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        ArrowPreference(
                            title = stringResource(R.string.dl_entry),
                            summary = stringResource(R.string.dl_entry_summary),
                            onClick = { showDownload = true },
                        )
                    }
                }

                val currentError = errorText
                if (currentError != null) {
                    item { SmallTitle(stringResource(R.string.section_error)) }
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = currentError,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.error,
                                fontFamily = FontFamily.Monospace,
                            )
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                text = stringResource(R.string.btn_retry),
                                onClick = { launchServer() },
                                enabled = !busy,
                            )
                        }
                    }
                }

                item { SmallTitle(stringResource(R.string.section_language)) }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        insideMargin = PaddingValues(0.dp),
                    ) {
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
                                val tag = when (index) {
                                    1 -> "zh-CN"
                                    2 -> "zh-TW"
                                    3 -> "en"
                                    else -> ""
                                }
                                Prefs.setLang(ctx, tag)
                                activity?.recreate()
                            },
                        )
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.footer_text),
                            style = MiuixTheme.textStyles.footnote2,
                            color = hintColor,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = appVersion(ctx),
                            style = MiuixTheme.textStyles.footnote2,
                            color = hintColor,
                        )
                    }
                }
            }

            PortDialog(
                show = showPortDialog,
                initial = portText,
                onDismiss = { showPortDialog = false },
                onSave = { value ->
                    portText = value.toString()
                    Prefs.setPort(ctx, value)
                    showPortDialog = false
                },
            )

            PasswordDialog(
                show = showPasswordDialog,
                initial = password,
                onDismiss = { showPasswordDialog = false },
                onSave = { value ->
                    password = value
                    Prefs.setPassword(ctx, value)
                    showPasswordDialog = false
                },
            )

            DataDirDialog(
                show = showDataDirDialog,
                initial = dataDirPath,
                onDismiss = { showDataDirDialog = false },
                onSave = { path ->
                    dataDirPath = path
                    Prefs.setDataDirPath(ctx, path)
                    showDataDirDialog = false
                    if (running) stopServer()
                },
            )
        }
    }
}

/** 列尾那個「>」箭頭 */
@Composable
private fun Chevron() {
    Symbol(
        symbol = MiuixIcons.Symbol.ChevronForward,
        contentDescription = null,
        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier.size(16.dp),
    )
}

/** 深/淺色切換：淺色畫太陽、深色畫月亮（簡筆線稿） */
@Composable
private fun ThemeToggle(dark: Boolean, description: String, onClick: () -> Unit) {
    val color = MiuixTheme.colorScheme.onBackground
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            val dp = size.minDimension / 24f
            val c = center
            val radius = 4.4f * dp
            val strokeWidth = 1.6f * dp
            if (!dark) {
                drawCircle(
                    color = color,
                    radius = radius,
                    center = c,
                    style = Stroke(width = strokeWidth),
                )
                repeat(8) { index ->
                    val angle = index * PI.toFloat() / 4f
                    val inner = radius + 2.6f * dp
                    val outer = radius + 5.4f * dp
                    val start = Offset(
                        c.x + cos(angle) * inner,
                        c.y + sin(angle) * inner,
                    )
                    val end = Offset(
                        c.x + cos(angle) * outer,
                        c.y + sin(angle) * outer,
                    )
                    drawLine(
                        color = color,
                        start = start,
                        end = end,
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                }
            } else {
                val outerCircle = Path().apply {
                    addOval(
                        Rect(
                            c.x - 6.0f * dp,
                            c.y - 6.0f * dp,
                            c.x + 6.0f * dp,
                            c.y + 6.0f * dp,
                        ),
                    )
                }
                val biteCenterX = c.x + 3.6f * dp
                val biteCenterY = c.y - 2.6f * dp
                val biteRadius = 5.5f * dp
                val bite = Path().apply {
                    addOval(
                        Rect(
                            biteCenterX - biteRadius,
                            biteCenterY - biteRadius,
                            biteCenterX + biteRadius,
                            biteCenterY + biteRadius,
                        ),
                    )
                }
                val moon = Path().apply { op(outerCircle, bite, PathOperation.Difference) }
                drawPath(moon, color)
            }
        }
    }
}

@Composable
private fun PortDialog(
    show: Boolean,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }

    LaunchedEffect(show, initial) {
        if (show) draft = initial
    }

    val issue = Ports.validate(draft)
    val issueLabel = issue?.let { stringResource(it.message) }

    OverlayDialog(
        show = show,
        title = stringResource(R.string.dialog_port_title),
        summary = stringResource(R.string.dialog_port_summary),
        onDismissRequest = onDismiss,
        renderInRootScaffold = false,
    ) {
        Column {
            TextField(
                value = draft,
                onValueChange = { input ->
                    draft = input.filter { it in '0'..'9' }.take(5)
                },
                label = stringResource(R.string.dialog_port_label),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            if (issueLabel != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = issueLabel,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.btn_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { onSave(Ports.toInt(draft)) },
                    enabled = issue == null,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.btn_save))
                }
            }
        }
    }
}

@Composable
private fun PasswordDialog(
    show: Boolean,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }

    LaunchedEffect(show, initial) {
        if (show) draft = initial
    }

    OverlayDialog(
        show = show,
        title = stringResource(R.string.dialog_password_title),
        summary = stringResource(R.string.dialog_password_summary),
        onDismissRequest = onDismiss,
        renderInRootScaffold = false,
    ) {
        Column {
            TextField(
                value = draft,
                onValueChange = { draft = it },
                label = stringResource(R.string.dialog_password_label),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.dialog_password_hint),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.btn_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { onSave(draft) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.btn_save))
                }
            }
        }
    }
}

@Composable
private fun DataDirDialog(
    show: Boolean,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val ctx = LocalContext.current
    var draft by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    var needGrant by remember { mutableStateOf(false) }

    LaunchedEffect(show, initial) {
        if (show) {
            draft = initial
            error = null
            needGrant = false
        }
    }

    fun check(): Boolean {
        val path = draft.trim()
        return when {
            !path.startsWith("/") -> {
                error = ctx.getString(R.string.dialog_data_error_abs)
                needGrant = false
                false
            }
            !Downloader.ensureWritable(File(path)) -> {
                error = ctx.getString(R.string.dialog_data_error_write)
                needGrant = !hasAllFilesAccess()
                false
            }
            else -> {
                error = null
                needGrant = false
                true
            }
        }
    }

    OverlayDialog(
        show = show,
        title = stringResource(R.string.dialog_data_title),
        summary = stringResource(R.string.dialog_data_summary),
        onDismissRequest = onDismiss,
        renderInRootScaffold = false,
    ) {
        Column {
            TextField(
                value = draft,
                onValueChange = { draft = it },
                label = stringResource(R.string.dialog_data_label),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.dialog_data_hint),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (!hasAllFilesAccess()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.dialog_data_permission_note),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            val message = error
            if (message != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            if (needGrant) {
                TextButton(
                    text = stringResource(R.string.btn_grant),
                    onClick = { openAllFilesSettings(ctx) },
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.btn_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (check()) onSave(draft.trim())
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.btn_save))
                }
            }
        }
    }
}

@Composable
private fun WebScreen(url: String, onBack: () -> Unit, onStop: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.web_title),
                subtitle = url,
                expandable = false,
                navigationIcon = {
                    TextButton(text = stringResource(R.string.web_back), onClick = onBack)
                },
                actions = {
                    TextButton(text = stringResource(R.string.web_stop_service), onClick = onStop)
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, pageUrl: String?) {
                                loading = false
                            }
                        }
                        loadUrl(url)
                    }
                },
                onRelease = { view ->
                    runCatching {
                        view.stopLoading()
                        view.destroy()
                    }
                },
            )
            if (loading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    progress = null,
                )
            }
        }
    }
}

private fun hasAllFilesAccess(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

private fun openAllFilesSettings(ctx: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching {
            ctx.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:${ctx.packageName}"),
                ),
            )
        }
    }
}

private fun fmtSize(bytes: Long): String = when {
    bytes >= 1L shl 30 -> String.format(Locale.US, "%.1f GB", bytes / 1073741824.0)
    bytes >= 1L shl 20 -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
    bytes >= 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private fun appVersion(ctx: Context): String = runCatching {
    @Suppress("DEPRECATION")
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty()
}.getOrDefault("")
