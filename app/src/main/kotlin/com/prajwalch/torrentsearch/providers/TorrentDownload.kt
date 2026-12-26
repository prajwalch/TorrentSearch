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

class TorrentDownload(private val networkClient: NetworkClient) :
    SearchProvider,
    TorrentDetailsProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider {
    override val id = "torrentdownloadinfo"
    override val name = "TorrentDownload"
    override val url = "https://torrentdownload.info"
    override val supportedCategories = setOf(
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
            CategoryMapping(id = "Adult", category = Category.Porn),
            CategoryMapping(id = "AdultPornHDVideo", category = Category.Porn),
            CategoryMapping(id = "AdultPornPictures", category = Category.Porn),
            CategoryMapping(id = "AdultPornVideo", category = Category.Porn),
            CategoryMapping(id = "Anime", category = Category.Anime),
            CategoryMapping(id = "AnimeAnimeOther", category = Category.Anime),
            CategoryMapping(id = "AnimeEnglishtranslated", category = Category.Anime),
            CategoryMapping(id = "Applications", category = Category.Apps),
            CategoryMapping(id = "ApplicationsAndroid", category = Category.Apps),
            CategoryMapping(id = "ApplicationsWindows", category = Category.Apps),
            CategoryMapping(id = "AudioAudiobooks", category = Category.Books),
            CategoryMapping(id = "AudioBooks", category = Category.Books),
            CategoryMapping(id = "AudioMusic", category = Category.Music),
            CategoryMapping(id = "BooksAcademic", category = Category.Books),
            CategoryMapping(id = "BooksComics", category = Category.Books),
            CategoryMapping(id = "BooksEbooks", category = Category.Books),
            CategoryMapping(id = "BooksEducational", category = Category.Books),
            CategoryMapping(id = "BooksFiction", category = Category.Books),
            CategoryMapping(id = "BooksMagazines", category = Category.Books),
            CategoryMapping(id = "BooksNonfiction", category = Category.Books),
            CategoryMapping(id = "BooksTextbooks", category = Category.Books),
            CategoryMapping(id = "Ebooks", category = Category.Books),
            CategoryMapping(id = "Games", category = Category.Games),
            CategoryMapping(id = "GamesWindows", category = Category.Games),
            CategoryMapping(id = "Movies", category = Category.Movies),
            CategoryMapping(id = "MoviesAction", category = Category.Movies),
            CategoryMapping(id = "MoviesConcerts", category = Category.Movies),
            CategoryMapping(id = "MoviesCrime", category = Category.Movies),
            CategoryMapping(id = "MoviesDocumentary", category = Category.Movies),
            CategoryMapping(id = "MoviesDubbedMovies", category = Category.Movies),
            CategoryMapping(id = "MoviesHighresMovies", category = Category.Movies),
            CategoryMapping(id = "MoviesMusicvideos", category = Category.Movies),
            CategoryMapping(id = "MoviesThriller", category = Category.Movies),
            CategoryMapping(id = "Music", category = Category.Music),
            CategoryMapping(id = "MusicFLAC", category = Category.Music),
            CategoryMapping(id = "MusicHardrock", category = Category.Music),
            CategoryMapping(id = "MusicLossless", category = Category.Music),
            CategoryMapping(id = "MusicMp", category = Category.Music),
            CategoryMapping(id = "MusicRB", category = Category.Music),
            CategoryMapping(id = "MusicTranceHouseDance", category = Category.Music),
            CategoryMapping(id = "OtherComics", category = Category.Books),
            CategoryMapping(id = "OtherEbooks", category = Category.Books),
            CategoryMapping(id = "Software", category = Category.Apps),
            CategoryMapping(id = "TV", category = Category.Series),
            CategoryMapping(id = "TVBBC", category = Category.Series),
            CategoryMapping(id = "TVshows", category = Category.Series),
            CategoryMapping(id = "Television", category = Category.Series),
            CategoryMapping(id = "VideoMovies", category = Category.Movies),
            CategoryMapping(id = "VideoMusic", category = Category.Music),
            CategoryMapping(id = "XXX", category = Category.Porn),
            CategoryMapping(id = "XXXHDVideo", category = Category.Porn),
            CategoryMapping(id = "XXXPictures", category = Category.Porn),
            CategoryMapping(id = "XXXVideo", category = Category.Porn),
        )
    )
    private val resultsPageParser = TorrentDownloadResultsParser(id, name, categoryMapper)
    private val detailsPageParser = TorrentDownloadDetailsPageParser(categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(url)
            append("/search")
            append("?q=$query")
        }

        val responseHtml = networkClient.getText(url = requestUrl)
        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val responseHtml = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(responseHtml)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val requestUrl = "$url/latest"
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = "$url/top"
        val responseHtml = networkClient.getText(requestUrl)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }
}

