package com.caspion.tomato

import android.content.Context
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.RectangleShape
import com.kyant.backdrop.backdrops.layerBackdrop as kyantLayerBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop as couiLayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.derivedStateOf
import top.yukonga.miuix.kmp.nav.core.NavController
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Home
import top.yukonga.miuix.kmp.icon.symbol.HomeFill
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.SettingsFill
import top.yukonga.miuix.kmp.symbol.toImageVector
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Settings as CouiSettings
import io.github.suqi8.coui.kmp.icon.extended.SettingsFill as CouiSettingsFill
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import com.caspion.tomato.liquid.LiquidBottomTabs
import com.caspion.tomato.liquid.LiquidBottomTab

class MainActivity : ComponentActivity() {
    private val onboarding by lazy { getSharedPreferences("first_launch", MODE_PRIVATE) }
    private var permissionsReady by mutableStateOf(false)
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { nextPermission() }
    private val specialPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { nextPermission() }

    private fun nextPermission() {
        val pkg = android.net.Uri.parse("package:$packageName")
        while (true) {
            val step = onboarding.getInt("next", 0)
            if (step >= 3) {
                permissionsReady = true
                return
            }
            onboarding.edit().putInt("next", step + 1).apply()
            try {
                when (step) {
                    0 -> if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                        android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        return
                    }
                    1 -> if (!android.os.Environment.isExternalStorageManager()) {
                        specialPermission.launch(android.content.Intent(
                            android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkg))
                        return
                    }
                    2 -> if (!packageManager.canRequestPackageInstalls()) {
                        specialPermission.launch(android.content.Intent(
                            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, pkg))
                        return
                    }
                }
            } catch (_: android.content.ActivityNotFoundException) {
                // 某些系統沒有對應的個別授權頁。
            } catch (_: SecurityException) {
                // 系統管理政策可能禁止變更此項。
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState?.getBoolean("permissionsPending") != true) nextPermission()
        // 每次開 App：後端沒在跑就清掉上次留下的快取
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
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MiuixTheme.colorScheme.surface),
                ) {
                if (permissionsReady) TomatoApp(
                    isDark = dark,
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        themeMode = mode
                        Prefs.setThemeMode(this@MainActivity, mode)
                    },
                    onToggleDark = {
                        themeMode = if (dark) Prefs.THEME_LIGHT else Prefs.THEME_DARK
                        Prefs.setThemeMode(this@MainActivity, themeMode)
                    },
                )
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("permissionsPending", !permissionsReady)
        super.onSaveInstanceState(outState)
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

private enum class Tab { Home, Downloader, About }

@kotlinx.serialization.Serializable
private sealed interface Route : NavKey {
    @kotlinx.serialization.Serializable
    data object Root : Route

    @kotlinx.serialization.Serializable
    data object Theme : Route

    @kotlinx.serialization.Serializable
    data object History : Route
}

