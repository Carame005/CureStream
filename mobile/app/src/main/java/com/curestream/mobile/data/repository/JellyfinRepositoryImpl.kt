package com.curestream.mobile.data.repository

import com.curestream.mobile.data.api.AuthRequest
import com.curestream.mobile.data.api.ItemDto
import com.curestream.mobile.data.api.JellyfinApi
import com.curestream.mobile.data.api.PlaybackInfoRequest
import com.curestream.mobile.data.secure.SecureStore
import com.curestream.mobile.domain.model.HealthStatus
import com.curestream.mobile.domain.model.MediaItem
import com.curestream.mobile.domain.model.PlaybackSession
import com.curestream.mobile.domain.model.ServerConfig
import com.curestream.mobile.domain.model.Session
import com.curestream.mobile.domain.model.ThemePreference
import com.curestream.mobile.domain.repository.JellyfinRepository
import com.curestream.mobile.log.JsonLogger
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JellyfinRepositoryImpl @Inject constructor(
    private val store: SecureStore,
    private val logger: JsonLogger,
    private val okHttp: OkHttpClient,
    private val json: Json,
) : JellyfinRepository {

    override fun savedServer(): ServerConfig? = store.server()

    override fun lastServerInput(): ServerConfig? = store.lastServerInput()

    override fun saveLastServerInput(config: ServerConfig) {
        store.saveLastServerInput(config)
    }

    override fun lastWatched(): Pair<String, Long>? = store.lastWatched()

    override fun saveLastWatched(itemId: String, positionMs: Long) {
        store.saveLastWatched(itemId, positionMs)
    }

    override fun currentSession(): Session? = store.session()

    override suspend fun saveServer(config: ServerConfig): HealthStatus {
        store.saveLastServerInput(config)
        val status = health(config)
        if (status.reachable) {
            val previous = store.server()
            store.saveServer(config)
            if (previous != null && (previous.host != config.host || previous.port != config.port)) {
                store.clearSession()
            }
        }
        return status
    }

    override suspend fun health(config: ServerConfig): HealthStatus {
        return try {
            val api = api(config)
            val health = api.health().string().trim()
            val info = api.publicInfo()
            HealthStatus(
                reachable = health == "Healthy",
                message = if (health == "Healthy") "Servidor disponible" else "El servidor respondió: $health",
                version = info.version,
            )
        } catch (_: Exception) {
            HealthStatus(false, "No se pudo conectar con Jellyfin en ${config.host}:${config.port}")
        }
    }

    override suspend fun login(username: String, password: String): Session {
        val server = store.server() ?: error("Configura el servidor antes de entrar")
        return try {
            val response = api(server).authenticate(AuthRequest(username.trim(), password))
            val token = response.accessToken ?: error("Usuario o contraseña incorrectos")
            val userId = response.user?.id ?: error("Usuario o contraseña incorrectos")
            val session = Session(
                server = server,
                userId = userId,
                username = response.user.name ?: username,
                token = token,
                deviceId = store.deviceId(),
            )
            store.saveSession(session)
            logger.info("mobile.android.auth", "op_login", "Autenticación correcta")
            session
        } catch (error: HttpException) {
            logger.error("mobile.android.auth", "op_login", "Autenticación fallida")
            throw IllegalStateException("Usuario o contraseña incorrectos")
        }
    }

    override fun logout() {
        store.clearSession()
        logger.info("mobile.android.auth", "op_logout", "Sesión cerrada")
    }

    override suspend fun views(): List<MediaItem> {
        val session = requireSession()
        return api(session.server).views(session.userId).items.mapNotNull { it.toMedia() }
    }

    override suspend fun items(parentId: String): List<MediaItem> {
        val session = requireSession()
        return api(session.server).items(session.userId, parentId).items.mapNotNull { it.toMedia() }
    }

    override suspend fun boxSets(): List<MediaItem> {
        val session = requireSession()
        return api(session.server).boxSets(session.userId).items.mapNotNull { it.toMedia() }
    }

    override suspend fun latest(): List<MediaItem> {
        val session = requireSession()
        return api(session.server).latest(session.userId).mapNotNull { it.toMedia() }
            .filter { it.type == "Series" || it.type == "Movie" }
    }

    override suspend fun resume(): List<MediaItem> {
        val session = requireSession()
        return api(session.server).resume(session.userId).items.mapNotNull { it.toMedia() }
    }

    override suspend fun search(term: String): List<MediaItem> {
        val trimmed = term.trim()
        if (trimmed.isEmpty()) return emptyList()
        val session = requireSession()
        return api(session.server).search(session.userId, trimmed).items.mapNotNull { it.toMedia() }
    }

    override suspend fun favorites(): List<MediaItem> {
        val session = requireSession()
        return api(session.server).favorites(session.userId).items.mapNotNull { it.toMedia() }
    }

    override suspend fun history(): List<MediaItem> {
        val session = requireSession()
        return api(session.server).history(session.userId).items.mapNotNull { it.toMedia() }
    }

    override suspend fun setFavorite(itemId: String, favorite: Boolean) {
        val session = requireSession()
        val client = api(session.server)
        if (favorite) client.addFavorite(session.userId, itemId) else client.removeFavorite(session.userId, itemId)
    }

    override suspend fun item(itemId: String): MediaItem {
        val session = requireSession()
        return api(session.server).item(session.userId, itemId).toMedia()
            ?: error("No se encontró el título")
    }

    override suspend fun seasons(seriesId: String): List<MediaItem> {
        val session = requireSession()
        return api(session.server).seasons(seriesId, session.userId).items.mapNotNull { it.toMedia() }
    }

    override suspend fun episodes(seriesId: String, seasonId: String): List<MediaItem> {
        val session = requireSession()
        return api(session.server).episodes(seriesId, session.userId, seasonId).items.mapNotNull { it.toMedia() }
    }

    override suspend fun preparePlayback(itemId: String): PlaybackSession {
        val session = requireSession()
        val detail = item(itemId)
        val info = api(session.server).playbackInfo(
            itemId = itemId,
            userId = session.userId,
            startTimeTicks = detail.playbackPositionTicks,
            body = PlaybackInfoRequest(session.userId),
        )
        val sourceId = info.mediaSources.firstOrNull()?.id ?: itemId
        val playSessionId = info.playSessionId ?: UUID.randomUUID().toString()
        val streamUrl =
            "${session.server.baseUrl()}Videos/$itemId/stream?static=true&mediaSourceId=$sourceId&playSessionId=$playSessionId"
        val playback = PlaybackSession(
            itemId = itemId,
            mediaSourceId = sourceId,
            playSessionId = playSessionId,
            streamUrl = streamUrl,
            startPositionMs = detail.playbackPositionTicks / 10_000,
        )
        runCatching {
            api(session.server).postSession(
                "Sessions/Playing",
                buildJsonObject {
                    put("ItemId", itemId)
                    put("MediaSourceId", sourceId)
                    put("PlaySessionId", playSessionId)
                    put("PositionTicks", detail.playbackPositionTicks)
                    put("CanSeek", true)
                },
            )
        }
        return playback
    }

    override suspend fun reportProgress(playback: PlaybackSession, positionMs: Long, paused: Boolean) {
        val session = requireSession()
        api(session.server).postSession(
            "Sessions/Playing/Progress",
            buildJsonObject {
                put("ItemId", playback.itemId)
                put("MediaSourceId", playback.mediaSourceId)
                put("PlaySessionId", playback.playSessionId)
                put("PositionTicks", positionMs * 10_000)
                put("IsPaused", paused)
                put("CanSeek", true)
            },
        )
    }

    override suspend fun reportStopped(playback: PlaybackSession, positionMs: Long) {
        val session = requireSession()
        api(session.server).postSession(
            "Sessions/Playing/Stopped",
            buildJsonObject {
                put("ItemId", playback.itemId)
                put("MediaSourceId", playback.mediaSourceId)
                put("PlaySessionId", playback.playSessionId)
                put("PositionTicks", positionMs * 10_000)
            },
        )
    }

    override fun imageUrl(itemId: String): String {
        val server = store.server() ?: return ""
        return "${server.baseUrl()}Items/$itemId/Images/Primary?maxWidth=480&quality=90"
    }

    override fun backdropUrl(itemId: String): String {
        val server = store.server() ?: return ""
        return "${server.baseUrl()}Items/$itemId/Images/Backdrop/0?maxWidth=1280&quality=85"
    }

    override fun themePreference(): ThemePreference = store.themePreference()

    override fun saveThemePreference(preference: ThemePreference) {
        store.saveThemePreference(preference)
    }

    override fun authHeader(): String {
        val session = store.session()
        val deviceId = store.deviceId()
        val token = session?.token
        val base =
            "MediaBrowser Client=\"CureStreamAndroid\", Device=\"Android\", DeviceId=\"$deviceId\", Version=\"0.1.0\""
        return if (token.isNullOrBlank()) base else "$base, Token=\"$token\""
    }

    private fun requireSession(): Session = store.session() ?: error("Inicia sesión para continuar")

    private fun api(server: ServerConfig): JellyfinApi {
        return Retrofit.Builder()
            .baseUrl(server.baseUrl())
            .client(okHttp)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(JellyfinApi::class.java)
    }
}

