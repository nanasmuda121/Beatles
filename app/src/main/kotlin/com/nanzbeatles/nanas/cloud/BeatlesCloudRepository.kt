/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.cloud

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import com.nanzbeatles.nanas.BuildConfig
import com.nanzbeatles.nanas.constants.BeatlesCloudLastCheckinWibKey
import com.nanzbeatles.nanas.constants.BeatlesCloudTokenKey
import com.nanzbeatles.nanas.constants.BeatlesCloudUserJsonKey
import com.nanzbeatles.nanas.constants.ProfileLocalAvatarUriV2Key
import com.nanzbeatles.nanas.constants.ProfileLocalBannerIsVideoKey
import com.nanzbeatles.nanas.constants.ProfileLocalBannerUriKey
import com.nanzbeatles.nanas.constants.ProfileLocalBioV2Key
import com.nanzbeatles.nanas.constants.ProfileLocalHandleV2Key
import com.nanzbeatles.nanas.constants.ProfileLocalNameV2Key
import com.nanzbeatles.nanas.db.MusicDatabase
import com.nanzbeatles.nanas.db.entities.PlaylistEntity
import com.nanzbeatles.nanas.db.entities.PlaylistSongMap
import com.nanzbeatles.nanas.db.entities.SongEntity
import com.nanzbeatles.nanas.streak.MusicJourneyManager
import com.nanzbeatles.nanas.utils.SecurityGuard
import com.nanzbeatles.nanas.utils.dataStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed class CloudApiResult<out T> {
    data class Success<T>(val data: T) : CloudApiResult<T>()
    data class Error(val message: String, val code: Int = 0) : CloudApiResult<Nothing>()
}

