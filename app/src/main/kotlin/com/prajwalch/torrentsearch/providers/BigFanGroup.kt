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

    private val categoryMap = mapOf(
        Category.Apps to 1,
        Category.Books to 38,
        Category.Games to 5,
        Category.Movies to 0,
        Category.Other to 9,
        Category.Porn to 42,
        Category.Series to 11,
    )
    private val resultsPageParser = BigFanGroupResultsPageParser(id, name)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/browse.php")
            append("?search=$query")
            append("&cat=${categoryMap[category] ?: 0}")
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(responseHtml, requestUrl)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/browse.php")
            append("?search=")
            append("&cat=${categoryMap[category] ?: 0}")
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(responseHtml, requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/browse.php")
            append("?search=")
            append("&cat=${categoryMap[category] ?: 0}")
            append("&s=seed")
            append("&d=desc")
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(responseHtml, requestUrl)
    }

    override suspend fun getMagnetUri(url: String): String {
        val detailsPageHtml = networkClient.getText(url)
        return BigFanGroupDetailsPageParser.extractMagnetUri(detailsPageHtml)
            ?: error("Failed to retrieve magnet URI from '$url'")
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return BigFanGroupDetailsPageParser.parse(responseHtml, detailsPageUrl)
    }
}

private class BigFanGroupResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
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
            ?.let(::categoryFromId)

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

private object BigFanGroupDetailsPageParser {
    private const val TORRENT_NAME = """h1:has(a[href^="/download.php?id="])"""
    private const val SIZE_LABEL = "td:containsOwn(Размер)"
    private const val UPLOAD_DATE_LABEL = "td:containsOwn(Добавлен)"
    private const val INFO_HASH_LABEL = "td:containsOwn(Хэш релиза)"
    private const val CATEGORY = """a[href^="browse.php?cat="]"""
    private const val FILE_DOWNLOAD_LINK = """a[href^="/download.php?id="]"""
    private const val DESCRIPTION = """td[style="vertical-align: top; text-align:left;"]"""
    private const val POSTER_URL = """td > a > img[width="240"]"""
    private const val SCREENSHOT_URL = "div.news-body > a > img"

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
                ?.let(::categoryFromId)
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

private fun categoryFromId(id: String): Category = when (id) {
    "13",
    "14",
    "15",
    "18",
    "19",
    "20",
    "21",
    "22",
    "23",
    "24",
    "26",
    "27",
    "28",
    "29",
    "30",
    "31",
    "33",
    "36",
    "39",
    "47",
    "48",
    "51",
    "52",
    "53",
        -> Category.Movies

    "11", "12", "25", "32", "37", "49", "50" -> Category.Series
    "35", "43", "44", "45", "46", "54", "55" -> Category.Music
    "5" -> Category.Games
    "38" -> Category.Books
    "9" -> Category.Other
    "1" -> Category.Apps
    "42" -> Category.Porn
    else -> Category.Other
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