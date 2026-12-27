package com.curestream.mobile.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

const val ITEM_FIELDS =
    "Overview,Path,PremiereDate,ProductionYear,Genres,RunTimeTicks,OfficialRating,DateCreated,BackdropImageTags,ParentBackdropItemId,ParentBackdropImageTags"

interface JellyfinApi {
    @GET("System/Info/Public")
    suspend fun publicInfo(): PublicInfoDto

    @GET("health")
    suspend fun health(): ResponseBody

    @POST("Users/AuthenticateByName")
    suspend fun authenticate(@Body body: AuthRequest): AuthResponseDto

    @GET("UserViews")
    suspend fun views(@Query("userId") userId: String): QueryResultDto

    @GET("Items")
    suspend fun items(
        @Query("userId") userId: String,
        @Query("parentId") parentId: String,
        @Query("fields") fields: String = ITEM_FIELDS,
        @Query("enableUserData") enableUserData: Boolean = true,
        @Query("enableImages") enableImages: Boolean = true,
        @Query("sortBy") sortBy: String = "SortName",
    ): QueryResultDto

    @GET("Items")
    suspend fun boxSets(
        @Query("userId") userId: String,
        @Query("recursive") recursive: Boolean = true,
        @Query("includeItemTypes") includeItemTypes: String = "BoxSet",
        @Query("fields") fields: String = ITEM_FIELDS,
        @Query("enableUserData") enableUserData: Boolean = true,
        @Query("enableImages") enableImages: Boolean = true,
        @Query("sortBy") sortBy: String = "SortName",
    ): QueryResultDto

    @GET("Items/Latest")
    suspend fun latest(
        @Query("userId") userId: String,
        @Query("limit") limit: Int = 24,
        @Query("includeItemTypes") includeItemTypes: String = "Movie,Series",
        @Query("fields") fields: String = ITEM_FIELDS,
        @Query("enableUserData") enableUserData: Boolean = true,
        @Query("enableImages") enableImages: Boolean = true,
    ): List<ItemDto>

    @GET("Users/{userId}/Items/Resume")
    suspend fun resume(
        @Path("userId") userId: String,
        @Query("limit") limit: Int = 16,
        @Query("mediaTypes") mediaTypes: String = "Video",
        @Query("fields") fields: String = ITEM_FIELDS,
        @Query("enableUserData") enableUserData: Boolean = true,
        @Query("enableImages") enableImages: Boolean = true,
    ): QueryResultDto

    @GET("Items")
    suspend fun search(
        @Query("userId") userId: String,
        @Query("searchTerm") searchTerm: String,
        @Query("recursive") recursive: Boolean = true,
        @Query("includeItemTypes") includeItemTypes: String = "Movie,Series,BoxSet",
        @Query("limit") limit: Int = 40,
        @Query("fields") fields: String = ITEM_FIELDS,
        @Query("enableUserData") enableUserData: Boolean = true,
        @Query("enableImages") enableImages: Boolean = true,
    ): QueryResultDto

    @GET("Items")
    suspend fun favorites(
        @Query("userId") userId: String,
        @Query("recursive") recursive: Boolean = true,
        @Query("filters") filters: String = "IsFavorite",
        @Query("includeItemTypes") includeItemTypes: String = "Movie,Series,BoxSet",
        @Query("fields") fields: String = ITEM_FIELDS,
        @Query("enableUserData") enableUserData: Boolean = true,
        @Query("enableImages") enableImages: Boolean = true,
        @Query("sortBy") sortBy: String = "SortName",
    ): QueryResultDto

    @GET("Items")
    suspend fun history(
        @Query("userId") userId: String,
        @Query("recursive") recursive: Boolean = true,
        @Query("filters") filters: String = "IsPlayed",
        @Query("includeItemTypes") includeItemTypes: String = "Movie,Episode",
        @Query("sortBy") sortBy: String = "DatePlayed",
        @Query("sortOrder") sortOrder: String = "Descending",
        @Query("limit") limit: Int = 60,
        @Query("fields") fields: String = ITEM_FIELDS,
        @Query("enableUserData") enableUserData: Boolean = true,
        @Query("enableImages") enableImages: Boolean = true,
    ): QueryResultDto

