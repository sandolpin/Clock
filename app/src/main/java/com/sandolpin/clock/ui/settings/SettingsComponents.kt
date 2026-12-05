package com.sandolpin.clock.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** 設定画面の共通の枠(タイトルバー + 戻るボタン + スクロールする本文)。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            content = content,
        )
    }
}

@Composable
fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}

/** 項目の下に出す補足の小さな文章。 */
@Composable
fun SettingsNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

private fun disabledAlpha(enabled: Boolean) = if (enabled) 1f else 0.38f

@Composable
fun SettingsNavItem(
    title: String,
    supporting: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = if (supporting != null) {
            { Text(supporting) }
        } else null,
        leadingContent = if (icon != null) {
            { Icon(icon, contentDescription = null) }
        } else null,
        trailingContent = {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        },
        modifier = Modifier
            .alpha(disabledAlpha(enabled))
            .clickable(enabled = enabled, onClick = onClick),
    )
}

@Composable
fun SettingsSwitchItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    supporting: String? = null,
    enabled: Boolean = true,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = if (supporting != null) {
            { Text(supporting) }
        } else null,
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        modifier = Modifier
            .alpha(disabledAlpha(enabled))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
    )
}

@Composable
fun SettingsCheckboxItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    ListItem(
        headlineContent = { Text(title) },
        trailingContent = { Checkbox(checked = checked, onCheckedChange = null, enabled = enabled) },
        modifier = Modifier
            .alpha(disabledAlpha(enabled))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            ),
    )
}

/**
 * 選択肢から1つ選ぶ項目。タップするとラジオボタンのダイアログが開く。
 * summary を渡すと、現在の選択のかわりにその文字を表示する。
 */
@Composable
fun <T> SettingsChoiceItem(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
    enabled: Boolean = true,
    summary: String? = null,
    describe: (T) -> String? = { null },
    trailing: (@Composable () -> Unit)? = null,
    optionPreview: (@Composable (T) -> Unit)? = null,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }

    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(summary ?: label(selected)) },
        trailingContent = trailing,
        modifier = Modifier
            .alpha(disabledAlpha(enabled))
            .clickable(enabled = enabled) { showDialog = true },
    )

    if (showDialog) {
        SettingsDialog(title = title, onDismiss = { showDialog = false }) {
            Column(modifier = Modifier.selectableGroup()) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = option == selected,
                                role = Role.RadioButton,
                                onClick = {
                                    onSelected(option)
                                    showDialog = false
                                },
                            )
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label(option), style = MaterialTheme.typography.bodyLarge)
                            val description = describe(option)
                            if (description != null) {
                                Text(
                                    description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        // 選択肢ごとの見本(秒針アニメーションの動きなど)
                        if (optionPreview != null) {
                            Spacer(Modifier.width(12.dp))
                            optionPreview(option)
                        }
                    }
                }
            }
        }
    }
}

/**
 * スライダー項目。ドラッグ中は画面内の値だけ動かし、指を離したときに1回だけ保存する
 * (ドラッグ中に毎フレーム保存すると無駄な書き込みになるため)。
 */
@Composable
fun SettingsSliderItem(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueLabel: (Float) -> String,
    onCommit: (Float) -> Unit,
    enabled: Boolean = true,
) {
    var dragValue by remember(value) { mutableFloatStateOf(value) }

    ListItem(
        headlineContent = { Text(title) },
        supportingContent = {
            Column {
                Text(valueLabel(dragValue))
                Slider(
                    value = dragValue,
                    onValueChange = { dragValue = it },
                    onValueChangeFinished = { onCommit(dragValue) },
                    valueRange = valueRange,
                    steps = steps,
                    enabled = enabled,
                )
            }
        },
        modifier = Modifier.alpha(disabledAlpha(enabled)),
    )
}

/** 文字を入力する項目(RSSのURLなど)。validate がエラー文を返す間は保存できない。 */
@Composable
fun SettingsTextFieldItem(
    title: String,
    value: String,
    onConfirm: (String) -> Unit,
    validate: (String) -> String? = { null },
    enabled: Boolean = true,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }

    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(value, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        modifier = Modifier
            .alpha(disabledAlpha(enabled))
            .clickable(enabled = enabled) { showDialog = true },
    )

    if (showDialog) {
        var text by rememberSaveable(value) { mutableStateOf(value) }
        val error = validate(text.trim())
        SettingsDialog(
            title = title,
            onDismiss = { showDialog = false },
            closeLabel = "キャンセル",
            confirmLabel = "保存",
            confirmEnabled = error == null,
            onConfirm = {
                onConfirm(text.trim())
                showDialog = false
            },
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                isError = error != null,
                supportingText = if (error != null) {
                    { Text(error) }
                } else null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
