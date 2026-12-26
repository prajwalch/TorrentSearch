package com.prajwalch.torrentsearch.providers

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.MagnetUri
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.domain.model.TorrentDetails
import com.prajwalch.torrentsearch.network.NetworkClient
import com.prajwalch.torrentsearch.provider.LatestTorrentsProvider
import com.prajwalch.torrentsearch.provider.MagnetUriProvider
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

private object FormParamValues {
    const val CRITERIA_REGISTERED = 1
    const val CRITERIA_TOPIC_TITLE = 2
    const val CRITERIA_SEEDERS = 10
    // const val CRITERIA_PEERS = 11

    // const val ORDER_ASC = 1
    const val ORDER_DESC = 2

    const val DATE_ALL_TIME = -1
    const val DATE_TODAY = 1
    // const val DATE_LAST_3_DAYS = 3
    // const val DATE_LAST_WEEK = 7
    // const val DATE_LAST_2_WEEKS = 14
    // const val DATE_LAST_MONTH = 30
}


class NoNameClub(private val networkClient: NetworkClient) :
    SearchProvider,
    LatestTorrentsProvider,
    TopTorrentsProvider,
    MagnetUriProvider,
    TorrentDetailsProvider {
    override val id = "nonameclub"
    override val name = "NoNameClub"
    override val url = "https://nnmclub.to"
    override val supportedCategories = setOf(
        Category.Anime,
        Category.Apps,
        Category.Books,
        Category.Games,
        Category.Movies,
        Category.Music,
        Category.Series,
        Category.Other,
    )
    override val enabledByDefault = false

    private val categoryMapper = CategoryMapper(
        listOf(
            CategoryMapping(id = "615", category = Category.Anime, defaultSearchParam = true),
            CategoryMapping(id = "616", category = Category.Anime),
            CategoryMapping(id = "617", category = Category.Anime),
            CategoryMapping(id = "648", category = Category.Anime),
            CategoryMapping(id = "619", category = Category.Anime),
            CategoryMapping(id = "620", category = Category.Anime),
            CategoryMapping(id = "623", category = Category.Anime),
            CategoryMapping(id = "622", category = Category.Anime),
            CategoryMapping(id = "621", category = Category.Anime),
            CategoryMapping(id = "632", category = Category.Anime),
            CategoryMapping(id = "624", category = Category.Anime),
            CategoryMapping(id = "627", category = Category.Anime),
            CategoryMapping(id = "626", category = Category.Anime),
            CategoryMapping(id = "625", category = Category.Anime),
            CategoryMapping(id = "644", category = Category.Anime),
            CategoryMapping(id = "628", category = Category.Anime),
            CategoryMapping(id = "635", category = Category.Anime),
            CategoryMapping(id = "634", category = Category.Anime),
            CategoryMapping(id = "638", category = Category.Anime),
            CategoryMapping(id = "646", category = Category.Anime),
            CategoryMapping(id = "645", category = Category.Anime),
            CategoryMapping(id = "639", category = Category.Anime),
            CategoryMapping(id = "640", category = Category.Anime),

            CategoryMapping(id = "512", category = Category.Apps, defaultSearchParam = true),
            CategoryMapping(id = "503", category = Category.Apps),
            CategoryMapping(id = "504", category = Category.Apps),
            CategoryMapping(id = "506", category = Category.Apps),
            CategoryMapping(id = "763", category = Category.Apps),
            CategoryMapping(id = "1335", category = Category.Apps),
            CategoryMapping(id = "1241", category = Category.Apps),
            CategoryMapping(id = "1023", category = Category.Apps),
            CategoryMapping(id = "717", category = Category.Apps),
            CategoryMapping(id = "509", category = Category.Apps),
            CategoryMapping(id = "508", category = Category.Apps),
            CategoryMapping(id = "510", category = Category.Apps),
            CategoryMapping(id = "1254", category = Category.Apps),
            CategoryMapping(id = "1042", category = Category.Apps),
            CategoryMapping(id = "511", category = Category.Apps),
            CategoryMapping(id = "916", category = Category.Apps),
            CategoryMapping(id = "561", category = Category.Apps),
            CategoryMapping(id = "1284", category = Category.Apps),
            CategoryMapping(id = "562", category = Category.Apps),
            CategoryMapping(id = "513", category = Category.Apps),
            CategoryMapping(id = "514", category = Category.Apps),
            CategoryMapping(id = "515", category = Category.Apps),
            CategoryMapping(id = "516", category = Category.Apps),
            CategoryMapping(id = "517", category = Category.Apps),
            CategoryMapping(id = "518", category = Category.Apps),
            CategoryMapping(id = "519", category = Category.Apps),
            CategoryMapping(id = "520", category = Category.Apps),
            CategoryMapping(id = "521", category = Category.Apps),
            CategoryMapping(id = "522", category = Category.Apps),
            CategoryMapping(id = "523", category = Category.Apps),
            CategoryMapping(id = "524", category = Category.Apps),
            CategoryMapping(id = "532", category = Category.Apps),
            CategoryMapping(id = "533", category = Category.Apps),
            CategoryMapping(id = "535", category = Category.Apps),
            CategoryMapping(id = "530", category = Category.Apps),
            CategoryMapping(id = "529", category = Category.Apps),
            CategoryMapping(id = "525", category = Category.Apps),
            CategoryMapping(id = "526", category = Category.Apps),
            CategoryMapping(id = "527", category = Category.Apps),
            CategoryMapping(id = "545", category = Category.Apps),
            CategoryMapping(id = "764", category = Category.Apps),
            CategoryMapping(id = "765", category = Category.Apps),
            CategoryMapping(id = "820", category = Category.Apps),
            CategoryMapping(id = "552", category = Category.Apps),
            CategoryMapping(id = "553", category = Category.Apps),
            CategoryMapping(id = "554", category = Category.Apps),
            CategoryMapping(id = "550", category = Category.Apps),
            CategoryMapping(id = "549", category = Category.Apps),
            CategoryMapping(id = "548", category = Category.Apps),

            CategoryMapping(id = "434", category = Category.Books, defaultSearchParam = true),
            CategoryMapping(id = "432", category = Category.Books),
            CategoryMapping(id = "755", category = Category.Books),
            CategoryMapping(id = "481", category = Category.Books),
            CategoryMapping(id = "557", category = Category.Books),
            CategoryMapping(id = "442", category = Category.Books),
            CategoryMapping(id = "441", category = Category.Books),
            CategoryMapping(id = "875", category = Category.Books),
            CategoryMapping(id = "1176", category = Category.Books),
            CategoryMapping(id = "444", category = Category.Books),
            CategoryMapping(id = "443", category = Category.Books),
            CategoryMapping(id = "440", category = Category.Books),
            CategoryMapping(id = "1199", category = Category.Books),
            CategoryMapping(id = "433", category = Category.Books),
            CategoryMapping(id = "447", category = Category.Books),
            CategoryMapping(id = "445", category = Category.Books),
            CategoryMapping(id = "817", category = Category.Books),
            CategoryMapping(id = "818", category = Category.Books),
            CategoryMapping(id = "1349", category = Category.Books),
            CategoryMapping(id = "957", category = Category.Books),
            CategoryMapping(id = "931", category = Category.Books),
            CategoryMapping(id = "1152", category = Category.Books),
            CategoryMapping(id = "455", category = Category.Books),
            CategoryMapping(id = "453", category = Category.Books),
            CategoryMapping(id = "1063", category = Category.Books),
            CategoryMapping(id = "452", category = Category.Books),
            CategoryMapping(id = "451", category = Category.Books),
            CategoryMapping(id = "449", category = Category.Books),
            CategoryMapping(id = "1153", category = Category.Books),
            CategoryMapping(id = "1347", category = Category.Books),
            CategoryMapping(id = "482", category = Category.Books),
            CategoryMapping(id = "483", category = Category.Books),
            CategoryMapping(id = "484", category = Category.Books),
            CategoryMapping(id = "1343", category = Category.Books),
            CategoryMapping(id = "438", category = Category.Books),
            CategoryMapping(id = "485", category = Category.Books),
            CategoryMapping(id = "473", category = Category.Books),
            CategoryMapping(id = "472", category = Category.Books),
            CategoryMapping(id = "471", category = Category.Books),
            CategoryMapping(id = "895", category = Category.Books),
            CategoryMapping(id = "470", category = Category.Books),
            CategoryMapping(id = "896", category = Category.Books),
            CategoryMapping(id = "480", category = Category.Books),
            CategoryMapping(id = "439", category = Category.Books),
            CategoryMapping(id = "477", category = Category.Books),
            CategoryMapping(id = "476", category = Category.Books),
            CategoryMapping(id = "475", category = Category.Books),
            CategoryMapping(id = "474", category = Category.Books),
            CategoryMapping(id = "886", category = Category.Books),
            CategoryMapping(id = "478", category = Category.Books),
            CategoryMapping(id = "486", category = Category.Books),
            CategoryMapping(id = "490", category = Category.Books),
            CategoryMapping(id = "657", category = Category.Books),
            CategoryMapping(id = "489", category = Category.Books),
            CategoryMapping(id = "488", category = Category.Books),
            CategoryMapping(id = "487", category = Category.Books),
            CategoryMapping(id = "1198", category = Category.Books),
            CategoryMapping(id = "1227", category = Category.Books),
            CategoryMapping(id = "893", category = Category.Books),
            CategoryMapping(id = "491", category = Category.Books),
            CategoryMapping(id = "767", category = Category.Books),
            CategoryMapping(id = "299", category = Category.Books),
            CategoryMapping(id = "887", category = Category.Books),
            CategoryMapping(id = "301", category = Category.Books),
            CategoryMapping(id = "1334", category = Category.Books),
            CategoryMapping(id = "300", category = Category.Books),
            CategoryMapping(id = "1341", category = Category.Books),
            CategoryMapping(id = "492", category = Category.Books),
            CategoryMapping(id = "558", category = Category.Books),
            CategoryMapping(id = "1173", category = Category.Books),
            CategoryMapping(id = "1174", category = Category.Books),
            CategoryMapping(id = "1171", category = Category.Books),
            CategoryMapping(id = "662", category = Category.Books),
            CategoryMapping(id = "1175", category = Category.Books),
            CategoryMapping(id = "1172", category = Category.Books),
            CategoryMapping(id = "933", category = Category.Books),
            CategoryMapping(id = "815", category = Category.Books),
            CategoryMapping(id = "1170", category = Category.Books),
            CategoryMapping(id = "398", category = Category.Books),
            CategoryMapping(id = "816", category = Category.Books),

            CategoryMapping(id = "410", category = Category.Games, defaultSearchParam = true),
            CategoryMapping(id = "411", category = Category.Games),
            CategoryMapping(id = "412", category = Category.Games),
            CategoryMapping(id = "1008", category = Category.Games),
            CategoryMapping(id = "415", category = Category.Games),
            CategoryMapping(id = "746", category = Category.Games),
            CategoryMapping(id = "428", category = Category.Games),
            CategoryMapping(id = "1009", category = Category.Games),
            CategoryMapping(id = "413", category = Category.Games),
            CategoryMapping(id = "414", category = Category.Games),
            CategoryMapping(id = "1010", category = Category.Games),
            CategoryMapping(id = "1012", category = Category.Games),
            CategoryMapping(id = "1014", category = Category.Games),
            CategoryMapping(id = "416", category = Category.Games),
            CategoryMapping(id = "1013", category = Category.Games),
            CategoryMapping(id = "1015", category = Category.Games),
            CategoryMapping(id = "268", category = Category.Games),
            CategoryMapping(id = "1016", category = Category.Games),
            CategoryMapping(id = "1041", category = Category.Games),
            CategoryMapping(id = "1018", category = Category.Games),
            CategoryMapping(id = "1017", category = Category.Games),
            CategoryMapping(id = "972", category = Category.Games),
            CategoryMapping(id = "971", category = Category.Games),
            CategoryMapping(id = "970", category = Category.Games),
            CategoryMapping(id = "969", category = Category.Games),
            CategoryMapping(id = "968", category = Category.Games),
            CategoryMapping(id = "1146", category = Category.Games),
            CategoryMapping(id = "418", category = Category.Games),
            CategoryMapping(id = "1061", category = Category.Games),
            CategoryMapping(id = "1060", category = Category.Games),
            CategoryMapping(id = "1059", category = Category.Games),
            CategoryMapping(id = "1058", category = Category.Games),
            CategoryMapping(id = "1057", category = Category.Games),
            CategoryMapping(id = "1056", category = Category.Games),
            CategoryMapping(id = "1054", category = Category.Games),
            CategoryMapping(id = "1053", category = Category.Games),
            CategoryMapping(id = "1052", category = Category.Games),
            CategoryMapping(id = "1051", category = Category.Games),
            CategoryMapping(id = "1050", category = Category.Games),
            CategoryMapping(id = "1049", category = Category.Games),
            CategoryMapping(id = "1048", category = Category.Games),
            CategoryMapping(id = "1047", category = Category.Games),
            CategoryMapping(id = "1046", category = Category.Games),
            CategoryMapping(id = "1045", category = Category.Games),
            CategoryMapping(id = "1044", category = Category.Games),
            CategoryMapping(id = "382", category = Category.Games),
            CategoryMapping(id = "390", category = Category.Games),
            CategoryMapping(id = "387", category = Category.Games),
            CategoryMapping(id = "388", category = Category.Games),
            CategoryMapping(id = "1264", category = Category.Games),
            CategoryMapping(id = "1318", category = Category.Games),
            CategoryMapping(id = "385", category = Category.Games),
            CategoryMapping(id = "386", category = Category.Games),
            CategoryMapping(id = "848", category = Category.Games),
            CategoryMapping(id = "1321", category = Category.Games),
            CategoryMapping(id = "383", category = Category.Games),
            CategoryMapping(id = "384", category = Category.Games),
            CategoryMapping(id = "1292", category = Category.Games),
            CategoryMapping(id = "389", category = Category.Games),
            CategoryMapping(id = "391", category = Category.Games),
            CategoryMapping(id = "417", category = Category.Games),
            CategoryMapping(id = "1193", category = Category.Games),
            CategoryMapping(id = "1192", category = Category.Games),

            CategoryMapping(id = "216", category = Category.Movies, defaultSearchParam = true),
            CategoryMapping(id = "270", category = Category.Movies),
            CategoryMapping(id = "218", category = Category.Movies),
            CategoryMapping(id = "219", category = Category.Movies),
            CategoryMapping(id = "954", category = Category.Movies),
            CategoryMapping(id = "217", category = Category.Movies),
            CategoryMapping(id = "1293", category = Category.Movies),
            CategoryMapping(id = "1298", category = Category.Movies),
            CategoryMapping(id = "318", category = Category.Movies),
            CategoryMapping(id = "320", category = Category.Movies),
            CategoryMapping(id = "677", category = Category.Movies),
            CategoryMapping(id = "1177", category = Category.Movies),
            CategoryMapping(id = "319", category = Category.Movies),
            CategoryMapping(id = "678", category = Category.Movies),
            CategoryMapping(id = "885", category = Category.Movies),
            CategoryMapping(id = "908", category = Category.Movies),
            CategoryMapping(id = "1310", category = Category.Movies),
            CategoryMapping(id = "909", category = Category.Movies),
            CategoryMapping(id = "910", category = Category.Movies),
            CategoryMapping(id = "911", category = Category.Movies),
            CategoryMapping(id = "912", category = Category.Movies),
            CategoryMapping(id = "220", category = Category.Movies),
            CategoryMapping(id = "221", category = Category.Movies),
            CategoryMapping(id = "222", category = Category.Movies),
            CategoryMapping(id = "882", category = Category.Movies),
            CategoryMapping(id = "889", category = Category.Movies),
            CategoryMapping(id = "224", category = Category.Movies),
            CategoryMapping(id = "225", category = Category.Movies),
            CategoryMapping(id = "226", category = Category.Movies),
            CategoryMapping(id = "227", category = Category.Movies),
            CategoryMapping(id = "1296", category = Category.Movies),
            CategoryMapping(id = "891", category = Category.Movies),
            CategoryMapping(id = "1299", category = Category.Movies),
            CategoryMapping(id = "682", category = Category.Movies),
            CategoryMapping(id = "694", category = Category.Movies),
            CategoryMapping(id = "884", category = Category.Movies),
            CategoryMapping(id = "1211", category = Category.Movies),
            CategoryMapping(id = "693", category = Category.Movies),
            CategoryMapping(id = "913", category = Category.Movies),
            CategoryMapping(id = "228", category = Category.Movies),
            CategoryMapping(id = "1150", category = Category.Movies),
            CategoryMapping(id = "1311", category = Category.Movies),
            CategoryMapping(id = "1313", category = Category.Movies),
            CategoryMapping(id = "1312", category = Category.Movies),
            CategoryMapping(id = "256", category = Category.Movies),
            CategoryMapping(id = "257", category = Category.Movies),
            CategoryMapping(id = "258", category = Category.Movies),
            CategoryMapping(id = "883", category = Category.Movies),
            CategoryMapping(id = "955", category = Category.Movies),
            CategoryMapping(id = "905", category = Category.Movies),
            CategoryMapping(id = "271", category = Category.Movies),
            CategoryMapping(id = "1210", category = Category.Movies),
            CategoryMapping(id = "264", category = Category.Movies),
            CategoryMapping(id = "265", category = Category.Movies),
            CategoryMapping(id = "272", category = Category.Movies),
            CategoryMapping(id = "1262", category = Category.Movies),
            CategoryMapping(id = "266", category = Category.Movies),
            CategoryMapping(id = "1294", category = Category.Movies),

            CategoryMapping(id = "313", category = Category.Music, defaultSearchParam = true),
            CategoryMapping(id = "1291", category = Category.Music),
            CategoryMapping(id = "680", category = Category.Music),
            CategoryMapping(id = "1149", category = Category.Music),
            CategoryMapping(id = "429", category = Category.Music),
            CategoryMapping(id = "681", category = Category.Music),
            CategoryMapping(id = "330", category = Category.Music),
            CategoryMapping(id = "1256", category = Category.Music),
            CategoryMapping(id = "1285", category = Category.Music),
            CategoryMapping(id = "370", category = Category.Music),
            CategoryMapping(id = "1260", category = Category.Music),
            CategoryMapping(id = "371", category = Category.Music),
            CategoryMapping(id = "1261", category = Category.Music),
            CategoryMapping(id = "375", category = Category.Music),
            CategoryMapping(id = "1259", category = Category.Music),
            CategoryMapping(id = "374", category = Category.Music),
            CategoryMapping(id = "1257", category = Category.Music),
            CategoryMapping(id = "373", category = Category.Music),
            CategoryMapping(id = "1258", category = Category.Music),
            CategoryMapping(id = "372", category = Category.Music),
            CategoryMapping(id = "1160", category = Category.Music),
            CategoryMapping(id = "876", category = Category.Music),
            CategoryMapping(id = "1255", category = Category.Music),
            CategoryMapping(id = "376", category = Category.Music),
            CategoryMapping(id = "326", category = Category.Music),
            CategoryMapping(id = "1352", category = Category.Music),
            CategoryMapping(id = "359", category = Category.Music),
            CategoryMapping(id = "358", category = Category.Music),
            CategoryMapping(id = "1353", category = Category.Music),
            CategoryMapping(id = "1188", category = Category.Music),
            CategoryMapping(id = "1189", category = Category.Music),
            CategoryMapping(id = "328", category = Category.Music),
            CategoryMapping(id = "1370", category = Category.Music),
            CategoryMapping(id = "1180", category = Category.Music),
            CategoryMapping(id = "1181", category = Category.Music),
            CategoryMapping(id = "364", category = Category.Music),
            CategoryMapping(id = "363", category = Category.Music),
            CategoryMapping(id = "1179", category = Category.Music),
            CategoryMapping(id = "879", category = Category.Music),
            CategoryMapping(id = "322", category = Category.Music),
            CategoryMapping(id = "1350", category = Category.Music),
            CategoryMapping(id = "962", category = Category.Music),
            CategoryMapping(id = "333", category = Category.Music),
            CategoryMapping(id = "1356", category = Category.Music),
            CategoryMapping(id = "965", category = Category.Music),
            CategoryMapping(id = "336", category = Category.Music),
            CategoryMapping(id = "1362", category = Category.Music),
            CategoryMapping(id = "337", category = Category.Music),
            CategoryMapping(id = "338", category = Category.Music),
            CategoryMapping(id = "1351", category = Category.Music),
            CategoryMapping(id = "963", category = Category.Music),
            CategoryMapping(id = "334", category = Category.Music),
            CategoryMapping(id = "1357", category = Category.Music),
            CategoryMapping(id = "961", category = Category.Music),
            CategoryMapping(id = "332", category = Category.Music),
            CategoryMapping(id = "325", category = Category.Music),
            CategoryMapping(id = "1354", category = Category.Music),
            CategoryMapping(id = "1355", category = Category.Music),
            CategoryMapping(id = "1165", category = Category.Music),
            CategoryMapping(id = "1166", category = Category.Music),
            CategoryMapping(id = "1168", category = Category.Music),
            CategoryMapping(id = "1167", category = Category.Music),
            CategoryMapping(id = "1162", category = Category.Music),
            CategoryMapping(id = "352", category = Category.Music),
            CategoryMapping(id = "1164", category = Category.Music),
            CategoryMapping(id = "1163", category = Category.Music),
            CategoryMapping(id = "1161", category = Category.Music),
            CategoryMapping(id = "353", category = Category.Music),
            CategoryMapping(id = "324", category = Category.Music),
            CategoryMapping(id = "1327", category = Category.Music),
            CategoryMapping(id = "1328", category = Category.Music),
            CategoryMapping(id = "1325", category = Category.Music),
            CategoryMapping(id = "1326", category = Category.Music),
            CategoryMapping(id = "1365", category = Category.Music),
            CategoryMapping(id = "1366", category = Category.Music),
            CategoryMapping(id = "1323", category = Category.Music),
            CategoryMapping(id = "1324", category = Category.Music),
            CategoryMapping(id = "976", category = Category.Music),
            CategoryMapping(id = "346", category = Category.Music),
            CategoryMapping(id = "1363", category = Category.Music),
            CategoryMapping(id = "977", category = Category.Music),
            CategoryMapping(id = "345", category = Category.Music),
            CategoryMapping(id = "349", category = Category.Music),
            CategoryMapping(id = "1243", category = Category.Music),
            CategoryMapping(id = "347", category = Category.Music),
            CategoryMapping(id = "979", category = Category.Music),
            CategoryMapping(id = "673", category = Category.Music),
            CategoryMapping(id = "671", category = Category.Music),
            CategoryMapping(id = "1224", category = Category.Music),
            CategoryMapping(id = "1225", category = Category.Music),
            CategoryMapping(id = "1367", category = Category.Music),
            CategoryMapping(id = "980", category = Category.Music),
            CategoryMapping(id = "672", category = Category.Music),
            CategoryMapping(id = "1316", category = Category.Music),
            CategoryMapping(id = "1317", category = Category.Music),
            CategoryMapping(id = "1364", category = Category.Music),
            CategoryMapping(id = "981", category = Category.Music),
            CategoryMapping(id = "344", category = Category.Music),
            CategoryMapping(id = "1368", category = Category.Music),
            CategoryMapping(id = "983", category = Category.Music),
            CategoryMapping(id = "984", category = Category.Music),
            CategoryMapping(id = "982", category = Category.Music),
            CategoryMapping(id = "348", category = Category.Music),
            CategoryMapping(id = "674", category = Category.Music),
            CategoryMapping(id = "323", category = Category.Music),
            CategoryMapping(id = "1369", category = Category.Music),
            CategoryMapping(id = "1187", category = Category.Music),
            CategoryMapping(id = "339", category = Category.Music),
            CategoryMapping(id = "1186", category = Category.Music),
            CategoryMapping(id = "340", category = Category.Music),
            CategoryMapping(id = "1185", category = Category.Music),
            CategoryMapping(id = "341", category = Category.Music),
            CategoryMapping(id = "329", category = Category.Music),
            CategoryMapping(id = "1361", category = Category.Music),
            CategoryMapping(id = "369", category = Category.Music),
            CategoryMapping(id = "368", category = Category.Music),
            CategoryMapping(id = "1218", category = Category.Music),
            CategoryMapping(id = "365", category = Category.Music),
            CategoryMapping(id = "1217", category = Category.Music),
            CategoryMapping(id = "366", category = Category.Music),
            CategoryMapping(id = "1215", category = Category.Music),
            CategoryMapping(id = "1216", category = Category.Music),
            CategoryMapping(id = "1213", category = Category.Music),
            CategoryMapping(id = "367", category = Category.Music),
            CategoryMapping(id = "331", category = Category.Music),
            CategoryMapping(id = "1358", category = Category.Music),
            CategoryMapping(id = "1157", category = Category.Music),
            CategoryMapping(id = "711", category = Category.Music),
            CategoryMapping(id = "1159", category = Category.Music),
            CategoryMapping(id = "378", category = Category.Music),
            CategoryMapping(id = "1359", category = Category.Music),
            CategoryMapping(id = "1158", category = Category.Music),
            CategoryMapping(id = "379", category = Category.Music),
            CategoryMapping(id = "380", category = Category.Music),
            CategoryMapping(id = "1178", category = Category.Music),
            CategoryMapping(id = "1360", category = Category.Music),
            CategoryMapping(id = "361", category = Category.Music),
            CategoryMapping(id = "360", category = Category.Music),
            CategoryMapping(id = "327", category = Category.Music),
            CategoryMapping(id = "1184", category = Category.Music),
            CategoryMapping(id = "824", category = Category.Music),
            CategoryMapping(id = "1182", category = Category.Music),
            CategoryMapping(id = "354", category = Category.Music),
            CategoryMapping(id = "877", category = Category.Music),
            CategoryMapping(id = "1183", category = Category.Music),
            CategoryMapping(id = "1190", category = Category.Music),
            CategoryMapping(id = "917", category = Category.Music),
            CategoryMapping(id = "1096", category = Category.Music),
            CategoryMapping(id = "1097", category = Category.Music),
            CategoryMapping(id = "1095", category = Category.Music),

            CategoryMapping(id = "768", category = Category.Series, defaultSearchParam = true),
            CategoryMapping(id = "724", category = Category.Series),
            CategoryMapping(id = "725", category = Category.Series),
            CategoryMapping(id = "729", category = Category.Series),
            CategoryMapping(id = "731", category = Category.Series),
            CategoryMapping(id = "1345", category = Category.Series),
            CategoryMapping(id = "733", category = Category.Series),
            CategoryMapping(id = "1346", category = Category.Series),
            CategoryMapping(id = "1329", category = Category.Series),
            CategoryMapping(id = "1330", category = Category.Series),
            CategoryMapping(id = "1331", category = Category.Series),
            CategoryMapping(id = "1332", category = Category.Series),
            CategoryMapping(id = "1340", category = Category.Series),
            CategoryMapping(id = "658", category = Category.Series),
            CategoryMapping(id = "890", category = Category.Series),
            CategoryMapping(id = "1336", category = Category.Series),
            CategoryMapping(id = "1337", category = Category.Series),
            CategoryMapping(id = "1338", category = Category.Series),
            CategoryMapping(id = "1339", category = Category.Series),
            CategoryMapping(id = "660", category = Category.Series),
            CategoryMapping(id = "232", category = Category.Series),
            CategoryMapping(id = "734", category = Category.Series),
            CategoryMapping(id = "742", category = Category.Series),
            CategoryMapping(id = "735", category = Category.Series),
            CategoryMapping(id = "738", category = Category.Series),
            CategoryMapping(id = "967", category = Category.Series),
            CategoryMapping(id = "907", category = Category.Series),
            CategoryMapping(id = "739", category = Category.Series),
            CategoryMapping(id = "1109", category = Category.Series),
            CategoryMapping(id = "736", category = Category.Series),
            CategoryMapping(id = "737", category = Category.Series),
            CategoryMapping(id = "898", category = Category.Series),
            CategoryMapping(id = "935", category = Category.Series),
            CategoryMapping(id = "871", category = Category.Series),
            CategoryMapping(id = "973", category = Category.Series),
            CategoryMapping(id = "960", category = Category.Series),
            CategoryMapping(id = "1239", category = Category.Series),
            CategoryMapping(id = "740", category = Category.Series),
            CategoryMapping(id = "741", category = Category.Series),
            CategoryMapping(id = "1219", category = Category.Series),
            CategoryMapping(id = "1221", category = Category.Series),
            CategoryMapping(id = "1220", category = Category.Series),
            CategoryMapping(id = "722", category = Category.Series),
            CategoryMapping(id = "1344", category = Category.Series),
            CategoryMapping(id = "779", category = Category.Series),
            CategoryMapping(id = "1288", category = Category.Series),
            CategoryMapping(id = "787", category = Category.Series),
            CategoryMapping(id = "1141", category = Category.Series),
            CategoryMapping(id = "777", category = Category.Series),
            CategoryMapping(id = "786", category = Category.Series),
            CategoryMapping(id = "776", category = Category.Series),
            CategoryMapping(id = "785", category = Category.Series),
            CategoryMapping(id = "775", category = Category.Series),
            CategoryMapping(id = "1265", category = Category.Series),
            CategoryMapping(id = "1242", category = Category.Series),
            CategoryMapping(id = "1140", category = Category.Series),
            CategoryMapping(id = "782", category = Category.Series),
            CategoryMapping(id = "773", category = Category.Series),
            CategoryMapping(id = "1142", category = Category.Series),
            CategoryMapping(id = "772", category = Category.Series),
            CategoryMapping(id = "771", category = Category.Series),
            CategoryMapping(id = "783", category = Category.Series),
            CategoryMapping(id = "1144", category = Category.Series),
            CategoryMapping(id = "804", category = Category.Series),
            CategoryMapping(id = "1290", category = Category.Series),
            CategoryMapping(id = "1300", category = Category.Series),
            CategoryMapping(id = "784", category = Category.Series),
            CategoryMapping(id = "774", category = Category.Series),
            CategoryMapping(id = "922", category = Category.Series),
            CategoryMapping(id = "770", category = Category.Series),
            CategoryMapping(id = "1320", category = Category.Series),
            CategoryMapping(id = "780", category = Category.Series),
            CategoryMapping(id = "781", category = Category.Series),
            CategoryMapping(id = "1322", category = Category.Series),
            CategoryMapping(id = "769", category = Category.Series),
            CategoryMapping(id = "799", category = Category.Series),
            CategoryMapping(id = "800", category = Category.Series),
            CategoryMapping(id = "791", category = Category.Series),
            CategoryMapping(id = "793", category = Category.Series),
            CategoryMapping(id = "794", category = Category.Series),
            CategoryMapping(id = "796", category = Category.Series),
            CategoryMapping(id = "795", category = Category.Series),
            CategoryMapping(id = "713", category = Category.Series),
            CategoryMapping(id = "706", category = Category.Series),
            CategoryMapping(id = "577", category = Category.Series),
            CategoryMapping(id = "894", category = Category.Series),
            CategoryMapping(id = "578", category = Category.Series),
            CategoryMapping(id = "580", category = Category.Series),
            CategoryMapping(id = "579", category = Category.Series),
            CategoryMapping(id = "953", category = Category.Series),
            CategoryMapping(id = "581", category = Category.Series),
            CategoryMapping(id = "806", category = Category.Series),
            CategoryMapping(id = "714", category = Category.Series),
            CategoryMapping(id = "761", category = Category.Series),
            CategoryMapping(id = "809", category = Category.Series),
            CategoryMapping(id = "924", category = Category.Series),
            CategoryMapping(id = "812", category = Category.Series),
            CategoryMapping(id = "576", category = Category.Series),
            CategoryMapping(id = "590", category = Category.Series),
            CategoryMapping(id = "591", category = Category.Series),
            CategoryMapping(id = "588", category = Category.Series),
            CategoryMapping(id = "589", category = Category.Series),
            CategoryMapping(id = "598", category = Category.Series),
            CategoryMapping(id = "652", category = Category.Series),
            CategoryMapping(id = "599", category = Category.Series),
            CategoryMapping(id = "959", category = Category.Series),
            CategoryMapping(id = "956", category = Category.Series),
            CategoryMapping(id = "597", category = Category.Series),
            CategoryMapping(id = "593", category = Category.Series),
            CategoryMapping(id = "594", category = Category.Series),
            CategoryMapping(id = "819", category = Category.Series),
            CategoryMapping(id = "595", category = Category.Series),
            CategoryMapping(id = "587", category = Category.Series),
            CategoryMapping(id = "584", category = Category.Series),
            CategoryMapping(id = "586", category = Category.Series),
            CategoryMapping(id = "585", category = Category.Series),
            CategoryMapping(id = "600", category = Category.Series),
            CategoryMapping(id = "596", category = Category.Series),
            CategoryMapping(id = "1295", category = Category.Series),
            CategoryMapping(id = "614", category = Category.Series),
            CategoryMapping(id = "603", category = Category.Series),
            CategoryMapping(id = "1308", category = Category.Series),
            CategoryMapping(id = "1309", category = Category.Series),
            CategoryMapping(id = "1206", category = Category.Series),
            CategoryMapping(id = "1194", category = Category.Series),
            CategoryMapping(id = "1062", category = Category.Series),
            CategoryMapping(id = "974", category = Category.Series),
            CategoryMapping(id = "609", category = Category.Series),
            CategoryMapping(id = "1263", category = Category.Series),
            CategoryMapping(id = "951", category = Category.Series),
            CategoryMapping(id = "975", category = Category.Series),
            CategoryMapping(id = "608", category = Category.Series),
            CategoryMapping(id = "607", category = Category.Series),
            CategoryMapping(id = "606", category = Category.Series),
            CategoryMapping(id = "750", category = Category.Series),
            CategoryMapping(id = "605", category = Category.Series),
            CategoryMapping(id = "604", category = Category.Series),
            CategoryMapping(id = "950", category = Category.Series),
            CategoryMapping(id = "610", category = Category.Series),
            CategoryMapping(id = "613", category = Category.Series),
            CategoryMapping(id = "612", category = Category.Series),
            CategoryMapping(id = "653", category = Category.Series),
            CategoryMapping(id = "654", category = Category.Series),
            CategoryMapping(id = "611", category = Category.Series),
            CategoryMapping(id = "656", category = Category.Series),
            CategoryMapping(id = "437", category = Category.Series),
            CategoryMapping(id = "466", category = Category.Series),
            CategoryMapping(id = "1319", category = Category.Series),
            CategoryMapping(id = "463", category = Category.Series),
            CategoryMapping(id = "958", category = Category.Series),
            CategoryMapping(id = "1223", category = Category.Series),
            CategoryMapping(id = "467", category = Category.Series),
            CategoryMapping(id = "464", category = Category.Series),
            CategoryMapping(id = "465", category = Category.Series),
            CategoryMapping(id = "1348", category = Category.Series),
            CategoryMapping(id = "469", category = Category.Series),

            CategoryMapping(id = "48", category = Category.Other, defaultSearchParam = true),
            CategoryMapping(id = "925", category = Category.Other),
            CategoryMapping(id = "872", category = Category.Other),
        )
    )
    private val resultsPageParser = NnmClubResultsPageParser(id, name, categoryMapper)
    private val detailsPageParser = NnmClubDetailsPageParser(categoryMapper)

    override suspend fun search(query: String, category: Category): List<Torrent> {
        val requestUrl = "$url/forum/tracker.php"
        val formData = buildRequestFormPayload(
            query = query,
            category = category,
            sortCriteria = FormParamValues.CRITERIA_TOPIC_TITLE,
            dateRange = FormParamValues.DATE_ALL_TIME,
        )
        val responseHtml = networkClient.submitForm(url = requestUrl, formData = formData)

        return resultsPageParser.parse(html = responseHtml, pageUrl = requestUrl)
    }

    private fun buildRequestFormPayload(
        query: String?,
        category: Category,
        sortCriteria: Int,
        dateRange: Int,
    ): Map<String, String> = buildMap {
        put("f[]", categoryMapper.mapCategoryToSearchParam(category) ?: "-1")
        // Organize (Sort criteria)
        //
        // 1 = Registered
        // 2 = Topic title
        // 10 = Seeders
        // 11 = Peers/Leechers
        put("o", sortCriteria.toString())
        // Sort order
        //
        // 1 = Ascending
        // 2 = Descending
        put("s", FormParamValues.ORDER_DESC.toString())
        // Torrents for (Date)
        //
        // -1 = All time
        // 1 = Today
        // 3 = Last 3 days
        // 7 = Last week
        // 14 = Last 2 weeks
        // 30 = Last month
        // 90 = Last 3 months
        put("tm", dateRange.toString())
        put("shf", "1")
        put("ta", "-1")
        put("sns", "-1")
        put("sds", "4")
        // Search query
        // Blank when querying lastest/top torrents
        put("nm", query ?: "")
        put("submit", "Поиск")
    }

    override suspend fun getMagnetUri(url: String): String {
        val detailsPageHtml = networkClient.getText(url)
        return detailsPageParser.extractMagnetUri(detailsPageHtml)
            ?: error("Failed to retrieve magnet URI from '$url'")
    }

    override suspend fun getDetails(detailsPageUrl: String): TorrentDetails? {
        val detailsPageHtml = networkClient.getText(detailsPageUrl)
        return detailsPageParser.parse(detailsPageHtml)
    }

    override suspend fun getLastestTorrents(category: Category): List<Torrent> {
        val requestUrl = "$url/forum/tracker.php"
        val requestPayload = buildRequestFormPayload(
            query = null,
            category = category,
            sortCriteria = FormParamValues.CRITERIA_REGISTERED,
            dateRange = FormParamValues.DATE_TODAY,
        )
        val responseHtml = networkClient.submitForm(requestUrl, requestPayload)

        return resultsPageParser.parse(responseHtml, requestUrl)
    }

    override suspend fun getTopTorrents(category: Category): List<Torrent> {
        val requestUrl = "$url/forum/tracker.php"
        val requestPayload = buildRequestFormPayload(
            query = null,
            category = category,
            sortCriteria = FormParamValues.CRITERIA_SEEDERS,
            dateRange = FormParamValues.DATE_ALL_TIME,
        )
        val responseHtml = networkClient.submitForm(requestUrl, requestPayload)

        return resultsPageParser.parse(responseHtml, requestUrl)
    }
}

