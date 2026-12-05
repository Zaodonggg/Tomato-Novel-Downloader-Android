package com.caspion.tomato

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 查看日誌：等級篩選 + INFO/DEBUG 標籤 + 時間 */
@Composable
fun LogScreen(topPadding: Dp = 0.dp, onBack: () -> Unit) {
    val hintColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    var filter by remember { mutableIntStateOf(0) }
    val levels = listOf('I', 'D', 'W', 'E')

    val all = remember { Logger.entries() }
    val entries = remember(all, filter) {
        if (filter == 0) all else all.filter { it.level == levels[filter - 1] }
    }

    BoxContainer(topPadding) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 24.dp, top = 20.dp, bottom = 4.dp),
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Symbol(
                        symbol = MiuixIcons.Symbol.ChevronBackward,
                        contentDescription = stringResource(R.string.web_back),
                        tint = MiuixTheme.colorScheme.onBackground,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.log_dialog_title),
                    style = MiuixTheme.textStyles.title1,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
                )
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                OverlayDropdownPreference(
                    items = listOf(
                        stringResource(R.string.log_all),
                        "INFO",
                        "DEBUG",
                        "WARN",
                        "ERROR",
                    ),
                    selectedIndex = filter,
                    title = stringResource(R.string.log_level_title),
                    onSelectedIndexChange = { filter = it },
                )
            }
        }

        if (entries.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.log_empty),
                    style = MiuixTheme.textStyles.footnote2,
                    color = hintColor,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }
        } else {
            items(entries) { entry ->
                val (chipText, chipBg, chipFg) = when (entry.level) {
                    'D' -> Triple("DEBUG", Color(0xFFE3F2FD), Color(0xFF1565C0))
                    'W' -> Triple("WARN", Color(0xFFFFF3E0), Color(0xFFE65100))
                    'E' -> Triple("ERROR", Color(0xFFFFEBEE), Color(0xFFC62828))
                    else -> Triple("INFO", Color(0xFFE8F5E9), Color(0xFF2E7D32))
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = chipText,
                                style = MiuixTheme.textStyles.footnote2,
                                color = chipFg,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(chipBg)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = entry.time,
                                style = MiuixTheme.textStyles.footnote2,
                                color = hintColor,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = entry.message,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxContainer(topPadding: Dp, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topPadding, bottom = 24.dp),
            content = content,
        )
    }
}
