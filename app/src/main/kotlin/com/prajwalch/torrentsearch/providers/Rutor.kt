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
import com.prajwalch.torrentsearch.util.TorrentDateParser
import com.prajwalch.torrentsearch.util.TorrentUtils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

class Rutor(private val networkClient: NetworkClient) :
    SearchProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider,
    TorrentDetailsProvider {
    override val id = "rutorinfo"
    override val name = "Rutor"
    override val url = "https://rutor.info"
    override val supportedCategories = setOf(
        Category.Anime,
        Category.Apps,
        Category.Books,
        Category.Games,
        Category.Movies,
        Category.Music,
        Category.Other,
        Category.Series,
    )
    override val enabledByDefault = false

    private val categoryMapper = CategoryMapper(
        listOf(
            CategoryMapping(id = "10", category = Category.Anime, defaultSearchParam = true),
            CategoryMapping(id = "anime", category = Category.Anime),
            CategoryMapping(id = "9", category = Category.Apps, defaultSearchParam = true),
            CategoryMapping(id = "soft", category = Category.Apps),
            CategoryMapping(id = "11", category = Category.Books, defaultSearchParam = true),
            CategoryMapping(id = "knigi", category = Category.Books),
            CategoryMapping(id = "8", category = Category.Games, defaultSearchParam = true),
            CategoryMapping(id = "games", category = Category.Games),
            CategoryMapping(id = "1", category = Category.Movies, defaultSearchParam = true),
            CategoryMapping(id = "kino", category = Category.Movies),
            CategoryMapping(id = "nashe_kino", category = Category.Movies),
            CategoryMapping(id = "multiki", category = Category.Movies),
            CategoryMapping(id = "2", category = Category.Music, defaultSearchParam = true),
            CategoryMapping(id = "audio", category = Category.Music),
            CategoryMapping(id = "4", category = Category.Series, defaultSearchParam = true),
            CategoryMapping(id = "seriali", category = Category.Series),
            CategoryMapping(id = "nashi_seriali", category = Category.Series),
            CategoryMapping(id = "tv", category = Category.Series),
            CategoryMapping(id = "3", category = Category.Other, defaultSearchParam = true),
            CategoryMapping(id = "Other", category = Category.Other),
        )
    )
    private val resultsPageParser = RutorResultsPageParser(id, name)
    private val detailsPageParser = RutorDetailsPageParser(categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        // https://rutor.info/search/<page>/<category>/<match type>/<sort>/sinners
        // match type = 010 (full phrase)
        // sort = 2 (by seeders)
        val categoryId = categoryMapper.mapCategoryToSearchParam(category) ?: "0"
        val requestUrl = "$url/search/0/$categoryId/010/2/$query"
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(
            html = responseHtml,
            pageUrl = requestUrl,
            searchCategory = category,
        )
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        // https://rutor.info/browse/0/0/0/0
        // https://rutor.info/browse/<page>/<category>/0/<sort>
        val categoryId = categoryMapper.mapCategoryToSearchParam(category) ?: "0"
        val requestUrl = "$url/browse/0/$categoryId/0/0"
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(
            html = responseHtml,
            pageUrl = requestUrl,
            searchCategory = category,
        )
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = "$url/top"
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(
            html = responseHtml,
            pageUrl = requestUrl,
            searchCategory = category,
        )
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(html = responseHtml, pageUrl = detailsPageUrl)
    }
}

