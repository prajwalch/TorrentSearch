package com.prajwalch.torrentsearch.providers

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.MagnetUri
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.domain.model.TorrentDetails
import com.prajwalch.torrentsearch.network.NetworkClient
import com.prajwalch.torrentsearch.provider.CategoryMapping
import com.prajwalch.torrentsearch.provider.LatestTorrentsProvider
import com.prajwalch.torrentsearch.provider.MagnetUriProvider
import com.prajwalch.torrentsearch.provider.SearchProvider
import com.prajwalch.torrentsearch.provider.SearchProviderCategories
import com.prajwalch.torrentsearch.provider.SearchProviderId
import com.prajwalch.torrentsearch.provider.TopTorrentsProvider
import com.prajwalch.torrentsearch.provider.TorrentDetailsProvider
import com.prajwalch.torrentsearch.util.FileSizeUtils
import com.prajwalch.torrentsearch.util.TorrentDateParser
import com.prajwalch.torrentsearch.util.TorrentUtils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

class TheRarBg(private val networkClient: NetworkClient) :
    SearchProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider,
    MagnetUriProvider,
    TorrentDetailsProvider {
    override val id = "therarbag"
    override val name = "TheRarBg"
    override val url = "https://therarbg.com"
    override val supportedCategories = SearchProviderCategories(
        listOf(
            CategoryMapping(id = "Anime", category = Category.Anime),
            CategoryMapping(id = "Apps", category = Category.Apps),
            CategoryMapping(id = "Books", category = Category.Books),
            CategoryMapping(id = "Games", category = Category.Games),
            CategoryMapping(id = "Movies", category = Category.Movies),
            CategoryMapping(id = "Music", category = Category.Music),
            CategoryMapping(id = "XXX", category = Category.Porn),
            CategoryMapping(id = "Tv", category = Category.Series),
            CategoryMapping(id = "Other", category = Category.Other),
        )
    )
    override val isUnsafe = true
    override val enabledByDefault = false

    private val resultsPageParser = TheRarBgResultsPageParser(id, name, supportedCategories)
    private val detailsPageParser = TheRarBgDetailsPageParser(supportedCategories)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/get-posts")
            append("/keywords:$query")

            if (category != Category.All) {
                val category = supportedCategories.mapCategoryToFirstId(category = category) ?: ""
                append(":category:$category")
            }
        }
        val resultPageHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = resultPageHtml, pageUrl = requestUrl)
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(responseHtml)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/get-posts")
            append("/time:2D")

            if (category != Category.All) {
                val categoryName = supportedCategories.mapCategoryToFirstId(category) ?: ""
                append(":category:$categoryName")
            }
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/get-posts")
            append("/time:2D:order:-se")

            if (category != Category.All) {
                val categoryName = supportedCategories.mapCategoryToFirstId(category) ?: ""
                append(":category:$categoryName")
            }
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getMagnetUri(url: String): String {
        val detailsPageHtml = networkClient.getText(url)
        return detailsPageParser.extractMagnetUri(detailsPageHtml)
            ?: error("Failed to retrieve magnet URI from '$url'")
    }
}

private class TheRarBgResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val supportedCategories: SearchProviderCategories,
) {
    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default) {
            Jsoup.parse(html, pageUrl)
                .select(LIST_ITEM)
                .mapNotNull(::parseListItem)
        }

    fun parseListItem(listItem: Element): Torrent? {
        val detailsPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)
            ?.attr("abs:href")
            ?: return null
        val torrentId = TorrentUtils.createTorrentId(
            providerId = providerId,
            sourceId = detailsPageUrl,
        )
        val name = listItem.selectFirst(NAME)?.ownText() ?: return null
        val size = listItem.selectFirst(SIZE)?.attr("data-order")?.let(FileSizeUtils::formatBytes)
        val seeders = listItem.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
        val uploadDate = listItem.selectFirst(UPLOAD_DATE)
            ?.attr("data-order")
            ?.toLongOrNull()
            ?.let(TorrentDateParser::epochSecondToInstant)
        val category = listItem.selectFirst(CATEGORY)
            ?.ownText()
            ?.let(supportedCategories::mapIdToCategory)

        return Torrent(
            id = torrentId,
            name = name,
            size = size,
            seeders = seeders,
            peers = peers,
            providerName = providerName,
            uploadDate = uploadDate,
            category = category,
            magnetUri = MagnetUri.RequiresFetch(detailsPageUrl),
            detailsPageUrl = detailsPageUrl,
        )
    }

    private companion object {
        private const val LIST_ITEM = "table > tbody > tr.list-entry"
        private const val NAME = "td.cellName > div > a"
        private const val SIZE = "td.sizeCell"
        private const val SEEDERS = "td:nth-child(7)"
        private const val PEERS = "td:nth-child(8)"
        private const val UPLOAD_DATE = "td:nth-child(4)"
        private const val CATEGORY = "td:nth-child(3) > a"
        private const val DETAILS_PAGE_URL = NAME
    }
}

