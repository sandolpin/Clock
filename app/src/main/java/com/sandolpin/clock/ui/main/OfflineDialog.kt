package com.sandolpin.clock.ui.main

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sandolpin.clock.ui.theme.ClockTextSecondary

private val CardShape = RoundedCornerShape(18.dp)
private val ButtonShape = RoundedCornerShape(14.dp)
private val ButtonBorder = Color(0xFF8C8C8C)

/**
 * オフラインのときのお知らせ。黒いカードの縁が、白く光る。
 * ダークモードの設定に関係なく、時計画面と同じ黒で表示する。
 */
@Composable
fun OfflineDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    Box(modifier = modifier.widthIn(max = 380.dp)) {
        // 光(白い角丸の板を、ぼかして後ろに敷く)。ぼかしは Android 12以降で使える(minSdk 31 なので常に使える)
        Box(
            modifier = Modifier
                .matchParentSize()
                .blur(radius = 12.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                .background(Color.White.copy(alpha = 0.6f), CardShape),
        )
        // カード本体
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black, CardShape)
                .border(1.dp, Color(0xFF6A6A6A), CardShape)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = "デバイスがオフラインです",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "天気予報などのウィジェット表示は\nご利用になれません。",
                color = ClockTextSecondary,
                fontSize = 16.sp,
                lineHeight = 22.sp,
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // ×(閉じる)
                OutlinedAction(
                    onClick = onDismiss,
                    modifier = Modifier.padding(end = 10.dp),
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "閉じる",
                        tint = ClockTextSecondary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                // 接続設定を開く(端末のWi-Fi設定)
                OutlinedAction(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        } catch (e: ActivityNotFoundException) {
                            // 設定アプリが開けない端末では、何もしない
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = null,
                        tint = ClockTextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.size(10.dp))
                    Text("接続設定を開く", color = ClockTextSecondary, fontSize = 17.sp)
                }
            }
        }
    }
}

/** 灰色の枠だけのボタン(ダイアログ用)。 */
@Composable
private fun OutlinedAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .border(BorderStroke(1.5.dp, ButtonBorder), ButtonShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        content()
    }
}