private class NnmClubResultsPageParser(
    private val providerId: SearchProviderId,
    private val providerName: String,
    private val categoryMapper: CategoryMapper,
) {
    private companion object {
        private const val LIST_ITEM =
            """table.forumline.tablesorter > tbody > tr:has(a[href^="viewtopic.php?t="]):has(a[href^="download.php?id="])"""
        private const val TORRENT_NAME = """a[href^="viewtopic.php?t="] > b"""
        private const val SIZE = "td:nth-child(6) > u"
        private const val SEEDERS = "td.seedmed > b"
        private const val PEERS = "td.leechmed > b"
        private const val UPLOAD_DATE = "td:last-child > u"
        private const val CATEGORY = """a[href^="tracker.php?f="]"""
        private const val FILE_DOWNLOAD_LINK = """a[href^="download.php?id="]"""
        private const val DETAILS_PAGE_URL = """a[href^="viewtopic.php?t="]"""
    }

    suspend fun parse(html: String, pageUrl: String): List<Torrent> =
        withContext(Dispatchers.Default) {
            Jsoup.parse(html, pageUrl)
                .select(LIST_ITEM)
                .mapNotNull(::parseListItem)
        }

    private fun parseListItem(listItem: Element): Torrent? {
        val detailsPageUrl = listItem.selectFirst(DETAILS_PAGE_URL)?.attr("abs:href") ?: return null

        val torrentRemoteId = detailsPageUrl.substringAfterLast('=').takeIf { it.isNotBlank() }
        val torrentId = TorrentUtils.createTorrentId(
            providerId = providerId,
            sourceId = torrentRemoteId ?: detailsPageUrl,
        )

        val torrentName = listItem.selectFirst(TORRENT_NAME)?.ownText() ?: return null
        val size = listItem.selectFirst(SIZE)?.ownText()?.let(FileSizeUtils::formatBytes)
        val seeders = listItem.selectFirst(SEEDERS)?.ownText()?.toUIntOrNull()
        val peers = listItem.selectFirst(PEERS)?.ownText()?.toUIntOrNull()
        val uploadDate = listItem.selectFirst(UPLOAD_DATE)
            ?.ownText()
            ?.toLongOrNull()
            ?.let(TorrentDateParser::epochSecondToInstant)
        val category = listItem.selectFirst(CATEGORY)
            ?.attr("href")
            ?.removePrefix("tracker.php?f=")
            ?.takeWhile { it != '&' }
            ?.let(categoryMapper::mapIdToCategory)
        val fileDownloadLink = listItem.selectFirst(FILE_DOWNLOAD_LINK)?.attr("abs:href")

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
            fileDownloadLink = fileDownloadLink,
            detailsPageUrl = detailsPageUrl,
        )
    }
}

