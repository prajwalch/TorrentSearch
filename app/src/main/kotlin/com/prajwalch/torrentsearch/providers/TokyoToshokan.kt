package com.prajwalch.torrentsearch.providers

import com.prajwalch.torrentsearch.constant.TorrentSearchConstants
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

class TokyoToshokan(private val networkClient: NetworkClient) :
    SearchProvider,
    TorrentDetailsProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider {
    override val id = "tokyotoshokan"
    override val name = "TokyoToshokan"
    override val url = "https://tokyotosho.info"
    override val cloudflareSolverUrl = "$url/search.php?terms=one"
    override val supportedCategories = setOf(
        Category.Anime,
        Category.Books,
        Category.Music,
        Category.Porn,
        Category.Other,
    )
    override val isCloudflareProtected = true
    override val enabledByDefault = true

    private val categoryMapper = CategoryMapper(
        listOf(
            CategoryMapping(id = "1", category = Category.Anime, defaultSearchParam = true),
            CategoryMapping(id = "7", category = Category.Anime),
            CategoryMapping(id = "8", category = Category.Anime),
            CategoryMapping(id = "10", category = Category.Anime),
            CategoryMapping(id = "11", category = Category.Anime),
            CategoryMapping(id = "3", category = Category.Books, defaultSearchParam = true),
            CategoryMapping(id = "2", category = Category.Music, defaultSearchParam = true),
            CategoryMapping(id = "9", category = Category.Music),
            CategoryMapping(id = "15", category = Category.Porn, defaultSearchParam = true),
            CategoryMapping(id = "4", category = Category.Porn),
            CategoryMapping(id = "12", category = Category.Porn),
            CategoryMapping(id = "13", category = Category.Porn),
            CategoryMapping(id = "14", category = Category.Porn),
            CategoryMapping(id = "5", category = Category.Other, defaultSearchParam = true),
        )
    )
    private val resultsPageParser = TokyoToshokanResultsPageParser(id, name, categoryMapper)
    private val detailsPageParser = TokyoToshokanDetailsPageParser(categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/search.php")
            append("?terms=$query")
            // Type = Anime (1)
            val categoryId = categoryMapper.mapCategoryToSearchParam(category) ?: "0"
            append("&type=$categoryId")
            // Match query with torrent name.
            append("&searchName=true")
        }

        val responseHtml = networkClient.getText(url = requestUrl)
        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(html = responseHtml, pageUrl = detailsPageUrl)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/index.php")

            if (category != Category.All) {
                categoryMapper.mapCategoryToSearchParam(category)?.let { append("?cat=$it") }
            }
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        return getLastestTorrents(category)
    }
}

