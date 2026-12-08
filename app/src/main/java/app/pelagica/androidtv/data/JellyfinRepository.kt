package app.pelagica.androidtv.data

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import app.pelagica.androidtv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.extensions.authenticateUserByName
import org.jellyfin.sdk.api.client.extensions.authenticateWithQuickConnect
import org.jellyfin.sdk.api.client.extensions.authenticationApi
import org.jellyfin.sdk.api.client.extensions.imageApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.api.client.extensions.userDataApi
import org.jellyfin.sdk.api.client.extensions.userViewApi
import org.jellyfin.sdk.createJellyfin
import org.jellyfin.sdk.discovery.RecommendedServerInfo
import org.jellyfin.sdk.discovery.RecommendedServerInfoScore
import org.jellyfin.sdk.discovery.RecommendedServerIssue
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.api.AuthenticationResult
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.UpdateUserItemDataDto
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.UUID

data class DiscoveredServer(val name: String, val address: String)

data class Server(val address: String, val name: String)

data class Session(val server: Server, val username: String)

data class Library(
    val id: UUID,
    val name: String,
    val imageUrl: String?,
    val collectionType: CollectionType?,
)

data class LibraryItem(val id: UUID, val name: String, val year: Int?, val imageUrl: String?)

data class MovieDetails(
    val id: UUID,
    val type: BaseItemKind,
    val name: String,
    val premiereDate: LocalDate?,
    val communityRating: Float?,
    val criticRating: Float?,
    val runtimeTicks: Long?,
    val officialRating: String?,
    val seasonCount: Int?,
    val episodeCount: Int?,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    /** Height of the tallest video stream; null when the server sent no stream info. */
    val videoHeight: Int?,
    val genres: List<String>,
    val overview: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val logoUrl: String?,
    val hasTrailer: Boolean,
    val isFavorite: Boolean,
    val isOnWatchlist: Boolean,
    val resumeMinutes: Int?,
)

data class Season(val id: UUID, val name: String, val number: Int?)

data class Episode(
    val id: UUID,
    val name: String,
    val overview: String?,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val communityRating: Float?,
    val premiereDate: LocalDate?,
    val runtimeTicks: Long?,
    val positionTicks: Long,
    val played: Boolean,
    val imageUrl: String?,
)

data class ItemPage(val items: List<LibraryItem>, val totalCount: Int)

data class QuickConnectCode(val code: String, val secret: String)

class JellyfinException(message: String) : Exception(message)

/** Wraps the Jellyfin SDK and persists the current server and access token. */
class JellyfinRepository(context: Context) {
    private val jellyfin = createJellyfin {
        this.context = context.applicationContext
        clientInfo = ClientInfo(name = "Pelagica", version = BuildConfig.VERSION_NAME)
    }

    /** Shared API client, pointed at the current server and authenticated after sign-in. */
    val api: ApiClient = jellyfin.createApi()

    private var cachedConfig: PelagicaConfig? = null

    private val prefs = context.getSharedPreferences("jellyfin_session", Context.MODE_PRIVATE)

    fun discoverServers(): Flow<DiscoveredServer> =
        jellyfin.discovery.discoverLocalServers()
            .map { DiscoveredServer(name = it.name, address = it.address) }

