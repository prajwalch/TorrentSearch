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

class BigFanGroup(private val networkClient: NetworkClient) :
    SearchProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider,
    MagnetUriProvider,
    TorrentDetailsProvider {
    override val id = "bigfangroup"
    override val name = "BigFANGroup"
    override val url = "https://bigfangroup.org"
    override val supportedCategories =
        setOf(
            Category.Apps,
            Category.Books,
            Category.Games,
            Category.Movies,
            Category.Other,
            Category.Porn,
            Category.Series,
        )
    override val enabledByDefault = false

    private val categoryMapper = CategoryMapper(
        listOf(
            CategoryMapping(id = "0", category = Category.Movies, defaultSearchParam = true),
            CategoryMapping(id = "13", category = Category.Movies),
            CategoryMapping(id = "14", category = Category.Movies),
            CategoryMapping(id = "15", category = Category.Movies),
            CategoryMapping(id = "18", category = Category.Movies),
            CategoryMapping(id = "19", category = Category.Movies),
            CategoryMapping(id = "20", category = Category.Movies),
            CategoryMapping(id = "21", category = Category.Movies),
            CategoryMapping(id = "22", category = Category.Movies),
            CategoryMapping(id = "23", category = Category.Movies),
            CategoryMapping(id = "24", category = Category.Movies),
            CategoryMapping(id = "26", category = Category.Movies),
            CategoryMapping(id = "27", category = Category.Movies),
            CategoryMapping(id = "28", category = Category.Movies),
            CategoryMapping(id = "29", category = Category.Movies),
            CategoryMapping(id = "30", category = Category.Movies),
            CategoryMapping(id = "31", category = Category.Movies),
            CategoryMapping(id = "33", category = Category.Movies),
            CategoryMapping(id = "36", category = Category.Movies),
            CategoryMapping(id = "39", category = Category.Movies),
            CategoryMapping(id = "47", category = Category.Movies),
            CategoryMapping(id = "48", category = Category.Movies),
            CategoryMapping(id = "51", category = Category.Movies),
            CategoryMapping(id = "52", category = Category.Movies),
            CategoryMapping(id = "53", category = Category.Movies),
            CategoryMapping(id = "11", category = Category.Series, defaultSearchParam = true),
            CategoryMapping(id = "12", category = Category.Series),
            CategoryMapping(id = "25", category = Category.Series),
            CategoryMapping(id = "32", category = Category.Series),
            CategoryMapping(id = "37", category = Category.Series),
            CategoryMapping(id = "49", category = Category.Series),
            CategoryMapping(id = "50", category = Category.Series),
            CategoryMapping(id = "35", category = Category.Music),
            CategoryMapping(id = "43", category = Category.Music),
            CategoryMapping(id = "44", category = Category.Music),
            CategoryMapping(id = "45", category = Category.Music),
            CategoryMapping(id = "46", category = Category.Music),
            CategoryMapping(id = "54", category = Category.Music),
            CategoryMapping(id = "55", category = Category.Music),
            CategoryMapping(id = "5", category = Category.Games, defaultSearchParam = true),
            CategoryMapping(id = "38", category = Category.Books, defaultSearchParam = true),
            CategoryMapping(id = "1", category = Category.Apps, defaultSearchParam = true),
            CategoryMapping(id = "42", category = Category.Porn, defaultSearchParam = true),
            CategoryMapping(id = "9", category = Category.Other, defaultSearchParam = true),
        )
    )
    private val resultsPageParser = BigFanGroupResultsPageParser(id, name, categoryMapper)
    private val detailsPageParser = BigFanGroupDetailsPageParser(categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/browse.php")
            append("?search=$query")
            append("&cat=${categoryMapper.mapCategoryToSearchParam(category) ?: "0"}")
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(responseHtml, requestUrl)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/browse.php")
            append("?search=")
            append("&cat=${categoryMapper.mapCategoryToSearchParam(category) ?: "0"}")
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(responseHtml, requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/browse.php")
            append("?search=")
            append("&cat=${categoryMapper.mapCategoryToSearchParam(category) ?: "0"}")
            append("&s=seed")
            append("&d=desc")
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(responseHtml, requestUrl)
    }

    override suspend fun getMagnetUri(url: String): String {
        val detailsPageHtml = networkClient.getText(url)
        return detailsPageParser.extractMagnetUri(detailsPageHtml)
            ?: error("Failed to retrieve magnet URI from '$url'")
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(responseHtml, detailsPageUrl)
    }
}

private class BigFanGroupResultsPageParser(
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
        val torrentName = listItem.selectFirst(TORRENT_NAME)?.text() ?: return null
        val detailsPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)?.absUrl("href") ?: return null
        val remoteId = detailsPageUrl.takeLastWhile { it != '=' }
        val torrentId = TorrentUtils.createTorrentId(providerId, remoteId)
        val size = listItem.selectFirst(SIZE)?.text()
        val seeders = listItem.selectFirst(SEEDERS)?.text()?.replace(",", "")?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.text()?.replace(",", "")?.toUIntOrNull()
        val uploadDate = listItem.selectFirst(UPLOAD_DATE)
            ?.attr("alt")
            ?.normalizeRussianDate()
            ?.let { TorrentDateParser.parse(date = it, format = "d MMMM uuuu HH:mm:ss") }
        val category = listItem.selectFirst(CATEGORY)
            ?.attr("href")
            ?.takeLastWhile { it != '=' }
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
        private const val LIST_ITEM =
            """table > tbody#highlighted > tr:has(a[href^="browse.php?cat="])"""
        private const val TORRENT_NAME = """a[href^="details.php?id="]"""
        private const val SIZE = "td:nth-child(6)"
        private const val SEEDERS = "td:nth-child(7)"
        private const val PEERS = "td:nth-child(8)"
        private const val UPLOAD_DATE = """img[src="pic/time.png"]"""
        private const val CATEGORY = """a[href^="browse.php?cat="]"""
        private const val DETAILS_PAGE_URL = TORRENT_NAME
    }
}