private class RutorResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
) {
    suspend fun parse(
        html: String,
        pageUrl: String,
        searchCategory: Category,
    ): List<Torrent> = withContext(Dispatchers.Default) {
        Jsoup.parse(html, pageUrl)
            .select(LIST_ITEM)
            .drop(1)
            .mapNotNull { parseListItem(it, searchCategory) }
            .distinctBy { it.id }
    }

    private fun parseListItem(listItem: Element, searchCategory: Category): Torrent? {
        val torrentName = listItem.selectFirst(TORRENT_NAME)?.ownText() ?: return null
        val magnetUri = listItem.selectFirst(MAGNET_URI)?.attr("href") ?: return null
        val torrentId = TorrentUtils.createTorrentId(
            providerId = providerId,
            sourceId = TorrentUtils.getInfoHashFromMagnetUri(magnetUri),
        )
        val size = listItem.selectFirst(SIZE)?.ownText()
        val seeders = listItem.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
        val uploadDate = listItem.selectFirst(UPLOAD_DATE)
            ?.ownText()
            ?.let(TorrentDateParser::convertRussianMonthToEnglish)
            ?.let { TorrentDateParser.parse(date = it, format = "dd MMM yy") }
        val fileDownloadLink = listItem.selectFirst(FILE_DOWNLOAD_LINK)?.attr("abs:href")
        val detailsPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)?.attr("abs:href")

        return Torrent(
            id = torrentId,
            name = torrentName,
            size = size,
            seeders = seeders,
            peers = peers,
            uploadDate = uploadDate,
            category = searchCategory.takeIf { it != Category.All },
            providerName = providerName,
            magnetUri = MagnetUri.Available(magnetUri),
            fileDownloadLink = fileDownloadLink,
            detailsPageUrl = detailsPageUrl,
        )
    }

    private companion object {
        private const val LIST_ITEM = "div#index > table > tbody > tr"
        private const val TORRENT_NAME = "td:nth-child(2) > a:nth-child(3)"
        private const val SIZE = "td:nth-last-child(2)"
        private const val SEEDERS = "td:nth-last-child(1) > span:nth-child(1)"
        private const val PEERS = "td:nth-last-child(1) > span:nth-child(3)"
        private const val UPLOAD_DATE = "td:nth-child(1)"
        private const val MAGNET_URI = "td:nth-child(2) > a:nth-child(2)"
        private const val FILE_DOWNLOAD_LINK = "td:nth-child(2) > a:nth-child(1)"
        private const val DETAILS_PAGE_URL = TORRENT_NAME
    }
}

private class RutorDetailsPageParser(private val categoryMapper: CategoryMapper) {
    private companion object {
        private const val TORRENT_NAME = "div#all > h1"
        private const val DESCRIPTION = "table#details > tbody > tr:nth-child(1) > td:nth-child(2)"
        private const val POSTER_URL =
            "table#details > tbody > tr:nth-child(1) > td:nth-child(2) > img"
        private const val MAGNET_URI = "div#download > a:nth-child(1)"
        private const val FILE_DOWNLOAD_LINK = "div#download > a:nth-child(2)"
    }

    suspend fun parse(html: String, pageUrl: String): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val html = Jsoup.parse(html, pageUrl)

            val torrentName = html.selectFirst(TORRENT_NAME)?.text() ?: return@withContext null
            val magnetUri = html.selectFirst(MAGNET_URI)?.attr("href") ?: return@withContext null

            val infos = html.select("table#details > tbody > tr:nth-child(n+2)")
                .mapNotNull { tr ->
                    val header = tr.selectFirst("td.header")?.ownText() ?: return@mapNotNull null
                    val value = tr.selectFirst("td:nth-child(2)") ?: return@mapNotNull null

                    Pair(header, value)
                }
                .toMap()

            val size = infos["Размер"]?.ownText()?.takeWhile { it != '(' }?.trim()
            val seeders = infos["Раздают"]?.ownText()?.toUIntOrNull()
            val peers = infos["Качают"]?.ownText()?.toUIntOrNull()
            val uploadDate = infos["Добавлен"]
                ?.ownText()
                ?.takeWhile { it != '(' }
                ?.trim()
                ?.runCatching { TorrentDateParser.parse(date = this, format = "dd-MM-yyyy H:m:s") }
                ?.getOrNull()
            val category = infos["Категория"]
                ?.selectFirst("a")
                ?.attr("href")
                ?.substringAfter('/')
                ?.let(categoryMapper::mapIdToCategory)
            val uploader = infos["Залил"]?.text()
            val lastChecked = infos["Сидер замечен"]
                ?.ownText()
                ?.takeWhile { it != '(' }
                ?.trim()
                ?.runCatching { TorrentDateParser.parse(date = this, format = "dd-MM-yyyy H:m:s") }
                ?.getOrNull()
            val posterUrl = html.selectFirst(POSTER_URL)?.attr("src")
            val descriptionElement = html.selectFirst(DESCRIPTION)
            val screenshotUrls = descriptionElement?.let(::extractScreenshots)
            val description = descriptionElement
                ?.apply {
                    // Remove poster
                    selectFirst("img")?.remove()
                    // Remove screenshots and unsupported tags
                    select("div.hidewrap").remove()
                }
                ?.html()
            val fileDownloadLink = html.selectFirst(FILE_DOWNLOAD_LINK)?.attr("abs:href")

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
                screenshotUrls = screenshotUrls.orEmpty(),
            )
        }

    private fun extractScreenshots(description: Element): List<String>? {
        return description.select("div.hidewrap")
            .find { it.selectFirst("div.hidehead")?.ownText() == "Скриншоты" }
            ?.selectFirst("textarea.hidearea")
            ?.ownText()
            ?.let(Jsoup::parse)
            ?.select("a > img")
            ?.mapNotNull { it.attr("src") }
    }
}