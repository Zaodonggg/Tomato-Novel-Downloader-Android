package com.caspion.tomato.coui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.caspion.tomato.R
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Button
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController

/** ColorOS 17 版首頁 */
@Composable
fun CosHomePage(
    isDark: Boolean,
    statusLabel: String,
    binaryLine: String,
    binaryUpdate: String?,
    busy: Boolean,
    progress: Float?,
    portText: String,
    password: String,
    dataDirPath: String,
    running: Boolean,
    portIssue: Boolean,
    errorText: String?,
    onPrimary: () -> Unit,
    onStop: () -> Unit,
    onUpdateBackend: () -> Unit,
    onPort: () -> Unit,
    onPassword: () -> Unit,
    onPickDir: () -> Unit,
    onCustomDir: () -> Unit,
    topPadding: Dp = 0.dp,
) {
    val controller = remember(isDark) {
        ThemeController(if (isDark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
    }
    COUITheme(controller = controller) {
        CouiPageScaffold(
            title = stringResource(R.string.app_name),
            topBarStyle = CouiTopBarStyle.Large,
        ) { pageScope ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pageScope.contentPadding),
            contentPadding = PaddingValues(bottom = 140.dp),
        ) {
            item {
                Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                    BasicComponent(
                        title = statusLabel,
                        summary = buildString {
                            append(binaryLine)
                            if (progress != null) {
                                append(" · ")
                                append(stringResource(R.string.progress_percent, (progress * 100).toInt()))
                            }
                            binaryUpdate?.let { append(" · ").append(it) }
                        },
                    )
                }
            }
            item { SmallTitle(stringResource(R.string.section_connection)) }
            item {
                Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                    BasicComponent(
                        title = stringResource(R.string.row_port),
                        summary = stringResource(R.string.row_port_value, portText),
                        onClick = onPort,
                    )
                    BasicComponent(
                        title = stringResource(R.string.row_password),
                        summary = if (password.isEmpty()) {
                            stringResource(R.string.password_unset)
                        } else {
                            stringResource(R.string.password_set)
                        },
                        onClick = onPassword,
                    )
                    BasicComponent(
                        title = stringResource(R.string.row_data_dir),
                        summary = dataDirPath,
                        onClick = onPickDir,
                    )
                }
            }
            item { SmallTitle(stringResource(R.string.section_actions)) }
            item {
                Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                    Button(
                        onClick = onPrimary,
                        enabled = !busy && !portIssue,
                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                    ) {
                        Text(
                            if (running) {
                                stringResource(R.string.btn_open)
                            } else {
                                stringResource(R.string.btn_start)
                            },
                        )
                    }
                }
            }
            item {
                Card(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Button(
                        onClick = onStop,
                        enabled = running && !busy,
                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                    ) { Text(stringResource(R.string.btn_stop)) }
                }
            }
            item {
                Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                    Button(
                        onClick = onUpdateBackend,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                    ) { Text(stringResource(R.string.btn_update_backend)) }
                }
            }
            if (errorText != null) {
                item { SmallTitle(stringResource(R.string.section_error)) }
                item {
                    Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                        BasicComponent(title = errorText)
                    }
                }
            }
        }
        }
    }
}
