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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

import java.time.format.DateTimeParseException

class BitSearch(private val networkClient: NetworkClient) :
    SearchProvider,
    TorrentDetailsProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider {
    override val id = "bitsearch"
    override val name = "BitSearch"
    override val url = "https://bitsearch.to"
    override val supportedCategories: Set<Category> = setOf(
        Category.Anime,
        Category.Apps,
        Category.Books,
        Category.Games,
        Category.Movies,
        Category.Music,
        Category.Porn,
        Category.Series,
        Category.Other,
    )
    override val enabledByDefault = false

    private val categoryMapper = CategoryMapper(
        listOf(
            CategoryMapping(id = "4", category = Category.Anime, defaultSearchParam = true),
            CategoryMapping(id = "Anime", category = Category.Anime),
            CategoryMapping(id = "Anime/Dub/DualAudio", category = Category.Anime),
            CategoryMapping(id = "Anime/Raw", category = Category.Anime),
            CategoryMapping(id = "Anime/Series/Season", category = Category.Anime),
            CategoryMapping(id = "Anime/Subbed", category = Category.Anime),
            CategoryMapping(id = "5", category = Category.Apps, defaultSearchParam = true),
            CategoryMapping(id = "Softwares", category = Category.Apps),
            CategoryMapping(id = "Softwares/Android", category = Category.Apps),
            CategoryMapping(id = "Softwares/Mac", category = Category.Apps),
            CategoryMapping(id = "Softwares/Windows", category = Category.Apps),
            CategoryMapping(id = "9", category = Category.Books, defaultSearchParam = true),
            CategoryMapping(id = "AudioBook", category = Category.Books),
            CategoryMapping(id = "Ebook/Course", category = Category.Books),
            CategoryMapping(id = "6", category = Category.Games, defaultSearchParam = true),
            CategoryMapping(id = "Games", category = Category.Games),
            CategoryMapping(id = "Games/Android", category = Category.Games),
            CategoryMapping(id = "Games/Linux", category = Category.Games),
            CategoryMapping(id = "Games/Mac", category = Category.Games),
            CategoryMapping(id = "Games/Nintendo", category = Category.Games),
            CategoryMapping(id = "Games/PC", category = Category.Games),
            CategoryMapping(id = "2", category = Category.Movies, defaultSearchParam = true),
            CategoryMapping(id = "Movies", category = Category.Movies),
            CategoryMapping(id = "Movies/4K/UHD", category = Category.Movies),
            CategoryMapping(id = "Movies/BluRay", category = Category.Movies),
            CategoryMapping(id = "Movies/Dub/DualAudio", category = Category.Movies),
            CategoryMapping(id = "Movies/WEB-DL/WebRip", category = Category.Movies),
            CategoryMapping(id = "7", category = Category.Music, defaultSearchParam = true),
            CategoryMapping(id = "Music", category = Category.Music),
            CategoryMapping(id = "Music/Album", category = Category.Music),
            CategoryMapping(id = "Music/Lossless", category = Category.Music),
            CategoryMapping(id = "Music/Video", category = Category.Music),
            CategoryMapping(id = "Music/mp3", category = Category.Music),
            CategoryMapping(id = "10", category = Category.Porn, defaultSearchParam = true),
            CategoryMapping(id = "XXX", category = Category.Porn),
            CategoryMapping(id = "XXX/Games", category = Category.Porn),
            CategoryMapping(id = "XXX/Video", category = Category.Porn),
            CategoryMapping(id = "3", category = Category.Series, defaultSearchParam = true),
            CategoryMapping(id = "TV", category = Category.Series),
            CategoryMapping(id = "TV/Episode", category = Category.Series),
            CategoryMapping(id = "TV/SeasonPack", category = Category.Series),
            CategoryMapping(id = "1", category = Category.Other, defaultSearchParam = true),
            CategoryMapping(id = "Other", category = Category.Other),
            CategoryMapping(id = "Other/Android", category = Category.Other),
            CategoryMapping(id = "Other/Archive", category = Category.Other),
            CategoryMapping(id = "Other/Audio", category = Category.Other),
            CategoryMapping(id = "Other/Database", category = Category.Other),
            CategoryMapping(id = "Other/DiskImage", category = Category.Other),
            CategoryMapping(id = "Other/Document", category = Category.Other),
            CategoryMapping(id = "Other/Image", category = Category.Other),
            CategoryMapping(id = "Other/Program", category = Category.Other),
            CategoryMapping(id = "Other/SourceCode", category = Category.Other),
            CategoryMapping(id = "Other/Video", category = Category.Other),
        )
    )
    private val resultsPageParser = BitSearchResultsPageParser(id, name, categoryMapper)
    private val detailsPageParser = BitSearchDetailsPageParser(categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> =
        coroutineScope {
            val categoryId = categoryMapper.mapCategoryToSearchParam(category)
            val searches = (1..5).map { page ->
                async(Dispatchers.IO) {
                    search(query = query, categoryId = categoryId, page = page)
                }
            }

            searches.awaitAll().flatten()
        }

    private suspend fun search(query: String, categoryId: String?, page: Int): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/search")
            append("?q=$query")
            append("&page=$page")
            append("&sortBy=seeders")

            // Weird way to handle 'Category.All'
            if (categoryId != null) {
                append("&category=$categoryId")
            }
        }

        val responseHtml = networkClient.getText(requestUrl)
        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(html = responseHtml, pageUrl = detailsPageUrl)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/latest")
            categoryMapper.mapCategoryToSearchParam(category)?.let { append("?category=$it") }
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/trending")
            categoryMapper.mapCategoryToSearchParam(category)?.let { append("?category=$it") }
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }
}

