package com.prajwalch.torrentsearch.providers

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.MagnetUri
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.domain.model.TorrentDetails
import com.prajwalch.torrentsearch.network.NetworkClient
import com.prajwalch.torrentsearch.provider.LatestTorrentsProvider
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
import kotlinx.coroutines.withContext

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

class Dmhy(private val networkClient: NetworkClient) :
    SearchProvider,
    TorrentDetailsProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider {
    override val id = "dmhy"
    override val name = "Dmhy"
    override val url = "https://share.dmhy.org"
    override val supportedCategories = setOf(
        Category.Anime,
        Category.Books,
        Category.Games,
        Category.Music,
        Category.Series,
        Category.Other,
    )
    override val enabledByDefault = false

    private val categoryMapper = CategoryMapper(
        listOf(
            CategoryMapping(id = "2", category = Category.Anime, defaultSearchParam = true),
            CategoryMapping(id = "7", category = Category.Anime),
            CategoryMapping(id = "31", category = Category.Anime),
            CategoryMapping(id = "3", category = Category.Books, defaultSearchParam = true),
            CategoryMapping(id = "9", category = Category.Games, defaultSearchParam = true),
            CategoryMapping(id = "17", category = Category.Games),
            CategoryMapping(id = "18", category = Category.Games),
            CategoryMapping(id = "19", category = Category.Games),
            CategoryMapping(id = "20", category = Category.Games),
            CategoryMapping(id = "21", category = Category.Games),
            CategoryMapping(id = "4", category = Category.Music, defaultSearchParam = true),
            CategoryMapping(id = "15", category = Category.Music),
            CategoryMapping(id = "43", category = Category.Music),
            CategoryMapping(id = "44", category = Category.Music),
            CategoryMapping(id = "6", category = Category.Series, defaultSearchParam = true),
            CategoryMapping(id = "41", category = Category.Series),
            CategoryMapping(id = "42", category = Category.Series),
            CategoryMapping(id = "1", category = Category.Other, defaultSearchParam = true),
        )
    )
    private val resultsPageParser = DmhyResultsPageParser(id, name, categoryMapper)
    private val detailsPageParser = DmhyDetailsPageParser(categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/topics")
            append("/list")

            val categoryId = categoryMapper.mapCategoryToSearchParam(category) ?: "0"
            append("?keyword=$query")
            append("&sort_id=$categoryId")
            append("&team_id=0")
            append("&order=date-desc")
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(responseHtml)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val categoryId = categoryMapper.mapCategoryToSearchParam(category) ?: "0"
        val requestUrl = "$url/topics/list/sort_id/$categoryId"
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        return getLastestTorrents(category)
    }
}

private class DmhyResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val categoryMapper: CategoryMapper,
) {
    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default) {
            Jsoup
                .parse(html, pageUrl)
                .select(LIST_ITEM)
                .mapNotNull(::parseListItem)
        }

    private fun parseListItem(listItem: Element): Torrent? {
        val torrentName = listItem.selectFirst(TORRENT_NAME)?.ownText() ?: return null
        val magnetUri = listItem.selectFirst(MAGNET_URI)?.attr("href") ?: return null
        val torrentId = TorrentUtils.createTorrentId(
            providerId = providerId,
            sourceId = TorrentUtils.getInfoHashFromMagnetUri(magnetUri),
        )
        val size = listItem.selectFirst(SIZE)?.ownText()?.let(FileSizeUtils::normalizeSize)
        val seeders = listItem.selectFirst(SEEDERS)?.text()?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.text()?.toUIntOrNull()
        val uploadDate = listItem.selectFirst(UPLOAD_DATE)
            ?.ownText()
            ?.let { TorrentDateParser.parse(date = it, format = "yyyy/MM/dd HH:mm") }
        val category = listItem.selectFirst(CATEGORY)
            ?.className()
            ?.removePrefix("sort-")
            ?.let(categoryMapper::mapIdToCategory)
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
            magnetUri = MagnetUri.Available(magnetUri),
            detailsPageUrl = detailsPageUrl,
        )
    }

    private companion object {
        private const val LIST_ITEM = "table#topic_list > tbody > tr"
        private const val TORRENT_NAME = "td.title > a"
        private const val SIZE = "td:nth-child(5)"
        private const val SEEDERS = "td:nth-child(6)"
        private const val PEERS = "td:nth-child(7)"
        private const val UPLOAD_DATE = "td:nth-child(1) > span"
        private const val CATEGORY = "td:nth-child(2) > a"
        private const val MAGNET_URI = """td:nth-child(4) > a[href^="magnet:?xt="]"""
        private const val DETAILS_PAGE_URL = TORRENT_NAME
    }
}

private class DmhyDetailsPageParser(private val categoryMapper: CategoryMapper) {
    private companion object {
        private const val TORRENT_NAME = "div.topic-title > h3"
        private const val SIZE = "div.topic-title > div.info > ul > li:nth-child(6) > span"
        private const val UPLOAD_DATE = "div.topic-title > div.info > ul > li:nth-child(2) > span"
        private const val CATEGORY = "div.topic-title > div.info > ul > li:nth-child(1) > span > a"
        private const val DESCRIPTION = "div.topic-nfo"
        private const val MAGNET_URI =
            "div#resource-tabs > div#tabs-1 > p:nth-child(2) > a#a_magnet"
    }

    suspend fun parse(html: String): TorrentDetails? = withContext(Dispatchers.Default) {
        val html = Jsoup.parse(html)

        val torrentName = html.selectFirst(TORRENT_NAME)?.text() ?: return@withContext null
        val magnetUri = html.selectFirst(MAGNET_URI)?.attr("href") ?: return@withContext null
        val size = html.selectFirst(SIZE)?.text()?.let(FileSizeUtils::normalizeSize)
        val uploadDate = html.selectFirst(UPLOAD_DATE)
            ?.text()
            ?.takeWhile { !it.isWhitespace() }
            ?.let { TorrentDateParser.parse(date = it, format = "yyyy/MM/dd") }
        val category = html.selectFirst(CATEGORY)
            ?.attr("href")
            ?.removePrefix("/topics/list/sort_id/")
            ?.let(categoryMapper::mapIdToCategory)
        val description = html.selectFirst(DESCRIPTION)
            ?.apply { select("> *:lt(2)").remove() }
            ?.html()

        TorrentDetails(
            infoHash = TorrentUtils.getInfoHashFromMagnetUri(magnetUri),
            name = torrentName,
            size = size,
            uploadDate = uploadDate,
            category = category,
            magnetUri = magnetUri,
            description = description,
        )
    }
}