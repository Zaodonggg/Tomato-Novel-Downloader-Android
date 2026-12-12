package com.caspion.tomato.coui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.caspion.tomato.AppInfo
import com.caspion.tomato.Downloader
import com.caspion.tomato.Ports
import com.caspion.tomato.R
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.BasicComponentDefaults
import io.github.suqi8.coui.kmp.basic.Button
import io.github.suqi8.coui.kmp.basic.ButtonDefaults
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.LinearProgressIndicator
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.blur.MaterialBlurDefaults
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.theme.COUITheme
import java.io.File

/** ColorOS 17 版首頁 */
@Composable
fun CosHomePage(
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
    onPortSaved: (Int) -> Unit,
    onPasswordSaved: (String) -> Unit,
    onDataDirSaved: (String) -> Unit,
    onPickDir: () -> Unit,
) {
    val ctx = LocalContext.current
    var showPort by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showDataDir by remember { mutableStateOf(false) }

    CouiPage(
        title = stringResource(R.string.app_name),
        topBarStyle = CouiTopBarStyle.Large,
        wide = isWideWindow(),
        overlays = {
            CosPortDialog(
                show = showPort,
                initial = portText,
                onDismiss = { showPort = false },
                onSave = {
                    showPort = false
                    onPortSaved(it)
                },
            )
            CosPasswordDialog(
                show = showPassword,
                initial = password,
                onDismiss = { showPassword = false },
                onSave = {
                    showPassword = false
                    onPasswordSaved(it)
                },
            )
            CosDataDirDialog(
                show = showDataDir,
                initial = dataDirPath,
                onDismiss = { showDataDir = false },
                onSave = {
                    showDataDir = false
                    onDataDirSaved(it)
                },
            )
        },
    ) {
        item(key = "status") {
            PreferenceCategory(title = stringResource(R.string.section_status))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        BasicComponent(
                            title = statusLabel,
                            summary = binaryLine,
                            endActions = {
                                if (binaryUpdate != null) {
                                    Text(
                                        text = stringResource(R.string.bin_update_available, binaryUpdate),
                                        style = COUITheme.textStyles.bodyS,
                                        color = COUITheme.colorScheme.primary,
                                    )
                                }
                            },
                            bottomAction = if (busy || progress != null) {
                                {
                                    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                        LinearProgressIndicator(
                                            modifier = Modifier.fillMaxWidth(),
                                            progress = progress,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = progress?.let {
                                                stringResource(R.string.progress_percent, (it * 100).toInt())
                                            } ?: stringResource(R.string.progress_working),
                                            style = COUITheme.textStyles.bodyXS,
                                            color = COUITheme.colorScheme.labelSecondary,
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }

        item(key = "connection") {
            PreferenceCategory(title = stringResource(R.string.section_connection))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.row_port),
                            summary = stringResource(R.string.row_port_value, portText),
                            onClick = { showPort = true },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.row_password),
                            summary = if (password.isEmpty()) {
                                stringResource(R.string.password_unset)
                            } else {
                                stringResource(R.string.password_set)
                            },
                            onClick = { showPassword = true },
                        )
                    }
                    item {
                        OverlayDropdownPreference(
                            items = listOf(
                                stringResource(R.string.save_path_pick),
                                stringResource(R.string.save_path_custom),
                            ),
                            selectedIndex = -1,
                            title = stringResource(R.string.row_data_dir),
                            summary = dataDirPath,
                            onSelectedIndexChange = { index ->
                                if (index == 0) onPickDir() else showDataDir = true
                            },
                        )
                    }
                }
            }
        }

        item(key = "actions") {
            PreferenceCategory(title = stringResource(R.string.section_actions))
            Button(
                onClick = onPrimary,
                enabled = !busy && !portIssue,
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
            ) {
                Text(if (running) stringResource(R.string.btn_open) else stringResource(R.string.btn_start))
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        BasicComponent(
                            title = stringResource(R.string.btn_stop),
                            enabled = running && !busy,
                            onClick = onStop,
                        )
                    }
                    item {
                        BasicComponent(
                            title = stringResource(R.string.btn_update_backend),
                            enabled = !busy,
                            onClick = onUpdateBackend,
                        )
                    }
                }
            }
        }

        if (errorText != null) {
            item(key = "error") {
                PreferenceCategory(title = stringResource(R.string.section_error))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                ) {
                    CardListGroup {
                        item {
                            BasicComponent(
                                title = errorText,
                                titleColor = BasicComponentDefaults.titleColor(color = COUITheme.colorScheme.error),
                            )
                        }
                        item {
                            BasicComponent(
                                title = stringResource(R.string.btn_retry),
                                enabled = !busy,
                                onClick = onPrimary,
                            )
                        }
                    }
                }
            }
        }

        item(key = "footer") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.footer_text),
                    style = COUITheme.textStyles.bodyXS,
                    color = COUITheme.colorScheme.labelTertiary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = AppInfo.version(ctx),
                    style = COUITheme.textStyles.bodyXS,
                    color = COUITheme.colorScheme.labelTertiary,
                )
            }
        }

        item(key = "bottom_bar_clearance") {
            Spacer(Modifier.height(72.dp))
        }
    }
}

