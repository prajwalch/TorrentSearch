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

class AniRena(private val networkClient: NetworkClient) :
    SearchProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider,
    MagnetUriProvider,
    TorrentDetailsProvider {
    override val id = "anirena"
    override val name = "AniRena"
    override val url = "https://anirena.com"
    override val supportedCategories = setOf(
        Category.Anime,
        Category.Apps,
        Category.Books,
        Category.Music,
        Category.Porn,
        Category.Series,
        Category.Other,
    )
    override val enabledByDefault = false

    private val categoryMapper = CategoryMapper(
        listOf(
            CategoryMapping(id = "anime", category = Category.Anime, defaultSearchParam = true),
            CategoryMapping(id = "software", category = Category.Apps, defaultSearchParam = true),
            CategoryMapping(id = "manga", category = Category.Books, defaultSearchParam = true),
            CategoryMapping(id = "Literature", category = Category.Books),
            CategoryMapping(id = "audio", category = Category.Music, defaultSearchParam = true),
            CategoryMapping(id = "hentai", category = Category.Porn, defaultSearchParam = true),
            CategoryMapping(id = "live", category = Category.Series, defaultSearchParam = true),
            CategoryMapping(id = "Live Action", category = Category.Series),
            CategoryMapping(id = "other", category = Category.Other, defaultSearchParam = true),
        )
    )
    private val resultsPageParser = AniRenaResultsPageParser(id, name, categoryMapper)
    private val detailsPageParser = AniRenaDetailsPageParser(networkClient, categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("?q=$query")
            append("&page=1")

            if (category != Category.All) {
                categoryMapper.mapCategoryToSearchParam(category)?.let { append("&cat=$it") }
            }
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val responseHtml = networkClient.getText(url)
        return resultsPageParser.parse(html = responseHtml, pageUrl = url)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        return getLastestTorrents(category)
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(html = responseHtml, pageUrl = detailsPageUrl)
    }

    override suspend fun getMagnetUri(url: String): String {
        return networkClient.get(url).let { it.headers["Location"] }
            ?: error("Failed to retrieve magnet URI from '$url'")
    }
}

private class AniRenaResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val categoryMapper: CategoryMapper,
) {
    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default) {
            Jsoup.parse(html, pageUrl)
                .select(LIST_ITEM)
                .mapNotNull(::parseListItem)
        }

    private fun parseListItem(listItem: Element): Torrent? {
        val torrentName = listItem.selectFirst(TORRENT_NAME)?.ownText() ?: return null
        val magnetUriSourceUrl = listItem.selectFirst(MAGNET_URI_SRC_URL)
            ?.attr("abs:href")
            ?: return null
//        val magnetUri = getMagnetUri(magnetUriSourceUrl, networkClient) ?: return null

        val torrentRemoteId = listItem.selectFirst(TORRENT_ID)
            ?.attr("data-torrent-id")
            ?: magnetUriSourceUrl.removeSurrounding("/torrrents/", "/magnet")
        val torrentId = TorrentUtils.createTorrentId(
            providerId = providerId,
            sourceId = torrentRemoteId,
        )

        val size = listItem.selectFirst(SIZE)?.ownText()
        val seeders = listItem.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
        val uploadDate = listItem.attr("data-created-ts")
            .takeIf { it.isNotBlank() }
            ?.toLongOrNull()
            ?.let(TorrentDateParser::epochSecondToInstant)
        val category = listItem.selectFirst(CATEGORY)
            ?.attr("title")
            ?.takeIf { it.isNotBlank() }
            ?.takeWhile { it != '/' }
            ?.trim()
            ?.let(categoryMapper::mapIdToCategory)
        val fileDownloadLink = listItem.selectFirst(FILE_DOWNLOAD_LINK)?.attr("abs:href")
        val detailsPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)?.attr("abs:href")

        return Torrent(
            id = torrentId,
            name = torrentName,
            size = size,
            seeders = seeders,
            peers = peers,
            uploadDate = uploadDate,
            category = category,
            providerName = providerName,
            magnetUri = MagnetUri.RequiresFetch(magnetUriSourceUrl),
            fileDownloadLink = fileDownloadLink,
            detailsPageUrl = detailsPageUrl,
        )
    }

    private companion object {
        private const val LIST_ITEM = "table.tl-table > tbody > tr"
        private const val TORRENT_NAME = "td.col-name > div.tl-name-wrap > a.tl-torrent-name"
        private const val TORRENT_ID = TORRENT_NAME
        private const val SIZE = "td.col-size"
        private const val SEEDERS = "td.col-se > span.tl-se"
        private const val PEERS = "td.col-le > span.tl-le"
        private const val CATEGORY = "td.col-cat"
        private const val MAGNET_URI_SRC_URL = "td.col-actions > div.tl-actions > a:nth-child(1)"
        private const val FILE_DOWNLOAD_LINK = "td.col-actions > div.tl-actions > a:nth-child(2)"
        private const val DETAILS_PAGE_URL = TORRENT_NAME
    }
}

