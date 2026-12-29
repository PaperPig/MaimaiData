package com.paperpig.maimaidata.network.friend

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.annotations.SerializedName
import com.paperpig.maimaidata.model.FriendSource
import com.paperpig.maimaidata.model.FriendRawScore
import com.paperpig.maimaidata.model.FriendScoreSnapshot
import com.paperpig.maimaidata.utils.FriendStore
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class FriendSummaryDto(
    @SerializedName("provider") val provider: String = "",
    @SerializedName("display_name") val displayName: String = "",
    @SerializedName("identifier") val identifier: String = "",
    @SerializedName("rating") val rating: Int = 0,
    @SerializedName("record_count") val recordCount: Int = 0,
    @SerializedName("synced_at") val syncedAt: Long = 0L
) {
    fun toFriendSource(): FriendSource? = FriendSource.fromWireKey(provider)
}

private data class FriendChartScoreDto(
    @SerializedName("song_id") val songId: Int? = null,
    val type: String? = null,
    @SerializedName("level_index") val levelIndex: Int? = null,
    val achievements: Double? = null
) {
    fun toScore(): FriendRawScore {
        val id = songId ?: throw IOException("好友成绩缺少歌曲 ID")
        val chartType = type?.takeIf { it.isNotBlank() } ?: throw IOException("好友成绩缺少谱面类型")
        val difficulty = levelIndex ?: throw IOException("好友成绩缺少难度")
        val value = achievements ?: throw IOException("好友成绩缺少达成率")
        if (id <= 0 || difficulty < 0 || !value.isFinite() || value < 0 || value > Int.MAX_VALUE / 10000.0) {
            throw IOException("好友成绩格式无效，已保留原成绩")
        }
        return FriendRawScore(id, chartType, difficulty, value)
    }
}

private data class FriendRecordsDto(
    val provider: String? = null,
    @SerializedName("display_name") val displayName: String? = null,
    val identifier: String? = null,
    val rating: Int? = null,
    @SerializedName("record_count") val recordCount: Int? = null,
    @SerializedName("synced_at") val syncedAt: Long? = null,
    val records: List<FriendChartScoreDto?>? = null
) {
    fun toSnapshot(): FriendScoreSnapshot {
        val source = FriendSource.fromWireKey(provider) ?: throw IOException("好友成绩平台无效")
        val account = identifier?.takeIf { it.isNotBlank() } ?: throw IOException("好友成绩缺少账号标识")
        val time = syncedAt?.takeIf { it > 0 } ?: throw IOException("好友成绩缺少同步时间")
        val scores = records?.map { it?.toScore() ?: throw IOException("好友成绩记录无效") }
            ?: throw IOException("好友成绩尚未完整返回，请稍后刷新")
        if (recordCount != scores.size) {
            throw IOException("好友成绩不完整，已保留原成绩")
        }
        return FriendScoreSnapshot(source, displayName.orEmpty(), account, rating ?: 0, time, scores)
    }
}

data class RedeemInviteResult(
    @SerializedName("view_token") val viewToken: String = "",
    @SerializedName("friend") val friend: FriendSummaryDto = FriendSummaryDto()
)

data class OwnerInviteResult(
    @SerializedName("code") val code: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("expires_at") val expiresAt: Long = 0L
)

data class OwnerViewerItem(
    @SerializedName("id") val id: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("created_at") val createdAt: Long = 0L,
    @SerializedName("last_used_at") val lastUsedAt: Long = 0L
)

private data class OwnerViewersResponse(
    @SerializedName("viewers") val viewers: List<OwnerViewerItem> = emptyList()
)

private data class RevokeOwnerGrantResponse(
    @SerializedName("deleted") val deleted: Boolean = false
)

private data class RelayErrorBody(
    @SerializedName("error") val error: String? = null,
    @SerializedName("message") val message: String? = null
)

class FriendRelayException(
    val statusCode: Int,
    val errorCode: String?,
    message: String,
    val retryAfterSeconds: Int? = null
) : IOException(message)

/**
 * Cloudflare Worker 好友中继轻后端客户端。
 * 仅处理 owner_token / view_token 与一次性好友码，永不接触上游 OAuth client_secret 或 Token。
 */