@Composable
private fun CosPortDialog(
    show: Boolean,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    LaunchedEffect(show, initial) { if (show) draft = initial }
    val issue = Ports.validate(draft)
    val blur = panelBlur(MaterialBlurDefaults::dialog)
    OverlayDialog(
        show = show,
        title = stringResource(R.string.dialog_port_title),
        summary = stringResource(R.string.dialog_port_summary),
        backgroundModifier = blur?.backgroundModifier ?: Modifier,
        backgroundColor = blur?.backgroundColor ?: DialogDefaults.backgroundColor(),
        materialStroke = blur != null,
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                TextField(
                    value = draft,
                    onValueChange = { input -> draft = input.filter { it in '0'..'9' }.take(5) },
                    label = stringResource(R.string.dialog_port_label),
                    backgroundMode = TextFieldMode.Line,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                issue?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(it.message),
                        style = COUITheme.textStyles.bodyS,
                        color = COUITheme.colorScheme.error,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            DialogButtonBar(
                negative = DialogButtonBarAction(stringResource(R.string.btn_cancel), onClick = onDismiss),
                positive = DialogButtonBarAction(
                    text = stringResource(R.string.btn_save),
                    enabled = issue == null,
                    recommended = true,
                ) { onSave(Ports.toInt(draft)) },
            )
        }
    }
}

@Composable
private fun CosPasswordDialog(
    show: Boolean,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    LaunchedEffect(show, initial) { if (show) draft = initial }
    val blur = panelBlur(MaterialBlurDefaults::dialog)
    OverlayDialog(
        show = show,
        title = stringResource(R.string.dialog_password_title),
        summary = stringResource(R.string.dialog_password_summary),
        backgroundModifier = blur?.backgroundModifier ?: Modifier,
        backgroundColor = blur?.backgroundColor ?: DialogDefaults.backgroundColor(),
        materialStroke = blur != null,
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                TextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = stringResource(R.string.dialog_password_label),
                    backgroundMode = TextFieldMode.Line,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.dialog_password_hint),
                    style = COUITheme.textStyles.bodyS,
                    color = COUITheme.colorScheme.labelSecondary,
                )
            }
            Spacer(Modifier.height(16.dp))
            DialogButtonBar(
                negative = DialogButtonBarAction(stringResource(R.string.btn_cancel), onClick = onDismiss),
                positive = DialogButtonBarAction(stringResource(R.string.btn_save), recommended = true) {
                    onSave(draft)
                },
            )
        }
    }
}

@Composable
private fun CosDataDirDialog(
    show: Boolean,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    val ctx = LocalContext.current
    LaunchedEffect(show, initial) {
        if (show) {
            draft = initial
            error = null
        }
    }
    val blur = panelBlur(MaterialBlurDefaults::dialog)
    OverlayDialog(
        show = show,
        title = stringResource(R.string.dialog_data_title),
        summary = stringResource(R.string.dialog_data_summary),
        backgroundModifier = blur?.backgroundModifier ?: Modifier,
        backgroundColor = blur?.backgroundColor ?: DialogDefaults.backgroundColor(),
        materialStroke = blur != null,
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                TextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = stringResource(R.string.dialog_data_label),
                    backgroundMode = TextFieldMode.Line,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.dialog_data_hint),
                    style = COUITheme.textStyles.bodyS,
                    color = COUITheme.colorScheme.labelSecondary,
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = it,
                        style = COUITheme.textStyles.bodyS,
                        color = COUITheme.colorScheme.error,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            DialogButtonBar(
                negative = DialogButtonBarAction(stringResource(R.string.btn_cancel), onClick = onDismiss),
                positive = DialogButtonBarAction(stringResource(R.string.btn_save), recommended = true) {
                    val path = draft.trim()
                    when {
                        !path.startsWith("/") -> error = ctx.getString(R.string.dialog_data_error_abs)
                        !Downloader.ensureWritable(File(path)) -> error = ctx.getString(R.string.dialog_data_error_write)
                        else -> onSave(path)
                    }
                },
            )
        }
    }
}
