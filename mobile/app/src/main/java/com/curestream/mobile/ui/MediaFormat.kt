package com.curestream.mobile.ui

import com.curestream.mobile.domain.model.MediaItem

fun releaseLabel(item: MediaItem): String? {
    val raw = item.premiereDate
    if (!raw.isNullOrBlank() && raw.length >= 19) {
        val parsed = runCatching {
            val parser = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
            parser.timeZone = java.util.TimeZone.getTimeZone("UTC")
            parser.parse(raw.take(19))
        }.getOrNull()
        if (parsed != null) {
            return java.text.SimpleDateFormat("d/M/yyyy", java.util.Locale("es", "ES")).format(parsed)
        }
    }
    return item.year?.toString()
}

fun itemTypeLabel(item: MediaItem): String = when (item.type) {
    "BoxSet" -> "Saga"
    "Movie" -> "Película"
    "Series" -> "Serie"
    "Season" -> "Temporada"
    "Episode" -> "Episodio"
    else -> item.type
}

fun durationLabel(ticks: Long?): String? {
    if (ticks == null || ticks <= 0) return null
    val totalMinutes = Math.round(ticks / 10_000_000.0 / 60.0).toInt()
    if (totalMinutes < 60) return "$totalMinutes min"
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (minutes == 0) "$hours h" else "$hours h $minutes min"
}

fun progressRatio(item: MediaItem): Float {
    item.playedPercentage?.let { if (it > 0) return (it / 100.0).toFloat().coerceIn(0f, 1f) }
    val runtime = item.runTimeTicks ?: return 0f
    if (runtime <= 0 || item.playbackPositionTicks <= 0) return 0f
    return (item.playbackPositionTicks.toFloat() / runtime.toFloat()).coerceIn(0f, 1f)
}

fun playable(item: MediaItem): Boolean = item.type == "Movie" || item.type == "Episode"
