package com.prajwalch.torrentsearch.providers

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.MagnetUri
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.domain.model.TorrentDetails
import com.prajwalch.torrentsearch.network.NetworkClient
import com.prajwalch.torrentsearch.provider.LatestTorrentsProvider
import com.prajwalch.torrentsearch.provider.MagnetUriProvider
import com.prajwalch.torrentsearch.provider.SearchProvider
import com.prajwalch.torrentsearch.provider.SearchProviderId
import com.prajwalch.torrentsearch.provider.TopTorrentsProvider
import com.prajwalch.torrentsearch.provider.TorrentDetailsProvider
import com.prajwalch.torrentsearch.util.CategoryMapper
import com.prajwalch.torrentsearch.util.CategoryMapping
import com.prajwalch.torrentsearch.util.FileSizeUtils
import com.prajwalch.torrentsearch.util.TorrentDateParser
import com.prajwalch.torrentsearch.util.TorrentUtils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

class Bt4g(private val networkClient: NetworkClient) :
    SearchProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider,
    MagnetUriProvider,
    TorrentDetailsProvider {
    override val id = "bt4g"
    override val name = "BT4G"
    override val url = "https://bt4gprx.com"
    override val cloudflareSolverUrl = "$url/search?q=ubuntu"
    override val supportedCategories = setOf(
        Category.Apps,
        Category.Books,
        Category.Movies,
        Category.Music,
        Category.Other,
    )
    override val isCloudflareProtected = true
    override val enabledByDefault = false

    private val categoryMapper = CategoryMapper(
        listOf(
            CategoryMapping(id = "app", category = Category.Apps, defaultSearchParam = true),
            CategoryMapping(id = "Application", category = Category.Apps),
            CategoryMapping(id = "doc", category = Category.Books, defaultSearchParam = true),
            CategoryMapping(id = "movie", category = Category.Movies, defaultSearchParam = true),
            CategoryMapping(id = "Video", category = Category.Movies),
            CategoryMapping(id = "audio", category = Category.Music, defaultSearchParam = true),
            CategoryMapping(id = "other", category = Category.Other, defaultSearchParam = true),
        )
    )
    private val resultsPageParser = Bt4gResultsPageParser(id, name, categoryMapper)
    private val detailsPageParser = Bt4gDetailsPageParser(categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val categoryId = categoryMapper.mapCategoryToSearchParam(category) ?: "all"
        val requestUrl = "$url/search?q=$query&category=$categoryId&orderby=seeders&p=1"
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(responseHtml)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val requestUrl = "$url/new"
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = "$url/week"
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getMagnetUri(url: String): String {
        val detailsPageHtml = networkClient.getText(url)
        val infoHash = detailsPageParser.extractInfoHash(detailsPageHtml)
            ?: error("Failed to retrieve info hash from '$url'")

        return TorrentUtils.createMagnetUri(infoHash)
    }
}

private class Bt4gResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val categoryMapper: CategoryMapper,
) {
    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default) {
            Jsoup.parse(html, pageUrl)
                .select(LIST_ITEM)
                .map { async { parseListItem(it) } }
                .awaitAll()
                .filterNotNull()
        }

    fun parseListItem(listItem: Element): Torrent? {
        val detailsPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)?.attr("abs:href") ?: return null

        val torrentRemoteId = detailsPageUrl.takeLastWhile { it != '/' }
        val torrentId = TorrentUtils.createTorrentId(
            providerId = providerId,
            sourceId = torrentRemoteId,
        )

        val torrentName = listItem.selectFirst(TORRENT_NAME)?.text() ?: return null
        val size = listItem.selectFirst(SIZE)?.ownText()?.let(FileSizeUtils::normalizeSize)
        val seeders = listItem.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
        val uploadDate = listItem.selectFirst(UPLOAD_DATE)
            ?.ownText()
            ?.removePrefix("Creation Time: ")
            ?.trim()
            ?.let { rawDate ->
                runCatching {
                    TorrentDateParser.parse(date = rawDate, format = "yyyy-MM-dd")
                }.recoverCatching {
                    TorrentDateParser.tryParseRelative(rawDate)
                }.getOrNull()
            }
        val category = listItem.selectFirst(CATEGORY)
            ?.ownText()
            ?.let(categoryMapper::mapIdToCategory)

        return Torrent(
            id = torrentId,
            name = torrentName,
            size = size,
            seeders = seeders,
            peers = peers,
            uploadDate = uploadDate,
            category = category,
            providerName = providerName,
            magnetUri = MagnetUri.RequiresFetch(detailsPageUrl),
            detailsPageUrl = detailsPageUrl,
        )
    }

    private companion object {
        private const val LIST_ITEM = "div.notion-list-item"
        private const val TORRENT_NAME = "div.notion-list-item-title > a"
        private const val SIZE = "div.notion-list-item-meta > span:nth-child(5) > b"
        private const val SEEDERS = "div.notion-list-item-meta span#seeders"
        private const val PEERS = "div.notion-list-item-meta span#leechers"
        private const val UPLOAD_DATE = "div.notion-list-item-meta > span:nth-child(2)"
        private const val CATEGORY = "div.notion-list-item-meta span.notion-tag"
        private const val DETAILS_PAGE_URL = TORRENT_NAME
    }
}