    @GET("Users/{userId}/Items/{itemId}")
    suspend fun item(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
        @Query("fields") fields: String = ITEM_FIELDS,
    ): ItemDto

    @POST("Users/{userId}/FavoriteItems/{itemId}")
    suspend fun addFavorite(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
    )

    @DELETE("Users/{userId}/FavoriteItems/{itemId}")
    suspend fun removeFavorite(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
    )

    @GET("Shows/{seriesId}/Seasons")
    suspend fun seasons(
        @Path("seriesId") seriesId: String,
        @Query("userId") userId: String,
        @Query("fields") fields: String = ITEM_FIELDS,
        @Query("enableUserData") enableUserData: Boolean = true,
        @Query("enableImages") enableImages: Boolean = true,
    ): QueryResultDto

    @GET("Shows/{seriesId}/Episodes")
    suspend fun episodes(
        @Path("seriesId") seriesId: String,
        @Query("userId") userId: String,
        @Query("seasonId") seasonId: String,
        @Query("fields") fields: String = ITEM_FIELDS,
        @Query("enableUserData") enableUserData: Boolean = true,
        @Query("enableImages") enableImages: Boolean = true,
    ): QueryResultDto

    @POST("Items/{itemId}/PlaybackInfo")
    suspend fun playbackInfo(
        @Path("itemId") itemId: String,
        @Query("userId") userId: String,
        @Query("startTimeTicks") startTimeTicks: Long,
        @Query("enableDirectPlay") enableDirectPlay: Boolean = true,
        @Query("enableDirectStream") enableDirectStream: Boolean = true,
        @Query("enableTranscoding") enableTranscoding: Boolean = true,
        @Body body: PlaybackInfoRequest,
    ): PlaybackInfoDto

    @POST
    suspend fun postSession(@Url url: String, @Body body: JsonObject)
}

@Serializable
data class PublicInfoDto(
    @SerialName("ServerName") val serverName: String? = null,
    @SerialName("Version") val version: String? = null,
)

@Serializable
data class AuthRequest(
    @SerialName("Username") val username: String,
    @SerialName("Pw") val password: String,
)

@Serializable
data class AuthResponseDto(
    @SerialName("AccessToken") val accessToken: String? = null,
    @SerialName("User") val user: AuthUserDto? = null,
)

@Serializable
data class AuthUserDto(
    @SerialName("Id") val id: String? = null,
    @SerialName("Name") val name: String? = null,
)

@Serializable
data class QueryResultDto(
    @SerialName("Items") val items: List<ItemDto> = emptyList(),
)

@Serializable
data class ItemDto(
    @SerialName("Id") val id: String? = null,
    @SerialName("Name") val name: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("Overview") val overview: String? = null,
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("PremiereDate") val premiereDate: String? = null,
    @SerialName("Path") val path: String? = null,
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("SeasonId") val seasonId: String? = null,
    @SerialName("ImageTags") val imageTags: JsonObject? = null,
    @SerialName("BackdropImageTags") val backdropImageTags: List<String>? = null,
    @SerialName("ParentBackdropItemId") val parentBackdropItemId: String? = null,
    @SerialName("ParentBackdropImageTags") val parentBackdropImageTags: List<String>? = null,
    @SerialName("UserData") val userData: UserDataDto? = null,
    @SerialName("Genres") val genres: List<String>? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("OfficialRating") val officialRating: String? = null,
    @SerialName("DateCreated") val dateCreated: String? = null,
    @SerialName("IndexNumber") val indexNumber: Int? = null,
    @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
)

@Serializable
data class UserDataDto(
    @SerialName("PlaybackPositionTicks") val playbackPositionTicks: Long? = null,
    @SerialName("Played") val played: Boolean? = null,
    @SerialName("IsFavorite") val isFavorite: Boolean? = null,
    @SerialName("PlayedPercentage") val playedPercentage: Double? = null,
)

@Serializable
data class PlaybackInfoRequest(
    @SerialName("UserId") val userId: String,
)

@Serializable
data class PlaybackInfoDto(
    @SerialName("MediaSources") val mediaSources: List<MediaSourceDto> = emptyList(),
    @SerialName("PlaySessionId") val playSessionId: String? = null,
)

@Serializable
data class MediaSourceDto(
    @SerialName("Id") val id: String? = null,
)
