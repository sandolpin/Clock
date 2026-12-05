package com.sandolpin.clock.ui.main

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.sandolpin.clock.data.settings.KeepScreenOnMode

/**
 * この画面を表示している間、ステータスバーとナビゲーションバーを隠す(全画面表示)。
 * 画面の端をスワイプすると一時的に表示される。この画面を離れると元に戻る。
 */
@Composable
fun ImmersiveModeEffect() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

/**
 * 設定に応じて、画面の常時点灯をオン/オフする。
 * 「充電中のみ」のときは、充電器につながっている間だけ点灯し続ける。
 */
@Composable
fun KeepScreenOnEffect(mode: KeepScreenOnMode) {
    val charging by rememberIsCharging(enabled = mode == KeepScreenOnMode.CHARGING_ONLY)
    val keepOn = when (mode) {
        KeepScreenOnMode.ALWAYS -> true
        KeepScreenOnMode.CHARGING_ONLY -> charging
        KeepScreenOnMode.NEVER -> false
    }

    val view = LocalView.current
    DisposableEffect(view, keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }
}

/**
 * 充電中かどうか。バッテリー状態のお知らせ(ブロードキャスト)を受け取って更新する。
 * enabled が false の間は、受け取りを登録しない。
 */
@Composable
private fun rememberIsCharging(enabled: Boolean): State<Boolean> {
    val context = LocalContext.current
    val charging = remember { mutableStateOf(false) }

    DisposableEffect(context, enabled) {
        if (!enabled) {
            charging.value = false
            return@DisposableEffect onDispose { }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                charging.value = intent.isPlugged()
            }
        }
        // 登録の戻り値は「現在のバッテリー状態」なので、これで最初の値を決める
        val current = ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        charging.value = current?.isPlugged() ?: false
        onDispose { context.unregisterReceiver(receiver) }
    }
    return charging
}

/** 充電器(AC・USB・ワイヤレス)につながっているか。 */
private fun Intent.isPlugged(): Boolean = getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
