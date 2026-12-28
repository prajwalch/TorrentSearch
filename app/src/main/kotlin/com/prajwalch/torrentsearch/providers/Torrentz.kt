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
import com.prajwalch.torrentsearch.util.TorrentDateParser
import com.prajwalch.torrentsearch.util.TorrentUtils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

class Torrentz(private val networkClient: NetworkClient) :
    SearchProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider,
    MagnetUriProvider,
    TorrentDetailsProvider {
    override val id = "torrentz"
    override val name = "Torrentz"
    override val url = "https://torrentz2.nz"
    override val supportedCategories = SearchProviderCategories(
        listOf(
            CategoryMapping(id = "1", category = Category.Other),
            CategoryMapping(id = "2", category = Category.Movies),
            CategoryMapping(id = "3", category = Category.Series),
            CategoryMapping(id = "4", category = Category.Anime),
            CategoryMapping(id = "5", category = Category.Apps),
            CategoryMapping(id = "6", category = Category.Games),
            CategoryMapping(id = "7", category = Category.Music),
            CategoryMapping(id = "9", category = Category.Books),
            CategoryMapping(id = "10", category = Category.Porn),
        )
    )
    override val enabledByDefault = false

    private val resultsPageParser = TorrentzResultsPageParser(id, name, supportedCategories)
    private val detailsPageParser = TorrentzDetailsPageParser(supportedCategories)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/search")
            append("?q=$query")

            if (category != Category.All) {
                supportedCategories.mapCategoryToFirstId(category)?.let { categoryId ->
                    append("&category=$categoryId")
                }
            }
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/latest")

            if (category != Category.All) {
                supportedCategories.mapCategoryToFirstId(category)?.let { categoryId ->
                    append("?category=$categoryId")
                }
            }
        }
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/trending")

            if (category != Category.All) {
                supportedCategories.mapCategoryToFirstId(category)?.let { categoryId ->
                    append("?category=$categoryId")
                }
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

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(html = responseHtml, pageUrl = detailsPageUrl)
    }
}

private class TorrentzResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val supportedCategories: SearchProviderCategories,
) {
    private companion object {
        private const val LIST_ITEM = "div.results > dl"
        private const val TORRENT_NAME = "dt > a"
        private const val SIZE = "dd > span.s"
        private const val SEEDERS = "dd > span.u"
        private const val PEERS = "dd > span.d"
        private const val UPLOAD_DATE = "dd > span.a > span"
        private const val CATEGORY = "dt"
        private const val DETAILS_PAGE_URL = "dt > a"
    }

    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default) {
            Jsoup.parse(html, pageUrl)
                .select(LIST_ITEM)
                .mapNotNull(::parseListItem)
        }

    private fun parseListItem(listItem: Element): Torrent? {
        val detailsPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)?.attr("abs:href") ?: return null
        val name = listItem.selectFirst(TORRENT_NAME)?.ownText() ?: return null

        val torrentRemoteId = detailsPageUrl.takeLastWhile { it != '/' }
        val torrentId = TorrentUtils.createTorrentId(
            providerId = providerId,
            sourceId = torrentRemoteId,
        )

        val size = listItem.selectFirst(SIZE)?.ownText()
        val seeders = listItem.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
        val uploadDate = listItem.selectFirst(UPLOAD_DATE)
            ?.attr("title")
            ?.let { rawDate ->
                runCatching {
                    TorrentDateParser.parseIso(rawDate)
                }.recoverCatching {
                    rawDate
                        .dropLastWhile { it != '(' }
                        .dropLast(2)
                        .dropLastWhile { !it.isWhitespace() }
                        .trim()
                        .let {
                            TorrentDateParser.parse(date = it, format = "E MMM dd yyyy HH:mm:ss")
                        }
                }.getOrNull()
            }
        val category = listItem.selectFirst(CATEGORY)
            ?.ownText()
            ?.trim()
            ?.removePrefix("» ")
            ?.let(::categoryIdFromRaw)
            ?.let(supportedCategories::mapIdToCategory)

        return Torrent(
            id = torrentId,
            name = name,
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

    private fun categoryIdFromRaw(raw: String): String? = when {
        raw.startsWith("Anime") -> "4"
        raw.startsWith("Other") -> "1"
        raw.startsWith("Softwares") -> "5"
        raw.startsWith("Music") -> "7"
        raw.startsWith("Games") -> "6"
        raw == "Movies" -> "2"
        raw == "TV" -> "3"
        else -> null
    }
}

private class TorrentzDetailsPageParser(
    private val supportedCategories: SearchProviderCategories,
) {
    private companion object {
        private const val TORRENT_NAME = "div.download > h2"
        private const val SIZE_LABEL = "td:containsOwn(Size)"
        private const val SEEDERS_LABEL = "td:containsOwn(Seeds)"
        private const val PEERS_LABEL = "td:containsOwn(Leechers)"
        private const val UPLOAD_DATE_LABEL = "td:containsOwn(Added)"
        private const val CATEGORY_ID = "div.download > p:last-child > a"
        private const val MAGNET_URI = """div.download a[href^="magnet:?"]"""
        private const val FILE_DOWNLOAD_LINK = """div.download a[href^="/dowload/torrent/"]"""
    }

    suspend fun parse(html: String, pageUrl: String): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val html = Jsoup.parse(html, pageUrl)
            val magnetUri = html.selectFirst(MAGNET_URI)?.attr("href") ?: return@withContext null
            val torrentName = html.selectFirst(TORRENT_NAME)?.ownText() ?: return@withContext null
            val size = html.selectFirst(SIZE_LABEL)?.nextElementSibling()?.ownText()
            val seeders = html.selectFirst(SEEDERS_LABEL)
                ?.nextElementSibling()
                ?.ownText()
                ?.toUIntOrNull()
            val peers = html.selectFirst(PEERS_LABEL)
                ?.nextElementSibling()
                ?.ownText()
                ?.toUIntOrNull()
            val uploadDate = html.selectFirst(UPLOAD_DATE_LABEL)
                ?.nextElementSibling()
                ?.ownText()
                ?.let { TorrentDateParser.parse(date = it, format = "M/d/yyyy") }
            val category = html.selectFirst(CATEGORY_ID)
                ?.attr("href")
                ?.takeLastWhile { it != '=' }
                ?.let(supportedCategories::mapIdToCategory)
            val fileDownloadLink = html.selectFirst(FILE_DOWNLOAD_LINK)?.attr("abs:href")

            TorrentDetails(
                infoHash = TorrentUtils.getInfoHashFromMagnetUri(magnetUri),
                name = torrentName,
                size = size,
                seeders = seeders,
                peers = peers,
                uploadDate = uploadDate,
                category = category,
                magnetUri = magnetUri,
                fileDownloadLink = fileDownloadLink,
            )
        }

    suspend fun extractMagnetUri(detailsPageHtml: String): String? =
        withContext(Dispatchers.Default) {
            Jsoup.parse(detailsPageHtml).selectFirst(MAGNET_URI)?.attr("href")
        }
}