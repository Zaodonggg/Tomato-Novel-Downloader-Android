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
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AboutScreen(onOpenTheme: () -> Unit, onOpenLogs: () -> Unit = {}, topPadding: androidx.compose.ui.unit.Dp = 0.dp, bottomPadding: androidx.compose.ui.unit.Dp = 0.dp) {
    val ctx = LocalContext.current
    var logLevel by remember { mutableStateOf(Prefs.logLevel(ctx)) }
    val scope = rememberCoroutineScope()
    val hintColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val accent = MiuixTheme.colorScheme.primary

    var release by remember { mutableStateOf<ReleaseInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var channel by remember { mutableStateOf(Prefs.updateChannel(ctx)) }
    var statusLine by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun checkUpdate(showDialog: Boolean = false) {
        if (checking) return
        scope.launch {
            checking = true
            error = null
            try {
                val info = withContext(Dispatchers.IO) { Updater.latest(channel) }
                release = info
                val newer = info != null && isNewerRelease(info.code, info.tag, AppInfo.versionCode(ctx), AppInfo.version(ctx))
                statusLine = when {
                    info == null -> ctx.getString(R.string.about_no_release)
                    newer -> ctx.getString(R.string.about_update_available, info.tag)
                    else -> ctx.getString(R.string.about_up_to_date)
                }
                if (showDialog && newer) showUpdateDialog = true
            } catch (t: Throwable) {
                statusLine = ctx.getString(R.string.about_check_failed)
            } finally {
                checking = false
            }
        }
    }

    fun directUpdate() {
        if (downloading) return
        scope.launch {
            downloading = true
            error = null
            progress = null
            try {
                val info = withContext(Dispatchers.IO) { Updater.latest(channel) }
                release = info
                if (info == null) {
                    statusLine = ctx.getString(R.string.about_no_release)
                    return@launch
                }
                // 已經是最新版就不下載
                if (!isNewerRelease(info.code, info.tag, AppInfo.versionCode(ctx), AppInfo.version(ctx))) {
                    statusLine = ctx.getString(R.string.about_up_to_date)
                    return@launch
                }
                val url = info.apkUrl
                if (url.isNullOrBlank()) {
                    error = ctx.getString(R.string.about_no_release)
                    return@launch
                }
                val updateTitle = ctx.getString(R.string.notif_update_title)
                ProgressNotificationService.start(ctx, updateTitle)
                val file = withContext(Dispatchers.IO) {
                    Updater.download(ctx, url) { p ->
                        progress = p
                        p?.let { ProgressNotificationService.update(ctx, (it * 100).toInt(), updateTitle) }
                    }
                }
                Updater.install(ctx, file)
                statusLine = ctx.getString(R.string.about_install_started)
            } catch (t: Throwable) {
                error = ctx.getString(R.string.about_install_failed)
            } finally {
                ProgressNotificationService.stop(ctx)
                downloading = false
                progress = null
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPadding, bottom = 32.dp + bottomPadding),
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
                    .padding(horizontal = 12.dp),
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
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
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

        item { SmallTitle(stringResource(R.string.section_update)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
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
                ArrowPreference(
                    title = stringResource(R.string.about_check_update),
                    summary = when {
                        checking -> stringResource(R.string.about_checking)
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

        item { SmallTitle(stringResource(R.string.section_debug)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                OverlayDropdownPreference(
                    items = listOf(
                        stringResource(R.string.log_level_normal),
                        stringResource(R.string.log_level_debug),
                    ),
                    selectedIndex = logLevel,
                    title = stringResource(R.string.log_level_title),
                    onSelectedIndexChange = { index ->
                        logLevel = index
                        Prefs.setLogLevel(ctx, index)
                        Logger.i("log level -> $index")
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.log_view),
                    onClick = onOpenLogs,
                )
                ArrowPreference(
                    title = stringResource(R.string.log_export),
                    onClick = {
                        val file = Logger.logFile()
                        if (file != null) {
                            val uri = androidx.core.content.FileProvider.getUriForFile(
                                ctx,
                                "${ctx.packageName}.fileprovider",
                                file,
                            )
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { ctx.startActivity(android.content.Intent.createChooser(intent, null)) }
                        }
                    },
                )
            }
        }

        item { SmallTitle(stringResource(R.string.section_author)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openUrl(ctx, AppInfo.profileUrl) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(
                        ctx = ctx,
                        url = AppInfo.avatarUrl,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape),
                    )
                    Spacer(Modifier.size(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Caspion",
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "@${AppInfo.GITHUB_USER}",
                            style = MiuixTheme.textStyles.footnote1,
                            color = hintColor,
                        )
                    }
                    ChevronMark()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openUrl(ctx, AppInfo.COOLAPK_URL) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.coolapk_avatar),
                        contentDescription = null,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.size(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Caspion",
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.about_coolapk),
                            style = MiuixTheme.textStyles.footnote1,
                            color = hintColor,
                        )
                    }
                    ChevronMark()
                }
            }
        }

        item { SmallTitle(stringResource(R.string.section_project)) }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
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


    val updateInfo = release
    if (showUpdateDialog && updateInfo != null) {
        OverlayDialog(
            show = true,
            title = stringResource(R.string.about_new_version),
            onDismissRequest = { showUpdateDialog = false },
            renderInRootScaffold = true,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.about_current_version, AppInfo.version(ctx)),
                    style = MiuixTheme.textStyles.body2,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.about_latest_version, updateInfo.tag),
                    style = MiuixTheme.textStyles.body2,
                )
                val lines = changelogLines(updateInfo.body)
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
                        onClick = { showUpdateDialog = false },
                        modifier = Modifier.weight(1f),
                    )
                    top.yukonga.miuix.kmp.basic.Button(
                        onClick = {
                            showUpdateDialog = false
                            directUpdate()
                        },
                        colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.dl_download))
                    }
                }
            }
        }
    }}