    /**
     * Resolves user input like "jellyfin.local" into a reachable server URL, trying
     * https/http and the default ports. Throws [JellyfinException] if none work.
     */
    suspend fun connect(input: String): Server {
        val addresses = runCatching { jellyfin.discovery.getAddressCandidates(input) }
            .onFailure { Log.w(TAG, "Failed to parse server address", it) }
            .getOrNull()
        if (addresses.isNullOrEmpty()) throw JellyfinException("Invalid server address")
        val candidates = runCatching { jellyfin.discovery.getRecommendedServers(addresses) }
            .getOrElse {
                Log.w(TAG, "Server discovery failed", it)
                throw JellyfinException("Could not reach the server")
            }

        candidates.forEach { Log.d(TAG, "${it.address}: ${it.score} ${it.issues}") }

        val best = BEST_SCORES.firstNotNullOfOrNull { score ->
            candidates.firstOrNull { it.score == score }
        } ?: throw JellyfinException(candidates.describeFailure())

        val server = Server(
            address = best.address,
            name = best.systemInfo.getOrNull()?.serverName ?: best.address,
        )
        api.update(baseUrl = server.address, accessToken = null)
        cachedConfig = null
        prefs.edit {
            putString(KEY_ADDRESS, server.address)
            putString(KEY_SERVER_NAME, server.name)
            remove(KEY_TOKEN)
            remove(KEY_USERNAME)
        }
        return server
    }

    suspend fun signIn(username: String, password: String): Session {
        val server = savedServer() ?: throw JellyfinException("No server selected")
        val result = try {
            api.authenticationApi.authenticateUserByName(username, password).content
        } catch (e: InvalidStatusException) {
            throw JellyfinException(
                if (e.status == 401) "Invalid username or password" else "Sign in failed (HTTP ${e.status})"
            )
        } catch (e: Exception) {
            throw JellyfinException("Could not reach the server")
        }

        return completeSignIn(server, result, fallbackName = username)
    }

    /**
     * Starts a Quick Connect request. The returned code is entered (or scanned) on a device
     * where the user is already signed in; poll [isQuickConnectAuthorized] with the secret.
     */
    suspend fun initiateQuickConnect(): QuickConnectCode {
        val result = try {
            api.authenticationApi.initiateQuickConnect().content
        } catch (e: InvalidStatusException) {
            throw JellyfinException(
                if (e.status == 401) "Quick Connect is disabled on this server" else "Quick Connect failed (HTTP ${e.status})"
            )
        } catch (e: Exception) {
            throw JellyfinException("Could not reach the server")
        }
        return QuickConnectCode(code = result.code, secret = result.secret)
    }

    suspend fun isQuickConnectAuthorized(secret: String): Boolean =
        try {
            api.authenticationApi.getQuickConnectState(secret).content.authenticated
        } catch (e: InvalidStatusException) {
            // The server forgets requests after a few minutes.
            throw JellyfinException(if (e.status == 404) "Quick Connect code expired" else "Quick Connect failed (HTTP ${e.status})")
        } catch (e: Exception) {
            throw JellyfinException("Could not reach the server")
        }

    suspend fun signInWithQuickConnect(secret: String): Session {
        val server = savedServer() ?: throw JellyfinException("No server selected")
        val result = try {
            api.authenticationApi.authenticateWithQuickConnect(secret).content
        } catch (e: InvalidStatusException) {
            throw JellyfinException("Sign in failed (HTTP ${e.status})")
        } catch (e: Exception) {
            throw JellyfinException("Could not reach the server")
        }
        return completeSignIn(server, result, fallbackName = null)
    }

    private fun completeSignIn(server: Server, result: AuthenticationResult, fallbackName: String?): Session {
        val token = result.accessToken ?: throw JellyfinException("Server did not return an access token")
        val name = result.user?.name ?: fallbackName ?: "User"
        api.update(accessToken = token)
        prefs.edit {
            putString(KEY_TOKEN, token)
            putString(KEY_USERNAME, name)
        }
        return Session(server, name)
    }

    fun quickConnectUrl(server: Server, code: String): String =
        "${server.address.trimEnd('/')}/web/#/quickconnect?code=$code"

