package com.prajwalch.torrentsearch.providers

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.MagnetUri
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.domain.model.TorrentDetails
import com.prajwalch.torrentsearch.extension.asObject
import com.prajwalch.torrentsearch.extension.getArray
import com.prajwalch.torrentsearch.extension.getLong
import com.prajwalch.torrentsearch.extension.getString
import com.prajwalch.torrentsearch.extension.getUInt
import com.prajwalch.torrentsearch.network.NetworkClient
import com.prajwalch.torrentsearch.provider.CategoryMapping
import com.prajwalch.torrentsearch.provider.LatestTorrentsProvider
import com.prajwalch.torrentsearch.provider.SearchProvider
import com.prajwalch.torrentsearch.provider.SearchProviderCategories
import com.prajwalch.torrentsearch.provider.TopTorrentsProvider
import com.prajwalch.torrentsearch.provider.TorrentDetailsProvider
import com.prajwalch.torrentsearch.util.FileSizeUtils
import com.prajwalch.torrentsearch.util.TorrentDateParser
import com.prajwalch.torrentsearch.util.TorrentUtils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

class NineSevenD(private val networkClient: NetworkClient) :
    SearchProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider,
    TorrentDetailsProvider {
    override val id = "97d"
    override val name = "97D"
    override val url = "https://97d.org"
    override val supportedCategories = SearchProviderCategories(
        listOf(CategoryMapping(id = "Porn", category = Category.Porn))
    )
    override val enabledByDefault = false

    private val resultsJsonParser = ResultsJsonParser()
    private val detailsJsonParser = DetailsJsonParser()

    private inner class ResultsJsonParser {
        suspend fun parse(json: JsonElement): List<Torrent> = withContext(Dispatchers.Default) {
            json.asObject()
                .getArray("items")
                ?.mapNotNull { parseItemObject(it.asObject()) }
                ?: emptyList()
        }

        private fun parseItemObject(obj: JsonObject): Torrent? {
            val remoteId = obj.getUInt("id") ?: return null
            val torrentId = TorrentUtils.createTorrentId(id, remoteId.toString())
            val torrentName = obj.getString("name") ?: return null
            val magnetUri = obj.getString("magnet") ?: return null
            val size = obj.getLong("size")?.toFloat()?.let(FileSizeUtils::formatBytes)
            val seeders = obj.getUInt("seeders")
            val peers = obj.getUInt("leechers")
            val uploadDate = obj.getString("created_at")?.let(TorrentDateParser::parseIso)
            val detailsPageUrl = "$url/view/$remoteId"

            return Torrent(
                id = torrentId,
                name = torrentName,
                size = size,
                seeders = seeders,
                peers = peers,
                uploadDate = uploadDate,
                category = Category.Porn,
                providerName = name,
                magnetUri = MagnetUri.Available(magnetUri),
                detailsPageUrl = detailsPageUrl,
            )
        }
    }

    private inner class DetailsJsonParser {
        suspend fun parse(json: JsonElement): TorrentDetails? = withContext(Dispatchers.Default) {
            val obj = json.asObject()
            val remoteId = obj.getString("id")
            val torrentName = obj.getString("name") ?: return@withContext null
            val magnetUri = obj.getString("magnet") ?: return@withContext null
            val size = obj.getLong("size")?.toFloat()?.let(FileSizeUtils::formatBytes)
            val seeders = obj.getUInt("seeders")
            val peers = obj.getUInt("leechers")
            val uploadDate = obj.getString("created_at")?.let(TorrentDateParser::parseIso)
            val uploader = obj.getString("submitter")
            val description = obj.getString("description")
            val fileDownloadLink = remoteId?.let { "$url/download/$it.torrent" }

            TorrentDetails(
                infoHash = TorrentUtils.getInfoHashFromMagnetUri(magnetUri),
                name = torrentName,
                size = size,
                seeders = seeders,
                peers = peers,
                uploadDate = uploadDate,
                uploader = uploader,
                category = Category.Porn,
                magnetUri = magnetUri,
                description = description,
                fileDownloadLink = fileDownloadLink,
            )
        }
    }

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val responseJson = networkClient.getJson("$url/api/v3/torrents?q=$query")
            ?: return emptyList()
        return resultsJsonParser.parse(responseJson)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val responseJson = networkClient.getJson("$url/api/v3/torrents") ?: return emptyList()
        return resultsJsonParser.parse(responseJson)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val responseJson = networkClient.getJson("$url/api/v3/torrents?s=seeders")
            ?: return emptyList()
        return resultsJsonParser.parse(responseJson)
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val torrentRemoteId = detailsPageUrl.takeLastWhile { it != '/' }
        val requestUrl = "$url/api/v3/torrents/$torrentRemoteId"
        val responseJson = networkClient.getJson(requestUrl) ?: return null

        return detailsJsonParser.parse(responseJson)
    }
}