class FriendRelayClient(
    private val okHttpClient: OkHttpClient = defaultOkHttpClient()
) {
    private val gson = Gson()

    fun buildOAuthStartUrl(
        baseUrl: String = FriendStore.DEFAULT_RELAY_BASE_URL,
        source: FriendSource
    ): String {
        val cleanBase = requireBaseUrl(baseUrl)
        return "$cleanBase/oauth/start/${source.wireKey}?mode=app"
    }

    @Throws(IOException::class)
    fun redeemInviteCode(
        baseUrl: String = FriendStore.DEFAULT_RELAY_BASE_URL,
        code: String
    ): RedeemInviteResult {
        val cleanBase = requireBaseUrl(baseUrl)
        val trimmedCode = code.trim()
        if (trimmedCode.isEmpty()) {
            throw FriendRelayException(0, "missing_code", "请输入一次性好友码")
        }
        val body = gson.toJson(mapOf("code" to trimmedCode)).toRequestBody(MEDIA_TYPE_JSON)
        val request = Request.Builder()
            .url("$cleanBase/api/friends/redeem")
            .post(body)
            .build()
        return executeJson(request, RedeemInviteResult::class.java)
    }

    @Throws(IOException::class)
    fun fetchFriendSummary(
        baseUrl: String = FriendStore.DEFAULT_RELAY_BASE_URL,
        viewToken: String,
        force: Boolean = true
    ): FriendSummaryDto {
        val cleanBase = requireBaseUrl(baseUrl)
        val trimmedToken = viewToken.trim()
        if (trimmedToken.isEmpty()) {
            throw FriendRelayException(401, "invalid_view_token", "缺少只读查看凭证，请重新用好友码添加")
        }
        val query = if (force) "?force=1" else ""
        val request = Request.Builder()
            .url("$cleanBase/api/friends/summary$query")
            .header("Authorization", "Bearer $trimmedToken")
            .get()
            .build()
        return executeJson(request, FriendSummaryDto::class.java)
    }

    @Throws(IOException::class)
    fun fetchFriendRecords(
        baseUrl: String = FriendStore.DEFAULT_RELAY_BASE_URL,
        viewToken: String,
        force: Boolean = true
    ): FriendScoreSnapshot {
        val cleanBase = requireBaseUrl(baseUrl)
        val trimmedToken = viewToken.trim()
        if (trimmedToken.isEmpty()) {
            throw FriendRelayException(401, "invalid_view_token", "缺少只读查看凭证，请重新用好友码添加")
        }
        val query = if (force) "?force=1" else ""
        val request = Request.Builder()
            .url("$cleanBase/api/friends/records$query")
            .header("Authorization", "Bearer $trimmedToken")
            .get()
            .build()
        return executeJson(request, FriendRecordsDto::class.java).toSnapshot()
    }

    @Throws(IOException::class)
    fun fetchOwnerProfile(
        baseUrl: String = FriendStore.DEFAULT_RELAY_BASE_URL,
        ownerToken: String
    ): FriendSummaryDto {
        val cleanBase = requireBaseUrl(baseUrl)
        val request = Request.Builder()
            .url("$cleanBase/api/owner/me")
            .header("Authorization", "Bearer ${ownerToken.trim()}")
            .get()
            .build()
        return executeJson(request, FriendSummaryDto::class.java)
    }

    @Throws(IOException::class)
    fun createInviteCode(
        baseUrl: String = FriendStore.DEFAULT_RELAY_BASE_URL,
        ownerToken: String,
        label: String
    ): OwnerInviteResult {
        val cleanBase = requireBaseUrl(baseUrl)
        val body = gson.toJson(mapOf("label" to label.trim().take(32))).toRequestBody(MEDIA_TYPE_JSON)
        val request = Request.Builder()
            .url("$cleanBase/api/owner/invites")
            .header("Authorization", "Bearer ${ownerToken.trim()}")
            .post(body)
            .build()
        return executeJson(request, OwnerInviteResult::class.java)
    }

    @Throws(IOException::class)
    fun listOwnerViewers(
        baseUrl: String = FriendStore.DEFAULT_RELAY_BASE_URL,
        ownerToken: String
    ): List<OwnerViewerItem> {
        val cleanBase = requireBaseUrl(baseUrl)
        val request = Request.Builder()
            .url("$cleanBase/api/owner/viewers")
            .header("Authorization", "Bearer ${ownerToken.trim()}")
            .get()
            .build()
        return executeJson(request, OwnerViewersResponse::class.java).viewers
    }

    @Throws(IOException::class)
    fun revokeViewer(
        baseUrl: String = FriendStore.DEFAULT_RELAY_BASE_URL,
        ownerToken: String,
        viewerId: String
    ) {
        val cleanBase = requireBaseUrl(baseUrl)
        val encodedId = URLEncoder.encode(viewerId, Charsets.UTF_8.name())
        val request = Request.Builder()
            .url("$cleanBase/api/owner/viewers/$encodedId")
            .header("Authorization", "Bearer ${ownerToken.trim()}")
            .delete()
            .build()
        executeRaw(request)
    }

    @Throws(IOException::class)
    fun revokeOwnerGrant(
        baseUrl: String = FriendStore.DEFAULT_RELAY_BASE_URL,
        ownerToken: String
    ) {
        val cleanBase = requireBaseUrl(baseUrl)
        val request = Request.Builder()
            .url("$cleanBase/api/owner/grant")
            .header("Authorization", "Bearer ${ownerToken.trim()}")
            .delete()
            .build()
        val result = executeJson(request, RevokeOwnerGrantResponse::class.java)
        if (!result.deleted) throw IOException("轻后端未确认解绑")
    }

    private fun <T> executeJson(request: Request, clazz: Class<T>): T {
        val raw = executeRaw(request)
        if (raw.isEmpty()) {
            throw IOException("轻后端返回空响应")
        }
        val parsed = try {
            gson.fromJson(raw, clazz)
        } catch (e: JsonParseException) {
            throw IOException("无法解析轻后端响应", e)
        }
        return parsed ?: throw IOException("无法解析轻后端响应")
    }

    private fun executeRaw(request: Request): String {
        okHttpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string()?.trim().orEmpty()
            if (response.isSuccessful) {
                return rawBody
            }
            val parsedError = runCatching {
                gson.fromJson(rawBody, RelayErrorBody::class.java)
            }.getOrNull()
            val errorCode = parsedError?.error?.takeIf { it.isNotBlank() }
            val serverMessage = parsedError?.message?.takeIf { it.isNotBlank() }
            val friendlyMessage = mapErrorMessage(response.code, errorCode, serverMessage)
            // 同步界面使用服务端给出的等待时间提示用户重试。
            val retryAfterSeconds = response.header("Retry-After")
                ?.trim()?.toIntOrNull()?.takeIf { response.code == 429 && it > 0 }
            throw FriendRelayException(response.code, errorCode, friendlyMessage, retryAfterSeconds)
        }
    }

    private fun mapErrorMessage(status: Int, errorCode: String?, serverMessage: String?): String {
        return when (errorCode) {
            "invalid_or_expired_code" -> "一次性好友码无效、已使用或已过期（10分钟有效），请让好友重新生成"
            "viewer_revoked" -> "好友已撤销你的查看权限"
            "invalid_view_token" -> "查看凭证无效，请移除后用新的好友码重新添加"
            "invalid_owner_token" -> "本人分享凭证已失效，请重新进行 OAuth 授权"
            "upstream_revoked", "upstream_unauthorized" -> "好友的上游授权已失效或被撤销，请让好友重新授权"
            "upstream_rate_limited" -> "上游查分器请求过于频繁，请稍后再试"
            "records_refresh_cooldown", "records_refresh_in_progress" -> "好友成绩暂不可刷新，请稍后再试"
            "records_refresh_timeout" -> "获取好友成绩超时，请稍后刷新"
            "provider_not_configured" -> "轻后端尚未配置该平台的 OAuth 应用凭据"
            "server_not_configured" -> "轻后端尚未配置 TOKEN_ENC_KEY"
            "refresh_in_progress" -> "正在刷新授权令牌，请稍后重试"
            else -> serverMessage ?: "请求轻后端失败（HTTP $status）"
        }
    }

    private fun requireBaseUrl(baseUrl: String): String {
        val normalized = FriendStore.normalizeRelayBaseUrl(baseUrl)
        if (normalized.isEmpty()) {
            throw FriendRelayException(0, "missing_relay_url", "好友中继服务地址无效")
        }
        return normalized
    }

    companion object {
        private val MEDIA_TYPE_JSON = "application/json; charset=utf-8".toMediaType()

        val instance: FriendRelayClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
            FriendRelayClient()
        }

        private fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }
    }
}