    /**
     * Restores the previous session. Returns the saved server (without a session) when
     * the stored token has been revoked, or null when nothing was saved.
     */
    suspend fun restore(): Pair<Server, Session?>? {
        val server = savedServer() ?: return null
        val token = prefs.getString(KEY_TOKEN, null)
        val username = prefs.getString(KEY_USERNAME, null)
        api.update(baseUrl = server.address, accessToken = token)
        if (token == null || username == null) return server to null

        return try {
            val user = api.userApi.getCurrentUser().content
            server to Session(server, user.name ?: username)
        } catch (e: InvalidStatusException) {
            if (e.status == 401) {
                clearToken()
                server to null
            } else {
                server to Session(server, username)
            }
        } catch (e: Exception) {
            // Server unreachable right now; keep the session and let later calls retry.
            server to Session(server, username)
        }
    }

    /** The current user's libraries, limited to the types the app can browse. */
    suspend fun libraries(): List<Library> {
        val views = try {
            withContext(Dispatchers.IO) { api.userViewApi.getUserViews().content.items }
        } catch (e: InvalidStatusException) {
            throw JellyfinException("Could not load libraries (HTTP ${e.status})")
        } catch (e: Exception) {
            throw JellyfinException("Could not reach the server")
        }
        return views
            .filter { it.collectionType in SUPPORTED_LIBRARY_TYPES }
            .map { view ->
                Library(
                    id = view.id,
                    name = view.name ?: "Library",
                    imageUrl = view.imageTags?.get(ImageType.PRIMARY)?.let { tag ->
                        api.imageApi.getItemImageUrl(view.id, ImageType.PRIMARY, maxWidth = 960, tag = tag)
                    },
                    collectionType = view.collectionType,
                )
            }
    }

    /** One page of a library's top-level items (movies, series or collections), sorted by name. */
    suspend fun libraryItems(library: Library, startIndex: Int, limit: Int): ItemPage {
        val result = try {
            withContext(Dispatchers.IO) {
                api.libraryApi.getItems(
                    parentId = library.id,
                    includeItemTypes = LIBRARY_ITEM_TYPES[library.collectionType]?.let(::listOf).orEmpty(),
                    recursive = true,
                    sortBy = listOf(ItemSortBy.SORT_NAME),
                    sortOrder = listOf(SortOrder.ASCENDING),
                    startIndex = startIndex,
                    limit = limit,
                    imageTypeLimit = 1,
                    enableImageTypes = listOf(ImageType.PRIMARY),
                ).content
            }
        } catch (e: InvalidStatusException) {
            throw JellyfinException("Could not load items (HTTP ${e.status})")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load library items", e)
            throw JellyfinException("Could not reach the server")
        }
        return ItemPage(result.items.map { it.toLibraryItem() }, result.totalRecordCount)
    }

    suspend fun similarItems(id: UUID, limit: Int = 16): List<LibraryItem> {
        val result = try {
            withContext(Dispatchers.IO) { api.libraryApi.getSimilarItems(id, limit = limit).content }
        } catch (e: InvalidStatusException) {
            throw JellyfinException("Could not load similar items (HTTP ${e.status})")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load similar items", e)
            throw JellyfinException("Could not reach the server")
        }
        return result.items.map { it.toLibraryItem() }
    }

    suspend fun seasons(seriesId: UUID): List<Season> = request("seasons") {
        api.showApi.getSeasons(seriesId).content.items.map { Season(it.id, it.name ?: "Season", it.indexNumber) }
    }

    suspend fun episodes(seriesId: UUID, seasonId: UUID): List<Episode> = request("episodes") {
        api.showApi.getEpisodes(
            seriesId,
            seasonId = seasonId,
            fields = listOf(ItemFields.OVERVIEW),
            enableUserData = true,
        ).content.items.map { it.toEpisode() }
    }

    /** The episode to continue with: the next unwatched one, or the first episode of the series. */
    suspend fun nextEpisode(seriesId: UUID): Episode? = request("next episode") {
        val nextUp = api.showApi.getNextUp(seriesId = seriesId, limit = 1).content.items.firstOrNull()
        (nextUp ?: api.showApi.getEpisodes(seriesId, limit = 1).content.items.firstOrNull())?.toEpisode()
    }

