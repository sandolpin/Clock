package com.sandolpin.clock.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * URL を GET して、本文を文字列で返す。通信は IO 用のスレッドで行う。
 * HTTP エラー(404 など)は IOException にする。天気・地名検索・RSS で共通に使う。
 */
suspend fun OkHttpClient.getString(url: HttpUrl): String = withContext(Dispatchers.IO) {
    val request = Request.Builder().url(url).build()
    newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
        response.body.string()
    }
}