private class TheRarBgDetailsPageParser(
    private val supportedCategories: SearchProviderCategories,
) {
    private companion object {
        private const val NAME = "div.postContL > h4:has(+ div.table-responsive)"
        private const val MAGNET_URI = """a[href^="magnet:?"]"""
    }

    suspend fun parse(html: String): TorrentDetails? = withContext(Dispatchers.Default) {
        val html = Jsoup.parse(html)

        val name = html.selectFirst(NAME)?.ownText() ?: return@withContext null
        val magnetUri = html.selectFirst(MAGNET_URI)?.attr("href") ?: return@withContext null
        val infoHash = TorrentUtils.getInfoHashFromMagnetUri(magnetUri)

        val detailRows = html.select("table.detailTable > tbody > tr")
            .mapNotNull { tr ->
                val label = tr.selectFirst("th")?.ownText() ?: return@mapNotNull null
                val value = tr.selectFirst("td") ?: return@mapNotNull null
                label to value
            }
            .toMap()
        val size = detailRows["Size:"]?.ownText()
        val seedersPeers = detailRows["Peers:"]?.ownText()?.trim()?.split(',')
        val seeders = seedersPeers?.firstOrNull()?.removePrefix("Seeders: ")?.toUIntOrNull()
        val peers = seedersPeers?.lastOrNull()
            ?.trim()
            ?.removePrefix("Leechers: ")
            ?.toUIntOrNull()
        val uploadDate = detailRows["Added:"]?.ownText()
            ?.let(::normalizeUploadDate)
            ?.let { TorrentDateParser.parse(date = it, format = "MMM d, yyyy, h:mm a") }
        val category = detailRows["Category:"]?.text()?.let(supportedCategories::mapIdToCategory)
        val uploader = detailRows["Uploader:"]?.text()
        val description = detailRows["Description:"]?.wholeText()

        TorrentDetails(
            infoHash = infoHash,
            name = name,
            size = size,
            seeders = seeders,
            peers = peers,
            uploadDate = uploadDate,
            category = category,
            uploader = uploader,
            magnetUri = magnetUri,
            description = description,
        )
    }

    private fun normalizeUploadDate(date: String): String =
        date
            .replace("a.m.", "AM")
            .replace("p.m.", "PM")
            .split(' ', limit = 5)
            .let { (month, day, year, time, amPm) ->
                val fixedTime = if (time.contains(':')) time else "$time:00"
                val fixedMonth = month
                    .replace("Jan.", "Jan")
                    .replace("Feb.", "Feb")
                    .replace("March", "Mar")
                    .replace("April", "Apr")
                    .replace("May", "May")
                    .replace("June", "Jun")
                    .replace("July", "Jul")
                    .replace("Aug.", "Aug")
                    .replace("Sept.", "Sep")
                    .replace("Oct.", "Oct")
                    .replace("Nov.", "Nov")
                    .replace("Dec.", "Dec")
                "$fixedMonth $day $year $fixedTime $amPm"
            }

    suspend fun extractMagnetUri(detailsPageHtml: String): String? =
        withContext(Dispatchers.Default) {
            Jsoup.parse(detailsPageHtml).selectFirst(MAGNET_URI)?.attr("href")
        }
}