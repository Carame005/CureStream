package com.curestream.mobile.domain.repository

import com.curestream.mobile.domain.model.HealthStatus
import com.curestream.mobile.domain.model.MediaItem
import com.curestream.mobile.domain.model.PlaybackSession
import com.curestream.mobile.domain.model.ServerConfig
import com.curestream.mobile.domain.model.Session

interface JellyfinRepository {
    fun savedServer(): ServerConfig?
    fun currentSession(): Session?
    suspend fun saveServer(config: ServerConfig): HealthStatus
    suspend fun health(config: ServerConfig): HealthStatus
    suspend fun login(username: String, password: String): Session
    fun logout()
    suspend fun views(): List<MediaItem>
    suspend fun items(parentId: String): List<MediaItem>
    suspend fun boxSets(): List<MediaItem>
    suspend fun latest(): List<MediaItem>
    suspend fun item(itemId: String): MediaItem
    suspend fun seasons(seriesId: String): List<MediaItem>
    suspend fun episodes(seriesId: String, seasonId: String): List<MediaItem>
    suspend fun preparePlayback(itemId: String): PlaybackSession
    suspend fun reportProgress(playback: PlaybackSession, positionMs: Long, paused: Boolean)
    suspend fun reportStopped(playback: PlaybackSession, positionMs: Long)
    fun imageUrl(itemId: String): String
    fun authHeader(): String
}
