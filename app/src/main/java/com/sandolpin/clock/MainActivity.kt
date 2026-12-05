package com.sandolpin.clock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandolpin.clock.ui.navigation.AppNavHost
import com.sandolpin.clock.ui.settings.SettingsViewModel
import com.sandolpin.clock.ui.theme.ClockTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * 唯一の Activity。設定を読み込み、テーマと画面遷移を組み立てる。
 * 全画面表示・常時点灯・縦横レイアウトは、段階2で追加する。
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val settingsViewModel: SettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val current = settings
            if (current == null) {
                // 設定の読み込み中(ごく短い間)は黒い画面を出しておく
                Box(modifier = Modifier.fillMaxSize().background(Color.Black))
            } else {
                ClockTheme(darkMode = current.darkMode) {
                    AppNavHost(settings = current, onUpdate = settingsViewModel::update)
                }
            }
        }
    }
}
