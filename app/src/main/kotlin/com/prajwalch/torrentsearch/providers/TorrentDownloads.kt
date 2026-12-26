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
import com.prajwalch.torrentsearch.util.TorrentDateParser
import com.prajwalch.torrentsearch.util.TorrentUtils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

class TorrentDownloads(private val networkClient: NetworkClient) :
    SearchProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider,
    MagnetUriProvider,
    TorrentDetailsProvider {
    override val id = "torrentdownloads"
    override val name = "TorrentDownloads"
    override val url = "https://torrentdownloads.pro"
    override val cloudflareSolverUrl = "$url/search/?s_cat=0&search=ubuntu"
    override val supportedCategories = setOf(
        Category.Anime,
        Category.Apps,
        Category.Books,
        Category.Games,
        Category.Movies,
        Category.Music,
        Category.Series,
        Category.Other,
    )
    override val isCloudflareProtected = true
    override val enabledByDefault = true

    private val categoryMapper = CategoryMapper(
        listOf(
            CategoryMapping(id = "1", category = Category.Anime, defaultSearchParam = true),
            CategoryMapping(id = "2", category = Category.Books, defaultSearchParam = true),
            CategoryMapping(id = "3", category = Category.Games, defaultSearchParam = true),
            CategoryMapping(id = "4", category = Category.Movies, defaultSearchParam = true),
            CategoryMapping(id = "5", category = Category.Music, defaultSearchParam = true),
            CategoryMapping(id = "7", category = Category.Apps, defaultSearchParam = true),
            CategoryMapping(id = "8", category = Category.Series, defaultSearchParam = true),
            CategoryMapping(id = "9", category = Category.Other, defaultSearchParam = true),
        )
    )
    private val resultsPageParser = TorrentDownloadsResultsPageParser(id, name, categoryMapper)
    private val detailsPageParser = TorrentDownloadsDetailsPageParser(categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/search")

            val categoryId = categoryMapper.mapCategoryToSearchParam(category) ?: "0"
            append("/?s_cat=$categoryId")
            append("&search=$query")
        }
        val responseHtml = networkClient.getText(url = requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val requestUrl = when (category) {
            Category.Anime -> "$url/view/today/Anime.html"
            Category.Apps -> "$url/view/today/Software.html"
            Category.Books -> "$url/view/today/Books.html"
            Category.Games -> "$url/view/today/Games.html"
            Category.Movies -> "$url/view/today/Movies.html"
            Category.Music -> "$url/view/today/Music.html"
            Category.Series -> "$url/view/today/TV_Shows.html"
            Category.Other -> "$url/view/today/Other.html"
            else -> "$url/most-active"
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = when (category) {
            Category.Anime -> "$url/view/popular/Anime.html"
            Category.Apps -> "$url/view/popular/Software.html"
            Category.Books -> "$url/view/popular/Books.html"
            Category.Games -> "$url/view/popular/Games.html"
            Category.Movies -> "$url/view/popular/Movies.html"
            Category.Music -> "$url/view/popular/Music.html"
            Category.Series -> "$url/view/popular/TV_Shows.html"
            Category.Other -> "$url/view/popular/Other.html"
            else -> "$url/most-seeded"
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getMagnetUri(url: String): String {
        val detailsPageHtml = networkClient.getText(url)
        return detailsPageParser.extractMagnetUri(detailsPageHtml)
            ?: error("Failed to retrieve magnet URI from '$url'")
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(html = responseHtml, pageUrl = detailsPageUrl)
    }
}

private class TorrentDownloadsResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val categoryMapper: CategoryMapper,
) {
    private companion object {
        private const val LIST_ITEM_CONTAINER = "div.inner_container"
        private const val LIST_ITEM = "div.grey_bar3"
        private const val TORRENT_NAME = "p:nth-child(1) > a:nth-child(2)"
        private const val SIZE = "span:nth-child(5)"
        private const val SEEDERS = "span:nth-child(4)"
        private const val PEERS = "span:nth-child(3)"
        private const val CATEGORY = "p:nth-child(1) > img:nth-child(1)"
        private const val DETAILS_PAGE_URL = TORRENT_NAME
    }

    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default.limitedParallelism(3)) {
            Jsoup.parse(html, pageUrl)
                .select(LIST_ITEM_CONTAINER)
                .last()
                ?.select(LIST_ITEM)
                ?.drop(2)
                ?.mapNotNull(::parseListItem)
                .orEmpty()
        }

    private fun parseListItem(listItem: Element): Torrent? {
        val detailsPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)
            ?.attr("abs:href")
            ?: return null
        val name = listItem.selectFirst(TORRENT_NAME)
            ?.ownText()
            ?: return null

        val torrentId = TorrentUtils.createTorrentId(providerId, detailsPageUrl)
        val size = listItem.selectFirst(SIZE)?.ownText()
        val seeders = listItem.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
        val category = listItem.selectFirst(CATEGORY)
            ?.attr("src")
            ?.removePrefix("/templates/new/images/icons/menu_icon")
            ?.removeSuffix(".png")
            ?.let(categoryMapper::mapIdToCategory)

        return Torrent(
            id = torrentId,
            name = name,
            size = size,
            seeders = seeders,
            peers = peers,
            providerName = providerName,
            category = category,
            magnetUri = MagnetUri.RequiresFetch(detailsPageUrl),
            detailsPageUrl = detailsPageUrl,
        )
    }
}

