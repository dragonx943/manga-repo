package tsuki.site.vi

import okhttp3.HttpUrl.Companion.toHttpUrl
import tsuki.Broken
import tsuki.MangaLoaderContext
import tsuki.MangaSourceParser
import tsuki.config.ConfigKey
import tsuki.core.SinglePageMangaParser
import tsuki.exception.ParseException
import tsuki.model.Manga
import tsuki.model.MangaChapter
import tsuki.model.MangaListFilter
import tsuki.model.MangaListFilterCapabilities
import tsuki.model.MangaListFilterOptions
import tsuki.model.MangaPage
import tsuki.model.MangaState
import tsuki.model.RATING_UNKNOWN
import tsuki.model.SortOrder
import tsuki.network.UserAgents
import tsuki.util.generateUid
import tsuki.util.parseHtml
import tsuki.util.toAbsoluteUrl
import tsuki.util.urlBuilder
import java.util.EnumSet

@Broken("Dùng để thử nghiệm tính năng linking mới của Tsuki")
@MangaSourceParser("LNTDTranslation", "LNTD Translation", "vi")
internal class LNTDTranslation(context: MangaLoaderContext):
    SinglePageMangaParser(context, MangaParserSource.LNTDTranslation) {

    override val configKeyDomain: ConfigKey.Domain
        get() = ConfigKey.Domain("lntd-translation.com")

    override val userAgentKey = ConfigKey.UserAgent(UserAgents.KOTATSU)

    override fun onCreateConfig(keys: MutableCollection<ConfigKey<*>>) {
        super.onCreateConfig(keys)
        keys.remove(userAgentKey)
    }

    override val availableSortOrders: Set<SortOrder> = EnumSet.of(SortOrder.UPDATED)

    override val filterCapabilities: MangaListFilterCapabilities
        get() = MangaListFilterCapabilities()

    override suspend fun getFilterOptions() = MangaListFilterOptions()

    override suspend fun getList(order: SortOrder, filter: MangaListFilter): List<Manga> {
        val url = urlBuilder().addPathSegment("home")
        val request = webClient.httpGet(url.build()).parseHtml()
        return request.select("a.series-feature__link").mapNotNull { a ->
            val href = a.attr("href")
            val title = a.selectFirst("series-feature__title")?.text()
                ?: throw ParseException("Không tìm thấy title, báo bug ngay!", href)
            val img = a.selectFirst("img.series-feature__image")?.attr("src")
                ?: throw ParseException("Không tìm thấy url ảnh, báo bug ngay!", href)
            val state = when (a.selectFirst("span.status-badge.status-badge--progress")?.text()) {
                "Đang cập nhật" -> MangaState.ONGOING
                "Hoàn thành" -> MangaState.FINISHED
                else -> null
            }
            Manga(
                id = generateUid(href),
                title = title,
                altTitles = emptySet(),
                authors = emptySet(),
                coverUrl = img.toAbsoluteUrl("$domain/home"),
                description = a.selectFirst("p.series-feature__excerpt")?.text(),
                url = href,
                publicUrl = href.toAbsoluteUrl(domain),
                rating = RATING_UNKNOWN,
                contentRating = null,
                tags = emptySet(),
                state = state,
                source = source,
            )
        }
    }

    override suspend fun getDetails(manga: Manga): Manga {
        // TODO: Use new linking protocol
    }

    override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
        // TODO: Use new linking protocol
    }
}
