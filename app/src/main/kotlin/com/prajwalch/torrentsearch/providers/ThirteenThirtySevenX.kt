package com.prajwalch.torrentsearch.providers

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.MagnetUri
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.domain.model.TorrentDetails
import com.prajwalch.torrentsearch.network.NetworkClient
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

import java.time.Instant

class ThirteenThirtySevenX(private val networkClient: NetworkClient) :
    SearchProvider,
    TopTorrentsProvider,
    MagnetUriProvider,
    TorrentDetailsProvider {
    override val id = "1337x"
    override val name = "1337x"
    override val url = "https://1337x.to"
    override val supportedCategories = setOf(
        Category.Anime,
        Category.Apps,
        Category.Games,
        Category.Movies,
        Category.Music,
        Category.Other,
        Category.Porn,
        Category.Series,
    )
    override val isCloudflareProtected = true
    override val enabledByDefault = false

    private val categoryMapper = CategoryMapper(
        listOf(
            CategoryMapping(id = "Anime", category = Category.Anime, defaultSearchParam = true),
            CategoryMapping(id = "28", category = Category.Anime),
            CategoryMapping(id = "78", category = Category.Anime),
            CategoryMapping(id = "79", category = Category.Anime),
            CategoryMapping(id = "80", category = Category.Anime),
            CategoryMapping(id = "81", category = Category.Anime),

            CategoryMapping(id = "Apps", category = Category.Apps, defaultSearchParam = true),
            CategoryMapping(id = "18", category = Category.Apps),
            CategoryMapping(id = "19", category = Category.Apps),
            CategoryMapping(id = "20", category = Category.Apps),
            CategoryMapping(id = "21", category = Category.Apps),
            CategoryMapping(id = "56", category = Category.Apps),
            CategoryMapping(id = "57", category = Category.Apps),

            CategoryMapping(id = "Games", category = Category.Games, defaultSearchParam = true),
            CategoryMapping(id = "10", category = Category.Games),
            CategoryMapping(id = "11", category = Category.Games),
            CategoryMapping(id = "12", category = Category.Games),
            CategoryMapping(id = "13", category = Category.Games),
            CategoryMapping(id = "14", category = Category.Games),
            CategoryMapping(id = "15", category = Category.Games),
            CategoryMapping(id = "16", category = Category.Games),
            CategoryMapping(id = "17", category = Category.Games),
            CategoryMapping(id = "43", category = Category.Games),
            CategoryMapping(id = "44", category = Category.Games),
            CategoryMapping(id = "45", category = Category.Games),
            CategoryMapping(id = "46", category = Category.Games),
            CategoryMapping(id = "72", category = Category.Games),
            CategoryMapping(id = "77", category = Category.Games),
            CategoryMapping(id = "82", category = Category.Games),

            CategoryMapping(id = "Movies", category = Category.Movies, defaultSearchParam = true),
            CategoryMapping(id = "1", category = Category.Movies),
            CategoryMapping(id = "2", category = Category.Movies),
            CategoryMapping(id = "3", category = Category.Movies),
            CategoryMapping(id = "4", category = Category.Movies),
            CategoryMapping(id = "42", category = Category.Movies),
            CategoryMapping(id = "54", category = Category.Movies),
            CategoryMapping(id = "55", category = Category.Movies),
            CategoryMapping(id = "66", category = Category.Movies),
            CategoryMapping(id = "70", category = Category.Movies),
            CategoryMapping(id = "73", category = Category.Movies),
            CategoryMapping(id = "76", category = Category.Movies),

            CategoryMapping(id = "Music", category = Category.Music, defaultSearchParam = true),
            CategoryMapping(id = "22", category = Category.Music),
            CategoryMapping(id = "23", category = Category.Music),
            CategoryMapping(id = "24", category = Category.Music),
            CategoryMapping(id = "25", category = Category.Music),
            CategoryMapping(id = "26", category = Category.Music),
            CategoryMapping(id = "27", category = Category.Music),
            CategoryMapping(id = "53", category = Category.Music),
            CategoryMapping(id = "58", category = Category.Music),
            CategoryMapping(id = "59", category = Category.Music),
            CategoryMapping(id = "59", category = Category.Music),
            CategoryMapping(id = "60", category = Category.Music),
            CategoryMapping(id = "68", category = Category.Music),
            CategoryMapping(id = "69", category = Category.Music),

            CategoryMapping(id = "Other", category = Category.Other, defaultSearchParam = true),
            CategoryMapping(id = "33", category = Category.Other),
            CategoryMapping(id = "34", category = Category.Other),
            CategoryMapping(id = "35", category = Category.Other),
            CategoryMapping(id = "36", category = Category.Other),
            CategoryMapping(id = "37", category = Category.Other),
            CategoryMapping(id = "38", category = Category.Other),
            CategoryMapping(id = "39", category = Category.Other),
            CategoryMapping(id = "40", category = Category.Other),
            CategoryMapping(id = "47", category = Category.Other),
            CategoryMapping(id = "52", category = Category.Other),

            CategoryMapping(id = "XXX", category = Category.Porn, defaultSearchParam = true),
            CategoryMapping(id = "48", category = Category.Porn),
            CategoryMapping(id = "49", category = Category.Porn),
            CategoryMapping(id = "50", category = Category.Porn),
            CategoryMapping(id = "51", category = Category.Porn),
            CategoryMapping(id = "67", category = Category.Porn),

            CategoryMapping(id = "TV", category = Category.Series, defaultSearchParam = true),
            CategoryMapping(id = "Documentaries", category = Category.Series),
            CategoryMapping(id = "5", category = Category.Series),
            CategoryMapping(id = "6", category = Category.Series),
            CategoryMapping(id = "7", category = Category.Series),
            CategoryMapping(id = "41", category = Category.Series),
            CategoryMapping(id = "71", category = Category.Series),
            CategoryMapping(id = "74", category = Category.Series),
            CategoryMapping(id = "75", category = Category.Series),
            CategoryMapping(id = "9", category = Category.Series),
        )
    )
    private val resultsPageParser = ThirteenThirtySevenXResultsPageParser(id, name, categoryMapper)
    private val detailsPageParser = ThirteenThirtySevenXDetailsPageParser(categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = if (category == Category.All) {
            "$url/search/$query/1/"
        } else {
            val categoryId = categoryMapper.mapCategoryToSearchParam(category)!!
            "$url/category-search/$query/$categoryId/1/"
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = "$url/top-100"
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getMagnetUri(url: String): String {
        val detailsPageHtml = networkClient.getText(url)
        return detailsPageParser.extractMagnetUri(detailsPageHtml)
            ?: error("Failed to retrieve magnet URI from '$url'")
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val response = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(html = response, pageUrl = detailsPageUrl)
    }
}

private class ThirteenThirtySevenXResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val categoryMapper: CategoryMapper,
) {
    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default.limitedParallelism(3)) {
            Jsoup.parse(html, pageUrl)
                .select(LIST_ITEM)
                .mapNotNull(::parseListItem)
        }

    private fun parseListItem(listItem: Element): Torrent? {
        val detailsPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)
            ?.attr("abs:href")
            ?: return null
        val torrentId = TorrentUtils.createTorrentId(
            providerId = providerId,
            sourceId = detailsPageUrl,
        )
        val torrentName = listItem.selectFirst(TORRENT_NAME)?.ownText() ?: return null
        val size = listItem.selectFirst(SIZE)?.ownText()?.filter { it != ',' }
        val seeders = listItem.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
        val uploadDate = listItem.selectFirst(UPLOAD_DATE)?.ownText()?.let(::parseDate)
        val category = listItem.selectFirst(CATEGORY)?.attr("href")
            ?.removePrefix("/sub/")
            ?.takeWhile { it != '/' }
            ?.let(categoryMapper::mapIdToCategory)

        return Torrent(
            id = torrentId,
            name = torrentName,
            size = size,
            seeders = seeders,
            peers = peers,
            uploadDate = uploadDate,
            providerName = providerName,
            category = category,
            detailsPageUrl = detailsPageUrl,
            magnetUri = MagnetUri.RequiresFetch(detailsPageUrl),
        )
    }

    private fun parseDate(date: String): Instant? {
        // Possible formats:
        //  12:45am
        //  8pm Jun. 2nd
        //  May. 27th '26
        val normalizedDate = date
            // 27th, 3rd -> 27, 3
            .replace(Regex("(\\d+)(st|nd|rd|th)"), "$1")
            // 8pm, 12:25am -> 8 pm, 12:45 am
            .replace(Regex("(?<=\\d)(am|pm)\\b"), " $1")
            // Jun. -> Jun
            .replace(".", "")
            // '26 -> 26
            .replace("'", "")

        return runCatching {
            // May 31 26 (normalized)
            TorrentDateParser.parse(date = normalizedDate, format = "MMM d yy")
        }.recoverCatching {
            // 8 pm Jun 2 (normalized)
            val currentYear = TorrentDateParser.getCurrentYear()
            // 8 pm Jun 2 2020
            val reconstructedDate = "$normalizedDate $currentYear"

            TorrentDateParser.parse(date = reconstructedDate, format = "h a MMM d yyyy")
        }.recoverCatching {
            //  12:45 am (normalized)
            TorrentDateParser.tryParseTime(normalizedDate)
        }.getOrNull()
    }

    private companion object {
        private const val LIST_ITEM = "table.table-list > tbody > tr"
        private const val TORRENT_NAME = "td.name > a:nth-child(2)"
        private const val SIZE = "td.size"
        private const val SEEDERS = "td.seeds"
        private const val PEERS = "td.leeches"
        private const val UPLOAD_DATE = "td.coll-date"
        private const val CATEGORY = "td.name > a:nth-child(1)"
        private const val DETAILS_PAGE_URL = TORRENT_NAME
    }
}

