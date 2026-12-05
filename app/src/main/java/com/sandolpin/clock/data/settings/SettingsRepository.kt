package com.sandolpin.clock.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 設定の保存と読み出し。
 * 画面側は settings(Flow)を見るだけ。変更は update { 今の設定 -> 新しい設定 } で行う。
 */
@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val json: Json,
) {
    val settings: Flow<AppSettings> = dataStore.data
        .catch { e ->
            // ファイル読み込みに失敗したら初期設定で続行する
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { it.toSettings() }
        .distinctUntilChanged()

    /** 読み出し→変更→保存を、1回の編集としてまとめて行う(途中で他の更新が割り込まない)。 */
    suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { prefs -> prefs.write(transform(prefs.toSettings())) }
    }

    private object Keys {
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val KEEP_SCREEN_ON = stringPreferencesKey("keep_screen_on")

        val SHOW_SECOND_HAND = booleanPreferencesKey("show_second_hand")
        val SECOND_HAND_ANIMATION = stringPreferencesKey("second_hand_animation")
        val DEVICE_COLOR_SECOND_HAND = booleanPreferencesKey("device_color_second_hand")

        val FONT_FILE_NAME = stringPreferencesKey("font_file_name")
        val SHOW_ANALOG_CLOCK = booleanPreferencesKey("show_analog_clock")
        val ANALOG_POSITION = stringPreferencesKey("analog_position")
        val NO_ANALOG_LAYOUT = stringPreferencesKey("no_analog_layout")
        val ANALOG_SCALE = floatPreferencesKey("analog_scale")
        val SHOW_MINUTE_TICKS = booleanPreferencesKey("show_minute_ticks")
        val FONT_DISPLAY_NAME = stringPreferencesKey("font_display_name")
        val TEXT_WEIGHT = intPreferencesKey("text_weight")
        val TEXT_SCALE = floatPreferencesKey("text_scale")
        val SHOW_SECONDS = booleanPreferencesKey("show_seconds")
        val DATE_FORMAT = stringPreferencesKey("date_format")

        val VISIBLE_PAGES = stringSetPreferencesKey("visible_pages")
        val AUTO_SWITCH = booleanPreferencesKey("auto_switch")
        val AUTO_SWITCH_SECONDS = intPreferencesKey("auto_switch_seconds")
        val SWITCH_ANIMATION = stringPreferencesKey("switch_animation")

        val SHOW_SUN_SLIDER = booleanPreferencesKey("show_sun_slider")
        val LOCATION_MODE = stringPreferencesKey("location_mode")
        val REGION = stringPreferencesKey("region")
        val REGION_HISTORY = stringPreferencesKey("region_history")

        val NEWS_RSS_URL = stringPreferencesKey("news_rss_url")
        val NEWS_COUNT = intPreferencesKey("news_count")

        val QUAKE_INTERRUPT_ENABLED = booleanPreferencesKey("quake_interrupt_enabled")
        val QUAKE_INTERRUPT_MIN_SCALE = intPreferencesKey("quake_interrupt_min_scale")
    }

    /** 保存されていない項目は AppSettings の初期値を使う。 */
    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            darkMode = this[Keys.DARK_MODE].toEnum(d.darkMode),
            keepScreenOn = this[Keys.KEEP_SCREEN_ON].toEnum(d.keepScreenOn),

            showAnalogClock = this[Keys.SHOW_ANALOG_CLOCK] ?: d.showAnalogClock,
            analogPosition = this[Keys.ANALOG_POSITION].toEnum(d.analogPosition),
            noAnalogLayout = this[Keys.NO_ANALOG_LAYOUT].toEnum(d.noAnalogLayout),
            analogScale = (this[Keys.ANALOG_SCALE] ?: d.analogScale).coerceIn(0.5f, 1.0f),
            showMinuteTicks = this[Keys.SHOW_MINUTE_TICKS] ?: d.showMinuteTicks,
            showSecondHand = this[Keys.SHOW_SECOND_HAND] ?: d.showSecondHand,
            secondHandAnimation = this[Keys.SECOND_HAND_ANIMATION].toEnum(d.secondHandAnimation),
            useDeviceColorForSecondHand = this[Keys.DEVICE_COLOR_SECOND_HAND] ?: d.useDeviceColorForSecondHand,

            fontFileName = this[Keys.FONT_FILE_NAME],
            fontDisplayName = this[Keys.FONT_DISPLAY_NAME],
            textWeight = (this[Keys.TEXT_WEIGHT] ?: d.textWeight).coerceIn(100, 900),
            textScale = (this[Keys.TEXT_SCALE] ?: d.textScale).coerceIn(0.5f, 1.25f),
            showSeconds = this[Keys.SHOW_SECONDS] ?: d.showSeconds,
            dateFormat = this[Keys.DATE_FORMAT].toEnum(d.dateFormat),

            visiblePages = this[Keys.VISIBLE_PAGES]
                ?.mapNotNull { name -> WidgetPage.entries.firstOrNull { it.name == name } }
                ?.toSet()
                ?.takeIf { it.isNotEmpty() }
                ?: d.visiblePages,
            autoSwitch = this[Keys.AUTO_SWITCH] ?: d.autoSwitch,
            autoSwitchSeconds = this[Keys.AUTO_SWITCH_SECONDS] ?: d.autoSwitchSeconds,
            switchAnimation = this[Keys.SWITCH_ANIMATION].toEnum(d.switchAnimation),

            showSunSlider = this[Keys.SHOW_SUN_SLIDER] ?: d.showSunSlider,
            locationMode = this[Keys.LOCATION_MODE].toEnum(d.locationMode),
            region = this[Keys.REGION]?.let { runCatching { json.decodeFromString<Region>(it) }.getOrNull() },
            regionHistory = this[Keys.REGION_HISTORY]
                ?.let { runCatching { json.decodeFromString<List<Region>>(it) }.getOrNull() }
                ?: d.regionHistory,

            newsRssUrl = this[Keys.NEWS_RSS_URL] ?: d.newsRssUrl,
            newsCount = this[Keys.NEWS_COUNT] ?: d.newsCount,

            quakeInterruptEnabled = this[Keys.QUAKE_INTERRUPT_ENABLED] ?: d.quakeInterruptEnabled,
            quakeInterruptMinScale = this[Keys.QUAKE_INTERRUPT_MIN_SCALE] ?: d.quakeInterruptMinScale,
        )
    }

    private fun MutablePreferences.write(s: AppSettings) {
        this[Keys.DARK_MODE] = s.darkMode.name
        this[Keys.KEEP_SCREEN_ON] = s.keepScreenOn.name

        this[Keys.SHOW_ANALOG_CLOCK] = s.showAnalogClock
        this[Keys.ANALOG_POSITION] = s.analogPosition.name
        this[Keys.NO_ANALOG_LAYOUT] = s.noAnalogLayout.name
        this[Keys.ANALOG_SCALE] = s.analogScale
        this[Keys.SHOW_MINUTE_TICKS] = s.showMinuteTicks
        this[Keys.SHOW_SECOND_HAND] = s.showSecondHand
        this[Keys.SECOND_HAND_ANIMATION] = s.secondHandAnimation.name
        this[Keys.DEVICE_COLOR_SECOND_HAND] = s.useDeviceColorForSecondHand

        setOrRemove(Keys.FONT_FILE_NAME, s.fontFileName)
        setOrRemove(Keys.FONT_DISPLAY_NAME, s.fontDisplayName)
        this[Keys.TEXT_WEIGHT] = s.textWeight
        this[Keys.TEXT_SCALE] = s.textScale
        this[Keys.SHOW_SECONDS] = s.showSeconds
        this[Keys.DATE_FORMAT] = s.dateFormat.name

        this[Keys.VISIBLE_PAGES] = s.visiblePages.map { it.name }.toSet()
        this[Keys.AUTO_SWITCH] = s.autoSwitch
        this[Keys.AUTO_SWITCH_SECONDS] = s.autoSwitchSeconds
        this[Keys.SWITCH_ANIMATION] = s.switchAnimation.name

        this[Keys.SHOW_SUN_SLIDER] = s.showSunSlider
        this[Keys.LOCATION_MODE] = s.locationMode.name
        setOrRemove(Keys.REGION, s.region?.let { json.encodeToString(it) })
        this[Keys.REGION_HISTORY] = json.encodeToString(s.regionHistory)

        this[Keys.NEWS_RSS_URL] = s.newsRssUrl
        this[Keys.NEWS_COUNT] = s.newsCount

        this[Keys.QUAKE_INTERRUPT_ENABLED] = s.quakeInterruptEnabled
        this[Keys.QUAKE_INTERRUPT_MIN_SCALE] = s.quakeInterruptMinScale
    }

    private fun MutablePreferences.setOrRemove(key: Preferences.Key<String>, value: String?) {
        if (value != null) this[key] = value else remove(key)
    }

    /** 保存された名前から enum を復元する。未知の名前(将来の削除など)は初期値に戻す。 */
    private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
        enumValues<E>().firstOrNull { it.name == this } ?: default
}
