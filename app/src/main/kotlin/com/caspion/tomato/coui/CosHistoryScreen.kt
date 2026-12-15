package com.caspion.tomato.coui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.caspion.tomato.History
import com.caspion.tomato.HistoryEntry
import com.caspion.tomato.R
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.blur.MaterialBlurDefaults
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Share
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.layout.ListDialogItem
import io.github.suqi8.coui.kmp.menu.OverlayContextMenu
import io.github.suqi8.coui.kmp.overlay.OverlayListDialog
import io.github.suqi8.coui.kmp.theme.COUITheme
import java.io.File

/** ColorOS 17 版歷史頁 */
@Composable
fun CosHistoryScreen(
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    var entries by remember { mutableStateOf(History.list(ctx)) }
    var deleting by remember { mutableStateOf<HistoryEntry?>(null) }
    var lastDeleting by remember { mutableStateOf<HistoryEntry?>(null) }

    CouiPage(
        title = stringResource(R.string.history_title),
        onBack = onBack,
        topBarStyle = CouiTopBarStyle.Large,
        wide = isWideWindow(),
        overlays = {
            val blur = panelBlur(MaterialBlurDefaults::dialog)
            OverlayListDialog(
                show = deleting != null,
                title = stringResource(R.string.history_delete_title),
                summary = (deleting ?: lastDeleting)?.title.orEmpty(),
                backgroundModifier = blur?.backgroundModifier ?: Modifier,
                backgroundColor = blur?.backgroundColor ?: DialogDefaults.backgroundColor(),
                materialStroke = blur != null,
                items = listOf(
                    ListDialogItem(stringResource(R.string.history_delete_private)),
                    ListDialogItem(stringResource(R.string.history_delete_custom)),
                    ListDialogItem(
                        text = stringResource(R.string.history_delete_both),
                        textColor = COUITheme.colorScheme.error,
                    ),
                ),
                onItemClick = { index ->
                    val entry = deleting ?: lastDeleting ?: return@OverlayListDialog
                    when (index) {
                        0 -> History.deleteFrom(History.internalRoot(ctx), entry)
                        1 -> History.deleteFrom(History.customRoot(ctx), entry, custom = true)
                        else -> {
                            History.deleteFrom(History.internalRoot(ctx), entry)
                            History.deleteFrom(History.externalRoot(ctx), entry)
                            History.deleteFrom(History.customRoot(ctx), entry, custom = true)
                        }
                    }
                    History.remove(ctx, entry.id)
                    entries = History.list(ctx)
                    deleting = null
                },
                negative = DialogButtonBarAction(
                    text = stringResource(R.string.btn_cancel),
                    onClick = { deleting = null },
                ),
                onDismissRequest = { deleting = null },
            )
        },
    ) {
        if (entries.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    title = stringResource(R.string.history_empty),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp),
                )
            }
        } else {
            item(key = "history_group") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                ) {
                    CardListGroup {
                        entries.forEach { entry ->
                            item(key = entry.id) {
                                val interaction = remember(entry.id) { MutableInteractionSource() }
                                OverlayContextMenu(
                                    entries = listOf(
                                        DropdownEntry(
                                            items = listOf(
                                                DropdownItem(
                                                    text = stringResource(R.string.history_share),
                                                    onClick = { shareEntry(ctx, entry) },
                                                    icon = { m ->
                                                        Icon(
                                                            imageVector = COUIIcons.Share,
                                                            contentDescription = null,
                                                            modifier = m,
                                                        )
                                                    },
                                                ),
                                                DropdownItem(
                                                    text = stringResource(R.string.history_delete),
                                                    onClick = {
                                                        lastDeleting = entry
                                                        deleting = entry
                                                    },
                                                    icon = { m ->
                                                        Icon(
                                                            imageVector = COUIIcons.Delete,
                                                            contentDescription = null,
                                                            tint = COUITheme.colorScheme.error,
                                                            modifier = m,
                                                        )
                                                    },
                                                ),
                                            ),
                                        ),
                                    ),
                                    anchorInteractionSource = interaction,
                                ) {
                                    BasicComponent(
                                        title = entry.title.ifBlank { entry.id },
                                        summary = entry.subtitle,
                                        onClick = {},
                                        interactionSource = interaction,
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
