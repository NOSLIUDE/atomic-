package com.atomic.iptv.model

enum class AccountType(val label: String) {
    XTREAM("XTREAM"),
    M3U_URL("M3U URL"),
    M3U_FILE("M3U FILE"),
    M3U_TXT("M3U TXT")
}

data class IptvAccount(
    val id: Long,
    val name: String,
    val type: AccountType,
    val serverUrl: String,
    val username: String = "",
    val password: String = "",
    val validity: String = "Sem expiração",
    val localContent: String = ""
)

data class LiveChannel(
    val id: Int,
    val number: String,
    val name: String,
    val category: String,
    val logoUrl: String = "",
    val streamUrl: String,
    val epgNow: String = "Transmissão Ao Vivo",
    val epgNext: String = "",
    val isFavorite: Boolean = false
)

data class MovieItem(
    val id: Int,
    val title: String,
    val genre: String,
    val year: String,
    val duration: String,
    val rating: String,
    val posterUrl: String,
    val backdropUrl: String,
    val synopsis: String,
    val director: String,
    val cast: String,
    val streamUrl: String,
    val containerExtension: String = "mp4"
)

data class EpisodeItem(
    val id: String,
    val number: String,
    val title: String,
    val duration: String,
    val streamUrl: String
)

data class SeriesItem(
    val id: Int,
    val title: String,
    val genre: String,
    val year: String,
    val rating: String,
    val posterUrl: String,
    val synopsis: String,
    val seasons: Map<Int, List<EpisodeItem>> = emptyMap()
)

data class PlayerSettings(
    val decoder: String = "Hardware (MediaCodec)",
    val bufferMs: Int = 3000,
    val aspectMode: Int = 0, // 0=FIT, 3=FILL, 4=ZOOM
    val autoSyncOnLaunch: Boolean = true,
    val lastSyncLabel: String = "Nunca sincronizado",
    val epgFallbackUrl: String = "",
    val tmdbApiKey: String = ""
)

data class EpgProgramItem(
    val id: String,
    val channelId: Int,
    val title: String,
    val description: String = "",
    val startTimeLabel: String,
    val endTimeLabel: String,
    val startEpochMs: Long,
    val endEpochMs: Long
) {
    val timeRangeLabel: String
        get() = if (endTimeLabel.isNotBlank()) "$startTimeLabel - $endTimeLabel" else startTimeLabel
}

data class ScheduledProgram(
    val id: String,
    val channelId: Int,
    val channelName: String,
    val channelStreamUrl: String,
    val programTitle: String,
    val timeLabel: String,
    val triggerAtMs: Long
)