private class NnmClubDetailsPageParser(private val categoryMapper: CategoryMapper) {
    private companion object {
        private const val TORRENT_NAME = "a.maintitle"
        private const val SIZE_LABEL = "td:containsOwn(Размер:)"
        private const val UPLOAD_DATE_LABEL = "td:containsOwn(Зарегистрирован:)"
        private const val LAST_CHECKED_LABEL = "td:containsOwn(Проверка:)"
        private const val CATEGORY = "span.nav > a.nav:nth-child(2)"
        private const val UPLOADER = "span.genmed > b"
        private const val DESCRIPTION = "div.postbody"
        private const val POSTER_IMAGE = "var.postImg"
        private const val SCREENSHOT = "a.highslide"
        private const val MAGNET_URI = """a[href^="magnet:?xt="]"""
    }

    suspend fun parse(detailsPageHtml: String): TorrentDetails? =
        withContext(Dispatchers.Default) {
            val dom = Jsoup.parse(detailsPageHtml)

            val torrentName = dom.selectFirst(TORRENT_NAME)?.ownText() ?: return@withContext null
            val magnetUri = dom.selectFirst(MAGNET_URI)?.attr("href") ?: return@withContext null
            val size = dom.selectFirst(SIZE_LABEL)
                ?.nextElementSibling()
                ?.selectFirst("span:nth-child(1)")
                ?.ownText()
                ?.trim()
            val uploadDate = dom.selectFirst(UPLOAD_DATE_LABEL)
                ?.nextElementSibling()
                ?.ownText()
                ?.trim()
                ?.dropLastWhile { !it.isWhitespace() }
                ?.trim()
                ?.let(TorrentDateParser::convertRussianMonthToEnglish)
                ?.let { TorrentDateParser.parse(date = it, format = "dd MMM yyyy") }
            val lastChecked = dom.selectFirst(LAST_CHECKED_LABEL)
                ?.nextElementSibling()
                ?.ownText()
                ?.trim()
                ?.removePrefix("Оформление проверено модератором")
                ?.trim()
                ?.dropLastWhile { !it.isWhitespace() }
                ?.trim()
                ?.let(TorrentDateParser::convertRussianMonthToEnglish)
                ?.let { TorrentDateParser.parse(date = it, format = "dd MMM yyyy") }
            val category = dom.selectFirst(CATEGORY)
                ?.attr("href")
                ?.takeLastWhile { it != '=' }
                ?.let(categoryMapper::mapIdToCategory)
            val uploader = dom.selectFirst(UPLOADER)?.ownText()
            val description = dom.selectFirst(DESCRIPTION)?.html()
            val posterImageUrl = dom.selectFirst(POSTER_IMAGE)?.attr("title")
            val screenshotUrls = dom.select(SCREENSHOT).map { it.attr("href") }

            TorrentDetails(
                infoHash = TorrentUtils.getInfoHashFromMagnetUri(magnetUri),
                name = torrentName,
                size = size,
                uploadDate = uploadDate,
                lastChecked = lastChecked,
                category = category,
                uploader = uploader,
                description = description,
                magnetUri = magnetUri,
                posterUrl = posterImageUrl,
                screenshotUrls = screenshotUrls,
            )
        }

    suspend fun extractMagnetUri(detailsPageHtml: String): String? =
        withContext(Dispatchers.Default) {
            Jsoup.parse(detailsPageHtml).selectFirst(MAGNET_URI)?.attr("href")
        }
}