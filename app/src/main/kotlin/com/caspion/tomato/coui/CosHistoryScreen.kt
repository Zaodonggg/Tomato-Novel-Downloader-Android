package com.caspion.tomato.coui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.caspion.tomato.History
import com.caspion.tomato.HistoryEntry
import com.caspion.tomato.R
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Button
import io.github.suqi8.coui.kmp.basic.ButtonDefaults
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Share
import io.github.suqi8.coui.kmp.menu.OverlayContextMenu
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController
import java.io.File

/** ColorOS 17 版歷史頁 */
@Composable
fun CosHistoryScreen(
    isDark: Boolean,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    var entries by remember { mutableStateOf(History.list(ctx)) }
    var deleting by remember { mutableStateOf<HistoryEntry?>(null) }
    val controller = remember(isDark) {
        ThemeController(if (isDark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
    }

    COUITheme(controller = controller) {
        CouiPageScaffold(
            title = stringResource(R.string.history_title),
            topBarStyle = CouiTopBarStyle.Small,
            onBack = onBack,
        ) { scope ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(scope.contentPadding),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                if (entries.isEmpty()) {
                    item {
                        Card(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            BasicComponent(title = stringResource(R.string.history_empty))
                        }
                    }
                } else {
                    items(entries, key = { it.id }) { entry ->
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
                                            onClick = { deleting = entry },
                                            icon = { m ->
                                                Icon(
                                                    imageVector = COUIIcons.Delete,
                                                    contentDescription = null,
                                                    modifier = m,
                                                )
                                            },
                                        ),
                                    ),
                                ),
                            ),
                            anchorInteractionSource = interaction,
                        ) {
                            Card(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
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

        deleting?.let { entry ->
            OverlayDialog(
                show = true,
                title = stringResource(R.string.history_delete_title),
                onDismissRequest = { deleting = null },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        text = stringResource(R.string.history_delete_private),
                        onClick = {
                            History.deleteFrom(History.internalRoot(ctx), entry)
                            History.remove(ctx, entry.id)
                            entries = History.list(ctx)
                            deleting = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        text = stringResource(R.string.history_delete_custom),
                        onClick = {
                            History.deleteFrom(History.customRoot(ctx), entry)
                            History.remove(ctx, entry.id)
                            entries = History.list(ctx)
                            deleting = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            History.deleteFrom(History.internalRoot(ctx), entry)
                            History.deleteFrom(History.externalRoot(ctx), entry)
                            History.deleteFrom(History.customRoot(ctx), entry)
                            History.remove(ctx, entry.id)
                            entries = History.list(ctx)
                            deleting = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(
                            color = Color(0xFFD32F2F),
                            contentColor = Color.White,
                        ),
                    ) {
                        io.github.suqi8.coui.kmp.basic.Text(stringResource(R.string.history_delete_both))
                    }
                    TextButton(
                        text = stringResource(R.string.btn_cancel),
                        onClick = { deleting = null },
                        modifier = Modifier.fillMaxWidth(),
                    )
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