    private suspend fun <T> request(what: String, block: suspend () -> T): T =
        try {
            withContext(Dispatchers.IO) { block() }
        } catch (e: InvalidStatusException) {
            throw JellyfinException("Could not load $what (HTTP ${e.status})")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load $what", e)
            throw JellyfinException("Could not reach the server")
        }

    private fun BaseItemDto.toEpisode() = Episode(
        id = id,
        name = name ?: "Untitled",
        overview = overview,
        seasonNumber = parentIndexNumber,
        episodeNumber = indexNumber,
        communityRating = communityRating,
        premiereDate = premiereDate?.toLocalDate(),
        runtimeTicks = runTimeTicks,
        positionTicks = userData?.playbackPositionTicks ?: 0,
        played = userData?.played == true,
        imageUrl = imageTags?.get(ImageType.PRIMARY)?.let { tag ->
            api.imageApi.getItemImageUrl(id, ImageType.PRIMARY, maxWidth = 480, tag = tag)
        },
    )

    private fun BaseItemDto.toLibraryItem() = LibraryItem(
        id = id,
        name = name ?: "Untitled",
        year = productionYear,
        imageUrl = imageTags?.get(ImageType.PRIMARY)?.let { tag ->
            api.imageApi.getItemImageUrl(id, ImageType.PRIMARY, maxWidth = 400, tag = tag)
        },
    )

    suspend fun movieDetails(id: UUID): MovieDetails {
        val item = try {
            withContext(Dispatchers.IO) { api.libraryApi.getItem(id).content }
        } catch (e: InvalidStatusException) {
            throw JellyfinException("Could not load details (HTTP ${e.status})")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load item details", e)
            throw JellyfinException("Could not reach the server")
        }
        fun image(type: ImageType, maxWidth: Int) = item.imageTags?.get(type)?.let { tag ->
            api.imageApi.getItemImageUrl(item.id, type, maxWidth = maxWidth, tag = tag)
        }
        return MovieDetails(
            id = item.id,
            name = item.name ?: "Untitled",
            type = item.type,
            premiereDate = item.premiereDate?.toLocalDate(),
            communityRating = item.communityRating,
            criticRating = item.criticRating,
            runtimeTicks = item.runTimeTicks,
            officialRating = item.officialRating,
            seasonCount = item.childCount,
            episodeCount = item.recursiveItemCount,
            seasonNumber = item.parentIndexNumber,
            episodeNumber = item.indexNumber,
            videoHeight = item.mediaStreams?.let { streams ->
                streams.filter { it.type == MediaStreamType.VIDEO }.maxOfOrNull { it.height ?: 0 } ?: 0
            },
            genres = item.genres.orEmpty(),
            overview = item.overview,
            posterUrl = image(ImageType.PRIMARY, maxWidth = 600),
            backdropUrl = item.backdropImageTags?.firstOrNull()?.let { tag ->
                api.imageApi.getItemImageUrl(item.id, ImageType.BACKDROP, imageIndex = 0, maxWidth = 1920, tag = tag)
            },
            logoUrl = image(ImageType.LOGO, maxWidth = 800),
            hasTrailer = (item.localTrailerCount ?: 0) > 0 || !item.remoteTrailers.isNullOrEmpty(),
            isFavorite = item.userData?.isFavorite == true,
            isOnWatchlist = item.userData?.likes == true,
            resumeMinutes = item.userData?.playbackPositionTicks
                ?.takeIf { it > 0 }
                ?.let { (it / TICKS_PER_MINUTE).toInt() },
        )
    }

    suspend fun setFavorite(id: UUID, favorite: Boolean): Boolean =
        try {
            withContext(Dispatchers.IO) {
                if (favorite) api.userDataApi.markFavoriteItem(id).content.isFavorite
                else api.userDataApi.unmarkFavoriteItem(id).content.isFavorite
            }
        } catch (e: InvalidStatusException) {
            throw JellyfinException("Could not update favorites (HTTP ${e.status})")
        } catch (e: Exception) {
            throw JellyfinException("Could not reach the server")
        }

