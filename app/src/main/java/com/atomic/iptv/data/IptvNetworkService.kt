package com.atomic.iptv.data

import android.net.Uri
import android.util.JsonReader
import android.util.JsonToken
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.text.Normalizer
import com.atomic.iptv.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.Reader
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit


data class ParsedUrlInfo(
    val fullUrl: String,
    val host: String,
    val username: String,
    val password: String
)

data class LoadedPlaylist(
    val channels: List<LiveChannel>,
    val movies: List<MovieItem>,
    val series: List<SeriesItem>,
    val expiryFormatted: String
)

object IptvNetworkService {

    private val GROUP_REGEX = Regex("""group-title="([^"]*)"""")
    private val LOGO_REGEX = Regex("""tvg-logo="([^"]*)"""")
    private val URL_REGEX = Regex("""https?://[^\s"'<>]+""")

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun normalizeHost(rawHost: String): String {
        val trimmed = rawHost.trim().trimEnd('/')
        return if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }

    private fun getString(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", "AtomicPlayerIPTV/1.0").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}: ${resp.message}")
            return resp.body?.string() ?: ""
        }
    }

    private inline fun <T> streamReader(url: String, block: (BufferedReader) -> T): T {
        val req = Request.Builder().url(url).header("User-Agent", "AtomicPlayerIPTV/1.0").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}: ${resp.message}")
            val body = resp.body ?: throw IllegalStateException("Resposta vazia do servidor.")
            return body.charStream().buffered(64 * 1024).use(block)
        }
    }

    suspend fun loadXtreamAccount(rawHost: String, user: String, pass: String): LoadedPlaylist =
        withContext(Dispatchers.IO) {
            val host = normalizeHost(rawHost)
            val baseApi = "$host/player_api.php?username=$user&password=$pass"

            // 1. Auth & Account Info
            val authJson = JSONObject(getString(baseApi))
            val userInfo = authJson.optJSONObject("user_info")
                ?: throw IllegalStateException("Resposta inválida do servidor Xtream.")
            if (userInfo.optInt("auth", 0) != 1) {
                throw IllegalStateException("Autenticação recusada (usuário ou senha inválidos).")
            }
            val expTs = userInfo.optString("exp_date", "")
            val expiry = if (expTs.isNotBlank() && expTs != "null") {
                val ms = expTs.toLongOrNull()?.times(1000L)
                if (ms != null) SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(ms)) else "Ilimitada"
            } else "Ilimitada"

            // 2. Carrega apenas Canais Ao Vivo no login inicial (streaming JsonReader = baixo uso de RAM)
            val liveCatMap = runCatching { parseCategoryMap(getString("$baseApi&action=get_live_categories")) }
                .getOrDefault(emptyMap())
            val channels = runCatching {
                streamReader("$baseApi&action=get_live_streams") { reader ->
                    parseLiveStreamsStreaming(reader, liveCatMap, host, user, pass)
                }
            }.getOrDefault(emptyList())

            LoadedPlaylist(channels, emptyList(), emptyList(), expiry)
        }

    suspend fun loadXtreamVod(rawHost: String, user: String, pass: String): List<MovieItem> =
        withContext(Dispatchers.IO) {
            val host = normalizeHost(rawHost)
            val baseApi = "$host/player_api.php?username=$user&password=$pass"
            val vodCatMap = runCatching { parseCategoryMap(getString("$baseApi&action=get_vod_categories")) }
                .getOrDefault(emptyMap())
            streamReader("$baseApi&action=get_vod_streams") { reader ->
                parseVodStreamsStreaming(reader, vodCatMap, host, user, pass)
            }
        }

    suspend fun loadXtreamSeries(rawHost: String, user: String, pass: String): List<SeriesItem> =
        withContext(Dispatchers.IO) {
            val host = normalizeHost(rawHost)
            val baseApi = "$host/player_api.php?username=$user&password=$pass"
            val serCatMap = runCatching { parseCategoryMap(getString("$baseApi&action=get_series_categories")) }
                .getOrDefault(emptyMap())
            streamReader("$baseApi&action=get_series") { reader ->
                parseSeriesStreaming(reader, serCatMap)
            }
        }

    private fun parseLiveStreamsStreaming(
        reader: Reader,
        catMap: Map<String, String>,
        host: String,
        user: String,
        pass: String
    ): List<LiveChannel> {
        val list = ArrayList<LiveChannel>(1024)
        JsonReader(reader).use { jr ->
            jr.isLenient = true
            if (jr.peek() != JsonToken.BEGIN_ARRAY) return emptyList()
            jr.beginArray()
            var idx = 1
            while (jr.hasNext()) {
                var streamId = idx
                var num = idx
                var name = "Canal $idx"
                var catId = ""
                var icon = ""
                jr.beginObject()
                while (jr.hasNext()) {
                    when (jr.nextName()) {
                        "stream_id" -> streamId = nextIntSafe(jr, idx)
                        "num" -> num = nextIntSafe(jr, idx)
                        "name" -> name = nextStringSafe(jr, name)
                        "category_id" -> catId = nextStringSafe(jr, "")
                        "stream_icon" -> icon = nextStringSafe(jr, "")
                        else -> jr.skipValue()
                    }
                }
                jr.endObject()
                list.add(
                    LiveChannel(
                        id = streamId,
                        number = num.toString().padStart(3, '0'),
                        name = name,
                        category = catMap[catId] ?: "Geral",
                        logoUrl = icon,
                        streamUrl = "$host/live/$user/$pass/$streamId.m3u8"
                    )
                )
                idx++
            }
            jr.endArray()
        }
        return list
    }

    private fun parseVodStreamsStreaming(
        reader: Reader,
        catMap: Map<String, String>,
        host: String,
        user: String,
        pass: String
    ): List<MovieItem> {
        val list = ArrayList<MovieItem>(1024)
        JsonReader(reader).use { jr ->
            jr.isLenient = true
            if (jr.peek() != JsonToken.BEGIN_ARRAY) return emptyList()
            jr.beginArray()
            var idx = 1
            while (jr.hasNext()) {
                var streamId = idx
                var name = "Filme $idx"
                var catId = ""
                var ext = "mp4"
                var poster = ""
                var year = ""
                var rating = "0.0"
                jr.beginObject()
                while (jr.hasNext()) {
                    when (jr.nextName()) {
                        "stream_id" -> streamId = nextIntSafe(jr, idx)
                        "name" -> name = nextStringSafe(jr, name)
                        "category_id" -> catId = nextStringSafe(jr, "")
                        "container_extension" -> ext = nextStringSafe(jr, "mp4").ifBlank { "mp4" }
                        "stream_icon" -> poster = nextStringSafe(jr, "")
                        "releasedate" -> year = nextStringSafe(jr, "").take(4)
                        "rating" -> rating = nextStringSafe(jr, "0.0").ifBlank { "0.0" }
                        else -> jr.skipValue()
                    }
                }
                jr.endObject()
                list.add(
                    MovieItem(
                        id = streamId,
                        title = name,
                        genre = catMap[catId] ?: "VOD",
                        year = year,
                        duration = "",
                        rating = rating,
                        posterUrl = poster,
                        backdropUrl = poster,
                        synopsis = "Toque para carregar sinopse e detalhes do servidor...",
                        director = "",
                        cast = "",
                        streamUrl = "$host/movie/$user/$pass/$streamId.$ext",
                        containerExtension = ext
                    )
                )
                idx++
            }
            jr.endArray()
        }
        return list
    }

    private fun parseSeriesStreaming(
        reader: Reader,
        catMap: Map<String, String>
    ): List<SeriesItem> {
        val list = ArrayList<SeriesItem>(512)
        JsonReader(reader).use { jr ->
            jr.isLenient = true
            if (jr.peek() != JsonToken.BEGIN_ARRAY) return emptyList()
            jr.beginArray()
            var idx = 1
            while (jr.hasNext()) {
                var sid = idx
                var name = "Série $idx"
                var catId = ""
                var year = ""
                var rating = "0.0"
                var cover = ""
                var plot = "Selecione para carregar temporadas e episódios."
                jr.beginObject()
                while (jr.hasNext()) {
                    when (jr.nextName()) {
                        "series_id" -> sid = nextIntSafe(jr, idx)
                        "name" -> name = nextStringSafe(jr, name)
                        "category_id" -> catId = nextStringSafe(jr, "")
                        "releaseDate" -> year = nextStringSafe(jr, "").take(4)
                        "rating" -> rating = nextStringSafe(jr, "0.0").ifBlank { "0.0" }
                        "cover" -> cover = nextStringSafe(jr, "")
                        "plot" -> plot = nextStringSafe(jr, plot)
                        else -> jr.skipValue()
                    }
                }
                jr.endObject()
                list.add(
                    SeriesItem(
                        id = sid,
                        title = name,
                        genre = catMap[catId] ?: "Séries",
                        year = year,
                        rating = rating,
                        posterUrl = cover,
                        synopsis = plot
                    )
                )
                idx++
            }
            jr.endArray()
        }
        return list
    }

    private fun nextStringSafe(jr: JsonReader, fallback: String): String {
        return when (jr.peek()) {
            JsonToken.NULL -> {
                jr.nextNull()
                fallback
            }
            JsonToken.STRING -> jr.nextString() ?: fallback
            JsonToken.NUMBER -> jr.nextString() ?: fallback
            JsonToken.BOOLEAN -> jr.nextBoolean().toString()
            else -> {
                jr.skipValue()
                fallback
            }
        }
    }

    private fun nextIntSafe(jr: JsonReader, fallback: Int): Int {
        return when (jr.peek()) {
            JsonToken.NULL -> {
                jr.nextNull()
                fallback
            }
            JsonToken.NUMBER -> runCatching { jr.nextInt() }.getOrDefault(fallback)
            JsonToken.STRING -> jr.nextString()?.toIntOrNull() ?: fallback
            else -> {
                jr.skipValue()
                fallback
            }
        }
    }

    suspend fun fetchXtreamMovieDetails(rawHost: String, user: String, pass: String, movie: MovieItem): MovieItem =
        withContext(Dispatchers.IO) {
            val host = normalizeHost(rawHost)
            val url = "$host/player_api.php?username=$user&password=$pass&action=get_vod_info&vod_id=${movie.id}"
            val root = JSONObject(getString(url))
            val info = root.optJSONObject("info") ?: return@withContext movie
            val backdrops = info.optJSONArray("backdrop_path")
            val backdrop = if (backdrops != null && backdrops.length() > 0) backdrops.optString(0) else movie.backdropUrl
            movie.copy(
                synopsis = info.optString("plot", movie.synopsis).ifBlank { "Sinopse não informada pelo servidor." },
                director = info.optString("director", "Não informado"),
                cast = info.optString("cast", "Não informado"),
                duration = info.optString("duration", movie.duration),
                genre = info.optString("genre", movie.genre).ifBlank { movie.genre },
                year = info.optString("releasedate", movie.year).take(4),
                backdropUrl = backdrop.ifBlank { movie.posterUrl }
            )
        }

    suspend fun fetchXtreamSeriesDetails(rawHost: String, user: String, pass: String, seriesItem: SeriesItem): SeriesItem =
        withContext(Dispatchers.IO) {
            val host = normalizeHost(rawHost)
            val url = "$host/player_api.php?username=$user&password=$pass&action=get_series_info&series_id=${seriesItem.id}"
            val root = JSONObject(getString(url))
            val info = root.optJSONObject("info")
            val episodesObj = root.optJSONObject("episodes") ?: JSONObject()
            val seasonsMap = linkedMapOf<Int, List<EpisodeItem>>()

            val keys = episodesObj.keys()
            while (keys.hasNext()) {
                val seasonKey = keys.next()
                val seasonNum = seasonKey.toIntOrNull() ?: continue
                val arr = episodesObj.optJSONArray(seasonKey) ?: continue
                val eps = mutableListOf<EpisodeItem>()
                for (i in 0 until arr.length()) {
                    val epObj = arr.getJSONObject(i)
                    val epId = epObj.optString("id", "")
                    val ext = epObj.optString("container_extension", "mp4").ifBlank { "mp4" }
                    val epInfo = epObj.optJSONObject("info")
                    eps.add(
                        EpisodeItem(
                            id = epId,
                            number = epObj.optString("episode_num", "${i + 1}").padStart(2, '0'),
                            title = epObj.optString("title", "Episódio ${i + 1}"),
                            duration = epInfo?.optString("duration", "") ?: "",
                            streamUrl = "$host/series/$user/$pass/$epId.$ext"
                        )
                    )
                }
                seasonsMap[seasonNum] = eps
            }

            seriesItem.copy(
                synopsis = info?.optString("plot", seriesItem.synopsis)?.ifBlank { seriesItem.synopsis } ?: seriesItem.synopsis,
                seasons = seasonsMap.toSortedMap()
            )
        }

    suspend fun fetchXtreamShortEpg(rawHost: String, user: String, pass: String, streamId: Int): Pair<String, String> =
        withContext(Dispatchers.IO) {
            val host = normalizeHost(rawHost)
            val url = "$host/player_api.php?username=$user&password=$pass&action=get_short_epg&stream_id=$streamId&limit=2"
            val root = JSONObject(getString(url))
            val listings = root.optJSONArray("epg_listings") ?: return@withContext ("Ao Vivo" to "")
            val now = if (listings.length() > 0) decodeBase64OrPlain(listings.getJSONObject(0).optString("title", "Ao Vivo")) else "Ao Vivo"
            val next = if (listings.length() > 1) decodeBase64OrPlain(listings.getJSONObject(1).optString("title", "")) else ""
            now to next
        }

    suspend fun fetchXtreamEpgList(rawHost: String, user: String, pass: String, streamId: Int): List<EpgProgramItem> =
        withContext(Dispatchers.IO) {
            val host = normalizeHost(rawHost)
            val shortUrl = "$host/player_api.php?username=$user&password=$pass&action=get_short_epg&stream_id=$streamId&limit=30"
            var listings = runCatching { JSONObject(getString(shortUrl)).optJSONArray("epg_listings") }.getOrNull()
            if (listings == null || listings.length() == 0) {
                val fullUrl = "$host/player_api.php?username=$user&password=$pass&action=get_simple_data_table&stream_id=$streamId"
                listings = runCatching { JSONObject(getString(fullUrl)).optJSONArray("epg_listings") }.getOrNull()
            }
            if (listings == null || listings.length() == 0) return@withContext emptyList()

            val dtFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val hmFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            val nowMs = System.currentTimeMillis()
            val result = mutableListOf<EpgProgramItem>()

            for (i in 0 until listings.length()) {
                val o = listings.optJSONObject(i) ?: continue
                val title = decodeBase64OrPlain(o.optString("title", "")).ifBlank { "Programa sem título" }
                val desc = decodeBase64OrPlain(o.optString("description", ""))

                val startTs = o.optString("start_timestamp", "").toLongOrNull()?.times(1000L)
                    ?: runCatching { dtFmt.parse(o.optString("start", ""))?.time }.getOrNull()
                    ?: 0L
                val endTs = o.optString("stop_timestamp", "").toLongOrNull()?.times(1000L)
                    ?: runCatching { dtFmt.parse(o.optString("end", ""))?.time }.getOrNull()
                    ?: 0L

                if (endTs > 0L && endTs < nowMs - 30 * 60_000L) continue

                val startLabel = if (startTs > 0L) hmFmt.format(Date(startTs)) else o.optString("start", "").takeLast(8).take(5)
                val endLabel = if (endTs > 0L) hmFmt.format(Date(endTs)) else o.optString("end", "").takeLast(8).take(5)
                val id = o.optString("id", "").ifBlank { "${streamId}_${startTs}_$i" }

                result.add(
                    EpgProgramItem(
                        id = id,
                        channelId = streamId,
                        title = title,
                        description = desc,
                        startTimeLabel = startLabel.ifBlank { "--:--" },
                        endTimeLabel = endLabel,
                        startEpochMs = startTs,
                        endEpochMs = endTs
                    )
                )
            }
            result.sortedBy { it.startEpochMs }
        }

    suspend fun loadM3uFromUrl(url: String): LoadedPlaylist =
        withContext(Dispatchers.IO) {
            streamReader(url.trim()) { reader ->
                parseM3uReader(reader)
            }
        }

    fun parseM3uText(content: String): LoadedPlaylist {
        return BufferedReader(StringReader(content)).use { reader ->
            parseM3uReader(reader)
        }
    }

    private val SERIES_EP_REGEX_1 = Regex("""(?i)[\s._-]*\b(?:S|T)(\d{1,2})[\s._-]*(?:E|EP|X)(\d{1,3})\b.*$""")
    private val SERIES_EP_REGEX_2 = Regex("""(?i)[\s._-]*\b(\d{1,2})x(\d{1,3})\b.*$""")
    private val SERIES_EP_REGEX_3 = Regex("""(?i)[\s._-]*\b(?:EP|EPIS[OÓ]DIO)[\s._-]*(\d{1,3})\b.*$""")

    private fun extractSeriesSeasonEpisode(rawTitle: String): Triple<String, Int, Int> {
        val t = rawTitle.trim()
        SERIES_EP_REGEX_1.find(t)?.let { m ->
            val s = m.groupValues[1].toIntOrNull() ?: 1
            val e = m.groupValues[2].toIntOrNull() ?: 1
            val clean = t.substring(0, m.range.first).trim(' ', '-', '_', '.', '|')
            return Triple(clean.ifBlank { t }, s.coerceAtLeast(1), e.coerceAtLeast(1))
        }
        SERIES_EP_REGEX_2.find(t)?.let { m ->
            val s = m.groupValues[1].toIntOrNull() ?: 1
            val e = m.groupValues[2].toIntOrNull() ?: 1
            val clean = t.substring(0, m.range.first).trim(' ', '-', '_', '.', '|')
            return Triple(clean.ifBlank { t }, s.coerceAtLeast(1), e.coerceAtLeast(1))
        }
        SERIES_EP_REGEX_3.find(t)?.let { m ->
            val e = m.groupValues[1].toIntOrNull() ?: 1
            val clean = t.substring(0, m.range.first).trim(' ', '-', '_', '.', '|')
            return Triple(clean.ifBlank { t }, 1, e.coerceAtLeast(1))
        }
        return Triple(t, 1, 1)
    }

    private fun parseM3uReader(reader: BufferedReader): LoadedPlaylist {
        val channels = ArrayList<LiveChannel>(512)
        val movies = ArrayList<MovieItem>(256)
        val seriesMap = LinkedHashMap<String, MutableMap<Int, MutableList<EpisodeItem>>>()
        val seriesMeta = HashMap<String, Triple<Int, String, String>>() // key -> (id, genre, poster)
        val seriesDisplayTitle = HashMap<String, String>()

        var pendingName = ""
        var pendingGroup = "Geral"
        var pendingLogo = ""
        var idx = 1

        while (true) {
            val raw = reader.readLine() ?: break
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                pendingGroup = GROUP_REGEX.find(line)?.groupValues?.getOrNull(1)?.ifBlank { "Geral" } ?: "Geral"
                pendingLogo = LOGO_REGEX.find(line)?.groupValues?.getOrNull(1) ?: ""
                pendingName = line.substringAfterLast(",", "Item $idx").trim()
            } else if (line.startsWith("http://", true) || line.startsWith("https://", true)) {
                val cleanUrl = line.substringBefore("|").trim()
                val urlPathLower = cleanUrl.substringBefore("?").lowercase(Locale.ROOT)
                val hasVodVideoExt = urlPathLower.endsWith(".mp4") ||
                    urlPathLower.endsWith(".mkv") ||
                    urlPathLower.endsWith(".avi") ||
                    urlPathLower.endsWith(".mov") ||
                    urlPathLower.endsWith(".m4v") ||
                    urlPathLower.endsWith(".wmv") ||
                    urlPathLower.endsWith(".flv")

                val isExplicitLiveUrl = urlPathLower.contains("/live/")
                val isExplicitSeriesUrl = urlPathLower.contains("/series/")
                val isExplicitMovieUrl = urlPathLower.contains("/movie/") || urlPathLower.contains("/vod/")

                val groupLower = pendingGroup.lowercase(Locale.ROOT)
                val nameLower = pendingName.lowercase(Locale.ROOT)
                val hasLiveGroupOrNameHint = groupLower.contains("canal") ||
                    groupLower.contains("canais") ||
                    groupLower.contains("ao vivo") ||
                    groupLower.contains("live") ||
                    groupLower.contains("24h") ||
                    groupLower.contains("24 h") ||
                    groupLower.contains("24 horas") ||
                    nameLower.contains("24h") ||
                    nameLower.contains("24 horas") ||
                    ((groupLower.contains("filme") && (groupLower.contains("série") || groupLower.contains("serie"))))

                val hasEpisodeTag = SERIES_EP_REGEX_1.containsMatchIn(pendingName) ||
                    SERIES_EP_REGEX_2.containsMatchIn(pendingName)

                val isSeries = !isExplicitLiveUrl && (
                    isExplicitSeriesUrl ||
                    (hasVodVideoExt && hasEpisodeTag) ||
                    (!hasLiveGroupOrNameHint && !isExplicitMovieUrl && (
                        hasEpisodeTag ||
                        groupLower.contains("série") ||
                        groupLower.contains("serie")
                    ))
                )

                val isMovie = !isExplicitLiveUrl && !isSeries && (
                    isExplicitMovieUrl ||
                    hasVodVideoExt ||
                    (!hasLiveGroupOrNameHint && (
                        groupLower.contains("vod") ||
                        groupLower.contains("filme")
                    ))
                )

                when {
                    isMovie -> {
                        movies.add(
                            MovieItem(
                                id = idx,
                                title = pendingName.ifBlank { "Filme $idx" },
                                genre = pendingGroup,
                                year = "",
                                duration = "",
                                rating = "HD",
                                posterUrl = pendingLogo,
                                backdropUrl = pendingLogo,
                                synopsis = "Filme carregado da lista M3U.",
                                director = "-",
                                cast = "-",
                                streamUrl = cleanUrl
                            )
                        )
                    }
                    isSeries -> {
                        val rawTitle = pendingName.ifBlank { "Série $idx" }
                        val (baseTitle, seasonNum, epNum) = extractSeriesSeasonEpisode(rawTitle)
                        val key = baseTitle.lowercase(Locale.ROOT)
                        if (!seriesMap.containsKey(key)) {
                            seriesMap[key] = sortedMapOf()
                            seriesMeta[key] = Triple(idx, pendingGroup, pendingLogo)
                            seriesDisplayTitle[key] = baseTitle
                        } else if (seriesMeta[key]?.third.isNullOrBlank() && pendingLogo.isNotBlank()) {
                            val old = seriesMeta[key]!!
                            seriesMeta[key] = old.copy(third = pendingLogo)
                        }
                        val seasons = seriesMap[key]!!
                        val epList = seasons.getOrPut(seasonNum) { mutableListOf() }
                        epList.add(
                            EpisodeItem(
                                id = "$idx",
                                number = epNum.toString().padStart(2, '0'),
                                title = rawTitle,
                                duration = "",
                                streamUrl = cleanUrl
                            )
                        )
                    }
                    else -> {
                        channels.add(
                            LiveChannel(
                                id = idx,
                                number = idx.toString().padStart(3, '0'),
                                name = pendingName.ifBlank { "Canal $idx" },
                                category = pendingGroup,
                                logoUrl = pendingLogo,
                                streamUrl = cleanUrl
                            )
                        )
                    }
                }
                pendingName = ""
                pendingGroup = "Geral"
                pendingLogo = ""
                idx++
            }
        }

        val series = seriesMap.entries.map { (key, seasons) ->
            val (sid, genre, poster) = seriesMeta[key]!!
            val sortedSeasons = seasons.mapValues { (_, eps) ->
                eps.sortedBy { it.number.toIntOrNull() ?: 0 }
            }.toSortedMap()
            SeriesItem(
                id = sid,
                title = seriesDisplayTitle[key] ?: "Série $sid",
                genre = genre,
                year = "",
                rating = "HD",
                posterUrl = poster,
                synopsis = "${sortedSeasons.size} temporada(s) disponível(is) na lista.",
                seasons = sortedSeasons
            )
        }

        return LoadedPlaylist(channels, movies, series, "Lista M3U")
    }


    fun parseIptvUrlMetadata(rawUrl: String): ParsedUrlInfo {
        val clean = rawUrl.trim()
        return try {
            val uri = Uri.parse(clean)
            val scheme = uri.scheme ?: "http"
            val authority = uri.authority ?: ""
            val host = if (authority.isNotBlank()) "$scheme://$authority" else clean
            val user = uri.getQueryParameter("username")
                ?: uri.getQueryParameter("user")
                ?: ""
            val pass = uri.getQueryParameter("password")
                ?: uri.getQueryParameter("pass")
                ?: ""
            ParsedUrlInfo(clean, host, user, pass)
        } catch (_: Exception) {
            ParsedUrlInfo(clean, clean, "", "")
        }
    }

    suspend fun fetchXtreamValidity(rawHost: String, user: String, pass: String): String =
        withContext(Dispatchers.IO) {
            if (user.isBlank() || pass.isBlank()) return@withContext "Sem expiração"
            val host = normalizeHost(rawHost)
            val url = "$host/player_api.php?username=${Uri.encode(user)}&password=${Uri.encode(pass)}"
            val authJson = JSONObject(getString(url))
            val userInfo = authJson.optJSONObject("user_info")
                ?: return@withContext "Servidor inválido"
            if (userInfo.optInt("auth", 0) != 1) {
                return@withContext "Credenciais inválidas"
            }
            val status = userInfo.optString("status", "Active")
            val expTs = userInfo.optString("exp_date", "")
            val dateStr = if (expTs.isNotBlank() && expTs != "null") {
                val ms = expTs.toLongOrNull()?.times(1000L)
                if (ms != null) SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(ms)) else "Ilimitada"
            } else {
                "Ilimitada"
            }
            if (status.equals("Expired", ignoreCase = true)) "Expirada ($dateStr)" else dateStr
        }

    fun extractUrlsFromTxt(content: String): List<String> {
        return URL_REGEX.findAll(content).map { it.value.trim() }.distinct().toList()
    }

    suspend fun runRealSpeedTest(): Triple<Double, Int, Int> = withContext(Dispatchers.IO) {
        val pings = mutableListOf<Int>()
        repeat(4) {
            val start = System.nanoTime()
            val req = Request.Builder().url("https://www.google.com/generate_204").build()
            client.newCall(req).execute().use { it.close() }
            pings.add(((System.nanoTime() - start) / 1_000_000L).toInt().coerceAtLeast(1))
        }
        val avgPing = pings.average().toInt()
        val jitter = (pings.maxOrNull()!! - pings.minOrNull()!!).coerceAtLeast(1)

        val dlStart = System.nanoTime()
        var totalBytes = 0L
        val dlReq = Request.Builder().url("https://speed.cloudflare.com/__down?bytes=5000000").build()
        client.newCall(dlReq).execute().use { resp ->
            val stream = resp.body?.byteStream() ?: throw IllegalStateException("Falha no teste de download.")
            val buf = ByteArray(16384)
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                totalBytes += read
            }
        }
        val elapsedSec = ((System.nanoTime() - dlStart) / 1_000_000_000.0).coerceAtLeast(0.05)
        val mbps = (totalBytes * 8.0) / (elapsedSec * 1_000_000.0)
        Triple(mbps, avgPing, jitter)
    }

    private fun parseCategoryMap(rawJson: String): Map<String, String> {
        if (rawJson.isBlank() || !rawJson.trimStart().startsWith("[")) return emptyMap()
        val arr = JSONArray(rawJson)
        val map = HashMap<String, String>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            map[obj.optString("category_id")] = obj.optString("category_name", "Geral")
        }
        return map
    }

    private fun decodeBase64OrPlain(value: String): String {
        if (value.isBlank()) return ""
        return try {
            val decoded = android.util.Base64.decode(value, android.util.Base64.DEFAULT)
            String(decoded, Charsets.UTF_8).ifBlank { value }
        } catch (_: Exception) {
            value
        }
    }

    // --- Sinopses: prioriza 100% o servidor IPTV; usa TMDB apenas se o usuário configurar API Key (sem alterar capas) ---

    private val TITLE_TAG_REGEX = Regex("""\[[^\]]*\]|\([^)]*\)""")
    private val TITLE_YEAR_REGEX = Regex("""\b(19\d{2}|20\d{2})\b""")
    private val TITLE_QUALITY_REGEX = Regex("""(?i)\b(4K|UHD|FHD|HD|SD|DUB|LEG|DUAL|H265|HEVC|HDR|CAM|TS|PT-BR|PTBR|NACIONAL|DUBLADO|LEGENDADO)\b""")

    private fun normalizeTitleForMatch(raw: String): String {
        val nfd = Normalizer.normalize(raw, Normalizer.Form.NFD)
        val noAccents = Regex("""\p{InCombiningDiacriticalMarks}+""").replace(nfd, "")
        return noAccents.lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun extractTitleAndYear(raw: String, existingYear: String): Pair<String, String> {
        var t = raw.substringAfter("|", raw)
        val yearInTitle = TITLE_YEAR_REGEX.findAll(t).lastOrNull()?.value ?: ""
        t = TITLE_TAG_REGEX.replace(t, " ")
        t = TITLE_QUALITY_REGEX.replace(t, " ")
        if (yearInTitle.isNotBlank()) {
            t = t.replace(yearInTitle, " ")
        }
        val clean = t.replace(Regex("""\s+"""), " ").trim(' ', '-', '_', '.', ':', '|')
        val finalYear = existingYear.take(4).ifBlank { yearInTitle }
        return clean to finalYear
    }

    private fun scoreTitleMatch(
        queryTitle: String,
        queryYear: String,
        candidateTitle: String,
        candidateYear: String
    ): Int {
        val qNorm = normalizeTitleForMatch(queryTitle)
        val cNorm = normalizeTitleForMatch(candidateTitle)
        if (qNorm.isBlank() || cNorm.isBlank()) return 0

        var score = 0
        if (qNorm == cNorm) {
            score = 100
        } else {
            val qTokens = qNorm.split(" ").filter { it.isNotBlank() }.toSet()
            val cTokens = cNorm.split(" ").filter { it.isNotBlank() }.toSet()
            if (qTokens.isEmpty() || cTokens.isEmpty()) return 0
            val inter = qTokens.intersect(cTokens).size
            val union = qTokens.union(cTokens).size
            val jaccard = (inter.toFloat() / union.toFloat())
            val containment = (inter.toFloat() / qTokens.size.toFloat())
            if (containment < 0.8f) return 0
            score = ((jaccard * 75f) + (containment * 25f)).toInt()
        }

        if (queryYear.length == 4 && candidateYear.length == 4) {
            val qy = queryYear.toIntOrNull()
            val cy = candidateYear.toIntOrNull()
            if (qy != null && cy != null) {
                val diff = kotlin.math.abs(qy - cy)
                score += when {
                    diff == 0 -> 35
                    diff == 1 -> 15
                    else -> -55
                }
            }
        }
        return score
    }

    suspend fun fetchMovieSynopsisFallback(movie: MovieItem, tmdbApiKey: String = ""): MovieItem =
        withContext(Dispatchers.IO) {
            // Sem chave TMDB configurada, mantém exclusivamente os dados e a capa do servidor IPTV
            if (tmdbApiKey.isBlank()) return@withContext movie
            val (cleanTitle, queryYear) = extractTitleAndYear(movie.title, movie.year)
            if (cleanTitle.isBlank()) return@withContext movie

            var synopsis = movie.synopsis
            var year = movie.year.ifBlank { queryYear }
            var rating = movie.rating

            runCatching {
                val yParam = if (queryYear.length == 4) "&year=$queryYear" else ""
                val tmdbUrl = "https://api.themoviedb.org/3/search/movie?api_key=${Uri.encode(tmdbApiKey.trim())}&language=pt-BR&query=${Uri.encode(cleanTitle)}$yParam"
                val results = JSONObject(getString(tmdbUrl)).optJSONArray("results")
                if (results != null && results.length() > 0) {
                    var bestItem: JSONObject? = null
                    var bestScore = 0
                    for (i in 0 until results.length().coerceAtMost(8)) {
                        val item = results.getJSONObject(i)
                        val cTitle = item.optString("title", item.optString("original_title", ""))
                        val cYear = item.optString("release_date", "").take(4)
                        val sc = scoreTitleMatch(cleanTitle, queryYear, cTitle, cYear)
                        if (sc > bestScore) {
                            bestScore = sc
                            bestItem = item
                        }
                    }
                    val chosen = bestItem
                    if (chosen != null && bestScore >= 75) {
                        val ov = chosen.optString("overview", "").trim()
                        if (ov.isNotBlank()) synopsis = ov
                        val rel = chosen.optString("release_date", "").take(4)
                        if (year.isBlank() && rel.isNotBlank()) year = rel
                        val vote = chosen.optDouble("vote_average", 0.0)
                        if (vote > 0.0 && (rating.isBlank() || rating.equals("HD", true))) {
                            rating = String.format(Locale.US, "%.1f", vote)
                        }
                    }
                }
            }

            movie.copy(
                synopsis = synopsis,
                year = year,
                rating = rating
            )
        }

    suspend fun fetchSeriesSynopsisFallback(series: SeriesItem, tmdbApiKey: String = ""): SeriesItem =
        withContext(Dispatchers.IO) {
            // Sem chave TMDB configurada, mantém exclusivamente os dados e a capa do servidor IPTV
            if (tmdbApiKey.isBlank()) return@withContext series
            val (cleanTitle, queryYear) = extractTitleAndYear(series.title, series.year)
            if (cleanTitle.isBlank()) return@withContext series

            var synopsis = series.synopsis
            var year = series.year.ifBlank { queryYear }
            var rating = series.rating

            runCatching {
                val tmdbUrl = "https://api.themoviedb.org/3/search/tv?api_key=${Uri.encode(tmdbApiKey.trim())}&language=pt-BR&query=${Uri.encode(cleanTitle)}"
                val results = JSONObject(getString(tmdbUrl)).optJSONArray("results")
                if (results != null && results.length() > 0) {
                    var bestItem: JSONObject? = null
                    var bestScore = 0
                    for (i in 0 until results.length().coerceAtMost(8)) {
                        val item = results.getJSONObject(i)
                        val cTitle = item.optString("name", item.optString("original_name", ""))
                        val cYear = item.optString("first_air_date", "").take(4)
                        val sc = scoreTitleMatch(cleanTitle, queryYear, cTitle, cYear)
                        if (sc > bestScore) {
                            bestScore = sc
                            bestItem = item
                        }
                    }
                    val chosen = bestItem
                    if (chosen != null && bestScore >= 75) {
                        val ov = chosen.optString("overview", "").trim()
                        if (ov.isNotBlank()) synopsis = ov
                        val rel = chosen.optString("first_air_date", "").take(4)
                        if (year.isBlank() && rel.isNotBlank()) year = rel
                        val vote = chosen.optDouble("vote_average", 0.0)
                        if (vote > 0.0 && (rating.isBlank() || rating.equals("HD", true))) {
                            rating = String.format(Locale.US, "%.1f", vote)
                        }
                    }
                }
            }

            series.copy(
                synopsis = synopsis,
                year = year,
                rating = rating
            )
        }

    // --- API Externa de EPG (XMLTV do Servidor + Fontes Públicas Brasileiras em Cache) ---

    private val DEFAULT_EPG_URLS = listOf(
        "https://raw.githubusercontent.com/limaalef/BrazilTVEPG/refs/heads/main/epg.xml",
        "https://raw.githubusercontent.com/limaalef/BrazilTVEPG/refs/heads/main/vivoplay.xml",
        "https://raw.githubusercontent.com/limaalef/BrazilTVEPG/refs/heads/main/claro.xml",
        "https://raw.githubusercontent.com/JulioCesarXY/EPG-Plex-Brazil/refs/heads/main/plex_epg_brasil.xml"
    )

    private data class CachedXmltvGuide(
        val loadedAtMs: Long,
        val channelNamesToIds: Map<String, List<String>>,
        val programmesByChannelId: Map<String, List<EpgProgramItem>>
    )

    private val xmltvCacheByUrl = java.util.concurrent.ConcurrentHashMap<String, CachedXmltvGuide>()

    private fun normalizeChannelMatchKey(raw: String): String {
        val noNum = raw.replace(Regex("""^\d{1,4}\s*[•\-|:]\s*"""), "")
        val nfd = Normalizer.normalize(noNum, Normalizer.Form.NFD)
        val noAccents = Regex("""\p{InCombiningDiacriticalMarks}+""").replace(nfd, "")
        return noAccents.lowercase(Locale.ROOT)
            .replace(Regex("""\[[^\]]*\]|\([^)]*\)"""), " ")
            .replace(Regex("""\b(fhd|uhd|hd|sd|4k|h265|hevc|br|brasil|pt|ao vivo|24h|tv|canal|sp|rj|mg|rs|ba|df|pr|ce|pe|alternativo|backup)\b"""), " ")
            .replace(Regex("""[^a-z0-9]"""), "")
            .trim()
    }

    private fun parseXmltvTimestamp(raw: String): Long {
        val clean = raw.trim()
        if (clean.length < 14) return 0L
        return runCatching {
            val fmt = if (clean.length >= 19) {
                SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
            } else {
                SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
            }
            fmt.parse(clean)?.time ?: 0L
        }.getOrDefault(0L)
    }

    private fun loadAndCacheXmltvUrl(url: String): CachedXmltvGuide? {
        val nowMs = System.currentTimeMillis()
        val existing = xmltvCacheByUrl[url]
        if (existing != null && (nowMs - existing.loadedAtMs) < 2 * 3600_000L) {
            return existing
        }
        val hmFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val parsed = runCatching {
            val req = Request.Builder().url(url).header("User-Agent", "AtomicPlayerIPTV/1.0").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val stream = resp.body?.byteStream() ?: return@use null
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                parser.setInput(stream, "UTF-8")

                val namesMap = HashMap<String, MutableList<String>>(512)
                val progsMap = HashMap<String, MutableList<EpgProgramItem>>(512)

                var currentChannelId = ""
                var progChannel = ""
                var progStart = 0L
                var progStop = 0L
                var progTitle = ""
                var progDesc = ""
                var inChannel = false
                var inProgramme = false
                var currentTag = ""

                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            currentTag = parser.name ?: ""
                            when (currentTag) {
                                "channel" -> {
                                    inChannel = true
                                    currentChannelId = parser.getAttributeValue(null, "id") ?: ""
                                    if (currentChannelId.isNotBlank()) {
                                        val normId = normalizeChannelMatchKey(currentChannelId.substringBefore("."))
                                        if (normId.isNotBlank()) {
                                            namesMap.getOrPut(normId) { mutableListOf() }.add(currentChannelId)
                                        }
                                    }
                                }
                                "programme" -> {
                                    inProgramme = true
                                    progChannel = parser.getAttributeValue(null, "channel") ?: ""
                                    progStart = parseXmltvTimestamp(parser.getAttributeValue(null, "start") ?: "")
                                    progStop = parseXmltvTimestamp(parser.getAttributeValue(null, "stop") ?: "")
                                    progTitle = ""
                                    progDesc = ""
                                }
                            }
                        }
                        XmlPullParser.TEXT -> {
                            val txt = parser.text ?: ""
                            if (txt.isNotBlank()) {
                                if (inChannel && currentTag == "display-name" && currentChannelId.isNotBlank()) {
                                    val norm = normalizeChannelMatchKey(txt)
                                    if (norm.isNotBlank()) {
                                        namesMap.getOrPut(norm) { mutableListOf() }.add(currentChannelId)
                                    }
                                } else if (inProgramme) {
                                    when (currentTag) {
                                        "title" -> progTitle += txt
                                        "desc" -> progDesc += txt
                                    }
                                }
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            when (parser.name) {
                                "channel" -> {
                                    inChannel = false
                                    currentChannelId = ""
                                }
                                "programme" -> {
                                    if (inProgramme && progChannel.isNotBlank() && progTitle.isNotBlank() &&
                                        (progStop == 0L || progStop >= nowMs - 30 * 60_000L)
                                    ) {
                                        val startLbl = if (progStart > 0L) hmFmt.format(Date(progStart)) else "--:--"
                                        val endLbl = if (progStop > 0L) hmFmt.format(Date(progStop)) else ""
                                        val list = progsMap.getOrPut(progChannel) { mutableListOf() }
                                        if (list.size < 40) {
                                            list.add(
                                                EpgProgramItem(
                                                    id = "${progChannel}_${progStart}_${list.size}",
                                                    channelId = 0,
                                                    title = progTitle.trim(),
                                                    description = progDesc.trim(),
                                                    startTimeLabel = startLbl,
                                                    endTimeLabel = endLbl,
                                                    startEpochMs = progStart,
                                                    endEpochMs = progStop
                                                )
                                            )
                                        }
                                    }
                                    inProgramme = false
                                }
                            }
                            currentTag = ""
                        }
                    }
                    event = parser.next()
                }
                if (progsMap.isEmpty()) null
                else CachedXmltvGuide(nowMs, namesMap, progsMap)
            }
        }.getOrNull()
        if (parsed != null) {
            xmltvCacheByUrl[url] = parsed
        }
        return parsed
    }

    suspend fun fetchExternalXmltvEpgForChannel(
        channelId: Int,
        channelName: String,
        customEpgUrl: String = "",
        serverXmltvUrl: String = ""
    ): List<EpgProgramItem> = withContext(Dispatchers.IO) {
        val key = normalizeChannelMatchKey(channelName)
        if (key.isBlank()) return@withContext emptyList()

        val urls = buildList {
            if (customEpgUrl.isNotBlank()) add(customEpgUrl.trim())
            if (serverXmltvUrl.isNotBlank()) add(serverXmltvUrl.trim())
            addAll(DEFAULT_EPG_URLS)
        }.distinct()

        for (url in urls) {
            val guide = loadAndCacheXmltvUrl(url) ?: continue
            val exactIds = guide.channelNamesToIds[key]
            val matchedIds = exactIds ?: guide.channelNamesToIds.entries
                .firstOrNull { (k, _) -> k.length >= 4 && (key == k || key.contains(k) || k.contains(key)) }
                ?.value
                ?: continue

            val programs = matchedIds.firstNotNullOfOrNull { cid ->
                guide.programmesByChannelId[cid]?.takeIf { it.isNotEmpty() }
            }
            if (!programs.isNullOrEmpty()) {
                return@withContext programs.map { it.copy(channelId = channelId) }.sortedBy { it.startEpochMs }
            }
        }
        emptyList()
    }
}