private class Bt4gDetailsPageParser(private val categoryMapper: CategoryMapper) {
    private companion object {
        private const val TORRENT_NAME = "h1.notion-detail-title"
        private const val SIZE = "span.notion-property-label:containsOwn(File Size)"
        private const val SEEDERS = "span#seeders"
        private const val PEERS = "span#leechers"
        private const val UPLOAD_DATE = "span.notion-property-label:containsOwn(Creation Time)"
        private const val CATEGORY = "span.notion-property-label:containsOwn(File Type)"
        private const val LAST_CHECKED = "span.notion-property-label:containsOwn(Updated)"
        private const val MAGNET_LINK_BTN = """a[href^="//downloadtorrentfile.com/hash/"]"""
    }

    suspend fun parse(html: String): TorrentDetails? = withContext(Dispatchers.Default) {
        val html = Jsoup.parse(html)

        val infoHash = html.selectFirst(MAGNET_LINK_BTN)
            ?.attr("href")
            ?.removePrefix("//downloadtorrentfile.com/hash/")
            ?.takeWhile { it != '?' }
            ?: return@withContext null
        val torrentName = html.selectFirst(TORRENT_NAME)?.ownText() ?: return@withContext null
        val size = html.selectFirst(SIZE)
            ?.nextElementSibling()
            ?.ownText()
            ?.let(FileSizeUtils::normalizeSize)
        val seeders = html.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
        val peers = html.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
        val uploadDate = html.selectFirst(UPLOAD_DATE)
            ?.nextElementSibling()
            ?.ownText()
            ?.let { TorrentDateParser.parse(date = it, format = "yyyy-MM-dd") }
        val category = html.selectFirst(CATEGORY)
            ?.nextElementSibling()
            ?.ownText()
            ?.let(categoryMapper::mapIdToCategory)
        val lastChecked = html.selectFirst(LAST_CHECKED)
            ?.nextElementSibling()
            ?.ownText()
            ?.let {
                runCatching { TorrentDateParser.tryParseRelative(it) }.getOrNull()
            }

        TorrentDetails(
            infoHash = infoHash,
            magnetUri = TorrentUtils.createMagnetUri(infoHash),
            name = torrentName,
            size = size,
            seeders = seeders,
            peers = peers,
            uploadDate = uploadDate,
            category = category,
            lastChecked = lastChecked,
        )
    }

    suspend fun extractInfoHash(html: String): String? = withContext(Dispatchers.Default) {
        Jsoup.parse(html)
            .selectFirst(MAGNET_LINK_BTN)
            ?.attr("href")
            ?.removePrefix("//downloadtorrentfile.com/hash/")
            ?.takeWhile { it != '?' }
    }
}