@Composable
private fun TomatoApp(
    isDark: Boolean,
    themeMode: Int,
    onThemeModeChange: (Int) -> Unit,
    onToggleDark: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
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
    var binaryUpdate by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(Server.isAlive) }
    val backendState by Server.state.collectAsState()
    var showWeb by remember { mutableStateOf(false) }
    var webUrl by remember { mutableStateOf("") }
    var barStyle by rememberSaveable { mutableStateOf(Prefs.barStyle(ctx).coerceAtMost(3)) }
    var liquidBar by rememberSaveable { mutableStateOf(Prefs.liquidBar(ctx)) }
    var predictiveBack by rememberSaveable { mutableStateOf(Prefs.predictiveBack(ctx)) }
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            val path = treeUriToPath(ctx, uri)
            if (path != null && Downloader.ensureWritable(File(path))) {
                dataDirPath = path
                Prefs.setDataDirPath(ctx, path)
                if (Server.isAlive) {
                    Server.stop()
                    running = false
                }
                errorText = null
            } else {
                errorText = ctx.getString(R.string.dialog_data_error_write)
            }
        }
    }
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

    fun restingStatus(): Status = if (hasBinary) Status.Ready else Status.Missing

    // 後端可能由下載器分頁自動啟動；首頁只同步狀態，不自動開啟 WebView。
    LaunchedEffect(backendState, busy) {
        if (busy) return@LaunchedEffect
        when {
            backendState.starting -> {
                running = false
                if (status !is Status.Downloading && status !is Status.Preparing && status !is Status.Checking) {
                    status = Status.Starting
                }
            }
            backendState.alive && backendState.port > 0 -> {
                running = true
                status = Status.Running(backendState.port)
                errorText = null
                refreshInfo()
            }
            else -> {
                if (running || status is Status.Running || status is Status.Starting) {
                    running = false
                    status = restingStatus()
                }
                backendState.error?.let { message ->
                    if (errorText == null) errorText = message
                }
            }
        }
    }

    fun downloadBinary(force: Boolean) {
        if (busy) return
        scope.launch {
            busy = true
            errorText = null
            progress = null
            status = Status.Downloading
            val updateTitle = ctx.getString(R.string.notif_update_title)
            ProgressNotificationService.start(ctx, updateTitle)
            try {
                withContext(Dispatchers.IO) {
                    Downloader.ensure(ctx, force) { done, total ->
                        progress = if (total > 0) {
                            (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        } else {
                            null
                        }
                        val pct = if (total > 0) (done * 100 / total).toInt() else 0
                        ProgressNotificationService.update(ctx, pct, updateTitle)
                    }
                }
                refreshInfo()
                binaryUpdate = null
                if (Server.isAlive) {
                    // 換了新主程式：重啟後端讓新版本生效
                    status = Status.Preparing
                    Server.stop()
                    running = false
                    val port = Prefs.port(ctx)
                    val restartError = withContext(Dispatchers.IO) {
                        Server.start(ctx, port, Prefs.password(ctx), Downloader.privateDir(ctx))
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
                ProgressNotificationService.stop(ctx)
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
                val startTitle = ctx.getString(R.string.notif_update_title)
                if (!hasBinary) ProgressNotificationService.start(ctx, startTitle)
                withContext(Dispatchers.IO) {
                    Downloader.ensure(ctx, false) { done, total ->
                        progress = if (total > 0) {
                            (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        } else {
                            null
                        }
                        val pct = if (total > 0) (done * 100 / total).toInt() else 0
                        ProgressNotificationService.update(ctx, pct, startTitle)
                    }
                }
                progress = null
                refreshInfo()

                status = Status.Checking(targetPort)
                // 若下載器分頁正在自動啟動，直接等待同一把啟動鎖，不把正在啟動的端口誤判為佔用。
                if (!Server.isAlive && !Server.isStarting &&
                    !withContext(Dispatchers.IO) { Ports.isFree(targetPort) }
                ) {
                    errorText = ctx.getString(R.string.error_port_in_use, targetPort)
                    status = restingStatus()
                    return@launch
                }

                status = Status.Starting
                val error = withContext(Dispatchers.IO) {
                    Server.ensureStarted(ctx, targetPort, password, Downloader.privateDir(ctx))
                }
                if (error != null) {
                    errorText = error
                    status = Status.StartFailed
                    running = false
                } else {
                    val actualPort = Server.currentPort.takeIf { it > 0 } ?: targetPort
                    running = true
                    // 讓下載器把小說輸出到使用者選的資料夾（快取在工作目錄）
                    withContext(Dispatchers.IO) {
                        runCatching {
                            Api.setSavePath("http://127.0.0.1:$actualPort", dir.absolutePath)
                        }
                    }
                    status = Status.Running(actualPort)
                    webUrl = "http://127.0.0.1:$actualPort/"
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
        // 檢查上游主程式是否有新版
        val latest = withContext(Dispatchers.IO) {
            runCatching { Downloader.latestTag() }.getOrNull()
        }
        if (latest != null) {
            val installed = Prefs.binaryTag(ctx)
            when {
                installed.isEmpty() -> if (hasBinary) Prefs.setBinaryTag(ctx, latest)
                installed != latest -> binaryUpdate = latest
            }
        }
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

    val pagerState = rememberPagerState(initialPage = tab.ordinal) { Tab.entries.size }
    var tabNavigation by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var tabIntent by remember { mutableStateOf(0) }
    LaunchedEffect(pagerState) {
        snapshotFlow { Triple(pagerState.currentPage, pagerState.isScrollInProgress, tabNavigation?.isActive == true) }
            .collect { (page, scrolling, navigating) ->
                if (!scrolling && !navigating) {
                    Tab.entries.getOrNull(page)?.let { tab = it }
                }
            }
    }

    fun selectTab(next: Tab) {
        if (tab == next && pagerState.currentPage == next.ordinal && !pagerState.isScrollInProgress) return
        val intent = ++tabIntent
        tabNavigation?.cancel()
        tab = next
        tabNavigation = scope.launch {
            try {
                // 使用者指定保留平滑切頁；快速點選只保留最新意圖。
                pagerState.animateScrollToPage(next.ordinal)
            } finally {
                if (tabIntent == intent) tabNavigation = null
            }
        }
    }

    // 用 Miuix 官方導航（miuix-nav）：預測返回、前一頁預覽、轉場都由它處理
    val backStack = rememberNavBackStack<Route>(Route.Root)
    val navController = remember(backStack) { NavController(backStack) }
    val onTheme by remember {
        derivedStateOf { navController.backStack.lastOrNull() is Route.Theme }
    }
    val onSubPage by remember {
        derivedStateOf { navController.backStack.lastOrNull() !is Route.Root }
    }

    // 真正選中下載器分頁時才自動啟動後端；預載頁與首頁→設定都不會觸發。
    LaunchedEffect(tab, onSubPage) {
        if (tab == Tab.Downloader && !onSubPage) {
            withContext(Dispatchers.IO) {
                Server.ensureStarted(
                    ctx,
                    Prefs.port(ctx),
                    Prefs.password(ctx),
                    Downloader.privateDir(ctx),
                )
            }
        }
    }

    // 一律用 Miuix 預設的水平轉場（從右進、向右退）；只有「無動畫」才換掉
    // 文檔建議：目標已在堆疊中就不要重複 push，避免 duplicate contentKey
    fun pushOnce(route: Route) {
        if (navController.backStack.none { it == route }) navController.push(route)
    }
    val navTransition = if (!predictiveBack) {
        NavTransitions.None
    } else {
        NavTransitions.MiuixDefault
    }

    val backdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val liquidBackdrop = com.kyant.backdrop.backdrops.rememberLayerBackdrop()

    val bottomBarContent: @Composable (io.github.suqi8.coui.kmp.blur.Backdrop?) -> Unit = { cosBackdrop ->
        // Miuix 底栏全部使用 rc08 组件库官方图标；COUI 仅设置图标使用 2.3.0 官方 Settings / SettingsFill。
        val miuixOff = listOf(
            MiuixIcons.Symbol.Home.toImageVector(),
            MiuixIcons.Symbol.Download.toImageVector(),
            MiuixIcons.Symbol.Settings.toImageVector(),
        )
        val miuixOn = listOf(
            MiuixIcons.Symbol.HomeFill.toImageVector(),
            MiuixIcons.Symbol.Download.toImageVector(),
            MiuixIcons.Symbol.SettingsFill.toImageVector(),
        )
        // COUI 的主页、下载保留用户提供的原始图标；设置图标改用组件库新版。
        val couiOff = listOf(NavIconsOriginal.couiHomeOff, NavIconsOriginal.couiDownloadOff, COUIIcons.CouiSettings)
        val couiOn = listOf(NavIconsOriginal.couiHomeOn, NavIconsOriginal.couiDownloadOn, COUIIcons.CouiSettingsFill)
        val offIcons = if (barStyle == 3) couiOff else miuixOff
        val onIcons = if (barStyle == 3) couiOn else miuixOn
        val labels = listOf(
            stringResource(R.string.tab_home),
            stringResource(R.string.tab_downloader),
            stringResource(R.string.tab_about),
        )
        // COUI 17 浮動膠囊底欄：由組件內部彈簧控制 visible，不套外層 AnimatedVisibility 以保持膠囊陰影完整；
        // LocalMaterialBackdrop 僅在底欄外層提供，絕不可包到 Scaffold/content 內以免自採樣造成 RenderNode 遞迴閃退
        if (!liquidBar && barStyle == 3) {
            val materialProvider = com.caspion.tomato.coui.rememberMaterialBackdropProvider(cosBackdrop)
            androidx.compose.runtime.CompositionLocalProvider(
                io.github.suqi8.coui.kmp.effect.LocalMaterialBackdrop provides materialProvider,
            ) {
                io.github.suqi8.coui.kmp.basic.FloatingNavigationBar(
                    visible = !onSubPage,
                    materialEffect = true,
                ) {
                    Tab.entries.forEachIndexed { index, item ->
                        val isSelected = tab == item
                        io.github.suqi8.coui.kmp.basic.FloatingNavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                selectTab(item)
                            },
                            icon = if (isSelected) onIcons[index] else offIcons[index],
                            label = labels[index],
                            colors = io.github.suqi8.coui.kmp.basic.FloatingNavigationBarDefaults.itemColors(
                                selectedColor = io.github.suqi8.coui.kmp.theme.COUITheme.colorScheme.labelPrimary,
                                unselectedColor = io.github.suqi8.coui.kmp.theme.COUITheme.colorScheme.labelSecondary,
                            ),
                        )
                    }
                }
            }
        } else {
            androidx.compose.animation.AnimatedVisibility(
                visible = !onSubPage,
                enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it },
                exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { it },
            ) {
                androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxWidth()) {
                    if (liquidBar) {
                        LiquidBottomTabs(
                            selectedTabIndex = { tab.ordinal },
                            onTabSelected = { index ->
                                selectTab(Tab.entries[index])
                            },
                            backdrop = liquidBackdrop,
                            tabsCount = Tab.entries.size,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 36.dp, end = 36.dp, top = 8.dp, bottom = 16.dp),
                        ) {
                            Tab.entries.forEachIndexed { index, item ->
                                val isSelected = tab == item
                                LiquidBottomTab(onClick = {
                                    selectTab(item)
                                }) {
                                    val contentColor = if (isDark) Color.White else Color.Black
                                    top.yukonga.miuix.kmp.basic.Icon(
                                        imageVector = if (isSelected) onIcons[index] else offIcons[index],
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Text(
                                        text = labels[index],
                                        style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp),
                                        color = contentColor,
                                    )
                                }
                            }
                        }
                    } else when (barStyle) {
                        // 0 預設：不透明標準底欄
                        0 -> NavigationBar {
                            Tab.entries.forEachIndexed { index, item ->
                                val isSelected = tab == item
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = {
                                        selectTab(item)
                                    },
                                    icon = if (isSelected) onIcons[index] else offIcons[index],
                                    label = labels[index],
                                )
                            }
                        }

                        // 1 OS3：半透明 + 背景模糊
                        1 -> NavigationBar(
                            color = Color.Transparent,
                            modifier = Modifier.textureBlur(backdrop, RectangleShape),
                        ) {
                            Tab.entries.forEachIndexed { index, item ->
                                val isSelected = tab == item
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = {
                                        selectTab(item)
                                    },
                                    icon = if (isSelected) onIcons[index] else offIcons[index],
                                    label = labels[index],
                                )
                            }
                        }

                        // 2 OS4：Miuix 玻璃底欄
                        else -> GlassNavigationBar(
                            modifier = Modifier.padding(horizontal = 48.dp),
                            items = Tab.entries.mapIndexed { index, item ->
                                GlassNavigationItem(
                                    icon = if (tab == item) onIcons[index] else offIcons[index],
                                    label = labels[index],
                                )
                            },
                            selectedIndex = tab.ordinal,
                            onSelect = { index ->
                                selectTab(Tab.entries[index])
                            },
                            selectedColor = MiuixTheme.colorScheme.onBackground,
                            unselectedColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            backdrop = backdrop,
                        )
                    }
                }
            }
        }
    }

    val scaffoldBody: @Composable (PaddingValues, io.github.suqi8.coui.kmp.blur.LayerBackdrop?) -> Unit = { padding, cosBackdrop ->
        AutoUpdateDialog(ctx, isCos = barStyle == 3)
        SponsorLaunchDialog(ctx, isCos = barStyle == 3)
        val glassBar = true
        val topInset = padding.calculateTopPadding()
        val bottomInset = padding.calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    when {
                        liquidBar -> Modifier
                            .kyantLayerBackdrop(liquidBackdrop)
                            .background(MiuixTheme.colorScheme.surface)
                        barStyle == 3 && cosBackdrop != null -> Modifier.couiLayerBackdrop(cosBackdrop)
                        else -> Modifier.layerBackdrop(backdrop)
                    },
                ),
        ) {
            val pageContent: @Composable (Int) -> Unit = { page ->
                when (page) {
                    1 -> if (barStyle == 3) {
                        com.caspion.tomato.coui.CosTheme {
                            com.caspion.tomato.coui.CosDownloaderScreen(
                                onOpenHistory = { pushOnce(Route.History) },
                            )
                        }
                    } else {
                    DownloaderTab(
                        topPadding = topInset,
                        bottomPadding = if (glassBar) 132.dp else bottomInset,
                        barStyle = barStyle,
                        onOpenHistory = { pushOnce(Route.History) },
                    )
                    }

                    2 -> if (barStyle == 3) {
                        com.caspion.tomato.coui.CosTheme {
                            com.caspion.tomato.coui.CosAboutScreen(
                                onOpenTheme = { pushOnce(Route.Theme) },
                            )
                        }
                    } else {
                    AboutScreen(
                        onOpenTheme = { pushOnce(Route.Theme) },
                        barStyle = barStyle,
                        topPadding = topInset,
                        bottomPadding = if (glassBar) 132.dp else bottomInset,
                    )
                    }

                    else -> {
                    if (barStyle == 3) {
                        com.caspion.tomato.coui.CosTheme {
                        com.caspion.tomato.coui.CosHomePage(
                            statusLabel = statusLabel(status),
                            binaryLine = binaryLine,
                            binaryUpdate = binaryUpdate,
                            busy = busy,
                            progress = progress,
                            portText = portText,
                            password = password,
                            dataDirPath = dataDirPath,
                            running = running,
                            portIssue = portIssue != null,
                            errorText = errorText,
                            onPrimary = { if (running) openWeb() else launchServer() },
                            onStop = { stopServer() },
                            onUpdateBackend = { downloadBinary(hasBinary) },
                            onPortSaved = { value ->
                                portText = value.toString()
                                Prefs.setPort(ctx, value)
                            },
                            onPasswordSaved = { value ->
                                password = value
                                Prefs.setPassword(ctx, value)
                            },
                            onDataDirSaved = { path ->
                                dataDirPath = path
                                Prefs.setDataDirPath(ctx, path)
                                if (running) stopServer()
                            },
                            onPickDir = { folderPicker.launch(null) },
                        )
                        }
                    } else {
                    MiuixPageScaffold(
                        title = stringResource(R.string.app_name),
                        barStyle = barStyle,
                    ) { scrollBehavior, pagePadding ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().miuixPageScroll(scrollBehavior),
                        contentPadding = PaddingValues(
                            top = pagePadding.calculateTopPadding(),
                            bottom = if (glassBar) 132.dp else bottomInset + 24.dp,
                        ),
                    ) {
                        item { SmallTitle(stringResource(R.string.section_status)) }
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp),
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = statusLabel(status),
                                        style = MiuixTheme.textStyles.headline2,
                                        modifier = Modifier.weight(1f),
                                    )
                                    binaryUpdate?.let { tag ->
                                        Text(
                                            text = stringResource(
                                                R.string.bin_update_available,
                                                tag,
                                            ),
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.primary,
                                        )
                                    }
                                }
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
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                ArrowPreference(
                                    title = stringResource(R.string.row_port),
                                    summary = stringResource(R.string.row_port_value, portText),
                                    onClick = { showPortDialog = true },
                                )
                                ArrowPreference(
                                    title = stringResource(R.string.row_password),
                                    summary = if (password.isEmpty()) {
                                        stringResource(R.string.password_unset)
                                    } else {
                                        stringResource(R.string.password_set)
                                    },
                                    onClick = { showPasswordDialog = true },
                                )
                                if (barStyle == 2) {
                                    GlassDropdownPreference(
                                        backdrop = LocalMiuixPageBackdrop.current,
                                        items = listOf(
                                            stringResource(R.string.save_path_pick),
                                            stringResource(R.string.save_path_custom),
                                        ),
                                        selectedIndex = -1,
                                        showValue = false,
                                        title = stringResource(R.string.row_data_dir),
                                        summary = dataDirPath,
                                        onSelectedIndexChange = { index ->
                                            if (index == 0) {
                                                folderPicker.launch(null)
                                            } else {
                                                showDataDirDialog = true
                                            }
                                        },
                                    )
                                } else {
                                    OverlayDropdownPreference(
                                        items = listOf(
                                            stringResource(R.string.save_path_pick),
                                            stringResource(R.string.save_path_custom),
                                        ),
                                        selectedIndex = -1,
                                        showValue = false,
                                        title = stringResource(R.string.row_data_dir),
                                        summary = dataDirPath,
                                        onSelectedIndexChange = { index ->
                                            if (index == 0) {
                                                folderPicker.launch(null)
                                            } else {
                                                showDataDirDialog = true
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        item { SmallTitle(stringResource(R.string.section_actions)) }
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 12.dp),
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Button(
                                    onClick = { if (running) openWeb() else launchServer() },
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
                                    text = AppInfo.version(ctx),
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = hintColor,
                                )
                            }
                        }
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

            NavDisplay(
                navController = navController,
                modifier = Modifier.fillMaxSize(),
                onBack = {
                    if (!navController.pop()) {
                        scope.launch { pagerState.animateScrollToPage(0) }
                    }
                },
                transition = navTransition,
            ) {
                entry<Route.Root> {
                    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxSize(),
                            overscrollEffect = null,
                        ) { page ->
                            pageContent(page)
                        }
                    }
                }
                entry<Route.History> {
                    if (barStyle == 3) {
                        com.caspion.tomato.coui.CosTheme {
                            com.caspion.tomato.coui.CosHistoryScreen(
                                onBack = { navController.pop() },
                            )
                        }
                    } else {
                    HistoryScreen(
                        topPadding = padding.calculateTopPadding(),
                        barStyle = barStyle,
                        onBack = { navController.pop() },
                    )
                    }
                }
                entry<Route.Theme> {
                    if (barStyle == 3) {
                        com.caspion.tomato.coui.CosTheme {
                        com.caspion.tomato.coui.CosThemeScreen(
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                            barStyle = barStyle,
                            onBarStyleChange = {
                                barStyle = it
                                Prefs.setBarStyle(ctx, it.coerceAtMost(3))
                            },
                            liquidBar = liquidBar,
                            onLiquidBarChange = {
                                liquidBar = it
                                Prefs.setLiquidBar(ctx, it)
                            },
                            predictiveBack = predictiveBack,
                            onPredictiveBackChange = {
                                predictiveBack = it
                                Prefs.setPredictiveBack(ctx, it)
                            },
                            onBack = { navController.pop() },
                        )
                        }
                    } else {
                    ThemeScreen(
                        topPadding = padding.calculateTopPadding(),
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                        barStyle = barStyle,
                        liquidBar = liquidBar,
                        onLiquidBarChange = {
                            liquidBar = it
                            Prefs.setLiquidBar(ctx, it)
                        },
                        onBarStyleChange = {
                            barStyle = it
                            Prefs.setBarStyle(ctx, it.coerceAtMost(3))
                        },
                        predictiveBack = predictiveBack,
                        onPredictiveBackChange = {
                            predictiveBack = it
                            Prefs.setPredictiveBack(ctx, it)
                        },
                        onBack = { navController.pop() },
                    )
                    }
                }
            }
            if (barStyle == 3 && !liquidBar && !onSubPage) {
                io.github.suqi8.coui.kmp.basic.FloatingNavigationBarScrim(Modifier.align(Alignment.BottomCenter))
            }
        }
    }

    // COS 模式使用 COUI 根 Scaffold，確保所有 OverlayDialog / ListDialog 都在 FloatingNavigationBar 上層繪製；
    // 嚴禁在 Scaffold 外層提供 LocalMaterialBackdrop 或 LocalPageBackdrop，避免被記錄層內的按鈕自採樣
    if (barStyle == 3) {
        com.caspion.tomato.coui.CosTheme {
            val cosBackdrop = com.caspion.tomato.coui.rememberPageBackdrop()
            val popupBlur = com.caspion.tomato.coui.rememberPopupMaterialBlur(cosBackdrop)
            androidx.compose.runtime.CompositionLocalProvider(
                io.github.suqi8.coui.kmp.effect.LocalPopupMaterialBlur provides popupBlur,
                io.github.suqi8.coui.kmp.effect.LocalPanelMaterialBlur provides popupBlur,
            ) {
                io.github.suqi8.coui.kmp.basic.Scaffold(
                    containerColor = io.github.suqi8.coui.kmp.theme.COUITheme.colorScheme.backgroundWithCard,
                    contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
                    bottomBar = { bottomBarContent(cosBackdrop) },
                    content = { padding -> scaffoldBody(padding, cosBackdrop) },
                )
            }
        }
    } else {
        Scaffold(
            bottomBar = { bottomBarContent(null) },
            content = { padding -> scaffoldBody(padding, null) },
        )
    }
}


