package com.prajwalch.torrentsearch.providers

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.MagnetUri
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.domain.model.TorrentDetails
import com.prajwalch.torrentsearch.extension.asObject
import com.prajwalch.torrentsearch.extension.getString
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

import java.security.MessageDigest

class Ext(private val networkClient: NetworkClient) :
    SearchProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider,
    MagnetUriProvider,
    TorrentDetailsProvider {
    override val id = "extdotto"
    override val name = "Ext"
    override val url = "https://ext.to"
    override val cloudflareSolverUrl = "$url/browse/?q=ubuntu"
    override val supportedCategories = setOf(
        Category.Anime,
        Category.Apps,
        Category.Books,
        Category.Games,
        Category.Movies,
        Category.Music,
        Category.Other,
        Category.Porn,
        Category.Series,
    )
    override val enabledByDefault = false
    override val isCloudflareProtected = true

    private val categoryMapper = CategoryMapper(
        listOf(
            CategoryMapping(id = "7", category = Category.Anime, defaultSearchParam = true),
            CategoryMapping(id = "anime", category = Category.Anime),
            CategoryMapping(id = "5", category = Category.Apps, defaultSearchParam = true),
            CategoryMapping(id = "applications", category = Category.Apps),
            CategoryMapping(id = "6", category = Category.Books, defaultSearchParam = true),
            CategoryMapping(id = "books", category = Category.Books),
            CategoryMapping(id = "4", category = Category.Games, defaultSearchParam = true),
            CategoryMapping(id = "games", category = Category.Games),
            CategoryMapping(id = "1", category = Category.Movies, defaultSearchParam = true),
            CategoryMapping(id = "movies", category = Category.Movies),
            CategoryMapping(id = "3", category = Category.Music, defaultSearchParam = true),
            CategoryMapping(id = "music", category = Category.Music),
            CategoryMapping(id = "10", category = Category.Porn, defaultSearchParam = true),
            CategoryMapping(id = "xxx", category = Category.Porn),
            CategoryMapping(id = "2", category = Category.Series, defaultSearchParam = true),
            CategoryMapping(id = "tv", category = Category.Series),
            CategoryMapping(id = "8", category = Category.Other, defaultSearchParam = true),
            CategoryMapping(id = "other", category = Category.Other),
        )
    )
    private val resultsPageParser = ExtResultsPageParser(id, name, categoryMapper)
    private val detailsPageParser = ExtDetailsPageParser(networkClient, categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/browse/?")
            categoryMapper.mapCategoryToSearchParam(category)?.let { append("cat=$it&") }
            append("q=$query")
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
            append("/browse/")
            append("?sort=age")
            append("&order=desc")
            append("&age=4")

            if (category != Category.All) {
                categoryMapper.mapCategoryToSearchParam(category)?.let { append("&cat=$it") }
            }
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/browse/")
            append("?sort=seeds")
            append("&order=desc")
            append("&age=4")

            if (category != Category.All) {
                categoryMapper.mapCategoryToSearchParam(category)?.let { append("&cat=$it") }
            }
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getMagnetUri(url: String): String {
        val detailsPageHtml = networkClient.getText(url)
        return detailsPageParser.getMagnetUri(detailsPageHtml)
            ?: error("Failed to retrieve magnet URI from '$url'")
    }
}

private class ExtResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val categoryMapper: CategoryMapper,
) {
    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default) {
            Jsoup.parse(html, pageUrl)
                .select(LIST_ITEM)
                .mapNotNull { async { parseListItem(it) } }
                .awaitAll()
                .filterNotNull()
        }

    /*
    private fun extractSearchPageToken(html: Document): String? {
        return html.select("script")
            .map { it.data().trim() }
            .filter { it.isNotBlank() }
            .find { it.startsWith("window.searchPageToken") }
            ?.removeSuffix("';")
            ?.takeLastWhile { it != '\'' }
    }
     */

    private fun parseListItem(listItem: Element): Torrent? {
        val torrentName = listItem.selectFirst(TORRENT_NAME)?.text() ?: return null
        val detailsPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)?.attr("abs:href") ?: return null

        val torrentRemoteId = listItem.selectFirst(TORRENT_ID)?.attr("data-id") ?: return null
        val torrentId = TorrentUtils.createTorrentId(providerId, torrentRemoteId)

        val size = listItem.selectFirst(SIZE)?.ownText()
        val seeders = listItem.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
        val uploadDate = listItem.selectFirst(UPLOAD_DATE)
            ?.attr("title")
            ?.let { TorrentDateParser.parse(date = it, format = "dd MMMM yyyy") }
        val category = listItem.selectFirst(CATEGORY)
            ?.attr("href")
            ?.removeSurrounding("/", "/")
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

    /*
    private suspend fun getMagnetUri(
        torrentId: String,
        sessionId: String?,
        pageToken: String?,
    ): String? {
        if (pageToken == null || sessionId == null) {
            return null
        }

        val timestamp = System.currentTimeMillis() / 1000
        val hmacToken = ExtUtils.computeHMAC(torrentId, timestamp, pageToken)
        return networkClient.submitForm(
            url = "https://ext.to/ajax/getSearchMagnet.php",
            formData = mapOf(
                "torrent_id" to torrentId,
                "hash" to "",
                "name" to "",
                "timestamp" to timestamp.toString(),
                "hmac" to hmacToken,
                "sessid" to sessionId,
            ),
        )
            .let(Json::parseToJsonElement)
            .asObject()
            .getString("url")
    }
     */

    private companion object {
        private const val LIST_ITEM = "table.search-table > tbody > tr"
        private const val TORRENT_NAME = "td:nth-child(1) > div:nth-child(1) > a.torrent-title-link"
        private const val SIZE = "td:nth-child(2) > div > span:nth-child(2)"
        private const val SEEDERS = "td:nth-child(5) > div > span:nth-child(2)"
        private const val PEERS = "td:nth-child(6) > div > span:nth-child(2)"
        private const val UPLOAD_DATE = "td:nth-child(4) > div > span:nth-child(2)"
        private const val CATEGORY =
            "td:nth-child(1) > div:nth-child(1) > div.related-posted > a:nth-child(2)"
        private const val TORRENT_ID = "td:nth-child(1) > div:nth-child(2) > a.search-magnet-btn"
        private const val DETAILS_PAGE_URL = TORRENT_NAME
    }
}

