package com.prajwalch.torrentsearch.providers

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.MagnetUri
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.domain.model.TorrentDetails
import com.prajwalch.torrentsearch.network.NetworkClient
import com.prajwalch.torrentsearch.provider.CategoryMapping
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

class FileMood(private val networkClient: NetworkClient) : SearchProvider, TorrentDetailsProvider {
    override val id = "filemood"
    override val name = "FileMood"
    override val url = "https://filemood.com"
    override val supportedCategories = SearchProviderCategories(
        listOf(CategoryMapping(id = "Other", Category.Other))
    )
    override val enabledByDefault = false

    private val resultsPageParser = FileMoodResultsPageParser(id, name)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/result")
            append("?q=$query")
            append("+in%3Atitle")
        }
        val responseHtml = networkClient.getText(url = requestUrl)
        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return FileMoodDetailsPageParser.parse(responseHtml)
    }
}

private class FileMoodResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
) {
    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default) {
            Jsoup
                .parse(html, pageUrl)
                .select(LIST_ITEM)
                .mapNotNull(::parseListItem)
        }

    private fun parseListItem(listItem: Element): Torrent? {
        val torrentName = listItem.selectFirst(NAME)?.text() ?: return null
        val descriptionPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)
            ?.attr("abs:href")
            ?.takeIf { it.isNotBlank() }
            ?: return null
        val infoHash = descriptionPageUrl
            .removeSuffix(".html")
            .takeLastWhile { it != '-' }
            .lowercase()
            .trim()
        val torrentId = TorrentUtils.createTorrentId(providerId, infoHash)
        val magnetUri = TorrentUtils.createMagnetUri(infoHash)
        val size = listItem.selectFirst(SIZE)?.text()
        val (seeders, peers) = listItem.selectFirst(SEEDERS_PEERS)?.text()
            ?.split('/')
            ?: listOf(null, null)

        return Torrent(
            id = torrentId,
            name = torrentName,
            size = size,
            seeders = seeders?.toUIntOrNull(),
            peers = peers?.toUIntOrNull(),
            category = Category.Other,
            providerName = providerName,
            magnetUri = MagnetUri.Available(magnetUri),
            detailsPageUrl = descriptionPageUrl,
        )
    }

    private companion object {
        private const val LIST_ITEM = "table > tbody > tr:has(a.btn-success)"
        private const val NAME = "> td.dn-title"
        private const val SIZE = "td.dn-size"
        private const val SEEDERS_PEERS = "td.dn-status"
        private const val DETAILS_PAGE_URL = "td.dn-btn > div > a"
    }
}

private object FileMoodDetailsPageParser {
    private const val TORRENT_NAME =
        "div.well > table:nth-child(1) > tbody > tr:nth-child(1) > td > h1 > b"
    private const val SIZE =
        "div.well > table:nth-child(3) > tbody > tr:nth-child(2) > td:nth-child(2) > p > b"
    private const val LAST_CHECKED =
        "div.well > table:nth-child(3) > tbody > tr:nth-child(4) > td:nth-child(2) > p > b"
    private const val INFO_HASH =
        "div.well > table:nth-child(3) > tbody > tr:nth-child(5) > td:nth-child(2) > p"

    suspend fun parse(html: String): TorrentDetails? = withContext(Dispatchers.Default) {
        val html = Jsoup.parse(html)

        val torrentName = html.selectFirst(TORRENT_NAME)?.ownText() ?: return@withContext null
        val infoHash = html.selectFirst(INFO_HASH)
            ?.ownText()
            ?.lowercase()
            ?.trim()
            ?: return@withContext null
        val magnetUri = TorrentUtils.createMagnetUri(infoHash)
        val size = html.selectFirst(SIZE)?.ownText()
        val lastChecked = html.selectFirst(LAST_CHECKED)?.ownText()
            ?.takeIf { it.isNotBlank() }
            ?.takeWhile { !it.isWhitespace() }
            ?.let { TorrentDateParser.parse(date = it, format = "yyyy-MM-dd") }

        TorrentDetails(
            infoHash = infoHash,
            name = torrentName,
            size = size,
            category = Category.Other,
            lastChecked = lastChecked,
            magnetUri = magnetUri,
        )
    }
}