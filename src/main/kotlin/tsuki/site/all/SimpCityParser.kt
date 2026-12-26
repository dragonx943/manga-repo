package tsuki.site.all

import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.Response
import tsuki.Broken
import tsuki.MangaLoaderContext
import tsuki.MangaParserAuthProvider
import tsuki.MangaSourceParser
import tsuki.config.ConfigKey
import tsuki.core.PagedMangaParser
import tsuki.exception.AuthRequiredException
import tsuki.exception.ParseException
import tsuki.model.ContentRating
import tsuki.model.ContentType
import tsuki.model.Manga
import tsuki.model.MangaChapter
import tsuki.model.MangaListFilter
import tsuki.model.MangaListFilterCapabilities
import tsuki.model.MangaListFilterOptions
import tsuki.model.MangaPage
import tsuki.model.MangaParserSource
import tsuki.model.RATING_UNKNOWN
import tsuki.model.SortOrder
import tsuki.network.CloudFlareHelper
import tsuki.network.CommonHeaders
import tsuki.util.copy
import tsuki.util.generateUid
import tsuki.util.getCookies
import tsuki.util.parseHtml
import tsuki.util.urlBuilder
import java.util.EnumSet

@Broken("Work in progress")
@MangaSourceParser("SIMPCITY_ASIANS", "SimpCity (Asians)", "", ContentType.IMAGE_SET)
internal class SimpCityParser(context: MangaLoaderContext):
    PagedMangaParser(context, MangaParserSource.SIMPCITY_ASIANS, 21), MangaParserAuthProvider {

    override val configKeyDomain = ConfigKey.Domain("simpcity.cr")

    override fun onCreateConfig(keys: MutableCollection<ConfigKey<*>>) {
        super.onCreateConfig(keys)
        keys.remove(userAgentKey)
    }

    override val authUrl: String
        get() = domain

    override suspend fun isAuthorized(): Boolean =
        context.cookieJar.getCookies(domain).any {
            it.name.contains("user") && it.name.contains("session") && it.value.isNotEmpty()
        }

    override suspend fun getUsername(): String {
        val request = webClient.httpGet(domain).parseHtml()
        return request.selectFirst("div.p-nav-opposite a")?.attr("title")
            ?: throw AuthRequiredException(source, IllegalStateException("No user found!"))
    }

    override val availableSortOrders: Set<SortOrder> = EnumSet.of(SortOrder.UPDATED)

    override val filterCapabilities: MangaListFilterCapabilities
        get() = MangaListFilterCapabilities()

    override suspend fun getFilterOptions() = MangaListFilterOptions()

    override suspend fun getListPage(page: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
        val url = urlBuilder().addEncodedPathSegments("forums/asians.48/page-$page").build()
        val request = webClient.httpGet(url)

        val protection = CloudFlareHelper.checkResponseForProtection(request.copy())
        if (protection != CloudFlareHelper.PROTECTION_NOT_DETECTED) {
            request.close()
            context.requestBrowserAction(this, url.toString())
        }

        val response = request.parseHtml()
        return response.select("a.avatar.dcThumbnail").mapNotNull { a ->
            val href = a.attr("href")
            val img = a.selectFirst("img")?.attr("style")
                ?.substringAfter("background-image: url(")
                ?.substringBefore(");")
                ?: throw ParseException("No image data!", href)

            // prevent Rules and Guidelines from that site
            if (img.contains("no_image", true) || img.isEmpty()) return@mapNotNull null

            Manga(
                id = generateUid(href),
                title = a.attr("title"),
                altTitles = emptySet(),
                url = href,
                publicUrl = href,
                rating = RATING_UNKNOWN,
                contentRating = ContentRating.ADULT,
                coverUrl = img,
                tags = emptySet(),
                state = null,
                authors = emptySet(),
                source = source,
            )
        }
    }

    override suspend fun getDetails(manga: Manga): Manga {
        TODO("Not yet implemented")
    }

    override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
        TODO("Not yet implemented")
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url.toString()
        val headers = request.headers.newBuilder()
            .add(CommonHeaders.REFERER, "https://$domain/")
            .build()

        val newRequest = request.newBuilder()
            .headers(headers)
            .build()

        return chain.proceed(newRequest)
    }
}
