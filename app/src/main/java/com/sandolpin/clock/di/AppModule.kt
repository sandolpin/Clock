package com.sandolpin.clock.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/** 設定の保存先。ファイル名は "settings"(端末内の datastore/settings.preferences_pb)。 */
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * アプリ全体で共有する部品(シングルトン)を提供するモジュール。
 * Repository や ViewModel は、コンストラクタで型を書くだけでここから受け取れる。
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.settingsDataStore

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        // APIに知らない項目が増えても落ちないようにする
        ignoreUnknownKeys = true
        // null と書かれた項目を既定値で受ける
        coerceInputValues = true
        explicitNulls = false
    }

    /**
     * 共通の HTTP クライアント。
     * 地震情報の WebSocket では、これを newBuilder() で複製して ping 間隔などを追加する予定。
     */
    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
}
