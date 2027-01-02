package com.paperpig.maimaidata.shared.friend

sealed interface OAuthCallbackParseResult {
    data object Ignored : OAuthCallbackParseResult
    data class AuthError(val message: String) : OAuthCallbackParseResult
    data object Invalid : OAuthCallbackParseResult
    data class Authorized(
        val source: SharedFriendSource,
        val ownerToken: String,
        val displayName: String,
        val identifier: String,
        val rating: Int,
        val recordCount: Int
    ) : OAuthCallbackParseResult
}

object FriendManageRules {
    const val DEFAULT_RELAY_BASE_URL = "https://maimai-oauth.pppg.site"
    const val OAUTH_CALLBACK_SCHEME = "maimaidata"
    const val OAUTH_CALLBACK_HOST = "friend-oauth"
    const val INVITE_LABEL_MAX_LENGTH = 32
    const val UNNAMED_VIEWER_LABEL = "未命名好友"

    private val OWNER_AUTH_EXPIRED_CODES = setOf(
        "invalid_owner_token",
        "upstream_revoked",
        "upstream_unauthorized"
    )

    private val VIEWER_SCORE_REVOKED_CODES = setOf(
        "viewer_revoked",
        "invalid_view_token",
        "upstream_revoked",
        "upstream_unauthorized",
        "upstream_forbidden"
    )

    fun normalizeRelayBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        return if (lower.startsWith("https://") || lower.startsWith("http://")) {
            trimmed
        } else {
            ""
        }
    }

    fun mapRelayErrorMessage(status: Int, errorCode: String?, serverMessage: String?): String {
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

    fun isOwnerAuthorizationExpiredError(statusCode: Int, errorCode: String?): Boolean =
        statusCode == 401 && errorCode in OWNER_AUTH_EXPIRED_CODES

    fun isInvalidOwnerTokenForUnbind(statusCode: Int, errorCode: String?): Boolean =
        statusCode == 401 && errorCode == "invalid_owner_token"

    fun isViewerScoreRevokedError(errorCode: String?): Boolean =
        errorCode != null && errorCode in VIEWER_SCORE_REVOKED_CODES

    fun ownerAccountPrimaryValue(grant: SharedOwnerShareGrant): String =
        if (grant.source == SharedFriendSource.LXNS) grant.displayName else grant.identifier

    fun ownerAccountDetailValue(grant: SharedOwnerShareGrant): String =
        if (grant.source == SharedFriendSource.LXNS) grant.identifier else grant.displayName

    fun sanitizeInviteLabel(raw: String): String =
        raw.trim().take(INVITE_LABEL_MAX_LENGTH)

    fun viewerDisplayName(label: String): String =
        label.ifBlank { UNNAMED_VIEWER_LABEL }

    fun parseOAuthCallback(
        scheme: String?,
        host: String?,
        queryParams: Map<String, String?>
    ): OAuthCallbackParseResult {
        if (scheme != OAUTH_CALLBACK_SCHEME || host != OAUTH_CALLBACK_HOST) {
            return OAuthCallbackParseResult.Ignored
        }
        val error = queryParams["error"]?.takeIf { it.isNotBlank() }
        if (error != null) {
            return OAuthCallbackParseResult.AuthError(error)
        }
        val source = SharedFriendSource.fromWireKey(queryParams["provider"])
        val ownerToken = queryParams["owner_token"]?.trim().orEmpty()
        if (source == null || ownerToken.isEmpty()) {
            return OAuthCallbackParseResult.Invalid
        }
        return OAuthCallbackParseResult.Authorized(
            source = source,
            ownerToken = ownerToken,
            displayName = queryParams["display_name"].orEmpty(),
            identifier = queryParams["identifier"].orEmpty(),
            rating = queryParams["rating"]?.toIntOrNull() ?: 0,
            recordCount = queryParams["record_count"]?.toIntOrNull() ?: 0
        )
    }
}
