package com.sandolpin.clock.data.news

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

/** ニュース1件。 */
data class NewsItem(
    val title: String,
    /** 概要。RSSに無い、または空のときは空文字 */
    val summary: String,
    /** 記事のURL(QRコードにする) */
    val link: String,
)

/**
 * RSS(2.0 / 1.0)を解析して、記事の一覧にする。標準の XmlPullParser を使うので、追加のライブラリは不要。
 * どこにあっても <item> を拾うので、RSS 2.0 と 1.0(RDF)のどちらでも動く。
 * Atom(<entry>)には対応していない。
 */
object RssParser {

    fun parse(xml: String): List<NewsItem> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(StringReader(xml))
        }

        val items = mutableListOf<NewsItem>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                readItem(parser)?.let { items += it }
            }
            event = parser.next()
        }
        return items
    }

    /** <item> の中を読む。終わりの </item> まで進めて、見出しとリンクが揃っていれば返す。 */
    private fun readItem(parser: XmlPullParser): NewsItem? {
        var title = ""
        var summary = ""
        var link = ""

        while (true) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "title" -> title = readText(parser)
                    "link" -> link = readText(parser)
                    "description" -> summary = readText(parser)
                    else -> skip(parser)
                }
                XmlPullParser.END_TAG -> if (parser.name == "item") break
                XmlPullParser.END_DOCUMENT -> break
            }
        }

        val cleanTitle = clean(title)
        val cleanLink = link.trim()
        if (cleanTitle.isEmpty() || cleanLink.isEmpty()) return null
        return NewsItem(title = cleanTitle, summary = clean(summary), link = cleanLink)
    }

    /** タグの中の文字を読む(CDATA も読める)。中にタグが入っていたら、文字だけ集める。 */
    private fun readText(parser: XmlPullParser): String {
        val builder = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> builder.append(parser.text)
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> return builder.toString()
            }
        }
        return builder.toString()
    }

    /** 使わないタグを、中身ごと読み飛ばす。 */
    private fun skip(parser: XmlPullParser) {
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> return
            }
        }
    }

    private val htmlTag = Regex("<[^>]*>")
    private val spaces = Regex("\\s+")

    /** HTMLのタグと余分な空白を取り除く。 */
    private fun clean(text: String): String =
        text.replace(htmlTag, "")
            .replace("&nbsp;", " ")
            .replace(spaces, " ")
            .trim()
}
