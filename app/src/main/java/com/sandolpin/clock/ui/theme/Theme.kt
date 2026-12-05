package com.sandolpin.clock.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.sandolpin.clock.data.settings.DarkMode

/**
 * アプリのテーマ。色は端末の壁紙から作る Dynamic Color(Android 12以降なので常に使える)。
 * ダークモード設定は、設定画面とダイアログに適用される。時計画面は別途、黒で描画する。
 */
@Composable
fun ClockTheme(
    darkMode: DarkMode,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (darkMode) {
        DarkMode.ON -> true
        DarkMode.OFF -> false
        DarkMode.SYSTEM -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val colorScheme = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

    // 明るい設定画面のとき、ステータスバーの文字が白で読めなくなるのを防ぐ
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !darkTheme
        controller.isAppearanceLightNavigationBars = !darkTheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content,
    )
}