private class BitSearchResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val categoryMapper: CategoryMapper,
) {
    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default) {
            Jsoup
                .parse(html, pageUrl)
                .select(LIST_ITEM)
                .mapNotNull { parseListItem(it) }
        }

    private fun parseListItem(listItem: Element): Torrent? {
        val nameElement = listItem.selectFirst(TORRENT_NAME) ?: return null
        val name = nameElement.text()
        val magnetUri = listItem.selectFirst(MAGNET_LINK)?.attr("href") ?: return null

        val torrentRemoteId = nameElement.attr("href")
            .takeLastWhile { it != '/' }
            .takeIf { it.isNotBlank() }
        val torrentId = TorrentUtils.createTorrentId(
            providerId = providerId,
            sourceId = torrentRemoteId ?: TorrentUtils.getInfoHashFromMagnetUri(magnetUri),
        )

        val size = listItem.selectFirst(SIZE)?.ownText()
        val seeders = listItem.selectFirst(SEEDERS)?.text()
        val peers = listItem.selectFirst(PEERS)?.text()
        val uploadDate = listItem.selectFirst(UPLOAD_DATE)?.ownText()?.let {
            try {
                TorrentDateParser.parse(date = it, format = "M/d/yyyy")
            } catch (_: DateTimeParseException) {
                TorrentDateParser.tryParseRelative(it)
            }
        }
        val category = listItem.selectFirst(CATEGORY)
            ?.ownText()
            ?.replace(" ", "")
            ?.let(categoryMapper::mapIdToCategory)
        val fileDownloadLink = listItem.selectFirst(FILE_DOWNLOAD_LINK)?.attr("abs:href")
        val detailsPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)?.attr("abs:href")

        return Torrent(
            id = torrentId,
            name = name,
            size = size,
            seeders = seeders?.toUIntOrNull(),
            peers = peers?.toUIntOrNull(),
            providerName = providerName,
            uploadDate = uploadDate,
            category = category,
            magnetUri = MagnetUri.Available(magnetUri),
            fileDownloadLink = fileDownloadLink,
            detailsPageUrl = detailsPageUrl,
        )
    }

    private companion object {
        private const val LIST_ITEM = "div.space-y-4 > div > div:nth-child(1)"
        private const val TORRENT_INFO = "> div:nth-child(1)"
        private const val DOWNLOAD_LINKS = "> div:nth-child(2)"
        private const val CATEGORY_AND_METADATA = "$TORRENT_INFO > div:nth-last-child(2)"
        private const val SWARM_STATS = "$TORRENT_INFO > div:nth-last-child(1)"
        private const val TORRENT_NAME = "$TORRENT_INFO h3"
        private const val SIZE = "$CATEGORY_AND_METADATA > span:nth-child(2) > span"
        private const val SEEDERS = """$SWARM_STATS [data-swarm-field="seeders"]"""
        private const val PEERS = """$SWARM_STATS [data-swarm-field="leechers"]"""
        private const val UPLOAD_DATE = "$CATEGORY_AND_METADATA > span:nth-child(3) > span"
        private const val CATEGORY = "$CATEGORY_AND_METADATA > span:nth-child(1) > span"
        private const val MAGNET_LINK = "$DOWNLOAD_LINKS > a:nth-child(2)"
        private const val FILE_DOWNLOAD_LINK = "$DOWNLOAD_LINKS > a:nth-child(1)"
        private const val DETAILS_PAGE_URL = "$TORRENT_NAME > a"
    }
}

