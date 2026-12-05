package com.sandolpin.clock.ui.main

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.sandolpin.clock.ui.theme.ClockTextSecondary
import com.sandolpin.clock.ui.theme.WarningColor

/**
 * 右下のアイコン。オフラインのときだけ、歯車の左隣に黄色い注意アイコンを出す。
 * 注意アイコンをタップすると、オフラインのダイアログがもう一度開く。
 */
@Composable
fun StatusIcons(
    isOffline: Boolean,
    onWarningClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (isOffline) {
            IconButton(onClick = onWarningClick) {
                Icon(Icons.Filled.Warning, contentDescription = "オフライン", tint = WarningColor)
            }
        }
        IconButton(onClick = onSettingsClick) {
            Icon(Icons.Filled.Settings, contentDescription = "設定", tint = ClockTextSecondary)
        }
    }
}
