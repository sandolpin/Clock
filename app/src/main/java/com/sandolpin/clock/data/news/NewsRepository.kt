package com.sandolpin.clock.data.news

import com.sandolpin.clock.data.network.getString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ニュースの取得と、メモリ上のキャッシュ。
 * 設定画面から戻るたびに取り直さないよう、新しい(1時間以内の)結果があればそれを返す。
 */
@Singleton
class NewsRepository @Inject constructor(
    private val client: OkHttpClient,
) {
    private class Cached(val url: String, val items: List<NewsItem>, val fetchedAtMillis: Long)

    private var cache: Cached? = null

    private val _loadedCount = MutableStateFlow(0)

    /** 実際に読み込めた記事の数。自動切り替えが「ニュースを全件見せる時間」を決めるのに使う。 */
    val loadedCount: StateFlow<Int> = _loadedCount

    /**
     * 記事の一覧を返す。maxAgeMillis 以内の同じURLの結果があればそれを返し、なければ取得する。
     * 失敗したら例外を投げる(通信エラー、URLの間違い、解析エラー、記事が0件)。
     */
    suspend fun get(url: String, maxAgeMillis: Long): List<NewsItem> {
        val cached = cache
        if (cached != null && cached.url == url &&
            System.currentTimeMillis() - cached.fetchedAtMillis < maxAgeMillis
        ) {
            return cached.items
        }

        // 別のURLに変わったときは、前のURLの件数を捨てる
        if (cached?.url != url) _loadedCount.value = 0

        val httpUrl = url.toHttpUrlOrNull() ?: throw IOException("URLが正しくありません")
        val items = RssParser.parse(client.getString(httpUrl))
        if (items.isEmpty()) throw IOException("記事が見つかりません")

        cache = Cached(url, items, System.currentTimeMillis())
        _loadedCount.value = items.size
        return items
    }
}