private class BitSearchDetailsPageParser(private val categoryMapper: CategoryMapper) {
    private companion object {
        private const val NAME =
            "body > div > main > div > main > div > div.lg\\:col-span-2.space-y-4.sm\\:space-y-6.lg\\:space-y-8 > div.bg-white.rounded-xl.shadow-lg.border.border-gray-200.overflow-hidden > div.bg-gradient-to-r.from-blue-600.to-purple-600.p-3.sm\\:p-4.text-white > div > div.flex.flex-col.sm\\:flex-row.gap-3.sm\\:gap-4 > div.flex-1.min-w-0.text-center.sm\\:text-left > h1"
        private const val SIZE =
            "body > div > main > div > main > div > div.lg\\:col-span-2.space-y-4.sm\\:space-y-6.lg\\:space-y-8 > div.bg-white.rounded-xl.shadow-lg.border.border-gray-200.overflow-hidden > div.bg-gradient-to-r.from-blue-600.to-purple-600.p-3.sm\\:p-4.text-white > div > div.grid.grid-cols-2.sm\\:grid-cols-4.gap-2.sm\\:gap-3 > div:nth-child(3) > div.text-lg.sm\\:text-xl.font-bold.text-white"
        private const val SEEDERS =
            "body > div > main > div > main > div > div.lg\\:col-span-2.space-y-4.sm\\:space-y-6.lg\\:space-y-8 > div.bg-white.rounded-xl.shadow-lg.border.border-gray-200.overflow-hidden > div.bg-gradient-to-r.from-blue-600.to-purple-600.p-3.sm\\:p-4.text-white > div > div.grid.grid-cols-2.sm\\:grid-cols-4.gap-2.sm\\:gap-3 > div:nth-child(1) > div.text-lg.sm\\:text-xl.font-bold.text-white"
        private const val PEERS =
            "body > div > main > div > main > div > div.lg\\:col-span-2.space-y-4.sm\\:space-y-6.lg\\:space-y-8 > div.bg-white.rounded-xl.shadow-lg.border.border-gray-200.overflow-hidden > div.bg-gradient-to-r.from-blue-600.to-purple-600.p-3.sm\\:p-4.text-white > div > div.grid.grid-cols-2.sm\\:grid-cols-4.gap-2.sm\\:gap-3 > div:nth-child(2) > div.text-lg.sm\\:text-xl.font-bold.text-white"
        private const val UPLOAD_DATE =
            "body > div > main > div > main > div > div.lg\\:col-span-2.space-y-4.sm\\:space-y-6.lg\\:space-y-8 > div.flex.flex-col.gap-6 > div:nth-child(1) > div.p-6 > div.grid.grid-cols-1.md\\:grid-cols-2.gap-8 > div.space-y-4 > div > div:nth-child(1) > div.text-sm.font-bold.text-gray-900"
        private const val LAST_CHECKED =
            "body > div > main > div > main > div > div.lg\\:col-span-2.space-y-4.sm\\:space-y-6.lg\\:space-y-8 > div.flex.flex-col.gap-6 > div:nth-child(1) > div.p-6 > div.grid.grid-cols-1.md\\:grid-cols-2.gap-8 > div.space-y-4 > div > div:nth-child(2) > div.text-sm.font-bold.text-gray-900"
        private const val CATEGORY =
            "body > div > main > div > main > div > div.lg\\:col-span-2.space-y-4.sm\\:space-y-6.lg\\:space-y-8 > div.bg-white.rounded-xl.shadow-lg.border.border-gray-200.overflow-hidden > div.bg-gradient-to-r.from-blue-600.to-purple-600.p-3.sm\\:p-4.text-white > div > div.flex.flex-col.sm\\:flex-row.gap-3.sm\\:gap-4 > div.flex-1.min-w-0.text-center.sm\\:text-left > div.flex.flex-wrap.justify-center.sm\\:justify-start.gap-1\\.5.sm\\:gap-2.mb-2.sm\\:mb-3 > span.inline-flex.items-center.px-2.sm\\:px-3.py-1.rounded-full.text-xs.font-semibold.bg-white.bg-opacity-20.text-white.backdrop-blur-sm"
        private const val MAGNET_URI = """a[href^="magnet:?"]"""
        private const val FILE_DOWNLOAD_LINK = """a[href^="/download/torrent/"]"""
        private const val DATE_FORMAT = "M/d/yyyy"
    }

    suspend fun parse(html: String, pageUrl: String): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val html = Jsoup.parse(html, pageUrl)

            val name = html.selectFirst(NAME)?.ownText() ?: return@withContext null
            val magnetUri = html.selectFirst(MAGNET_URI)?.attr("href") ?: return@withContext null
            val infoHash = TorrentUtils.getInfoHashFromMagnetUri(magnetUri)
            val size = html.selectFirst(SIZE)?.ownText()
            val seeders = html.selectFirst(SEEDERS)?.text()?.toUIntOrNull()
            val peers = html.selectFirst(PEERS)?.text()?.toUIntOrNull()
            val uploadDate = html.selectFirst(UPLOAD_DATE)?.ownText()
                ?.let { TorrentDateParser.parse(date = it, format = DATE_FORMAT) }
            val lastChecked = html.selectFirst(LAST_CHECKED)?.ownText()
                ?.let { TorrentDateParser.parse(date = it, format = DATE_FORMAT) }
            val category = html.selectFirst(CATEGORY)
                ?.ownText()
                ?.let(categoryMapper::mapIdToCategory)
            val fileDownloadLink = html.selectFirst(FILE_DOWNLOAD_LINK)?.attr("abs:href")

            TorrentDetails(
                infoHash = infoHash,
                name = name,
                size = size,
                seeders = seeders,
                peers = peers,
                uploadDate = uploadDate,
                category = category,
                lastChecked = lastChecked,
                magnetUri = magnetUri,
                fileDownloadLink = fileDownloadLink,
            )
        }
}