private class BigFanGroupDetailsPageParser(private val categoryMapper: CategoryMapper) {
    private companion object {
        private const val TORRENT_NAME = """h1:has(a[href^="/download.php?id="])"""
        private const val SIZE_LABEL = "td:containsOwn(Размер)"
        private const val UPLOAD_DATE_LABEL = "td:containsOwn(Добавлен)"
        private const val INFO_HASH_LABEL = "td:containsOwn(Хэш релиза)"
        private const val CATEGORY = """a[href^="browse.php?cat="]"""
        private const val FILE_DOWNLOAD_LINK = """a[href^="/download.php?id="]"""
        private const val DESCRIPTION = """td[style="vertical-align: top; text-align:left;"]"""
        private const val POSTER_URL = """td > a > img[width="240"]"""
        private const val SCREENSHOT_URL = "div.news-body > a > img"
    }

    suspend fun parse(html: String, pageUrl: String): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val dom = Jsoup.parse(html, pageUrl)
            val torrentName = dom.selectFirst(TORRENT_NAME)
                ?.selectFirst("a")
                ?.ownText() ?: return@withContext null
            val infoHash = dom.selectFirst(INFO_HASH_LABEL)
                ?.nextElementSibling()
                ?.ownText()
                ?: return@withContext null
            val magnetUri = TorrentUtils.createMagnetUri(infoHash)
            val size = dom.selectFirst(SIZE_LABEL)
                ?.nextElementSibling()
                ?.ownText()
                ?.takeWhile { it != '(' }
                ?.trim()
            val uploadDate = dom.selectFirst(UPLOAD_DATE_LABEL)
                ?.nextElementSibling()
                ?.ownText()
                ?.normalizeRussianDate()
                ?.let { TorrentDateParser.parse(date = it, format = "d MMMM uuuu HH:mm:ss") }
            val category = dom.selectFirst(CATEGORY)
                ?.attr("href")
                ?.takeLastWhile { it != '=' }
                ?.let(categoryMapper::mapIdToCategory)
            val fileDownloadLink = dom.selectFirst(FILE_DOWNLOAD_LINK)?.absUrl("href")
            val description = dom.selectFirst(DESCRIPTION)?.html()
            val posterUrl = dom.selectFirst(POSTER_URL)?.absUrl("src")
            val screenshotUrls = dom.select(SCREENSHOT_URL).map { it.absUrl("src") }

            TorrentDetails(
                infoHash = infoHash,
                name = torrentName,
                size = size,
                uploadDate = uploadDate,
                category = category,
                magnetUri = magnetUri,
                fileDownloadLink = fileDownloadLink,
                description = description,
                posterUrl = posterUrl,
                screenshotUrls = screenshotUrls,
            )
        }

    suspend fun extractMagnetUri(html: String): String? = withContext(Dispatchers.Default) {
        Jsoup.parse(html)
            .selectFirst(INFO_HASH_LABEL)
            ?.nextElementSibling()
            ?.ownText()
            ?.let(TorrentUtils::createMagnetUri)
    }
}

private fun String.normalizeRussianDate(): String {
    return replace(" в ", " ")
        .replace("января", "January")
        .replace("февраля", "February")
        .replace("марта", "March")
        .replace("апреля", "April")
        .replace("мая", "May")
        .replace("июня", "June")
        .replace("июля", "July")
        .replace("августа", "August")
        .replace("сентября", "September")
        .replace("октября", "October")
        .replace("ноября", "November")
        .replace("декабря", "December")
}