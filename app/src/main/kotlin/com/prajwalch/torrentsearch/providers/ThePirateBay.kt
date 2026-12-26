package com.prajwalch.torrentsearch.providers

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.MagnetUri
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.domain.model.TorrentDetails
import com.prajwalch.torrentsearch.extension.asArray
import com.prajwalch.torrentsearch.extension.asObject
import com.prajwalch.torrentsearch.extension.getLong
import com.prajwalch.torrentsearch.extension.getString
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
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

class ThePirateBay(private val networkClient: NetworkClient) :
    SearchProvider,
    TorrentDetailsProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider {
    override val id = "thepiratebay"
    override val name = "ThePirateBay"
    override val url = "https://thepiratebay.org"
    override val supportedCategories = setOf(
        Category.Apps,
        Category.Books,
        Category.Games,
        Category.Movies,
        Category.Music,
        Category.Porn,
        Category.Series,
        Category.Other,
    )
    override val isUnsafe = true
    override val enabledByDefault = false
    override val alternateUrlDomains = listOf("https://knaben.xyz/thepiratebay/")

    private val categoryMapper = CategoryMapper(
        listOf(
            CategoryMapping(id = "300", category = Category.Apps, defaultSearchParam = true),
            CategoryMapping(id = "301", category = Category.Apps),
            CategoryMapping(id = "302", category = Category.Apps),
            CategoryMapping(id = "303", category = Category.Apps),
            CategoryMapping(id = "304", category = Category.Apps),
            CategoryMapping(id = "305", category = Category.Apps),
            CategoryMapping(id = "306", category = Category.Apps),
            CategoryMapping(id = "399", category = Category.Apps),
            CategoryMapping(id = "601", category = Category.Books, defaultSearchParam = true),
            CategoryMapping(id = "102", category = Category.Books),
            CategoryMapping(id = "602", category = Category.Books),
            CategoryMapping(id = "603", category = Category.Books),
            CategoryMapping(id = "604", category = Category.Books),
            CategoryMapping(id = "605", category = Category.Books),
            CategoryMapping(id = "699", category = Category.Books),
            CategoryMapping(id = "400", category = Category.Games, defaultSearchParam = true),
            CategoryMapping(id = "401", category = Category.Games),
            CategoryMapping(id = "402", category = Category.Games),
            CategoryMapping(id = "403", category = Category.Games),
            CategoryMapping(id = "404", category = Category.Games),
            CategoryMapping(id = "405", category = Category.Games),
            CategoryMapping(id = "406", category = Category.Games),
            CategoryMapping(id = "407", category = Category.Games),
            CategoryMapping(id = "408", category = Category.Games),
            CategoryMapping(id = "499", category = Category.Games),
            CategoryMapping(id = "200", category = Category.Movies, defaultSearchParam = true),
            CategoryMapping(id = "201", category = Category.Movies),
            CategoryMapping(id = "202", category = Category.Movies),
            CategoryMapping(id = "204", category = Category.Movies),
            CategoryMapping(id = "207", category = Category.Movies),
            CategoryMapping(id = "209", category = Category.Movies),
            CategoryMapping(id = "210", category = Category.Movies),
            CategoryMapping(id = "211", category = Category.Movies),
            CategoryMapping(id = "299", category = Category.Movies),
            CategoryMapping(id = "101", category = Category.Music, defaultSearchParam = true),
            CategoryMapping(id = "100", category = Category.Music),
            CategoryMapping(id = "103", category = Category.Music),
            CategoryMapping(id = "104", category = Category.Music),
            CategoryMapping(id = "199", category = Category.Music),
            CategoryMapping(id = "203", category = Category.Music),
            CategoryMapping(id = "500", category = Category.Porn, defaultSearchParam = true),
            CategoryMapping(id = "501", category = Category.Porn),
            CategoryMapping(id = "502", category = Category.Porn),
            CategoryMapping(id = "503", category = Category.Porn),
            CategoryMapping(id = "504", category = Category.Porn),
            CategoryMapping(id = "505", category = Category.Porn),
            CategoryMapping(id = "506", category = Category.Porn),
            CategoryMapping(id = "507", category = Category.Porn),
            CategoryMapping(id = "599", category = Category.Porn),
            CategoryMapping(id = "200", category = Category.Series, defaultSearchParam = true),
            CategoryMapping(id = "205", category = Category.Series),
            CategoryMapping(id = "206", category = Category.Series),
            CategoryMapping(id = "208", category = Category.Series),
            CategoryMapping(id = "212", category = Category.Series),
            CategoryMapping(id = "600", category = Category.Other, defaultSearchParam = true),
        )
    )
    private val resultsJsonParser = TBPResultsJsonParser(id, name, url, categoryMapper)
    private val detailsJsonParser = TBPDetailsJsonParser(categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(API_URL)
            append("/q.php")
            append("?q=$query")

            val categoryIndex = categoryMapper.mapCategoryToSearchParam(category) ?: "0"
            append("&cat=$categoryIndex")
        }

        val responseJson = networkClient.getJson(requestUrl) ?: return emptyList()
        return resultsJsonParser.parse(responseJson)
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val id = detailsPageUrl.takeLastWhile { it != '=' }
        val requestUrl = "$API_URL/t.php?id=$id"

        return networkClient.getJson(requestUrl)?.let { detailsJsonParser.parse(it) }
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val requestUrl = if (category == Category.All) {
            "$API_URL/precompiled/data_top100_recent.json"
        } else {
            val categoryId = categoryMapper.mapCategoryToSearchParam(category) ?: "0"
            "$API_URL/q.php?q=category%3A$categoryId"
        }
        val responseJson = networkClient.getJson(requestUrl) ?: return emptyList()

        return resultsJsonParser.parse(responseJson)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = buildString {
            append(API_URL)
            append("/precompiled")

            if (category == Category.All) {
                append("/data_top100_48h.json")
            } else {
                val categoryId = categoryMapper.mapCategoryToSearchParam(category) ?: "0"
                append("/data_top100_48h_$categoryId.json")
            }
        }
        val responseJson = networkClient.getJson(requestUrl) ?: return emptyList()

        return resultsJsonParser.parse(responseJson)
    }

    private companion object {
        private const val API_URL = "https://apibay.org"
    }
}

