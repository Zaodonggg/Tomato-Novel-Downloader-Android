package com.caspion.tomato

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AboutScreen(onOpenTheme: () -> Unit, barStyle: Int = 0, topPadding: androidx.compose.ui.unit.Dp = 0.dp, bottomPadding: androidx.compose.ui.unit.Dp = 0.dp) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val hintColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val accent = MiuixTheme.colorScheme.primary

    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var lastReleaseInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showSponsorDialog by remember { mutableStateOf(false) }
    var channel by remember { mutableStateOf(Prefs.updateChannel(ctx)) }
    var statusLine by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    val updateTransfer by AppUpdateTask.state.collectAsState()
    val progress = updateTransfer.progress
    var error by remember { mutableStateOf<String?>(null) }

    fun checkUpdate(showDialog: Boolean = false) {
        if (checking) return
        scope.launch {
            checking = true
            error = null
            try {
                val info = withContext(Dispatchers.IO) { Updater.latest(channel) }
                release = info
                if (info != null) lastReleaseInfo = info
                val newer = info != null && isNewerRelease(info.code, info.tag, AppInfo.versionCode(ctx), AppInfo.version(ctx))
                statusLine = when {
                    info == null -> ctx.getString(R.string.about_no_release)
                    newer -> ctx.getString(R.string.about_update_available, info.tag)
                    else -> ctx.getString(R.string.about_up_to_date)
                }
                if (showDialog && info != null) showUpdateDialog = true
            } catch (t: Throwable) {
                statusLine = ctx.getString(R.string.about_check_failed)
            } finally {
                checking = false
            }
        }
    }

    fun directUpdate(forceDownload: Boolean = false) {
        if (downloading) return
        scope.launch {
            downloading = true
            error = null
            try {
                val info = if (forceDownload) release else withContext(Dispatchers.IO) { Updater.latest(channel) }
                release = info
                if (info == null) {
                    statusLine = ctx.getString(R.string.about_no_release)
                    return@launch
                }
                // 已經是最新版就不下載
                if (!forceDownload && !isNewerRelease(info.code, info.tag, AppInfo.versionCode(ctx), AppInfo.version(ctx))) {
                    statusLine = ctx.getString(R.string.about_up_to_date)
                    return@launch
                }
                val url = info.apkUrl
                if (url.isNullOrBlank()) {
                    error = ctx.getString(R.string.about_no_release)
                    return@launch
                }
                val ok = performUpdateDownload(ctx, url)
                if (ok) {
                    statusLine = ctx.getString(R.string.about_install_started)
                } else {
                    error = ctx.getString(R.string.about_install_failed)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = ctx.getString(R.string.about_check_failed)
            } finally {
                downloading = false
            }
        }
    }

    LaunchedEffect(Unit) { checkUpdate() }

    val langItems = listOf(
        stringResource(R.string.lang_system),
        stringResource(R.string.lang_zh_cn),
        stringResource(R.string.lang_zh_tw),
        stringResource(R.string.lang_en),
    )

    MiuixPageScaffold(
        title = stringResource(R.string.tab_about),
        barStyle = barStyle,
    ) { scrollBehavior, pagePadding ->
    LazyColumn(
        modifier = Modifier.fillMaxSize().miuixPageScroll(scrollBehavior),
        contentPadding = PaddingValues(
            top = pagePadding.calculateTopPadding(),
            bottom = pagePadding.calculateBottomPadding() + 80.dp,
        ),
    ) {
        // App 圖示 + 名稱 + 版本
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MiuixTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.mipmap.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MiuixTheme.textStyles.title2,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = AppInfo.version(ctx),
                    style = MiuixTheme.textStyles.footnote1,
                    color = hintColor,
                )
                val line = statusLine
                if (line != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = line,
                        style = MiuixTheme.textStyles.footnote1,
                        color = if (release != null && isNewerRelease(
                                release?.code,
                                release?.tag.orEmpty(),
                                AppInfo.versionCode(ctx),
                                AppInfo.version(ctx),
                            )
                        ) {
                            accent
                        } else {
                            hintColor
                        },
                    )
                }
            }
        }

        item { SmallTitle(stringResource(R.string.section_theme)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                ArrowPreference(
                    title = stringResource(R.string.theme_title),
                    summary = stringResource(R.string.theme_entry_summary),
                    onClick = onOpenTheme,
                )
            }
        }

        item { SmallTitle(stringResource(R.string.section_language)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                if (barStyle == 2) {
                    GlassDropdownPreference(
                        backdrop = LocalMiuixPageBackdrop.current,
                        items = langItems,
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
                            (ctx as? android.app.Activity)?.recreate()
                        },
                    )
                } else {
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
                            val tag = when (index) {
                                1 -> "zh-CN"
                                2 -> "zh-TW"
                                3 -> "en"
                                else -> ""
                            }
                            Prefs.setLang(ctx, tag)
                            (ctx as? android.app.Activity)?.recreate()
                        },
                    )
                }
            }
        }

        item { SmallTitle(stringResource(R.string.section_update)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                if (barStyle == 2) {
                    GlassDropdownPreference(
                        backdrop = LocalMiuixPageBackdrop.current,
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
                } else {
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
                ArrowPreference(
                    title = stringResource(R.string.about_check_update),
                    summary = when {
                        checking -> stringResource(R.string.about_checking)
                        statusLine != null -> statusLine
                        else -> stringResource(R.string.about_check_update_summary)
                    },
                    onClick = { checkUpdate(showDialog = true) },
                )
                ArrowPreference(
                    title = stringResource(R.string.about_direct_update),
                    summary = when {
                        downloading -> progress?.let {
                            stringResource(R.string.about_downloading, (it * 100).toInt())
                        } ?: stringResource(R.string.about_downloading, 0)
                        else -> stringResource(R.string.about_direct_update_summary)
                    },
                    onClick = { directUpdate() },
                )
            }
        }

        item { SmallTitle(stringResource(R.string.section_author)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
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

        item { SmallTitle(stringResource(R.string.section_sponsor)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                ArrowPreference(
                    title = stringResource(R.string.about_sponsor),
                    summary = stringResource(R.string.about_sponsor_summary),
                    onClick = { showSponsorDialog = true },
                )
            }
        }

        item { SmallTitle(stringResource(R.string.section_project)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                ArrowPreference(
                    title = stringResource(R.string.about_project),
                    summary = AppInfo.repoUrl,
                    onClick = { openUrl(ctx, AppInfo.repoUrl) },
                )
            }
        }

        val currentError = error
        if (currentError != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = currentError,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
            }
        }

    }
    }

    val updateInfo = release ?: lastReleaseInfo
    if (updateInfo != null) {
        UpdateInfoDialog(
            info = updateInfo,
            show = showUpdateDialog,
            downloading = downloading,
            onDismiss = { showUpdateDialog = false },
            onDownload = {
                if (!AppUpdateTask.state.value.running) directUpdate(forceDownload = true)
            },
        )
    }

    SponsorDialog(
        show = showSponsorDialog,
        onDismiss = { showSponsorDialog = false },
    )
}

