package com.prajwalch.torrentsearch.providers

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.MagnetUri
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.domain.model.TorrentDetails
import com.prajwalch.torrentsearch.network.NetworkClient
import com.prajwalch.torrentsearch.provider.CategoryMapping
import com.prajwalch.torrentsearch.provider.MagnetUriProvider
import com.prajwalch.torrentsearch.provider.SearchProvider
import com.prajwalch.torrentsearch.provider.SearchProviderCategories
import com.prajwalch.torrentsearch.provider.SearchProviderId
import com.prajwalch.torrentsearch.provider.TorrentDetailsProvider
import com.prajwalch.torrentsearch.util.TorrentDateParser
import com.prajwalch.torrentsearch.util.TorrentUtils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

class Btetree(private val networkClient: NetworkClient) :
    SearchProvider,
    MagnetUriProvider,
    TorrentDetailsProvider {
    override val id = "btetree"
    override val name = "BT.etree"
    override val url = "https://bt.etree.org"
    override val cloudflareSolverUrl = "$url/?searchzzz=test&cat=0&incldead=1"
    override val supportedCategories = SearchProviderCategories(
        listOf(CategoryMapping(id = "Music", Category.Music))
    )
    override val isCloudflareProtected = true
    override val enabledByDefault = false

    private val resultsPageParser = BtetreeResultsPageParser(id, name)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = "$url/?searchzzzz=$query&cat=0&incldead=1"
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(responseHtml, requestUrl)
    }

    override suspend fun getMagnetUri(url: String): String {
        return BtetreeDetailsPageParser.extractMagnetUri(networkClient.getText(url))
            ?: error("Failed to retrieve magnet URI from '$url'")
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return BtetreeDetailsPageParser.parse(responseHtml, detailsPageUrl)
    }
}

private class BtetreeResultsPageParser(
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
        val detailsPageUrlAlt = "$detailsPageUrl&dllist=1#seeders"

        val torrentRemoteId = detailsPageUrl.takeLastWhile { it != '=' }
        val torrentId = TorrentUtils.createTorrentId(providerId, torrentRemoteId)

        val size = listItem.selectFirst(SIZE)?.text()
        val seeders = listItem.selectFirst(SEEDERS)?.text()?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.text()?.toUIntOrNull()
        val fileDownloadLink = listItem.selectFirst(FILE_DOWNLOAD_LINK)?.absUrl("href")

        return Torrent(
            id = torrentId,
            name = torrentName,
            size = size,
            seeders = seeders,
            peers = peers,
            category = Category.Music,
            providerName = providerName,
            magnetUri = MagnetUri.RequiresFetch(detailsPageUrl),
            fileDownloadLink = fileDownloadLink,
            detailsPageUrl = detailsPageUrlAlt,
        )
    }

    private companion object {
        private const val LIST_ITEM =
            """table[bgcolor="#CCCCCC"] tbody tr:has(a[href^="download.php"])"""
        private const val TORRENT_NAME = "a.details_link"
        private const val SIZE = "td:nth-child(6)"
        private const val SEEDERS = "td:nth-child(8)"
        private const val PEERS = "td:nth-child(9)"
        private const val FILE_DOWNLOAD_LINK = """a[href^="download.php"]"""
        private const val DETAILS_PAGE_URL = TORRENT_NAME
    }
}

private object BtetreeDetailsPageParser {
    private const val TORRENT_NAME_LABEL = "td.heading:containsOwn(Show)"
    private const val SIZE_LABEL = "td.heading:containsOwn(Size)"
    private const val SEEDERS_LABEL = """td.heading:has(> a[name="seeders"])"""
    private const val PEERS_LABEL = """td.heading:has(> a[name="leechers"])"""
    private const val UPLOAD_DATE_LABEL = "td.heading:containsOwn(Added)"
    private const val INFO_HASH_LABEL = "td.heading:containsOwn(Info hash)"
    private const val FILE_DOWNLOAD_LINK_LABEL = "td.heading:containsOwn(Torrent)"
    private const val DESCRIPTION_LABEL = "td.heading:containsOwn(Description)"

    suspend fun parse(html: String, pageUrl: String): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val dom = Jsoup.parse(html, pageUrl)

            val torrentName = dom.selectFirst(TORRENT_NAME_LABEL)
                ?.nextElementSibling()
                ?.text()
                ?: return@withContext null
            val infoHash = dom.selectFirst(INFO_HASH_LABEL)
                ?.nextElementSibling()
                ?.text()
                ?: return@withContext null
            val magnetUri = TorrentUtils.createMagnetUri(infoHash)
            val size = dom.selectFirst(SIZE_LABEL)
                ?.nextElementSibling()
                ?.ownText()
                ?.takeWhile { it != '(' }
                ?.trim()
            val seeders = dom.selectFirst(SEEDERS_LABEL)
                ?.nextElementSibling()
                ?.selectFirst("b:nth-child(1)")
                ?.ownText()
                ?.takeWhile { !it.isWhitespace() }
                ?.trim()
                ?.toUIntOrNull()
            val peers = dom.selectFirst(PEERS_LABEL)
                ?.nextElementSibling()
                ?.selectFirst("b:nth-child(1)")
                ?.ownText()
                ?.takeWhile { !it.isWhitespace() }
                ?.trim()
                ?.toUIntOrNull()
            val uploadDate = dom.selectFirst(UPLOAD_DATE_LABEL)
                ?.nextElementSibling()
                ?.ownText()
                ?.let { TorrentDateParser.parse(date = it, format = "uuuu-MM-dd HH:mm:ss") }
            val fileDownloadLink = dom.selectFirst(FILE_DOWNLOAD_LINK_LABEL)
                ?.nextElementSibling()
                ?.selectFirst("a.index")
                ?.absUrl("href")
            val description = dom.selectFirst(DESCRIPTION_LABEL)
                ?.nextElementSibling()
                ?.html()

            TorrentDetails(
                infoHash = infoHash,
                name = torrentName,
                size = size,
                seeders = seeders,
                peers = peers,
                uploadDate = uploadDate,
                category = Category.Music,
                magnetUri = magnetUri,
                fileDownloadLink = fileDownloadLink,
                description = description,
            )
        }

    suspend fun extractMagnetUri(html: String): String? = withContext(Dispatchers.Default) {
        Jsoup.parse(html)
            .selectFirst(INFO_HASH_LABEL)
            ?.nextElementSibling()
            ?.text()
            ?.let(TorrentUtils::createMagnetUri)
    }
}