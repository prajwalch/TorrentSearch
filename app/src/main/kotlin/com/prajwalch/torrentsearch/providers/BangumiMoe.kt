package com.prajwalch.torrentsearch.providers

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.MagnetUri
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.domain.model.TorrentDetails
import com.prajwalch.torrentsearch.extension.asObject
import com.prajwalch.torrentsearch.extension.getArray
import com.prajwalch.torrentsearch.extension.getString
import com.prajwalch.torrentsearch.extension.getUInt
import com.prajwalch.torrentsearch.network.NetworkClient
import com.prajwalch.torrentsearch.provider.CategoryMapping
import com.prajwalch.torrentsearch.provider.LatestTorrentsProvider
import com.prajwalch.torrentsearch.provider.SearchProvider
import com.prajwalch.torrentsearch.provider.SearchProviderCategories
import com.prajwalch.torrentsearch.provider.SearchProviderId
import com.prajwalch.torrentsearch.provider.TorrentDetailsProvider
import com.prajwalch.torrentsearch.util.TorrentDateParser
import com.prajwalch.torrentsearch.util.TorrentUtils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

class BangumiMoe(private val networkClient: NetworkClient) :
    SearchProvider,
    LatestTorrentsProvider,
    TorrentDetailsProvider {
    override val id = "bangumimoe"
    override val name = "BangumiMoe"
    override val url = "https://bangumi.moe"
    override val supportedCategories = SearchProviderCategories(
        listOf(CategoryMapping(id = "Anime", category = Category.Anime))
    )
    override val enabledByDefault = false

    private val resultsJsonParser = BangumiMoeResultsJsonParser(id, name, url)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = "$url/api/v2/torrent/search"
        val responseJson = networkClient.postJson(
            url = requestUrl,
            payload = buildJsonObject { put("query", JsonPrimitive(query)) },
        ) ?: return emptyList()

        return resultsJsonParser.parse(responseJson)
    }

    private suspend fun parseDetailsJson(json: JsonElement): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val obj = json.asObject()
            val torrentName = obj.getString("title") ?: return@withContext null
            val magnetUri = obj.getString("magnet") ?: return@withContext null
            val infoHash = obj.getString("infohash")
                ?: TorrentUtils.getInfoHashFromMagnetUri(magnetUri)
            val size = obj.getString("size")
            val seeders = obj.getUInt("seeders")
            val peers = obj.getUInt("leechers")
            val uploadDate = obj.getString("publish_time")?.let(TorrentDateParser::parseIso)

            TorrentDetails(
                infoHash = infoHash,
                magnetUri = magnetUri,
                name = torrentName,
                size = size,
                seeders = seeders,
                peers = peers,
                uploadDate = uploadDate,
                category = Category.Anime,
            )
        }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val torrentId = detailsPageUrl.takeLastWhile { it != '/' }
        val requestUrl = "https://bangumi.moe/api/torrent/fetch"
        val responseJson = networkClient.postJson(
            url = requestUrl,
            payload = buildJsonObject { put("_id", JsonPrimitive(torrentId)) }
        ) ?: return null

        return parseDetailsJson(responseJson)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val requestUrl = "$url/api/torrent/latest"
        val responseJson = networkClient.getJson(requestUrl) ?: return emptyList()

        return resultsJsonParser.parse(responseJson)
    }
}

private class BangumiMoeResultsJsonParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val providerUrl: String,
) {
    suspend fun parse(json: JsonElement): List<Torrent> = withContext(Dispatchers.Default) {
        json.asObject()
            .getArray("torrents")
            ?.mapNotNull { it.asObject() }
            ?.mapNotNull { parseTorrentObject(it) }
            .orEmpty()
    }

    private fun parseTorrentObject(obj: JsonObject): Torrent? {
        val torrentName = obj.getString("title") ?: return null
        val magnetUri = obj.getString("magnet") ?: return null

        val torrentRemoteId = obj.getString("_id")
        val torrentId = TorrentUtils.createTorrentId(
            providerId = providerId,
            sourceId = torrentRemoteId ?: TorrentUtils.getInfoHashFromMagnetUri(magnetUri),
        )

        val size = obj.getString("size")
        val seeders = obj.getUInt("seeders")
        val peers = obj.getUInt("leechers")
        val uploadDate = obj.getString("publish_time")?.let(TorrentDateParser::parseIso)
        val detailsPageUrl = torrentRemoteId?.let { "$providerUrl/torrent/$it" }

        return Torrent(
            id = torrentId,
            name = torrentName,
            size = size,
            seeders = seeders,
            peers = peers,
            uploadDate = uploadDate,
            providerName = providerName,
            category = Category.Anime,
            magnetUri = MagnetUri.Available(magnetUri),
            detailsPageUrl = detailsPageUrl,
        )
    }
}