internal class TokyoToshokanResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val categoryMapper: CategoryMapper,
) {
    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default) {
            Jsoup
                .parse(html, pageUrl)
                .select(LIST_ITEM)
                .zipWithNext()
                .mapNotNull { (tr1, tr2) -> parseListItem(tr1, tr2) }
                .distinctBy { it.id }
        }

    private fun parseListItem(tr1: Element, tr2: Element): Torrent? {
        val torrentName = tr1.selectFirst(NAME)?.ownText() ?: return null
        val magnetUri = tr1.selectFirst(MAGNET_URI)?.attr("href") ?: return null
        val torrentId = TorrentUtils.createTorrentId(
            providerId = providerId,
            sourceId = TorrentUtils.getInfoHashFromMagnetUri(magnetUri),
        )
        val fileDownloadLink = tr1.selectFirst(FILE_DOWNLOAD_LINK)?.attr("abs:href")
        val detailsPageUrl = tr1.selectFirst(DETAILS_PAGE_URL)?.attr("abs:href")
        val category = tr1.selectFirst(CATEGORY)
            ?.attr("href")
            ?.removePrefix("/?cat=")
            ?.let(categoryMapper::mapIdToCategory)

        val (rawSize, rawUploadDate) = tr2.selectFirst(SIZE_AND_UPLOAD_DATE)
            ?.ownText()
            ?.split('|')
            ?.drop(1)
            ?.map { it.trim().dropWhile { ch -> !ch.isWhitespace() }.trim() }
            ?: listOf(null, null)
        val size = rawSize?.let(FileSizeUtils::normalizeSize)
        val uploadDate = rawUploadDate?.let {
            TorrentDateParser.parse(date = it, format = "yyyy-MM-dd HH:mm z")
        }
        val seeders = tr2.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
        val peers = tr2.selectFirst(PEERS)?.ownText()?.toUIntOrNull()

        return Torrent(
            id = torrentId,
            name = torrentName,
            size = size,
            seeders = seeders,
            peers = peers,
            providerName = providerName,
            uploadDate = uploadDate,
            category = category,
            detailsPageUrl = detailsPageUrl,
            magnetUri = MagnetUri.Available(magnetUri),
            fileDownloadLink = fileDownloadLink,
        )
    }

    private companion object {
        private const val LIST_ITEM = "table.listing > tbody > tr:nth-child(n+2)"
        private const val NAME = "td.desc-top > a:nth-child(2)"
        private const val SIZE_AND_UPLOAD_DATE = "td.desc-bot"
        private const val SEEDERS = "td.stats > span:nth-child(1)"
        private const val PEERS = "td.stats > span:nth-child(2)"
        private const val CATEGORY = "td:nth-child(1) > a"
        private const val MAGNET_URI = "td.desc-top > a:nth-child(1)"
        private const val FILE_DOWNLOAD_LINK = NAME
        private const val DETAILS_PAGE_URL = "td.web > a:last-child"
    }
}

private class TokyoToshokanDetailsPageParser(private val categoryMapper: CategoryMapper) {
    private companion object {
        private const val INFO_HASH = "#main > div.details > ul > li:nth-child(18)"
        private const val NAME = "#main > div.details > ul > li:nth-child(6) > a"
        private const val SIZE = "#main > div.details > ul > li:nth-child(10)"
        private const val SEEDERS = "#main > div.details > ul > li:nth-child(20)"
        private const val PEERS = "#main > div.details > ul > li:nth-child(22)"
        private const val UPLOAD_DATE = "#main > div.details > ul > li:nth-child(8)"
        private const val CATEGORY = "#main > div.details > ul > li:nth-child(2) > a"
        private const val UPLOADER = "#main > div.details > ul > li:nth-child(28)"
        private const val MAGNET_URI = """a[href^="magnet:?"]"""
    }

    suspend fun parse(html: String, pageUrl: String): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val html = Jsoup.parse(html, pageUrl)

            val nameAnchor = html.selectFirst(NAME) ?: return@withContext null
            val name = nameAnchor.text()
            val fileDownloadLink =
                if (nameAnchor.attr("type") == TorrentSearchConstants.MIME_TYPE_TORRENT) {
                    nameAnchor.attr("abs:href")
                } else {
                    null
                }
            val infoHash = html.selectFirst(INFO_HASH)?.ownText() ?: return@withContext null
            val magnetUri = html.selectFirst(MAGNET_URI)
                ?.attr("href")
                ?: TorrentUtils.createMagnetUri(infoHash)
            val size = html.selectFirst(SIZE)?.ownText()?.let(FileSizeUtils::normalizeSize)
            val seeders = html.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
            val peers = html.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
            val uploadDate = html.selectFirst(UPLOAD_DATE)
                ?.ownText()
                ?.let { TorrentDateParser.parse(date = it, format = "yyyy-MM-dd hh:mm z") }
            val category = html.selectFirst(CATEGORY)
                ?.attr("href")
                ?.removePrefix("index.php?cat=")
                ?.let(categoryMapper::mapIdToCategory)
            val uploader = html.selectFirst(UPLOADER)?.ownText()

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
                fileDownloadLink = fileDownloadLink,
            )
        }
}