private class TorrentDownloadResultsParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val categoryMapper: CategoryMapper,
) {
    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default) {
            val html = Jsoup.parse(html, pageUrl)

            if (html.selectFirst("h3")?.ownText() == "No Results Found") {
                emptyList()
            } else {
                html.select(LIST_ITEM).mapNotNull(::parseListItem)
            }
        }

    private fun parseListItem(listItem: Element): Torrent? {
        val torrentName = listItem.selectFirst(TORRENT_NAME)?.text() ?: return null
        val detailsPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)?.attr("abs:href") ?: return null
        val infoHash = detailsPageUrl
            .dropLastWhile { it != '/' }
            .dropLast(1)
            .takeLastWhile { it != '/' }
            .trim()
            .lowercase()
        val torrentId = TorrentUtils.createTorrentId(providerId = providerId, sourceId = infoHash)
        val magnetUri = TorrentUtils.createMagnetUri(infoHash)
        val size = listItem.selectFirst(SIZE)?.ownText()
        val seeders = listItem.selectFirst(SEEDERS)?.ownText()?.replace(",", "")?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.ownText()?.replace(",", "")?.toUIntOrNull()
        val uploadDate = listItem.selectFirst(UPLOAD_DATE)
            ?.ownText()
            ?.let(TorrentDateParser::tryParseRelative)
        val category = listItem.selectFirst(CATEGORY)
            ?.ownText()
            ?.replace(regex = Regex("[^A-Za-z]+"), "")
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
            magnetUri = MagnetUri.Available(magnetUri),
            detailsPageUrl = detailsPageUrl,
        )
    }

    private companion object {
        private const val LIST_ITEM = "table.table2 > tbody > tr:has(span.smallish)"
        private const val TORRENT_NAME = "td:nth-child(1) > div.tt-name > a"
        private const val SIZE = "td:nth-child(3)"
        private const val SEEDERS = "td:nth-child(4)"
        private const val PEERS = "td:nth-child(5)"
        private const val UPLOAD_DATE = "td:nth-child(2)"
        private const val CATEGORY = "td:nth-child(1) > div.tt-name > span"
        private const val DETAILS_PAGE_URL = TORRENT_NAME
    }
}

private class TorrentDownloadDetailsPageParser(private val categoryMapper: CategoryMapper) {
    private companion object {
        private const val TORRENT_INFO_TABLE_BODY = "table.torrentinfo > tbody"
        private const val TORRENT_NAME =
            "$TORRENT_INFO_TABLE_BODY > tr:nth-child(1) > td:nth-child(2)"
        private const val SIZE = "$TORRENT_INFO_TABLE_BODY > tr:nth-child(6) > td:nth-child(2)"
        private const val SEEDERS =
            "$TORRENT_INFO_TABLE_BODY > tr:nth-child(5) > td:nth-child(2) > span:nth-child(1)"
        private const val PEERS =
            "$TORRENT_INFO_TABLE_BODY > tr:nth-child(5) > td:nth-child(2) > span:nth-child(2)"
        private const val UPLOAD_DATE =
            "$TORRENT_INFO_TABLE_BODY > tr:nth-child(8) > td:nth-child(2)"
        private const val CATEGORY = "$TORRENT_INFO_TABLE_BODY > tr:nth-child(4) > td:nth-child(2)"
        private const val MAGNET_URI = """a[href^="magnet:?"]"""
        private const val FILE_DOWNLOAD_LINK = """a[href^="https://itorrent.net/"]"""
    }

    suspend fun parse(html: String): TorrentDetails? = withContext(Dispatchers.Default) {
        val html = Jsoup.parse(html)

        val torrentName = html.selectFirst(TORRENT_NAME)?.ownText() ?: return@withContext null
        val magnetUri = html.selectFirst(MAGNET_URI)?.attr("href") ?: return@withContext null
        val infoHash = TorrentUtils.getInfoHashFromMagnetUri(magnetUri)
        val size = html.selectFirst(SIZE)?.ownText()
        val seeders = html.selectFirst(SEEDERS)
            ?.ownText()
            ?.removePrefix("Seeds: ")
            ?.trim()
            ?.toUIntOrNull()
        val peers = html.selectFirst(PEERS)
            ?.ownText()
            ?.removePrefix("Leechers: ")
            ?.trim()
            ?.toUIntOrNull()
        val uploadDate = html.selectFirst(UPLOAD_DATE)
            ?.ownText()
            ?.let { TorrentDateParser.parse(date = it, format = "d MMMM yyyy") }
        val category = html.selectFirst(CATEGORY)?.ownText()
            ?.replace(regex = Regex("[^A-Za-z]+"), "")
            ?.let(categoryMapper::mapIdToCategory)
        val fileDownloadLink = html.selectFirst(FILE_DOWNLOAD_LINK)?.attr("href")

        TorrentDetails(
            infoHash = infoHash,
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
}