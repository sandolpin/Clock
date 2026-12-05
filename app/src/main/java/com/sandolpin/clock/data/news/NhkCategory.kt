package com.sandolpin.clock.data.news

/**
 * NHKニュースのRSSカテゴリ。番号(cat0〜cat7)とカテゴリ名の対応は、公開されているフィード一覧で確認済み。
 * 以前の版で使っていた www3.nhk.or.jp のURLが保存されていても、同じカテゴリとして扱う。
 */
enum class NhkCategory(val label: String, val number: Int) {
    MAIN("主要ニュース", 0),
    SOCIETY("社会", 1),
    CULTURE("文化・エンタメ", 2),
    SCIENCE("科学・医療", 3),
    POLITICS("政治", 4),
    ECONOMY("経済", 5),
    WORLD("国際", 6),
    SPORTS("スポーツ", 7);

    val url: String get() = "https://www.nhk.or.jp/rss/news/cat$number.xml"

    companion object {
        private val pattern = Regex("""^https?://[^/]*nhk\.or\.jp/rss/news/cat(\d)\.xml$""")

        /** URLがNHKのカテゴリと一致すればそのカテゴリ、そうでなければ null(=カスタムURL)。 */
        fun fromUrl(url: String): NhkCategory? {
            val number = pattern.matchEntire(url.trim())?.groupValues?.get(1)?.toIntOrNull() ?: return null
            return entries.firstOrNull { it.number == number }
        }
    }
}
