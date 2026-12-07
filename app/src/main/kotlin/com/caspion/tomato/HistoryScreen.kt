package com.caspion.tomato

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 下載歷史：右滑（由右往左）可露出分享／刪除 */
@Composable
fun HistoryScreen(topPadding: androidx.compose.ui.unit.Dp = 0.dp, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var entries by remember { mutableStateOf(History.list(ctx)) }
    var deleting by remember { mutableStateOf<HistoryEntry?>(null) }
    var menuEntry by remember { mutableStateOf<HistoryEntry?>(null) }
    var menuPoint by remember { mutableStateOf<androidx.compose.ui.unit.IntOffset?>(null) }
    val hint = MiuixTheme.colorScheme.onSurfaceVariantSummary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topPadding, bottom = 24.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 24.dp, top = 20.dp, bottom = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Symbol(
                            symbol = MiuixIcons.Symbol.ChevronBackward,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onBackground,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MiuixTheme.textStyles.title1,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
                    )
                }
            }

            if (entries.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.history_empty),
                        style = MiuixTheme.textStyles.footnote2,
                        color = hint,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    )
                }
            } else {
                items(entries, key = { it.id }) { entry ->
                    HistoryRow(
                        entry = entry,
                        onLongPress = { point ->
                            menuEntry = entry
                            menuPoint = point
                        },
                    )
                }
            }
        }

        val entry = menuEntry
        val point = menuPoint
        if (entry != null && point != null) {
            OverlayListPopup(
                show = true,
                popupPositionProvider = AtPointPositionProvider(point),
                onDismissRequest = { menuEntry = null },
                renderInRootScaffold = true,
                minWidth = 180.dp,
            ) {
                ListPopupColumn {
                    BasicComponent(
                        title = stringResource(R.string.history_share),
                        onClick = {
                            menuEntry = null
                            shareEntry(ctx, entry)
                        },
                    )
                    BasicComponent(
                        title = stringResource(R.string.history_delete),
                        onClick = {
                            menuEntry = null
                            deleting = entry
                        },
                    )
                }
            }
        }

        deleting?.let { entry ->
            DeleteDialog(
                onDismiss = { deleting = null },
                onDeletePrivate = {
                    History.deleteFrom(History.internalRoot(ctx), entry)
                    History.remove(ctx, entry.id)
                    entries = History.list(ctx)
                    deleting = null
                },
                onDeleteCustom = {
                    History.deleteFrom(History.customRoot(ctx), entry)
                    History.remove(ctx, entry.id)
                    entries = History.list(ctx)
                    deleting = null
                },
                onDeleteBoth = {
                    History.deleteFrom(History.internalRoot(ctx), entry)
                    History.deleteFrom(History.externalRoot(ctx), entry)
                    History.deleteFrom(History.customRoot(ctx), entry)
                    History.remove(ctx, entry.id)
                    entries = History.list(ctx)
                    deleting = null
                },
            )
        }
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    onLongPress: (androidx.compose.ui.unit.IntOffset) -> Unit,
) {
    val hint = MiuixTheme.colorScheme.onSurfaceVariantSummary
    var topLeft by remember { mutableStateOf(androidx.compose.ui.unit.IntOffset.Zero) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInWindow()
                topLeft = IntOffset(b.left.roundToInt(), b.top.roundToInt())
            }
            .pointerInput(entry.id) {
                detectTapGestures(
                    onLongPress = { pos ->
                        onLongPress(
                            androidx.compose.ui.unit.IntOffset(
                                topLeft.x + pos.x.roundToInt(),
                                topLeft.y + pos.y.roundToInt(),
                            ),
                        )
                    },
                )
            },
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = entry.title.ifBlank { entry.id },
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = entry.subtitle,
                style = MiuixTheme.textStyles.footnote1,
                color = hint,
            )
        }
    }
}

@Composable
private fun DeleteDialog(
    onDismiss: () -> Unit,
    onDeletePrivate: () -> Unit,
    onDeleteCustom: () -> Unit,
    onDeleteBoth: () -> Unit,
) {
    OverlayDialog(
        show = true,
        title = stringResource(R.string.history_delete_title),
        onDismissRequest = onDismiss,
        renderInRootScaffold = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TextButton(
                text = stringResource(R.string.history_delete_private),
                onClick = onDeletePrivate,
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                text = stringResource(R.string.history_delete_custom),
                onClick = onDeleteCustom,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onDeleteBoth,
                colors = ButtonDefaults.buttonColorsPrimary(
                    color = Color(0xFFD32F2F),
                    contentColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.history_delete_both))
            }
            Spacer(Modifier.height(2.dp))
            TextButton(
                text = stringResource(R.string.btn_cancel),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun shareEntry(ctx: Context, entry: HistoryEntry) {
    val uris = mutableListOf<android.net.Uri>()
    listOf(History.internalRoot(ctx), History.externalRoot(ctx)).forEach { root ->
        entry.items.forEach { name ->
            val f = File(root, name)
            if (f.exists()) {
                runCatching {
                    uris += FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
                }
            }
        }
    }
    val intent = if (uris.isNotEmpty()) {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
    } else {
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "${entry.title}\n${File(History.customRoot(ctx), entry.items.firstOrNull().orEmpty()).absolutePath}",
            )
        }
    }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { ctx.startActivity(Intent.createChooser(intent, null)) }
}


/** 在長按位置附近顯示 popup（自動夾在視窗內） */
private class AtPointPositionProvider(
    private val point: IntOffset,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowBounds: IntRect,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
        popupMargin: IntRect,
        alignment: PopupPositionProvider.Align,
    ): IntOffset {
        val maxX = (windowBounds.right - popupContentSize.width).coerceAtLeast(windowBounds.left)
        val maxY = (windowBounds.bottom - popupContentSize.height).coerceAtLeast(windowBounds.top)
        return IntOffset(
            point.x.coerceIn(windowBounds.left, maxX),
            point.y.coerceIn(windowBounds.top, maxY),
        )
    }

    override fun getMargins(): PaddingValues =
        PaddingValues(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 8.dp)
}