/** GitHub Releases 的最小封裝 */
/** 從 release body 抽出幾行 changelog */
fun changelogLines(body: String): List<String> =
    body.lineSequence()
        .map { raw ->
            raw.trim()
                .replace(Regex("^#+\\s*"), "")
                .replace(Regex("^[-*]\\s*"), "")
                .replace("**", "")
                .trim()
        }
        .filter { it.isNotBlank() && !it.startsWith("![") && !it.startsWith("[") }
        .take(8)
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
private fun Avatar(ctx: Context, url: String, modifier: Modifier = Modifier) {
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

private fun openUrl(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

object Updater {
    fun latest(channel: String = "release"): ReleaseInfo? {
        if (channel == "canary") return latestCanary()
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

    /** Canary 頻道：取 releases 清單裡第一個 pre-release，沒有就退回第一個 */
    private fun latestCanary(): ReleaseInfo? {
        val listUrl = AppInfo.releasesApi.replace("/releases/latest", "/releases?per_page=20")
        val conn = (URL(listUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "TomatoDownloader/1.0 (Android)")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) throw java.io.IOException("HTTP $code")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = org.json.JSONArray(body)
            if (arr.length() == 0) return null
            var chosen: JSONObject? = null
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optBoolean("prerelease")) {
                    chosen = o
                    break
                }
            }
            if (chosen == null) chosen = arr.getJSONObject(0)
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
            return out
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
@Composable
private fun ChevronMark() {
    top.yukonga.miuix.kmp.symbol.Symbol(
        symbol = MiuixIcons.Symbol.ChevronForward,
        contentDescription = null,
        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier.size(16.dp),
    )
}


/**
 * App 啟動時自動檢查更新：有新版本就彈出對話框（取消 / Download）。
 * 已是最新則安靜略過。
 */
@Composable
fun AutoUpdateDialog(ctx: Context) {
    val scope = rememberCoroutineScope()
    val hintColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    var info by remember { mutableStateOf<ReleaseInfo?>(null) }
    var downloading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val channel = Prefs.updateChannel(ctx)
        val latest = withContext(Dispatchers.IO) {
            runCatching { Updater.latest(channel) }.getOrNull()
        }
        Logger.d("auto update check: latest=${latest?.tag} code=${latest?.code}")
        if (latest != null &&
            isNewerRelease(latest.code, latest.tag, AppInfo.versionCode(ctx), AppInfo.version(ctx))
        ) {
            info = latest
        }
    }

    val update = info
    if (update != null) {
        OverlayDialog(
            show = true,
            title = stringResource(R.string.about_new_version),
            onDismissRequest = { if (!downloading) info = null },
            renderInRootScaffold = true,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.about_current_version, AppInfo.version(ctx)),
                    style = MiuixTheme.textStyles.body2,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.about_latest_version, update.tag),
                    style = MiuixTheme.textStyles.body2,
                )
                val lines = changelogLines(update.body)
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
                        onClick = { if (!downloading) info = null },
                        modifier = Modifier.weight(1f),
                    )
                    top.yukonga.miuix.kmp.basic.Button(
                        onClick = {
                            val url = update.apkUrl ?: return@Button
                            if (downloading) return@Button
                            scope.launch {
                                downloading = true
                                val title = ctx.getString(R.string.notif_update_title)
                                ProgressNotificationService.start(ctx, title)
                                try {
                                    val file = withContext(Dispatchers.IO) {
                                        Updater.download(ctx, url) { p ->
                                            p?.let { ProgressNotificationService.update(ctx, (it * 100).toInt(), title) }
                                        }
                                    }
                                    Updater.install(ctx, file)
                                    info = null
                                } catch (t: Throwable) {
                                    Logger.e("auto update failed", t)
                                } finally {
                                    ProgressNotificationService.stop(ctx)
                                    downloading = false
                                }
                            }
                        },
                        colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.dl_download))
                    }
                }
            }
        }
    }
}