data class CloudMediaUploadState(
    val isProcessingAvatar: Boolean = false,
    val isProcessingBanner: Boolean = false,
    val isUploadingAvatar: Boolean = false,
    val isUploadingBanner: Boolean = false,
    val previewAvatarUrl: String? = null,
    val previewBannerUrl: String? = null,
    val previewBannerIsVideo: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

@Singleton
class BeatlesCloudRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val baseUrl: String
        get() = SecurityGuard.cloudBaseUrl

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val _sessionState = MutableStateFlow(CloudSessionState())
    val sessionState: StateFlow<CloudSessionState> = _sessionState.asStateFlow()

    private val _mediaUploadState = MutableStateFlow(CloudMediaUploadState())
    val mediaUploadState: StateFlow<CloudMediaUploadState> = _mediaUploadState.asStateFlow()

    @Volatile
    private var tokenCache: String? = null

    @Volatile
    private var lastPlayClaimMs: Long = 0L

    @Volatile
    private var lastHistorySyncMs: Long = 0L

    @Volatile
    private var lastCheckinWibDate: String? = null

    init {
        installBridgeHooks()
        restoreCachedSessionAndRefresh()
    }

    private fun installBridgeHooks() {
        BeatlesCloudBridge.onCheckinNeeded = {
            if (!tokenCache.isNullOrBlank()) {
                val todayWib = currentWibDateString()
                if (lastCheckinWibDate != todayWib) {
                    scope.launch { performDailyCheckin() }
                }
            }
        }
        BeatlesCloudBridge.onTrackPlayed = { songId, durationSeconds ->
            if (!tokenCache.isNullOrBlank() && durationSeconds >= 25L) {
                val now = System.currentTimeMillis()
                if (now - lastPlayClaimMs >= 22_000L) {
                    lastPlayClaimMs = now
                    scope.launch { reportTrackPlayed(songId, durationSeconds) }
                }
            }
        }
        BeatlesCloudBridge.onMissionCompleted = { missionId ->
            if (!tokenCache.isNullOrBlank() && missionId.isNotBlank()) {
                scope.launch { claimMissionReward(missionId) }
            }
        }
        BeatlesCloudBridge.onGameXpEarned = { gameType, xp ->
            if (!tokenCache.isNullOrBlank() && xp > 0) {
                scope.launch { claimGameXp(gameType, xp) }
            }
        }
    }

    private fun currentWibDateString(): String =
        Instant.now().atOffset(ZoneOffset.ofHours(7)).toLocalDate().toString()

    private fun restoreCachedSessionAndRefresh() {
        scope.launch {
            val prefs = context.dataStore.data.first()
            val savedToken = prefs[BeatlesCloudTokenKey].orEmpty()
            val savedUserJson = prefs[BeatlesCloudUserJsonKey].orEmpty()
            lastCheckinWibDate = prefs[BeatlesCloudLastCheckinWibKey]

            if (savedToken.isBlank()) {
                BeatlesCloudBridge.isCloudLoggedIn = false
                _sessionState.value = CloudSessionState(isLoggedIn = false)
                return@launch
            }

            tokenCache = savedToken
            BeatlesCloudBridge.isCloudLoggedIn = true
            val cachedUser = runCatching {
                if (savedUserJson.isNotBlank()) CloudUser.fromJson(JSONObject(savedUserJson)) else null
            }.getOrNull()
            _sessionState.value = CloudSessionState(
                isLoggedIn = true,
                isLoading = true,
                user = cachedUser,
            )
            refreshMe()
        }
    }

    suspend fun refreshMe(): CloudApiResult<CloudUser> {
        val tok = tokenCache ?: return CloudApiResult.Error("Belum login")
        val res = requestJson("GET", "/v1/me", null, tok)
        return when (res) {
            is CloudApiResult.Success -> {
                val userObj = res.data.optJSONObject("user")
                    ?: return CloudApiResult.Error("Respon server tidak lengkap")
                val user = CloudUser.fromJson(userObj)
                applyAuthenticatedUser(tok, user, false, null)
                CloudApiResult.Success(user)
            }
            is CloudApiResult.Error -> {
                if (res.code == 401 || res.code == 403) {
                    clearSessionLocally()
                } else {
                    _sessionState.value = _sessionState.value.copy(isLoading = false, lastError = res.message)
                }
                res
            }
        }
    }

    suspend fun login(username: String, password: String): CloudApiResult<CloudUser> {
        _sessionState.value = _sessionState.value.copy(isLoading = true, lastError = null)
        val body = JSONObject().apply {
            put("username", username.trim())
            put("password", password)
            put("deviceName", "${Build.MANUFACTURER} ${Build.MODEL}".take(60))
        }
        return when (val res = requestJson("POST", "/v1/auth/login", body, null)) {
            is CloudApiResult.Success -> {
                val tok = res.data.optString("token", "")
                val userObj = res.data.optJSONObject("user")
                if (tok.isBlank() || userObj == null) {
                    _sessionState.value = _sessionState.value.copy(isLoading = false)
                    CloudApiResult.Error("Respon login tidak valid")
                } else {
                    val user = CloudUser.fromJson(userObj)
                    applyAuthenticatedUser(tok, user, null, null)
                    CloudApiResult.Success(user)
                }
            }
            is CloudApiResult.Error -> {
                _sessionState.value = _sessionState.value.copy(isLoading = false, lastError = res.message)
                res
            }
        }
    }

    suspend fun register(username: String, displayName: String, password: String): CloudApiResult<CloudUser> {
        _sessionState.value = _sessionState.value.copy(isLoading = true, lastError = null)
        val body = JSONObject().apply {
            put("username", username.trim())
            put("displayName", displayName.trim().ifBlank { username.trim() })
            put("password", password)
            put("deviceName", "${Build.MANUFACTURER} ${Build.MODEL}".take(60))
        }
        return when (val res = requestJson("POST", "/v1/auth/register", body, null)) {
            is CloudApiResult.Success -> {
                val tok = res.data.optString("token", "")
                val userObj = res.data.optJSONObject("user")
                if (tok.isBlank() || userObj == null) {
                    _sessionState.value = _sessionState.value.copy(isLoading = false)
                    CloudApiResult.Error("Respon daftar tidak valid")
                } else {
                    val user = CloudUser.fromJson(userObj)
                    applyAuthenticatedUser(tok, user, false, null)
                    CloudApiResult.Success(user)
                }
            }
            is CloudApiResult.Error -> {
                _sessionState.value = _sessionState.value.copy(isLoading = false, lastError = res.message)
                res
            }
        }
    }

    suspend fun requestPasswordReset(username: String, note: String): CloudApiResult<String> {
        val body = JSONObject().apply {
            put("username", username.trim())
            put("note", note.trim())
        }
        return when (val res = requestJson("POST", "/v1/auth/reset-request", body, null)) {
            is CloudApiResult.Success -> CloudApiResult.Success(
                res.data.optString("message", "Permintaan reset password terkirim ke Dashboard Admin.")
            )
            is CloudApiResult.Error -> res
        }
    }

    suspend fun changePassword(oldPassword: String, newPassword: String): CloudApiResult<Unit> {
        val tok = tokenCache ?: return CloudApiResult.Error("Belum login")
        val body = JSONObject().apply {
            put("oldPassword", oldPassword)
            put("newPassword", newPassword)
        }
        return when (val res = requestJson("POST", "/v1/me/password", body, tok)) {
            is CloudApiResult.Success -> CloudApiResult.Success(Unit)
            is CloudApiResult.Error -> res
        }
    }

    suspend fun logout() {
        val tok = tokenCache
        clearSessionLocally()
        if (!tok.isNullOrBlank()) {
            scope.launch { requestJson("POST", "/v1/auth/logout", JSONObject(), tok) }
        }
    }

    private suspend fun clearSessionLocally() {
        tokenCache = null
        BeatlesCloudBridge.isCloudLoggedIn = false
        lastCheckinWibDate = null
        context.dataStore.edit { prefs ->
            prefs.remove(BeatlesCloudTokenKey)
            prefs.remove(BeatlesCloudUserJsonKey)
            prefs.remove(BeatlesCloudLastCheckinWibKey)
        }
        _sessionState.value = CloudSessionState(isLoggedIn = false)
    }

    suspend fun updateProfile(
        displayName: String,
        bio: String,
        showOnline: Boolean,
        showHistory: Boolean,
        showFavorites: Boolean,
    ): CloudApiResult<CloudUser> {
        val tok = tokenCache ?: return CloudApiResult.Error("Belum login")
        val body = JSONObject().apply {
            put("displayName", displayName.trim())
            put("bio", bio.trim())
            put("showOnline", showOnline)
            put("showHistory", showHistory)
            put("showFavorites", showFavorites)
        }
        return when (val res = requestJson("PATCH", "/v1/me", body, tok)) {
            is CloudApiResult.Success -> {
                val userObj = res.data.optJSONObject("user")
                    ?: return CloudApiResult.Error("Respon server tidak lengkap")
                val user = CloudUser.fromJson(userObj)
                applyAuthenticatedUser(tok, user, null, null)
                CloudApiResult.Success(user)
            }
            is CloudApiResult.Error -> res
        }
    }

    fun beginMediaProcessing(kind: String, rawUri: String) {
        val isAv = kind == "avatar"
        _mediaUploadState.value = _mediaUploadState.value.copy(
            isProcessingAvatar = if (isAv) true else _mediaUploadState.value.isProcessingAvatar,
            isProcessingBanner = if (!isAv) true else _mediaUploadState.value.isProcessingBanner,
            previewAvatarUrl = if (isAv) rawUri else _mediaUploadState.value.previewAvatarUrl,
            previewBannerUrl = if (!isAv) rawUri else _mediaUploadState.value.previewBannerUrl,
            previewBannerIsVideo = if (!isAv) kind == "banner_video" else _mediaUploadState.value.previewBannerIsVideo,
            statusMessage = if (isAv) "Memproses foto profil..." else "Memproses banner...",
            errorMessage = null,
        )
    }

    fun failMediaProcessing(kind: String, errorMsg: String) {
        val isAv = kind == "avatar"
        _mediaUploadState.value = _mediaUploadState.value.copy(
            isProcessingAvatar = if (isAv) false else _mediaUploadState.value.isProcessingAvatar,
            isProcessingBanner = if (!isAv) false else _mediaUploadState.value.isProcessingBanner,
            previewAvatarUrl = if (isAv) null else _mediaUploadState.value.previewAvatarUrl,
            previewBannerUrl = if (!isAv) null else _mediaUploadState.value.previewBannerUrl,
            statusMessage = null,
            errorMessage = errorMsg,
        )
    }

    fun launchCompressedMediaUpload(kind: String, compressed: CompressedMediaResult) {
        val isAv = kind == "avatar"
        val localFileUri = android.net.Uri.fromFile(compressed.file).toString()
        val prevUser = _sessionState.value.user

        // Show processed media immediately across Profile & Account cards before network upload completes
        _mediaUploadState.value = _mediaUploadState.value.copy(
            isProcessingAvatar = if (isAv) false else _mediaUploadState.value.isProcessingAvatar,
            isProcessingBanner = if (!isAv) false else _mediaUploadState.value.isProcessingBanner,
            isUploadingAvatar = if (isAv) true else _mediaUploadState.value.isUploadingAvatar,
            isUploadingBanner = if (!isAv) true else _mediaUploadState.value.isUploadingBanner,
            previewAvatarUrl = if (isAv) localFileUri else _mediaUploadState.value.previewAvatarUrl,
            previewBannerUrl = if (!isAv) localFileUri else _mediaUploadState.value.previewBannerUrl,
            previewBannerIsVideo = if (!isAv) compressed.isVideo else _mediaUploadState.value.previewBannerIsVideo,
            statusMessage = if (isAv) "Pratinjau tampil • mengunggah ke Cloud..." else "Banner tampil • mengunggah ke Cloud...",
            errorMessage = null,
        )

        if (prevUser != null) {
            val optimisticUser = if (isAv) {
                prevUser.copy(avatarUrl = localFileUri)
            } else {
                prevUser.copy(
                    bannerUrl = localFileUri,
                    bannerType = if (compressed.isVideo) "video" else "image",
                )
            }
            _sessionState.value = _sessionState.value.copy(user = optimisticUser)
        }

        scope.launch {
            context.dataStore.edit { prefs ->
                if (isAv) {
                    prefs[ProfileLocalAvatarUriV2Key] = localFileUri
                } else {
                    prefs[ProfileLocalBannerUriKey] = localFileUri
                    prefs[ProfileLocalBannerIsVideoKey] = compressed.isVideo
                }
            }
            when (val res = uploadCompressedMedia(kind, compressed)) {
                is CloudApiResult.Success -> {
                    _mediaUploadState.value = _mediaUploadState.value.copy(
                        isUploadingAvatar = if (isAv) false else _mediaUploadState.value.isUploadingAvatar,
                        isUploadingBanner = if (!isAv) false else _mediaUploadState.value.isUploadingBanner,
                        previewAvatarUrl = if (isAv) null else _mediaUploadState.value.previewAvatarUrl,
                        previewBannerUrl = if (!isAv) null else _mediaUploadState.value.previewBannerUrl,
                        statusMessage = if (isAv) "Foto profil tersimpan di Cloud!" else "Banner profil tersimpan di Cloud!",
                        errorMessage = null,
                    )
                }
                is CloudApiResult.Error -> {
                    if (prevUser != null && _sessionState.value.user != null) {
                        val reverted = _sessionState.value.user!!.copy(
                            avatarUrl = if (isAv) prevUser.avatarUrl else _sessionState.value.user!!.avatarUrl,
                            bannerUrl = if (!isAv) prevUser.bannerUrl else _sessionState.value.user!!.bannerUrl,
                            bannerType = if (!isAv) prevUser.bannerType else _sessionState.value.user!!.bannerType,
                        )
                        _sessionState.value = _sessionState.value.copy(user = reverted)
                    }
                    context.dataStore.edit { prefs ->
                        if (isAv && prevUser != null) {
                            prefs[ProfileLocalAvatarUriV2Key] = prevUser.avatarUrl
                        } else if (!isAv && prevUser != null) {
                            prefs[ProfileLocalBannerUriKey] = prevUser.bannerUrl
                            prefs[ProfileLocalBannerIsVideoKey] = prevUser.bannerType == "video"
                        }
                    }
                    _mediaUploadState.value = _mediaUploadState.value.copy(
                        isUploadingAvatar = if (isAv) false else _mediaUploadState.value.isUploadingAvatar,
                        isUploadingBanner = if (!isAv) false else _mediaUploadState.value.isUploadingBanner,
                        previewAvatarUrl = if (isAv) null else _mediaUploadState.value.previewAvatarUrl,
                        previewBannerUrl = if (!isAv) null else _mediaUploadState.value.previewBannerUrl,
                        statusMessage = null,
                        errorMessage = res.message,
                    )
                }
            }
        }
    }

    suspend fun uploadCompressedMedia(kind: String, compressed: CompressedMediaResult): CloudApiResult<CloudUser> {
        val tok = tokenCache ?: return CloudApiResult.Error("Login Beatles Cloud untuk sinkronisasi media")
        if (!compressed.file.exists() || compressed.file.length() <= 0L) {
            return CloudApiResult.Error("File media hasil kompresi tidak valid")
        }
        val signReq = JSONObject().apply {
            put("kind", kind)
            put("mimeType", compressed.mimeType)
            put("bytes", compressed.file.length())
            if (compressed.isVideo) {
                put("durationSec", compressed.durationSec)
            }
        }
        val signRes = when (val r = requestJson("POST", "/v1/media/sign", signReq, tok)) {
            is CloudApiResult.Success -> r.data
            is CloudApiResult.Error -> return r
        }

        val uploadUrl = signRes.optString("uploadUrl", "")
        val apiKey = signRes.optString("apiKey", "")
        val timestamp = signRes.optLong("timestamp", 0L).toString()
        val publicId = signRes.optString("publicId", "")
        val signature = signRes.optString("signature", "")
        if (uploadUrl.isBlank() || signature.isBlank() || publicId.isBlank()) {
            return CloudApiResult.Error("Signature upload server tidak valid")
        }

        val cldJson = withContext(Dispatchers.IO) {
            runCatching {
                val multipart = MultipartBody.Builder().setType(MultipartBody.FORM)
                    .addFormDataPart("api_key", apiKey)
                    .addFormDataPart("timestamp", timestamp)
                    .addFormDataPart("public_id", publicId)
                    .addFormDataPart("signature", signature)
                    .addFormDataPart(
                        "file",
                        compressed.file.name,
                        compressed.file.asRequestBody(compressed.mimeType.toMediaType()),
                    )
                    .build()
                val req = Request.Builder().url(uploadUrl).post(multipart).build()
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("Upload media gagal (${resp.code}). Silakan coba lagi beberapa saat.")
                    }
                    JSONObject(raw)
                }
            }
        }
        val uploaded = cldJson.getOrElse {
            return CloudApiResult.Error(it.message ?: "Upload media gagal")
        }

        val secureUrl = uploaded.optString("secure_url", "")
        val uploadedBytes = uploaded.optLong("bytes", compressed.file.length())
        val format = uploaded.optString("format", if (compressed.isVideo) "mp4" else "webp")
        val confirmBody = JSONObject().apply {
            put("kind", kind)
            put("publicId", publicId)
            put("secureUrl", secureUrl)
            put("bytes", uploadedBytes)
            if (compressed.isVideo) {
                put("durationSec", uploaded.optDouble("duration", compressed.durationSec).coerceIn(0.5, 8.0))
            }
            put("format", format)
        }
        return when (val conf = requestJson("POST", "/v1/media/confirm", confirmBody, tok)) {
            is CloudApiResult.Success -> {
                val userObj = conf.data.optJSONObject("user")
                    ?: return CloudApiResult.Error("Konfirmasi media berhasil namun profil kosong")
                val user = CloudUser.fromJson(userObj)
                applyAuthenticatedUser(tok, user, null, null)
                CloudApiResult.Success(user)
            }
            is CloudApiResult.Error -> conf
        }
    }

    suspend fun performDailyCheckin() {
        val tok = tokenCache ?: return
        val res = requestJson("POST", "/v1/events/checkin", JSONObject(), tok)
        if (res is CloudApiResult.Success) {
            val todayWib = currentWibDateString()
            lastCheckinWibDate = todayWib
            context.dataStore.edit { it[BeatlesCloudLastCheckinWibKey] = todayWib }
            res.data.optJSONObject("user")?.let {
                applyAuthenticatedUser(tok, CloudUser.fromJson(it), null, null)
            }
        }
    }

    suspend fun reportTrackPlayed(trackId: String, durationSeconds: Long) {
        val tok = tokenCache ?: return
        val body = JSONObject().apply {
            put("trackId", trackId)
            put("durationSeconds", durationSeconds)
        }
        val res = requestJson("POST", "/v1/events/play", body, tok)
        if (res is CloudApiResult.Success) {
            res.data.optJSONObject("user")?.let {
                applyAuthenticatedUser(tok, CloudUser.fromJson(it), null, null)
            }
        }
        // Best-effort lightweight history push (at most every 45s)
        val now = System.currentTimeMillis()
        if (now - lastHistorySyncMs >= 45_000L) {
            lastHistorySyncMs = now
            runCatching {
                val ev = database.events().first().firstOrNull()
                if (ev != null && ev.song.id == trackId) {
                    val item = CloudTrackItem(
                        trackId = ev.song.id,
                        title = ev.song.song.title,
                        artist = ev.song.artists.joinToString(", ") { it.name }.ifBlank { "Artist" },
                        album = ev.song.album?.title,
                        thumbnailUrl = ev.song.song.thumbnailUrl,
                        durationSec = ev.song.song.duration,
                        playedAt = now,
                    )
                    val syncBody = JSONObject().apply { put("track", item.toJson()) }
                    requestJson("POST", "/v1/sync/history", syncBody, tok)
                }
            }
        }
    }

    suspend fun claimMissionReward(missionId: String) {
        val tok = tokenCache ?: return
        val body = JSONObject().apply { put("missionId", missionId) }
        val res = requestJson("POST", "/v1/events/mission", body, tok)
        if (res is CloudApiResult.Success) {
            res.data.optJSONObject("user")?.let {
                applyAuthenticatedUser(tok, CloudUser.fromJson(it), null, null)
            }
        }
    }

    suspend fun claimGameXp(gameType: String, xp: Int) {
        val tok = tokenCache ?: return
        val body = JSONObject().apply {
            put("gameType", gameType)
            put("xp", xp)
        }
        val res = requestJson("POST", "/v1/events/game", body, tok)
        if (res is CloudApiResult.Success) {
            res.data.optJSONObject("user")?.let {
                applyAuthenticatedUser(tok, CloudUser.fromJson(it), null, null)
            }
        }
    }

    suspend fun syncLibraryToCloud(): CloudApiResult<String> {
        val tok = tokenCache ?: return CloudApiResult.Error("Belum login Beatles Cloud")
        return withContext(Dispatchers.IO) {
            // 1. History (latest 30 events)
            val events = database.events().first().take(30)
            val histArr = JSONArray()
            events.forEach { ev ->
                histArr.put(
                    CloudTrackItem(
                        trackId = ev.song.id,
                        title = ev.song.song.title,
                        artist = ev.song.artists.joinToString(", ") { it.name }.ifBlank { "Artist" },
                        album = ev.song.album?.title,
                        thumbnailUrl = ev.song.song.thumbnailUrl,
                        durationSec = ev.song.song.duration,
                        playedAt = ev.event.timestamp.atZone(ZoneOffset.systemDefault()).toInstant().toEpochMilli(),
                    ).toJson()
                )
            }
            if (histArr.length() > 0) {
                requestJson("POST", "/v1/sync/history", JSONObject().apply { put("items", histArr) }, tok)
            }

            // 2. Favorites (up to 150)
            val liked = database.likedSongsByCreateDateAsc().first().reversed().take(150)
            val favArr = JSONArray()
            liked.forEach { s ->
                favArr.put(
                    CloudTrackItem(
                        trackId = s.song.id,
                        title = s.song.title,
                        artist = s.artists.joinToString(", ") { it.name }.ifBlank { "Artist" },
                        album = s.album?.title,
                        thumbnailUrl = s.song.thumbnailUrl,
                        durationSec = s.song.duration,
                    ).toJson()
                )
            }
            requestJson("PUT", "/v1/sync/favorites", JSONObject().apply { put("items", favArr) }, tok)

            // 3. Playlists (create/update public mirror for top 25 local playlists)
            val remotePlRes = requestJson("GET", "/v1/playlists", null, tok)
            val existingByTitle = mutableMapOf<String, String>()
            if (remotePlRes is CloudApiResult.Success) {
                val arr = remotePlRes.data.optJSONArray("playlists") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "")
                    val title = o.optString("title", "")
                    if (id.isNotBlank() && title.isNotBlank()) {
                        existingByTitle[title.lowercase()] = id
                    }
                }
            }
            val localPlaylists = database.playlistsByUpdatedDateAsc().first().reversed().take(25)
            var syncedPlaylists = 0
            for (pl in localPlaylists) {
                val tracks = database.playlistSongs(pl.playlist.id).first().take(300)
                val trArr = JSONArray()
                tracks.forEach { ps ->
                    trArr.put(
                        CloudTrackItem(
                            trackId = ps.song.song.id,
                            title = ps.song.song.title,
                            artist = ps.song.artists.joinToString(", ") { it.name }.ifBlank { "Artist" },
                            album = ps.song.album?.title,
                            thumbnailUrl = ps.song.song.thumbnailUrl,
                            durationSec = ps.song.song.duration,
                        ).toJson()
                    )
                }
                val cover = pl.thumbnails.firstOrNull()?.takeIf { it.startsWith("https://") } ?: ""
                val plBody = JSONObject().apply {
                    put("title", pl.playlist.name.take(80))
                    if (cover.isNotBlank()) put("coverUrl", cover)
                    put("isPublic", true)
                    put("tracks", trArr)
                }
                val existingId = existingByTitle[pl.playlist.name.trim().lowercase()]
                val r = if (existingId != null) {
                    requestJson("PUT", "/v1/playlists/$existingId", plBody, tok)
                } else {
                    requestJson("POST", "/v1/playlists", plBody, tok)
                }
                if (r is CloudApiResult.Success) syncedPlaylists++
            }
            CloudApiResult.Success(
                "Tersinkron: ${histArr.length()} riwayat, ${favArr.length()} favorit, $syncedPlaylists playlist"
            )
        }
    }

    suspend fun fetchLeaderboard(type: String): CloudApiResult<List<CloudLeaderboardEntry>> {
        val safeType = if (type == "streak") "streak" else "exp"
        return when (val res = requestJson("GET", "/v1/leaderboard?type=$safeType&limit=50", null, null)) {
            is CloudApiResult.Success -> {
                val arr = res.data.optJSONArray("items") ?: JSONArray()
                val out = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val rank = obj.optInt("rank", i + 1)
                        add(CloudLeaderboardEntry(rank = rank, user = CloudUser.fromJson(obj)))
                    }
                }
                CloudApiResult.Success(out)
            }
            is CloudApiResult.Error -> res
        }
    }

    suspend fun searchUsers(query: String): CloudApiResult<List<CloudUser>> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return when (val res = requestJson("GET", "/v1/users/search?q=$encoded&limit=30", null, null)) {
            is CloudApiResult.Success -> {
                val arr = res.data.optJSONArray("items") ?: JSONArray()
                val out = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(CloudUser.fromJson(it)) }
                    }
                }
                CloudApiResult.Success(out)
            }
            is CloudApiResult.Error -> res
        }
    }

    suspend fun fetchPublicProfile(userId: Long): CloudApiResult<CloudPublicProfile> {
        return when (val res = requestJson("GET", "/v1/users/$userId", null, null)) {
            is CloudApiResult.Success -> {
                val uObj = res.data.optJSONObject("user")
                    ?: return CloudApiResult.Error("Profil pengguna tidak ditemukan")
                val histArr = res.data.optJSONArray("recentHistory") ?: JSONArray()
                val favArr = res.data.optJSONArray("favorites") ?: JSONArray()
                val plArr = res.data.optJSONArray("publicPlaylists") ?: JSONArray()
                val history = buildList {
                    for (i in 0 until histArr.length()) {
                        histArr.optJSONObject(i)?.let { CloudTrackItem.fromJson(it)?.let(::add) }
                    }
                }
                val favorites = buildList {
                    for (i in 0 until favArr.length()) {
                        favArr.optJSONObject(i)?.let { CloudTrackItem.fromJson(it)?.let(::add) }
                    }
                }
                val playlists = buildList {
                    for (i in 0 until plArr.length()) {
                        plArr.optJSONObject(i)?.let { add(CloudPublicPlaylistSummary.fromJson(it)) }
                    }
                }
                CloudApiResult.Success(
                    CloudPublicProfile(
                        user = CloudUser.fromJson(uObj),
                        recentHistory = history,
                        favorites = favorites,
                        publicPlaylists = playlists,
                    )
                )
            }
            is CloudApiResult.Error -> res
        }
    }

    suspend fun fetchPublicPlaylistDetail(ownerId: Long, playlistId: String): CloudApiResult<CloudPublicPlaylistDetail> {
        return when (val res = requestJson("GET", "/v1/users/$ownerId/playlists/$playlistId", null, null)) {
            is CloudApiResult.Success -> {
                val pObj = res.data.optJSONObject("playlist")
                    ?: return CloudApiResult.Error("Detail playlist tidak tersedia")
                CloudApiResult.Success(CloudPublicPlaylistDetail.fromJson(pObj))
            }
            is CloudApiResult.Error -> res
        }
    }

    suspend fun copyPublicPlaylistToLocal(detail: CloudPublicPlaylistDetail): CloudApiResult<Int> {
        if (detail.tracks.isEmpty()) {
            return CloudApiResult.Error("Playlist publik ini belum memiliki lagu")
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val localPlaylistId = PlaylistEntity.generatePlaylistId()
                database.query {
                    insert(
                        PlaylistEntity(
                            id = localPlaylistId,
                            name = detail.title.take(80),
                            bookmarkedAt = java.time.LocalDateTime.now(),
                            isEditable = true,
                        )
                    )
                    detail.tracks.forEachIndexed { index, track ->
                        insert(
                            SongEntity(
                                id = track.trackId,
                                title = track.title,
                                duration = track.durationSec.coerceAtLeast(0),
                                thumbnailUrl = track.thumbnailUrl,
                            )
                        )
                        insert(
                            PlaylistSongMap(
                                songId = track.trackId,
                                playlistId = localPlaylistId,
                                position = index,
                            )
                        )
                    }
                }
                // Also clone into Cloud account if logged in
                tokenCache?.let { tok ->
                    requestJson("POST", "/v1/playlists/${detail.id}/save", JSONObject(), tok)
                }
                CloudApiResult.Success(detail.tracks.size)
            }.getOrElse {
                CloudApiResult.Error(it.message ?: "Gagal menyimpan playlist ke Library lokal")
            }
        }
    }

    /**
     * Global Chat (Pull ONLY while Chat screen is actively visible; zero push notifications!).
     */
    suspend fun fetchChatMessages(afterId: Long = 0L): CloudApiResult<ChatPollResponse> {
        val qs = if (afterId > 0L) "?after=$afterId" else ""
        return when (val res = requestJson("GET", "/v1/chat$qs", null, tokenCache)) {
            is CloudApiResult.Success -> {
                val arr = res.data.optJSONArray("messages") ?: JSONArray()
                val msgs = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(CloudChatMessage.fromJson(it)) }
                    }
                }
                CloudApiResult.Success(
                    ChatPollResponse(
                        chatEnabled = res.data.optBoolean("chatEnabled", true),
                        slowmodeSec = res.data.optInt("slowmodeSec", 5),
                        maxChars = res.data.optInt("maxChars", 160),
                        maxMessages = res.data.optInt("maxMessages", 50),
                        messages = msgs,
                    )
                )
            }
            is CloudApiResult.Error -> res
        }
    }

    suspend fun sendChatMessage(message: String, sharedTrack: CloudTrackItem?): CloudApiResult<CloudChatMessage> {
        val tok = tokenCache ?: return CloudApiResult.Error("Masuk akun Beatles Cloud untuk mengirim pesan")
        val body = JSONObject().apply {
            put("message", message.trim())
            if (sharedTrack != null) {
                put("sharedTrack", sharedTrack.toJson())
            }
        }
        return when (val res = requestJson("POST", "/v1/chat", body, tok)) {
            is CloudApiResult.Success -> {
                val mObj = res.data.optJSONObject("message")
                    ?: return CloudApiResult.Error("Respon pesan tidak valid")
                CloudApiResult.Success(CloudChatMessage.fromJson(mObj))
            }
            is CloudApiResult.Error -> {
                // Refresh user flags on ban error so countdown/reason banner reflects latest ban status
                if (res.code == 403) {
                    scope.launch { refreshMe() }
                }
                res
            }
        }
    }

    suspend fun submitReport(category: String, title: String, message: String): CloudApiResult<Unit> {
        val tok = tokenCache ?: return CloudApiResult.Error("Login Beatles Cloud untuk mengirim laporan")
        val body = JSONObject().apply {
            put("category", if (category == "suggestion") "suggestion" else "bug")
            put("title", title.trim())
            put("message", message.trim())
            put("appVersion", BuildConfig.VERSION_NAME)
            put("deviceInfo", "${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})")
        }
        return when (val res = requestJson("POST", "/v1/reports", body, tok)) {
            is CloudApiResult.Success -> CloudApiResult.Success(Unit)
            is CloudApiResult.Error -> res
        }
    }

    suspend fun fetchMyReports(): CloudApiResult<List<CloudReportItem>> {
        val tok = tokenCache ?: return CloudApiResult.Error("Belum login")
        return when (val res = requestJson("GET", "/v1/reports/mine", null, tok)) {
            is CloudApiResult.Success -> {
                val arr = res.data.optJSONArray("reports") ?: JSONArray()
                val items = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(CloudReportItem.fromJson(it)) }
                    }
                }
                CloudApiResult.Success(items)
            }
            is CloudApiResult.Error -> res
        }
    }

    private suspend fun applyAuthenticatedUser(
        token: String,
        user: CloudUser,
        hasYtBackup: Boolean?,
        vaultUpdatedAt: Long?,
    ) {
        val mState = _mediaUploadState.value
        val effectiveUser = user.copy(
            avatarUrl = if (mState.isUploadingAvatar && !mState.previewAvatarUrl.isNullOrBlank()) mState.previewAvatarUrl else user.avatarUrl,
            bannerUrl = if (mState.isUploadingBanner && !mState.previewBannerUrl.isNullOrBlank()) mState.previewBannerUrl else user.bannerUrl,
            bannerType = if (mState.isUploadingBanner && !mState.previewBannerUrl.isNullOrBlank()) (if (mState.previewBannerIsVideo) "video" else "image") else user.bannerType,
        )

        tokenCache = token
        BeatlesCloudBridge.isCloudLoggedIn = true

        val userJson = serializeUserJson(effectiveUser)
        context.dataStore.edit { prefs ->
            prefs[BeatlesCloudTokenKey] = token
            prefs[BeatlesCloudUserJsonKey] = userJson
            prefs[ProfileLocalNameV2Key] = effectiveUser.displayName
            prefs[ProfileLocalHandleV2Key] = "@${effectiveUser.username}"
            if (effectiveUser.bio.isNotBlank()) prefs[ProfileLocalBioV2Key] = effectiveUser.bio
            if (effectiveUser.avatarUrl.isNotBlank()) prefs[ProfileLocalAvatarUriV2Key] = effectiveUser.avatarUrl
            if (effectiveUser.bannerUrl.isNotBlank()) {
                prefs[ProfileLocalBannerUriKey] = effectiveUser.bannerUrl
                prefs[ProfileLocalBannerIsVideoKey] = effectiveUser.bannerType == "video"
            }
        }

        val todayWib = currentWibDateString()
        MusicJourneyManager.applyServerAuthoritativeState(
            context = context,
            totalExp = effectiveUser.totalExp,
            serverLevel = effectiveUser.level,
            currentStreak = effectiveUser.currentStreak,
            bestStreak = effectiveUser.bestStreak,
            checkedInToday = effectiveUser.lastCheckinDate == todayWib,
        )

        val prev = _sessionState.value
        _sessionState.value = CloudSessionState(
            isLoggedIn = true,
            isLoading = false,
            user = effectiveUser,
            hasYtSessionBackup = hasYtBackup ?: prev.hasYtSessionBackup,
            vaultUpdatedAt = vaultUpdatedAt ?: prev.vaultUpdatedAt,
            lastError = null,
        )
    }

    private fun serializeUserJson(user: CloudUser): String = JSONObject().apply {
        put("id", user.id)
        put("uidLabel", user.uidLabel)
        put("username", user.username)
        put("displayName", user.displayName)
        put("bio", user.bio)
        put("avatarUrl", user.avatarUrl)
        put("bannerUrl", user.bannerUrl)
        put("bannerType", user.bannerType)
        put("bannerDurationSec", user.bannerDurationSec)
        put("totalExp", user.totalExp)
        put("level", user.level)
        put("levelTitleId", user.levelTitleId)
        put("levelTitleEn", user.levelTitleEn)
        put("levelBadgeUrl", user.levelBadgeUrl)
        put("currentStreak", user.currentStreak)
        put("bestStreak", user.bestStreak)
        put("isVerified", user.isVerified)
        put("verifiedBadgeUrl", user.verifiedBadgeUrl ?: JSONObject.NULL)
        put("role", user.role)
        put("roleBadgeUrl", user.roleBadgeUrl ?: JSONObject.NULL)
        put("isEarlyUser", user.isEarlyUser)
        put("isOnline", user.isOnline ?: JSONObject.NULL)
        put("lastSeenAt", user.lastSeenAt ?: JSONObject.NULL)
        put("createdAt", user.createdAt)
        put("rankExp", user.rankExp ?: JSONObject.NULL)
        put("rankStreak", user.rankStreak ?: JSONObject.NULL)
        put("isBanned", user.isBanned)
        put("isChatBanned", user.isChatBanned)
        put("chatBanUntil", user.chatBanUntil ?: JSONObject.NULL)
        put("chatBanReason", user.chatBanReason)
        put("reportBanned", user.reportBanned)
        put("lastCheckinDate", user.lastCheckinDate ?: JSONObject.NULL)
        put("showOnline", user.showOnline)
        put("showHistory", user.showHistory)
        put("showFavorites", user.showFavorites)
    }.toString()

    private suspend fun requestJson(
        method: String,
        path: String,
        body: JSONObject?,
        bearerToken: String?,
    ): CloudApiResult<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val reqBuilder = Request.Builder().url("$baseUrl$path")
            if (!bearerToken.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $bearerToken")
            }
            when (method) {
                "GET" -> reqBuilder.get()
                "DELETE" -> reqBuilder.delete(body?.toString()?.toRequestBody(jsonMediaType))
                "POST" -> reqBuilder.post((body ?: JSONObject()).toString().toRequestBody(jsonMediaType))
                "PUT" -> reqBuilder.put((body ?: JSONObject()).toString().toRequestBody(jsonMediaType))
                "PATCH" -> reqBuilder.patch((body ?: JSONObject()).toString().toRequestBody(jsonMediaType))
                else -> reqBuilder.get()
            }
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                if (!resp.isSuccessful || !obj.optBoolean("ok", resp.isSuccessful)) {
                    val errMsg = obj.optString("error", "").ifBlank {
                        obj.optString("message", "Permintaan gagal (${resp.code})")
                    }
                    return@withContext CloudApiResult.Error(errMsg, resp.code)
                }
                CloudApiResult.Success(obj)
            }
        }.getOrElse { e ->
            Timber.tag("BeatlesCloud").w(e, "HTTP failure on $method $path")
            CloudApiResult.Error("Koneksi ke server gagal: ${e.localizedMessage ?: "offline"}")
        }
    }
}

data class ChatPollResponse(
    val chatEnabled: Boolean,
    val slowmodeSec: Int,
    val maxChars: Int,
    val maxMessages: Int,
    val messages: List<CloudChatMessage>,
)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BeatlesCloudEntryPoint {
    fun cloudRepo(): BeatlesCloudRepository
}

fun provideBeatlesCloudRepo(context: Context): BeatlesCloudRepository =
    EntryPointAccessors.fromApplication(
        context.applicationContext,
        BeatlesCloudEntryPoint::class.java,
    ).cloudRepo()

@HiltViewModel
class BeatlesCloudViewModel @Inject constructor(
    val repo: BeatlesCloudRepository,
) : ViewModel()