private class ThirteenThirtySevenXDetailsPageParser(private val categoryMapper: CategoryMapper) {
    private companion object {
        private const val CONTAINER = "div.box-info.torrent-detail-page"
        private const val INFO_CONTAINER = "$CONTAINER > div:nth-child(2) > div:nth-child(1)"
        private const val INFO_COL_FIRST = "$INFO_CONTAINER > ul:nth-child(2)"
        private const val INFO_COL_SECOND = "$INFO_CONTAINER > ul:nth-child(3)"
        private const val TORRENT_NAME = "$CONTAINER > div.box-info-heading > h1"
        private const val CATEGORY = "$INFO_COL_FIRST > li:nth-child(1) > span"
        private const val SIZE = "$INFO_COL_FIRST > li:nth-child(4) > span"
        private const val UPLOADER = "$INFO_COL_FIRST > li:nth-child(5) > span"
        private const val LAST_CHECKED = "$INFO_COL_SECOND > li:nth-child(2) > span"
        private const val UPLOAD_DATE = "$INFO_COL_SECOND > li:nth-child(3) > span"
        private const val SEEDERS = "$INFO_COL_SECOND > li:nth-child(4) > span"
        private const val PEERS = "$INFO_COL_SECOND > li:nth-child(5) > span"
        private const val MAGNET_URI = """a[href^="magnet:?"]"""
        private const val FILE_DOWNLOAD_LINK = """a[href^="https://itorrents.org"]"""
        private const val DESCRIPTION = "div#description"
        private const val POSTER_URL = "div.torrent-image > img"
    }