private fun ItemDto.toMedia(): MediaItem? {
    val id = id ?: return null
    val ownBackdrop = !backdropImageTags.isNullOrEmpty()
    val parentBackdrop = !parentBackdropImageTags.isNullOrEmpty()
    val backdropId = when {
        ownBackdrop -> id
        parentBackdrop -> parentBackdropItemId
        else -> null
    }
    return MediaItem(
        id = id,
        name = name ?: "Sin título",
        type = type ?: "Unknown",
        overview = overview,
        year = productionYear,
        premiereDate = premiereDate,
        path = path,
        seriesName = seriesName,
        seriesId = seriesId,
        seasonId = seasonId,
        playbackPositionTicks = userData?.playbackPositionTicks ?: 0,
        played = userData?.played ?: false,
        collectionType = collectionType,
        hasPrimaryImage = imageTags?.containsKey("Primary") == true,
        hasBackdropImage = backdropId != null,
        backdropItemId = backdropId,
        genres = genres.orEmpty(),
        runTimeTicks = runTimeTicks,
        officialRating = officialRating,
        isFavorite = userData?.isFavorite ?: false,
        dateCreated = dateCreated,
        playedPercentage = userData?.playedPercentage,
        indexNumber = indexNumber,
        parentIndexNumber = parentIndexNumber,
    )
}
