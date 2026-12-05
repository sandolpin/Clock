// プロジェクト全体のビルド設定。各プラグインはここで宣言だけして、app モジュールで適用する。
// AGP 9 は Kotlin 対応を内蔵しているため、org.jetbrains.kotlin.android は使わない。
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