    suspend fun parse(html: String, pageUrl: String): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val html = Jsoup.parse(html, pageUrl)

            val torrentName = html.selectFirst(TORRENT_NAME)?.ownText() ?: return@withContext null
            val magnetUri = html.selectFirst(MAGNET_URI)?.attr("href") ?: return@withContext null
            val size = html.selectFirst(SIZE)?.ownText()?.filter { it != ',' }
            val seeders = html.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
            val peers = html.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
            val uploadDate = html.selectFirst(UPLOAD_DATE)
                ?.ownText()
                ?.let(TorrentDateParser::tryParseRelative)
            val category =
                html.selectFirst(CATEGORY)?.ownText()?.let(categoryMapper::mapIdToCategory)
            val uploader = html.selectFirst(UPLOADER)?.text()
            val lastChecked = html.selectFirst(LAST_CHECKED)
                ?.ownText()
                ?.let(TorrentDateParser::tryParseRelative)
            val fileDownloadLink = html.selectFirst(FILE_DOWNLOAD_LINK)?.attr("abs:href")
            val description = html.selectFirst(DESCRIPTION)?.let(::fixImageLinks)?.html()
            val posterUrl = html.selectFirst(POSTER_URL)?.attr("abs:src")

            TorrentDetails(
                infoHash = TorrentUtils.getInfoHashFromMagnetUri(magnetUri),
                name = torrentName,
                size = size,
                seeders = seeders,
                peers = peers,
                uploadDate = uploadDate,
                category = category,
                uploader = uploader,
                lastChecked = lastChecked,
                magnetUri = magnetUri,
                fileDownloadLink = fileDownloadLink,
                description = description,
                posterUrl = posterUrl,
            )
        }

    private fun fixImageLinks(description: Element): Element {
        return description.apply {
            select("img[data-original]").forEach { img ->
                val originalImageSource = img.attr("data-original").takeIf { it.isNotBlank() }
                if (originalImageSource != null) {
                    img.attr("src", originalImageSource)
                }
            }
        }
    }

    suspend fun extractMagnetUri(detailsPageHtml: String): String? =
        withContext(Dispatchers.Default) {
            Jsoup.parse(detailsPageHtml).selectFirst(MAGNET_URI)?.attr("href")
        }
}