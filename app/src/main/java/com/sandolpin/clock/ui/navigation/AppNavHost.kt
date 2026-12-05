package com.sandolpin.clock.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.sandolpin.clock.data.settings.AppSettings
import com.sandolpin.clock.data.settings.SettingsUpdate
import com.sandolpin.clock.ui.main.MainScreen
import com.sandolpin.clock.ui.settings.AnalogSettingsScreen
import com.sandolpin.clock.ui.settings.DigitalSettingsScreen
import com.sandolpin.clock.ui.settings.GeneralSettingsScreen
import com.sandolpin.clock.ui.settings.RegionSearchScreen
import com.sandolpin.clock.ui.settings.SettingsScreen
import com.sandolpin.clock.ui.settings.WidgetSettingsScreen

private object Routes {
    const val MAIN = "main"
    const val SETTINGS = "settings"
    const val SETTINGS_GENERAL = "settings/general"
    const val SETTINGS_ANALOG = "settings/analog"
    const val SETTINGS_DIGITAL = "settings/digital"
    const val SETTINGS_WIDGET = "settings/widget"
    const val REGION_SEARCH = "settings/region"
}

/** 画面の行き来(メイン ⇄ 設定 ⇄ 各サブ画面)を管理する。 */
@Composable
fun AppNavHost(
    settings: AppSettings,
    onUpdate: SettingsUpdate,
) {
    val navController = rememberNavController()
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(navController = navController, startDestination = Routes.MAIN) {
        composable(Routes.MAIN) {
            MainScreen(
                settings = settings,
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = back,
                onOpenGeneral = { navController.navigate(Routes.SETTINGS_GENERAL) },
                onOpenAnalog = { navController.navigate(Routes.SETTINGS_ANALOG) },
                onOpenDigital = { navController.navigate(Routes.SETTINGS_DIGITAL) },
                onOpenWidget = { navController.navigate(Routes.SETTINGS_WIDGET) },
            )
        }
        composable(Routes.SETTINGS_GENERAL) {
            GeneralSettingsScreen(settings = settings, onUpdate = onUpdate, onBack = back)
        }
        composable(Routes.SETTINGS_ANALOG) {
            AnalogSettingsScreen(settings = settings, onUpdate = onUpdate, onBack = back)
        }
        composable(Routes.SETTINGS_DIGITAL) {
            DigitalSettingsScreen(settings = settings, onUpdate = onUpdate, onBack = back)
        }
        composable(Routes.SETTINGS_WIDGET) {
            WidgetSettingsScreen(
                settings = settings,
                onUpdate = onUpdate,
                onBack = back,
                onOpenRegionSearch = { navController.navigate(Routes.REGION_SEARCH) },
            )
        }
        composable(Routes.REGION_SEARCH) {
            RegionSearchScreen(onBack = back)
        }
    }
}