private class TBPResultsJsonParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val providerUrl: String,
    private val categoryMapper: CategoryMapper,
) {
    suspend fun parse(json: JsonElement): List<Torrent> = withContext(Dispatchers.Default) {
        json
            .asArray()
            .map { rawArrayItem -> rawArrayItem.asObject() }
            .mapNotNull { torrentObject ->
                parseTorrentObject(torrentObject = torrentObject)
            }
    }

    /**
     * Parses the torrent object and returns [Torrent] if the object has a
     * expected layout, otherwise returns `null`.
     *
     * Object layout (only shown necessary fields).
     *
     *     id:                 <string>
     *     name:               <string>
     *     info_hash:          <string>
     *     leechers:           <number>
     *     seeders:            <number>
     *     size:               <bytes in string>
     *     added:              <seconds in string>
     *     category:           <seconds in string>
     */
    private fun parseTorrentObject(torrentObject: JsonObject): Torrent? {
        val name = torrentObject.getString("name") ?: return null
        // Yeah, this is how it returns empty results.
        if (name == "No results returned") return null

        val infoHash = torrentObject.getString("info_hash")?.lowercase()?.trim() ?: return null
        val torrentRemoteId = torrentObject.getString("id") ?: return null

        val torrentId = TorrentUtils.createTorrentId(
            providerId = providerId,
            sourceId = torrentRemoteId,
        )
        val magnetUri = TorrentUtils.createMagnetUri(infoHash)
        val detailsPageUrl = "$providerUrl/description.php?id=$torrentRemoteId"
        val size = torrentObject.getString("size")?.let(FileSizeUtils::formatBytes)
        val seeders = torrentObject.getString("seeders")?.toUIntOrNull()
        val peers = torrentObject.getString("leechers")?.toUIntOrNull()
        val uploadDate = torrentObject.getString("added")
            ?.toLongOrNull()
            ?.let(TorrentDateParser::epochSecondToInstant)
        val category = torrentObject.getString("category")?.let(categoryMapper::mapIdToCategory)

        return Torrent(
            id = torrentId,
            name = name,
            size = size,
            seeders = seeders,
            peers = peers,
            providerName = providerName,
            uploadDate = uploadDate,
            category = category,
            magnetUri = MagnetUri.Available(magnetUri),
            detailsPageUrl = detailsPageUrl,
        )
    }
}

private class TBPDetailsJsonParser(private val categoryMapper: CategoryMapper) {
    suspend fun parse(json: JsonElement): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val json = json.asObject()

            val infoHash = json.getString("info_hash")?.lowercase() ?: return@withContext null
            val name = json.getString("name") ?: return@withContext null
            val size = json.getLong("size")?.toFloat()?.let(FileSizeUtils::formatBytes)
            val seeders = json.getLong("seeders")?.toUInt()
            val peers = json.getLong("leechers")?.toUInt()
            val uploadDate = json.getLong("added")?.let(TorrentDateParser::epochSecondToInstant)
            val category =
                json.getLong("category")?.toString()?.let(categoryMapper::mapIdToCategory)
            val uploader = json.getString("username")
            val description = json.getString("descr")
            val magnetUri = TorrentUtils.createMagnetUri(infoHash)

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
                description = description,
            )
        }
}