private class AniRenaDetailsPageParser(
    private val networkClient: NetworkClient,
    private val categoryMapper: CategoryMapper,
) {
    private companion object {
        private const val INFO_HASH = "code.td-ov-stat-hash"
        private const val TORRENT_NAME = "h1.td-title"
        private const val SIZE =
            "div.td-ov-stats > div.td-ov-stat:nth-child(4) > div.td-ov-stat-num"
        private const val SEEDERS = "div.td-ov-stats > div.td-ov-stat--se > div.td-ov-stat-num"
        private const val PEERS = "div.td-ov-stats > div.td-ov-stat--le > div.td-ov-stat-num"
        private const val UPLOAD_DATE = "div.td-ov-meta > div.td-ov-meta-val:nth-child(6) > span"
        private const val CATEGORY = "div.td-ov-meta-val:nth-child(2) a.td-cat-name.td-cat-link"
        private const val UPLOADER = "div.td-ov-meta > div.td-ov-meta-val:nth-child(4)"
        private const val MAGNET_URI = "div.td-actions > a:nth-child(1)"
        private const val FILE_DOWNLOAD_LINK = "div.td-actions > a:nth-child(2)"
        private const val DESCRIPTION = "script#td-description-raw"
        private const val POSTER_URL = "div.td-anime-poster > img"
    }

    suspend fun parse(html: String, pageUrl: String): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val html = Jsoup.parse(html, pageUrl)

            val infoHash = html.selectFirst(INFO_HASH)
                ?.ownText()
                ?.lowercase()
                ?: return@withContext null
            val torrentName = html.selectFirst(TORRENT_NAME)?.text() ?: return@withContext null
            val size = html.selectFirst(SIZE)?.ownText()
            val seeders = html.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
            val peers = html.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
            val uploadDate = html.selectFirst(UPLOAD_DATE)
                ?.attr("data-utc")
                ?.let { TorrentDateParser.parse(date = it, format = "yyyy-MM-dd HH:mm") }
            val category = html.selectFirst(CATEGORY)
                ?.ownText()
                ?.let(categoryMapper::mapIdToCategory)
            val uploader = html.selectFirst(UPLOADER)?.ownText()
            val magnetUri = html.selectFirst(MAGNET_URI)
                ?.attr("abs:href")
                ?.let { getMagnetUri(it, networkClient) }
                ?: TorrentUtils.createMagnetUri(infoHash)
            val fileDownloadLink = html.selectFirst(FILE_DOWNLOAD_LINK)?.attr("abs:href")
            val description = html.selectFirst(DESCRIPTION)?.data()?.removeSurrounding("\"")
            val posterUrl = html.selectFirst(POSTER_URL)?.attr("abs:src")

            TorrentDetails(
                infoHash = infoHash,
                name = torrentName,
                size = size,
                seeders = seeders,
                peers = peers,
                uploadDate = uploadDate,
                category = category,
                uploader = uploader,
                magnetUri = magnetUri,
                fileDownloadLink = fileDownloadLink,
                description = description,
                posterUrl = posterUrl,
            )
        }
}

private suspend fun getMagnetUri(sourceUrl: String, networkClient: NetworkClient): String? {
    return networkClient.get(sourceUrl).let { it.headers["Location"] }
}