    // The KefinTweaks watchlist, which Pelagica uses, stores membership in the "likes" flag.
    suspend fun setOnWatchlist(id: UUID, onWatchlist: Boolean): Boolean =
        try {
            withContext(Dispatchers.IO) {
                api.userDataApi.updateItemUserData(id, data = UpdateUserItemDataDto(likes = onWatchlist)).content.likes == true
            }
        } catch (e: InvalidStatusException) {
            throw JellyfinException("Could not update watchlist (HTTP ${e.status})")
        } catch (e: Exception) {
            throw JellyfinException("Could not reach the server")
        }

    /** The server's Pelagica plugin settings, cached per server. Falls back to defaults if unavailable. */
    suspend fun pelagicaConfig(): PelagicaConfig {
        cachedConfig?.let { return it }
        val server = savedServer() ?: return PelagicaConfig.Fallback
        val config = withContext(Dispatchers.IO) {
            runCatching {
                val connection = URL("${server.address.trimEnd('/')}/Pelagica/Config").openConnection() as HttpURLConnection
                connection.connectTimeout = 5_000
                connection.readTimeout = 5_000
                try {
                    if (connection.responseCode != 200) null
                    else PelagicaConfig.parse(connection.inputStream.bufferedReader().use { it.readText() })
                } finally {
                    connection.disconnect()
                }
            }.onFailure { Log.w(TAG, "Failed to load Pelagica config", it) }.getOrNull()
        } ?: return PelagicaConfig.Fallback
        cachedConfig = config
        return config
    }

    suspend fun signOut() {
        runCatching { api.sessionApi.reportSessionEnded() }
        clearToken()
    }

    private fun clearToken() {
        api.update(accessToken = null)
        prefs.edit {
            remove(KEY_TOKEN)
            remove(KEY_USERNAME)
        }
    }

    private fun savedServer(): Server? {
        val address = prefs.getString(KEY_ADDRESS, null) ?: return null
        return Server(address, prefs.getString(KEY_SERVER_NAME, null) ?: address)
    }

    private fun Collection<RecommendedServerInfo>.describeFailure(): String =
        when (val issue = firstNotNullOfOrNull { it.firstIssueOrNull() }) {
            is RecommendedServerIssue.UnsupportedServerVersion -> "Server version ${issue.version} is not supported"
            is RecommendedServerIssue.InvalidProductName,
            is RecommendedServerIssue.MissingSystemInfo,
            RecommendedServerIssue.MissingVersion -> "This doesn't look like a Jellyfin server"
            is RecommendedServerIssue.SecureConnectionFailed -> "Secure connection failed"
            else -> "Could not reach the server"
        }

    private companion object {
        const val TAG = "JellyfinRepository"
        const val TICKS_PER_MINUTE = 600_000_000L
        val BEST_SCORES = listOf(
            RecommendedServerInfoScore.GREAT,
            RecommendedServerInfoScore.GOOD,
            RecommendedServerInfoScore.OK,
        )

        val SUPPORTED_LIBRARY_TYPES = setOf(
            CollectionType.MOVIES,
            CollectionType.TVSHOWS,
            CollectionType.BOXSETS,
        )

        /** What to list at the top level of each library type. */
        val LIBRARY_ITEM_TYPES = mapOf(
            CollectionType.MOVIES to BaseItemKind.MOVIE,
            CollectionType.TVSHOWS to BaseItemKind.SERIES,
            CollectionType.BOXSETS to BaseItemKind.BOX_SET,
        )

        const val KEY_ADDRESS = "server_address"
        const val KEY_SERVER_NAME = "server_name"
        const val KEY_TOKEN = "access_token"
        const val KEY_USERNAME = "username"
    }
}
