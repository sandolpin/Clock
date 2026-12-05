package com.sandolpin.clock.data.quake

import kotlinx.serialization.Serializable

/**
 * P2P地震情報 JSON API v2 の「地震情報(code 551)」。
 * 使う項目だけを書いている(ほかの項目は、AppModule の Json 設定 ignoreUnknownKeys で読み飛ばす)。
 * 既定値は、項目が無い・null のときの値(coerceInputValues と組み合わせて落ちないようにする)。
 */
@Serializable
data class QuakeDto(
    val id: String = "",
    val code: Int = 0,
    /** 情報を受け取った時刻 "yyyy/MM/dd HH:mm:ss.SSS"。並べ替えに使う */
    val time: String = "",
    val issue: IssueDto = IssueDto(),
    val earthquake: EarthquakeDto = EarthquakeDto(),
    val points: List<PointDto> = emptyList(),
)

@Serializable
data class IssueDto(
    /**
     * 情報の種類。ScalePrompt(震度速報) / Destination(震源に関する情報) /
     * ScaleAndDestination(震度・震源に関する情報) / DetailScale(各地の震度に関する情報) /
     * Foreign(遠地地震) / Other(その他)
     */
    val type: String = "",
)

@Serializable
data class EarthquakeDto(
    /** 発生時刻 "yyyy/MM/dd HH:mm:ss" */
    val time: String = "",
    val hypocenter: HypocenterDto? = null,
    /** 最大震度(10〜70)。-1 は「震度情報なし」 */
    val maxScale: Int = -1,
)

@Serializable
data class HypocenterDto(
    val name: String = "",
    /** 震源の深さ(km)。-1 = 不明、0 = ごく浅い */
    val depth: Int = -1,
    /** マグニチュード。-1 = 不明 */
    val magnitude: Double = -1.0,
)

@Serializable
data class PointDto(
    val pref: String = "",
    val scale: Int = -1,
)