private class ExtDetailsPageParser(
    private val networkClient: NetworkClient,
    private val categoryMapper: CategoryMapper,
) {
    private companion object {
        private const val SESSION_ID = """meta[name="csrf-token"]"""
        private const val TORRENT_ID = "a.detail-magnet-link.download-btn-magnet"
        private const val DETAILS_PAGE_CARD = "div.detal-page-left-block > div.card > div.card-body"
        private const val TORRENT_NAME = "$DETAILS_PAGE_CARD .card-title"
        private const val SIZE = "$DETAILS_PAGE_CARD .content-size"
        private const val SEEDERS = "$DETAILS_PAGE_CARD #seed-counter"
        private const val PEERS = "$DETAILS_PAGE_CARD #leech-counter"
        private const val UPLOAD_DATE =
            "$DETAILS_PAGE_CARD div.detail-torrent-poster-info > span:nth-child(1)"
        private const val CATEGORY =
            "$DETAILS_PAGE_CARD div.detail-torrent-poster-info > a:nth-child(3)"
        private const val UPLOADER =
            "$DETAILS_PAGE_CARD div.detail-torrent-poster-info span.external-user"
        private const val LAST_CHECKED = "$DETAILS_PAGE_CARD span.detail-update-date > strong"
        private const val TORRENT_SLUG = "$DETAILS_PAGE_CARD a.js-dscr"
        private const val MOVIE_PLOT = "$DETAILS_PAGE_CARD div.movie-info > div.plot-block"
        private const val SERIES_PLOT = "$DETAILS_PAGE_CARD div.plot-info > div.block-plot-tv"
        private const val POSTER_URL = "$DETAILS_PAGE_CARD div.poster-block > a > img"
        private const val POSTER_URL_1 = "$DETAILS_PAGE_CARD img.detail-torrent-image"
    }

    suspend fun parse(html: String, pageUrl: String): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val html = Jsoup.parse(html, pageUrl)

            val torrentId = html.selectFirst(TORRENT_ID)?.attr("data-id") ?: return@withContext null
            val sessionId = html.selectFirst(SESSION_ID)?.attr("content") ?: return@withContext null
            val pageToken = extractPageToken(html) ?: return@withContext null
            val magnetUri = fetchMagnetUri(
                torrentId = torrentId,
                sessionId = sessionId,
                pageToken = pageToken,
            ) ?: return@withContext null

            val torrentName = html.selectFirst(TORRENT_NAME)?.ownText() ?: return@withContext null
            val size = html.selectFirst(SIZE)?.ownText()?.removePrefix("Size: ")
            val seeders = html.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
            val peers = html.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
            val uploadDate = html.selectFirst(UPLOAD_DATE)
                ?.attr("title")
                ?.let { TorrentDateParser.parse(date = it, format = "dd MMMM yyyy") }
            val category = html.selectFirst(CATEGORY)
                ?.attr("href")
                ?.removeSurrounding("/")
                ?.let(categoryMapper::mapIdToCategory)
            val uploader = html.selectFirst(UPLOADER)?.ownText()
            val lastChecked = html.selectFirst(LAST_CHECKED)
                ?.ownText()
                ?.let(TorrentDateParser::tryParseRelative)

            val description = when (category) {
                Category.Movies -> html.selectFirst(MOVIE_PLOT)?.ownText()
                Category.Series -> html.selectFirst(SERIES_PLOT)?.ownText()
                else -> {
                    html.selectFirst(TORRENT_SLUG)
                        ?.attr("data-code")
                        ?.let { getDescription(torrentId = torrentId, torrentSlug = it) }
                }
            }
            val posterUrl = (html.selectFirst(POSTER_URL) ?: html.selectFirst(POSTER_URL_1))
                ?.attr("abs:src")
                ?.takeIf { !it.endsWith("no-torrent-image.png") }

            TorrentDetails(
                infoHash = TorrentUtils.getInfoHashFromMagnetUri(magnetUri),
                magnetUri = magnetUri,
                name = torrentName,
                size = size,
                seeders = seeders,
                peers = peers,
                uploadDate = uploadDate,
                category = category,
                uploader = uploader,
                lastChecked = lastChecked,
                description = description,
                posterUrl = posterUrl,
            )
        }

    private fun extractPageToken(html: Document): String? {
        return html.select("script")
            .mapNotNull { it.data().trim().lines().firstOrNull() }
            .find { it.startsWith("window.pageToken") }
            ?.removeSuffix("';")
            ?.takeLastWhile { it != '\'' }
    }

    suspend fun getMagnetUri(detailsPageHtml: String): String? =
        withContext(Dispatchers.Default) {
            val detailsPageDom = Jsoup.parse(detailsPageHtml)

            val torrentId = detailsPageDom.selectFirst(TORRENT_ID)
                ?.attr("data-id")
                ?: return@withContext null
            val sessionId = detailsPageDom.selectFirst(SESSION_ID)
                ?.attr("content")
                ?: return@withContext null
            val pageToken = detailsPageDom.select("script")
                .mapNotNull { it.data().trim().lines().firstOrNull() }
                .find { it.startsWith("window.pageToken") }
                ?.removeSuffix("';")
                ?.takeLastWhile { it != '\'' }
                ?: return@withContext null

            fetchMagnetUri(torrentId, sessionId, pageToken)
        }

    private suspend fun fetchMagnetUri(
        torrentId: String,
        sessionId: String,
        pageToken: String,
    ): String? {
        val timestamp = System.currentTimeMillis() / 1000
        val hmacToken = ExtUtils.computeHMAC(torrentId, timestamp, pageToken)

        return networkClient.submitForm(
            url = "https://ext.to/ajax/getTorrentMagnet.php",
            formData = mapOf(
                "torrent_id" to torrentId,
                "download_type" to "magnet",
                "timestamp" to timestamp.toString(),
                "hmac" to hmacToken,
                "sessid" to sessionId,
            ),
        )
            .let(Json::parseToJsonElement)
            .asObject()
            .getString("url")
    }

    private suspend fun getDescription(torrentId: String, torrentSlug: String): String? {
        return networkClient.getJson(
            url = "https://ext.to/ajax/torrentDescription.php?id=$torrentId&code=$torrentSlug",
            headers = mapOf("x-requested-with" to "XMLHttpRequest"),
        )
            ?.also { println(it) }
            ?.asObject()
            ?.getString("data")
    }
}

private object ExtUtils {
    fun computeHMAC(torrentId: String, timestamp: Long, pageToken: String): String {
        val data = "$torrentId|$timestamp|$pageToken".toByteArray()
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(data)

        return hashBytes.toHexString()
    }
}