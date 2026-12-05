package com.sandolpin.clock.ui.main

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandolpin.clock.data.settings.AppSettings
import com.sandolpin.clock.data.settings.LocationMode
import com.sandolpin.clock.ui.clock.AnalogClock
import com.sandolpin.clock.ui.clock.DigitalClock
import com.sandolpin.clock.ui.clock.rememberClockFont
import com.sandolpin.clock.ui.theme.ClockBackground
import com.sandolpin.clock.ui.theme.ClockTextSecondary
import com.sandolpin.clock.ui.widget.NewsViewModel
import com.sandolpin.clock.ui.widget.QuakeViewModel
import com.sandolpin.clock.ui.widget.SunSlider
import com.sandolpin.clock.ui.widget.WeatherViewModel
import com.sandolpin.clock.ui.widget.WidgetArea

/**
 * メイン画面。全画面表示・常時点灯の設定を反映し、画面の縦横比でレイアウトを切り替える。
 * 天気の取得と位置情報の権限も、ここから始める。
 */
@Composable
fun MainScreen(
    settings: AppSettings,
    onOpenSettings: () -> Unit,
    weatherViewModel: WeatherViewModel = hiltViewModel(),
    mainViewModel: MainViewModel = hiltViewModel(),
    newsViewModel: NewsViewModel = hiltViewModel(),
    quakeViewModel: QuakeViewModel = hiltViewModel(),
) {
    ImmersiveModeEffect()
    KeepScreenOnEffect(settings.keepScreenOn)

    val clockFont = rememberClockFont(settings.fontFileName, settings.textWeight)
    val weather by weatherViewModel.state.collectAsStateWithLifecycle()
    val pagerUi by mainViewModel.uiState.collectAsStateWithLifecycle()
    val news by newsViewModel.state.collectAsStateWithLifecycle()
    val quake by quakeViewModel.state.collectAsStateWithLifecycle()
    val isOffline by mainViewModel.isOffline.collectAsStateWithLifecycle()
    val offlineDialogVisible by mainViewModel.offlineDialogVisible.collectAsStateWithLifecycle()

    // 「現在地を使う」のときは、位置情報の権限を求める。
    // 求めるのは1回だけ(拒否されたら、指定した地域があればそれを使う)。
    var permissionAsked by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { weatherViewModel.onPermissionResult() }

    LaunchedEffect(settings.locationMode) {
        if (settings.locationMode == LocationMode.CURRENT_LOCATION &&
            !weatherViewModel.hasLocationPermission() &&
            !permissionAsked
        ) {
            permissionAsked = true
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                ),
            )
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ClockBackground),
    ) {
        // 向きの設定ではなく、実際の画面の縦横比で判断する(分割表示や折りたたみ端末にも対応できる)
        val landscape = maxWidth > maxHeight

        val sunSlider: @Composable () -> Unit = {
            SunSlider(location = weather.location, modifier = Modifier.fillMaxSize())
        }
        val analogClock: @Composable () -> Unit = { AnalogClock(settings, Modifier.fillMaxSize()) }
        val digitalClock: @Composable () -> Unit = {
            DigitalClock(
                settings = settings,
                modifier = Modifier.fillMaxSize(),
                font = clockFont,
                horizontalAlignment = if (landscape) Alignment.Start else Alignment.CenterHorizontally,
            )
        }
        val widgetArea: @Composable () -> Unit = {
            WidgetArea(
                settings = settings,
                weather = weather,
                news = news,
                quake = quake,
                isOffline = isOffline,
                pager = pagerUi,
                onUserInteraction = mainViewModel::onUserInteraction,
                onUserSettled = mainViewModel::onUserSettled,
                onNewsUserSettled = mainViewModel::onNewsItemSettled,
            )
        }

        if (landscape) {
            LandscapeLayout(
                showSunSlider = settings.showSunSlider,
                showAnalog = settings.showAnalogClock,
                analogPosition = settings.analogPosition,
                noAnalogLayout = settings.noAnalogLayout,
                sunSlider = sunSlider,
                analogClock = analogClock,
                digitalClock = digitalClock,
                widgetArea = widgetArea,
            )
        } else {
            PortraitLayout(
                showSunSlider = settings.showSunSlider,
                showAnalog = settings.showAnalogClock,
                sunSlider = sunSlider,
                analogClock = analogClock,
                digitalClock = digitalClock,
                widgetArea = widgetArea,
            )
        }

        // 右下: 設定ボタン(オフラインのときは、左隣に注意アイコンも並ぶ)
        StatusIcons(
            isOffline = isOffline,
            onWarningClick = mainViewModel::onOfflineIconClick,
            onSettingsClick = onOpenSettings,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(4.dp),
        )

        // オフラインのお知らせ。アイコンの上あたり(右下)に出す
        AnimatedVisibility(
            visible = isOffline && offlineDialogVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 24.dp, end = 24.dp, bottom = 64.dp),
        ) {
            OfflineDialog(onDismiss = mainViewModel::onOfflineDialogDismiss)
        }
    }
}

/** 時計とウィジェットの間の区切り線。 */
@Composable
internal fun ClockDivider() {
    HorizontalDivider(color = Color(0xFF3A3A3A), thickness = 2.dp)
}