/**
 * 贊助彈窗：設定頁與「首次安裝 / 更新後第一次開啟」共用同一個元件。
 */
@Composable
fun SponsorDialog(
    show: Boolean,
    onDismiss: () -> Unit,
) {
    OverlayDialog(
        show = show,
        title = stringResource(R.string.about_sponsor_dialog_title),
        onDismissRequest = onDismiss,
        renderInRootScaffold = true,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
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
            Spacer(Modifier.height(16.dp))
            TextButton(
                text = stringResource(R.string.btn_close),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** GitHub Releases 的最小封裝 */
/** 從 release body 抽出幾行 changelog */
fun changelogLines(body: String): List<String> =
    body.lineSequence()
        .map { raw ->
            var line = raw.trim()
            line = line.replace(Regex("^#{1,6}\\s*"), "")
            line = line.replace(Regex("^>\\s*"), "")
            line = line.replace(Regex("^[-*+]\\s+"), "• ")
            line = line.replace(Regex("^\\d+\\.\\s+"), "")
            line = line.replace(Regex("!\\[[^]]*]\\([^)]*\\)"), "")
            line = line.replace(Regex("\\[([^]]*)]\\([^)]*\\)"), "$1")
            line = line.replace(Regex("`{1,3}"), "")
            line = line.replace(Regex("\\*{1,3}"), "")
            line = line.replace(Regex("_{1,3}"), "")
            line = line.replace(Regex("<[^>]+>"), "")
            line.trim()
        }
        .filter {
            it.isNotBlank() &&
                !it.matches(Regex("^[|\\-: ]+$")) &&
                !it.startsWith("versionCode", ignoreCase = true)
        }
        .take(20)
        .toList()

data class ReleaseInfo(
    val tag: String,
    val apkUrl: String?,
    val pageUrl: String,
    val body: String = "",
    val code: Long? = null,
)

/** 取版本號內的數字段，用來比較新舊 */
fun versionParts(v: String): List<Int> =
    Regex("\\d+").findAll(v).map { it.value.toIntOrNull() ?: 0 }.toList()

/** 從 release body 抓 versionCode（格式：versionCode: 102） */
fun parseVersionCode(body: String): Long? =
    Regex("(?i)version[\\s_-]?code\\s*[:：=]?\\s*(\\d+)")
        .find(body)?.groupValues?.getOrNull(1)?.toLongOrNull()

fun isNewerRelease(
    latestCode: Long?,
    latestName: String,
    currentCode: Long,
    currentName: String,
): Boolean {
    if (latestCode != null) return latestCode > currentCode
    return isNewerVersion(latestName, currentName)
}

fun isNewerVersion(latest: String, current: String): Boolean {
    val a = versionParts(latest)
    val b = versionParts(current)
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

@Composable
internal fun Avatar(ctx: Context, url: String, modifier: Modifier = Modifier) {
    // 先顯示上次快取的頭像，再背景檢查 GitHub 上的有沒有變
    var bitmap by remember { mutableStateOf(loadAvatar(ctx)) }
    LaunchedEffect(url) {
        withContext(Dispatchers.IO) { runCatching { refreshAvatar(ctx, url) } }
        loadAvatar(ctx)?.let { bitmap = it }
    }
    Box(
        modifier = modifier.background(MiuixTheme.colorScheme.surfaceVariant),
    ) {
        bitmap?.let { image ->
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

private fun avatarFile(ctx: Context): File = File(ctx.filesDir, "avatar.png")
private fun avatarEtagFile(ctx: Context): File = File(ctx.filesDir, "avatar.etag")

private fun loadAvatar(ctx: Context): ImageBitmap? = runCatching {
    val file = avatarFile(ctx)
    if (!file.exists()) null else BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
}.getOrNull()

private fun refreshAvatar(ctx: Context, url: String) {
    val file = avatarFile(ctx)
    val etagFile = avatarEtagFile(ctx)
    val oldEtag = runCatching { etagFile.readText() }.getOrDefault("")
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 15_000
        instanceFollowRedirects = true
        if (oldEtag.isNotEmpty()) setRequestProperty("If-None-Match", oldEtag)
    }
    try {
        when (conn.responseCode) {
            HttpURLConnection.HTTP_NOT_MODIFIED -> return
            in 200..299 -> {
                conn.inputStream.use { input ->
                    file.outputStream().use { input.copyTo(it) }
                }
                val etag = conn.getHeaderField("ETag").orEmpty()
                if (etag.isNotEmpty()) etagFile.writeText(etag)
            }
        }
    } finally {
        conn.disconnect()
    }
}

internal fun openUrl(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

object Updater {
    fun latest(channel: String = "release"): ReleaseInfo? {
        if (channel == "canary") return latestCanary() ?: latestFromLatestApi()
        // 正式版頻道：優先從清單挑「非 canary」的最高 versionCode；
        // 這樣 canary 即使以一般 release 發佈（為了排在 Releases 最上面）也不會被正式版用戶收到。
        return latestStable() ?: latestFromLatestApi()
    }

    /** 直接抓 /releases/latest（清單被限流時的退路） */
    private fun latestFromLatestApi(): ReleaseInfo? {
        val conn = (URL(AppInfo.releasesApi).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "TomatoDownloader/1.0 (Android)")
        }
        return try {
            val code = conn.responseCode
            if (code == 404) return null
            if (code !in 200..299) throw java.io.IOException("HTTP $code")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val assets = json.optJSONArray("assets")
            var apk: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                        apk = asset.optString("browser_download_url")
                        break
                    }
                }
            }
            ReleaseInfo(
                tag = json.optString("tag_name"),
                apkUrl = apk,
                pageUrl = json.optString("html_url"),
                body = json.optString("body"),
                code = parseVersionCode(json.optString("body")),
            )
        } finally {
            conn.disconnect()
        }
    }

    /** 正式版：排除 tag 含 canary 的版本 */
    private fun latestStable(): ReleaseInfo? = latestFromList { tag ->
        !tag.contains("canary", ignoreCase = true)
    }

    /**
     * Canary 頻道：從 releases 清單中選「versionCode 最大」的版本，
     * 正式版與 pre-release 都算（只要比目前新就該收到）。
     */
    private fun latestCanary(): ReleaseInfo? = latestFromList { true }

    private fun latestFromList(accept: (String) -> Boolean): ReleaseInfo? {
        val listUrl = AppInfo.releasesApi.replace("/releases/latest", "/releases?per_page=30")
        val conn = (URL(listUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "TomatoDownloader/1.0 (Android)")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = runCatching { org.json.JSONArray(body) }.getOrNull() ?: return null
            if (arr.length() == 0) return null
            var best: JSONObject? = null
            var bestCode = -1L
            var bestCreated = ""
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optBoolean("draft")) continue
                if (!accept(o.optString("tag_name"))) continue
                val c = parseVersionCode(o.optString("body")) ?: 0L
                val created = o.optString("created_at")
                if (c > bestCode || (c == bestCode && created > bestCreated)) {
                    best = o
                    bestCode = c
                    bestCreated = created
                }
            }
            val chosen = best ?: return null
            val assets = chosen.optJSONArray("assets")
            var apk: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                        apk = asset.optString("browser_download_url")
                        break
                    }
                }
            }
            ReleaseInfo(
                tag = chosen.optString("tag_name"),
                apkUrl = apk,
                pageUrl = chosen.optString("html_url"),
                body = chosen.optString("body"),
                code = parseVersionCode(chosen.optString("body")),
            )
        } finally {
            conn.disconnect()
        }
    }

    fun download(ctx: Context, url: String, onProgress: (Float?) -> Unit): File {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, "update.apk")
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "TomatoDownloader/1.0 (Android)")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw java.io.IOException("HTTP $code")
            val total = conn.contentLengthLong
            var done = 0L
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        onProgress(if (total > 0) (done.toFloat() / total.toFloat()) else null)
                    }
                }
            }
            if (total > 0 && done != total) throw java.io.IOException("Incomplete update download")
            java.util.zip.ZipFile(out).use { apk ->
                if (apk.getEntry("AndroidManifest.xml") == null) throw java.io.IOException("Invalid update APK")
            }
            return out
        } catch (e: Exception) {
            out.delete()
            throw e
        } finally {
            conn.disconnect()
        }
    }

    fun install(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/** 與首頁列尾一致的箭頭 */


/**
 * App 啟動時自動檢查更新：有新版本就彈出對話框（取消 / Download）。
 * 已是最新則安靜略過。
 */
@Composable
fun AutoUpdateDialog(ctx: Context, isCos: Boolean = false) {
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<ReleaseInfo?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var show by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val channel = Prefs.updateChannel(ctx)
        val latest = withContext(Dispatchers.IO) {
            runCatching { Updater.latest(channel) }.getOrNull()
        }
        if (latest != null &&
            isNewerRelease(latest.code, latest.tag, AppInfo.versionCode(ctx), AppInfo.version(ctx))
        ) {
            info = latest
        }
    }

    val update = info
    if (update != null) {
        if (isCos) {
            com.caspion.tomato.coui.CosTheme {
                com.caspion.tomato.coui.CosUpdateInfoDialog(
                    show = show,
                    info = update,
                    downloading = downloading,
                    onDismiss = { show = false },
                    onDownload = {
                        val url = update.apkUrl
                        if (!downloading && url != null) {
                            scope.launch {
                                downloading = true
                                performUpdateDownload(ctx, url)
                                downloading = false
                                show = false
                            }
                        }
                    },
                )
            }
        } else {
        UpdateInfoDialog(
            info = update,
            show = show,
            downloading = downloading,
            onDismiss = { show = false },
            onDownload = {
                val url = update.apkUrl
                if (!downloading && url != null) {
                    scope.launch {
                        downloading = true
                        performUpdateDownload(ctx, url)
                        downloading = false
                        show = false
                    }
                }
            },
        )
        }
    }
}