@Composable
private fun PortDialog(
    show: Boolean,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    val state = rememberTextFieldState(initialText = initial)
    LaunchedEffect(show, initial) {
        if (show) state.setTextAndPlaceCursorAtEnd(initial)
    }
    val portInputTransformation = remember {
        InputTransformation {
            val text = asCharSequence().toString()
            val filtered = text.filter { it in '0'..'9' }.take(5)
            if (filtered != text) replace(0, length, filtered)
        }
    }

    val draft = state.text.toString()
    val issue = Ports.validate(draft)
    val issueLabel = issue?.let { stringResource(it.message) }

    OverlayDialog(
        show = show,
        title = stringResource(R.string.dialog_port_title),
        summary = stringResource(R.string.dialog_port_summary),
        onDismissRequest = onDismiss,
        renderInRootScaffold = true,
    ) {
        Column {
            TextField(
                state = state,
                label = stringResource(R.string.dialog_port_label),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                inputTransformation = portInputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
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
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.btn_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = stringResource(R.string.btn_save),
                    onClick = { onSave(Ports.toInt(state.text.toString())) },
                    enabled = issue == null,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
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
    val state = rememberTextFieldState(initialText = initial)
    LaunchedEffect(show, initial) {
        if (show) state.setTextAndPlaceCursorAtEnd(initial)
    }
    val passwordOutputTransformation = remember {
        OutputTransformation {
            val length = asCharSequence().length
            if (length > 0) replace(0, length, "•".repeat(length))
        }
    }

    OverlayDialog(
        show = show,
        title = stringResource(R.string.dialog_password_title),
        summary = stringResource(R.string.dialog_password_summary),
        onDismissRequest = onDismiss,
        renderInRootScaffold = true,
    ) {
        Column {
            TextField(
                state = state,
                label = stringResource(R.string.dialog_password_label),
                outputTransformation = passwordOutputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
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
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.btn_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = stringResource(R.string.btn_save),
                    onClick = { onSave(state.text.toString()) },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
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
    val state = rememberTextFieldState(initialText = initial)
    var error by remember { mutableStateOf<String?>(null) }
    var needGrant by remember { mutableStateOf(false) }

    LaunchedEffect(show, initial) {
        if (show) {
            state.setTextAndPlaceCursorAtEnd(initial)
            error = null
            needGrant = false
        }
    }

    fun check(): Boolean {
        val path = state.text.toString().trim()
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
        renderInRootScaffold = true,
    ) {
        Column {
            TextField(
                state = state,
                label = stringResource(R.string.dialog_data_label),
                lineLimits = TextFieldLineLimits.SingleLine,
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
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.btn_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = stringResource(R.string.btn_save),
                    onClick = { if (check()) onSave(state.text.toString().trim()) },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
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
    android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R ||
        android.os.Environment.isExternalStorageManager()

private fun openAllFilesSettings(ctx: Context) {
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
        runCatching {
            ctx.startActivity(
                android.content.Intent(
                    android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    android.net.Uri.parse("package:${ctx.packageName}"),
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

/** SAF 選擇的資料夾轉成實際檔案路徑（primary 或 SD 卡） */
private fun treeUriToPath(ctx: Context, uri: Uri): String? = runCatching {
    val docId = DocumentsContract.getTreeDocumentId(uri)
    val parts = docId.split(":", limit = 2)
    if (parts.size != 2) return null
    val volume = parts[0]
    val relative = parts[1]
    val base = if (volume.equals("primary", ignoreCase = true)) {
        android.os.Environment.getExternalStorageDirectory().absolutePath
    } else {
        "/storage/$volume"
    }
    if (relative.isEmpty()) base else "$base/$relative"
}.getOrNull()