private class TorrentDownloadsDetailsPageParser(private val categoryMapper: CategoryMapper) {
    private companion object {
        private const val TORRENT_NAME = "div.inner_container > h1.titl_1 > span"
        private const val SIZE = "div.inner_container > div:nth-child(13) > p"
        private const val SEEDERS = "div.inner_container > div:nth-child(15) > p"
        private const val PEERS = "div.inner_container > div:nth-child(16) > p"
        private const val UPLOAD_DATE = "div.inner_container > div:nth-child(19) > p"
        private const val CATEGORY = "div.inner_container > h1:nth-child(1) > img"
        private const val LAST_CHECKED = "div.inner_container > div:nth-child(18) > p"
        private const val MAGNET_URI = """a[href^="magnet:?"]"""
        private const val FILE_DOWNLOAD_LINK = "u.download > li:nth-child(2) > a"
        private const val DATE_FORMAT = "uuuu-MM-dd HH:mm:ss"
    }

    suspend fun parse(html: String, pageUrl: String): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val html = Jsoup.parse(html, pageUrl)

            val torrentName = html.selectFirst(TORRENT_NAME)?.ownText() ?: return@withContext null
            val magnetUri = html.selectFirst(MAGNET_URI)?.attr("href") ?: return@withContext null
            val size = html.selectFirst(SIZE)?.ownText()
            val seeders = html.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
            val peers = html.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
            val uploadDate = html.selectFirst(UPLOAD_DATE)
                ?.ownText()
                ?.trim()
                ?.runCatching { TorrentDateParser.parse(date = this, format = DATE_FORMAT) }
                ?.getOrNull()
            val category = html.selectFirst(CATEGORY)
                ?.attr("src")
                // when (url.removePrefix("/templates/new/images/icons/")) {
                // "menu_icon0.png" -> Category.All
                ?.removePrefix("/templates/new/images/icons/menu_icon")
                ?.removeSuffix(".png")
                ?.let(categoryMapper::mapIdToCategory)
            val lastChecked = html.selectFirst(LAST_CHECKED)
                ?.ownText()
                ?.removeSuffix(" ()")
                ?.trim()
                ?.runCatching { TorrentDateParser.parse(date = this, format = DATE_FORMAT) }
                ?.getOrNull()
            val fileDownloadLink = html.selectFirst(FILE_DOWNLOAD_LINK)?.attr("abs:href")

            TorrentDetails(
                infoHash = TorrentUtils.getInfoHashFromMagnetUri(magnetUri),
                name = torrentName,
                size = size,
                seeders = seeders,
                peers = peers,
                uploadDate = uploadDate,
                category = category,
                lastChecked = lastChecked,
                magnetUri = magnetUri,
                fileDownloadLink = fileDownloadLink
            )
        }

    suspend fun extractMagnetUri(detailsPageHtml: String): String? =
        withContext(Dispatchers.Default) {
            Jsoup.parse(detailsPageHtml).selectFirst(MAGNET_URI)?.attr("href")
        }
}