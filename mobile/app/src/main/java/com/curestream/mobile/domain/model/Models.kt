package com.curestream.mobile.domain.model

data class ServerConfig(
    val host: String,
    val port: Int,
) {
    fun baseUrl(): String = "http://${host.trim()}:${port}/"
}

data class Session(
    val server: ServerConfig,
    val userId: String,
    val username: String,
    val token: String,
    val deviceId: String,
)

data class MediaItem(
    val id: String,
    val name: String,
    val type: String,
    val overview: String?,
    val year: Int?,
    val premiereDate: String? = null,
    val path: String? = null,
    val seriesName: String?,
    val seriesId: String?,
    val seasonId: String?,
    val playbackPositionTicks: Long,
    val played: Boolean,
    val collectionType: String? = null,
    val hasPrimaryImage: Boolean,
    val hasBackdropImage: Boolean = false,
    val backdropItemId: String? = null,
    val genres: List<String> = emptyList(),
    val runTimeTicks: Long? = null,
    val officialRating: String? = null,
    val isFavorite: Boolean = false,
    val dateCreated: String? = null,
    val playedPercentage: Double? = null,
    val indexNumber: Int? = null,
    val parentIndexNumber: Int? = null,
)

data class PlaybackSession(
    val itemId: String,
    val mediaSourceId: String,
    val playSessionId: String,
    val streamUrl: String,
    val startPositionMs: Long,
)

data class HealthStatus(
    val reachable: Boolean,
    val message: String,
    val version: String? = null,
)

enum class ThemePreference {
    Light,
    Dark,
    System,
}
