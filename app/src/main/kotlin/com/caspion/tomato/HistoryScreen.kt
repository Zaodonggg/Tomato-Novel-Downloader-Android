package com.caspion.tomato

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.ListPopupDefaults
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.glassDialogSurface
import top.yukonga.miuix.kmp.layout.DialogMotion
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/** 下載歷史（Miuix 標準：Card.onLongPress + holdDownState + ListPopupDefaults.ContextMenuPositionProvider） */
@Composable
fun HistoryScreen(
    topPadding: Dp = 0.dp,
    barStyle: Int = 0,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    var entries by remember { mutableStateOf(History.list(ctx)) }
    var menuEntryId by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<HistoryEntry?>(null) }
    var lastDeleting by remember { mutableStateOf<HistoryEntry?>(null) }
    val listState = rememberLazyListState()
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) menuEntryId = null
    }

    MiuixPageScaffold(
        title = stringResource(R.string.history_title),
        barStyle = barStyle,
        onBack = onBack,
        overlays = { backdrop ->
            DeleteDialog(
                show = deleting != null,
                barStyle = barStyle,
                backdrop = backdrop,
                entry = deleting ?: lastDeleting,
                onDismiss = { deleting = null },
                onDeletePrivate = {
                    val e = deleting ?: lastDeleting ?: return@DeleteDialog
                    History.deleteFrom(History.internalRoot(ctx), e)
                    History.remove(ctx, e.id)
                    entries = History.list(ctx)
                    deleting = null
                },
                onDeleteCustom = {
                    val e = deleting ?: lastDeleting ?: return@DeleteDialog
                    History.deleteFrom(History.customRoot(ctx), e, custom = true)
                    History.remove(ctx, e.id)
                    entries = History.list(ctx)
                    deleting = null
                },
                onDeleteBoth = {
                    val e = deleting ?: lastDeleting ?: return@DeleteDialog
                    History.deleteFrom(History.internalRoot(ctx), e)
                    History.deleteFrom(History.externalRoot(ctx), e)
                    History.deleteFrom(History.customRoot(ctx), e, custom = true)
                    History.remove(ctx, e.id)
                    entries = History.list(ctx)
                    deleting = null
                },
            )
        },
    ) { scrollBehavior, contentPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().miuixPageScroll(scrollBehavior),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding(),
            ),
        ) {
            if (entries.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.history_empty),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
                    )
                }
            } else {
                items(entries, key = { it.id }) { entry ->
                    val menuOpen = menuEntryId == entry.id
                    // 外層負責卡片間距，內層 Box 嚴格貼合 Card 邊界讓 OverlayListPopup 精準錨定在卡片上
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                pressFeedbackType = PressFeedbackType.Sink,
                                holdDownState = menuOpen,
                                onLongPress = {
                                    menuEntryId = entry.id
                                },
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(
                                        text = entry.title.ifBlank { entry.id },
                                        style = MiuixTheme.textStyles.body1,
                                    )
                                    Text(
                                        text = entry.subtitle,
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                            OverlayListPopup(
                                show = menuOpen,
                                popupPositionProvider = ListPopupDefaults.ContextMenuPositionProvider,
                                // 貼齊卡片右緣（Miuix 官方 Align.End 語意，不用自寫定位器）
                                alignment = PopupPositionProvider.Align.End,
                                maxHeight = 320.dp,
                                onDismissRequest = { menuEntryId = null },
                                renderInRootScaffold = true,
                            ) {
                                ListPopupColumn {
                                    val items = listOf(
                                        DropdownItem(text = stringResource(R.string.history_share)),
                                        DropdownItem(text = stringResource(R.string.history_delete)),
                                    )
                                    items.forEachIndexed { index, item ->
                                        DropdownImpl(
                                            item = item,
                                            optionSize = items.size,
                                            isSelected = false,
                                            index = index,
                                            onSelectedIndexChange = {
                                                menuEntryId = null
                                                if (index == 0) {
                                                    shareEntry(ctx, entry)
                                                } else {
                                                    lastDeleting = entry
                                                    deleting = entry
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeleteDialog(
    show: Boolean,
    barStyle: Int = 0,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop? = null,
    entry: HistoryEntry?,
    onDismiss: () -> Unit,
    onDeletePrivate: () -> Unit,
    onDeleteCustom: () -> Unit,
    onDeleteBoth: () -> Unit,
) {
    OverlayDialog(
        show = show,
        title = stringResource(R.string.history_delete_title),
        summary = entry?.title.orEmpty(),
        onDismissRequest = onDismiss,
        renderInRootScaffold = true,
        motion = if (barStyle == 2) DialogMotion.Glass else DialogMotion.Default,
        surface = if (barStyle == 2) glassDialogSurface(backdrop) else null,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(if (barStyle == 2) 12.dp else 10.dp),
        ) {
            if (barStyle == 2) {
                GlassDialogButton(
                    onClick = onDeletePrivate,
                    modifier = Modifier.fillMaxWidth(),
                    role = GlassDialogButtonRole.Normal,
                ) {
                    Text(stringResource(R.string.history_delete_private), style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = onDeleteCustom,
                    modifier = Modifier.fillMaxWidth(),
                    role = GlassDialogButtonRole.Normal,
                ) {
                    Text(stringResource(R.string.history_delete_custom), style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = onDeleteBoth,
                    modifier = Modifier.fillMaxWidth(),
                    role = GlassDialogButtonRole.Destructive,
                ) {
                    Text(stringResource(R.string.history_delete_both), style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    role = GlassDialogButtonRole.Normal,
                ) {
                    Text(stringResource(R.string.btn_cancel), style = MiuixTheme.textStyles.button)
                }
            } else {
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
                TextButton(
                    text = stringResource(R.string.history_delete_both),
                    onClick = onDeleteBoth,
                    colors = ButtonDefaults.textButtonColors(
                        color = MiuixTheme.colorScheme.error,
                        disabledColor = MiuixTheme.colorScheme.error.copy(alpha = 0.3f),
                        textColor = MiuixTheme.colorScheme.onError,
                        disabledTextColor = MiuixTheme.colorScheme.onError.copy(alpha = 0.6f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    text = stringResource(R.string.btn_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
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
