package com.sandolpin.clock.data.settings

import com.sandolpin.clock.data.news.NhkCategory
import kotlinx.serialization.Serializable

/** 設定を書き換える関数の型。「今の設定を受け取って、新しい設定を返す」形で渡す。 */
typealias SettingsUpdate = ((AppSettings) -> AppSettings) -> Unit

enum class DarkMode(val label: String) {
    ON("ON"),
    OFF("OFF"),
    SYSTEM("システムに合わせる"),
}

enum class KeepScreenOnMode(val label: String, val description: String) {
    ALWAYS("常に点灯する", "アプリを開いている間、画面を消しません"),
    CHARGING_ONLY("充電中のみ点灯する", "充電していないときは通常どおり画面が消えます"),
    NEVER("点灯しない", "通常のスリープ設定に従います"),
}

enum class SecondHandAnimation(val label: String, val description: String) {
    CONTINUOUS("パターン1:連続", "なめらかに動き続けます"),
    STEP("パターン2:ステップ", "1秒ごとに進みます(省電力)"),
    ORIGINAL("パターン3:オリジナル1", "0.5秒待ってから、0.5秒で進みます(最後にゆっくり止まる)"),
    ORIGINAL_LINEAR("パターン4:オリジナル2", "0.5秒待ってから、0.5秒で一定の速さで進みます"),
}

/** アナログ時計を置く側(横向きのとき)。 */
enum class AnalogPosition(val label: String) {
    LEFT("左"),
    RIGHT("右"),
}

/** アナログ時計を非表示にしたときのレイアウト(横向きのとき)。 */
enum class NoAnalogLayout(val label: String, val description: String) {
    STACKED("パターン1", "デジタル時計の下にウィジェットを並べます"),
    SIDE_BY_SIDE("パターン2", "左にデジタル時計、右にウィジェットを並べます"),
}

enum class DateFormatType(val label: String) {
    KANJI_WEEKDAY("2026/12/3 (木)"),
    ENGLISH_WEEKDAY("2026/12/3 (Thu)"),
    MONTH_DAY("12/3"),
}

/** ウィジェット領域に表示できるページ。上から表示順。 */
enum class WidgetPage(val label: String) {
    CURRENT_WEATHER("今の天気"),
    HOURLY("1時間ごとの予報"),
    DAILY("日ごとの予報"),
    NEWS("ニュース"),
    QUAKE("地震情報"),
}

enum class SwitchAnimation(val label: String) {
    FADE("フェード"),
    SLIDE("スライド"),
}

enum class LocationMode(val label: String) {
    CURRENT_LOCATION("現在地を使う"),
    SPECIFIED("指定した地域を使う"),
}

/**
 * 割り込み(強制切り替え)の下限にできる震度。
 * code は P2P地震情報の scale 値(10=震度1 … 45=5弱, 50=5強, 55=6弱, 60=6強, 70=7)に合わせる。
 */
enum class QuakeScale(val code: Int, val label: String) {
    SCALE_3(30, "震度3"),
    SCALE_4(40, "震度4"),
    SCALE_5_LOWER(45, "震度5弱"),
    SCALE_5_UPPER(50, "震度5強"),
    SCALE_6_LOWER(55, "震度6弱"),
    SCALE_6_UPPER(60, "震度6強"),
    SCALE_7(70, "震度7");

    companion object {
        fun fromCode(code: Int): QuakeScale = entries.firstOrNull { it.code == code } ?: SCALE_3
    }
}

/** 天気の地域。Open-Meteo の地名検索(Geocoding API)の結果から作る。 */
@Serializable
data class Region(
    val name: String,
    val admin: String? = null,
    val country: String? = null,
    val latitude: Double,
    val longitude: Double,
    val timezone: String? = null,
) {
    /** 画面に出す名前。例: "前橋市 群馬県" */
    fun displayName(): String = listOfNotNull(name, admin).joinToString(" ")

    /** 補足の説明。例: "群馬県, 日本" */
    fun description(): String = listOfNotNull(admin, country).joinToString(", ")

    /** 同じ地域か(履歴の重複を防ぐために使う) */
    fun isSameAs(other: Region): Boolean =
        name == other.name &&
            kotlin.math.abs(latitude - other.latitude) < 0.001 &&
            kotlin.math.abs(longitude - other.longitude) < 0.001
}

object AutoSwitchOptions {
    val seconds = listOf(10, 15, 20, 25, 30, 60)
    fun label(seconds: Int): String = if (seconds >= 60) "${seconds / 60}分" else "${seconds}秒"
}

object NewsCountOptions {
    val counts = listOf(3, 4, 5)
}

/** アプリの全設定。DataStore に保存され、画面は Flow で最新の値を受け取る。 */
data class AppSettings(
    // 全般
    val darkMode: DarkMode = DarkMode.SYSTEM,
    val keepScreenOn: KeepScreenOnMode = KeepScreenOnMode.CHARGING_ONLY,

    // アナログ時計
    val showAnalogClock: Boolean = true,
    val analogPosition: AnalogPosition = AnalogPosition.LEFT,
    val noAnalogLayout: NoAnalogLayout = NoAnalogLayout.STACKED,
    val analogScale: Float = 1.0f, // 0.5〜1.0(1.0 で領域いっぱい)
    val showMinuteTicks: Boolean = true,
    val showSecondHand: Boolean = true,
    val secondHandAnimation: SecondHandAnimation = SecondHandAnimation.STEP,
    val useDeviceColorForSecondHand: Boolean = false,

    // デジタル時計
    val fontFileName: String? = null, // アプリ内にコピーしたフォントのファイル名(段階8)
    val fontDisplayName: String? = null,
    val textWeight: Int = 700, // 100〜900
    val textScale: Float = 1.0f, // 0.5〜1.25(1.25 で領域いっぱい)
    val showSeconds: Boolean = true,
    val dateFormat: DateFormatType = DateFormatType.KANJI_WEEKDAY,

    // ウィジェット
    val visiblePages: Set<WidgetPage> = WidgetPage.entries.toSet(),
    val autoSwitch: Boolean = true,
    val autoSwitchSeconds: Int = 15,
    val switchAnimation: SwitchAnimation = SwitchAnimation.SLIDE,

    // 天気
    val showSunSlider: Boolean = true,
    val locationMode: LocationMode = LocationMode.CURRENT_LOCATION,
    val region: Region? = null,
    val regionHistory: List<Region> = emptyList(),

    // ニュース
    val newsRssUrl: String = NhkCategory.MAIN.url,
    val newsCount: Int = 5,

    // 地震
    val quakeInterruptEnabled: Boolean = true,
    val quakeInterruptMinScale: Int = QuakeScale.SCALE_3.code,
)
