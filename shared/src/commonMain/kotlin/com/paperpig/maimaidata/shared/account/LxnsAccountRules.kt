package com.paperpig.maimaidata.shared.account

object LxnsAccountRules {
    const val PENDING_SYNC_PLAYER_NAME = "待首次同步"

    fun normalizeToken(rawToken: String): String = rawToken.trim()

    fun validateToken(rawToken: String): LxnsTokenValidation {
        return if (normalizeToken(rawToken).isNotBlank()) {
            LxnsTokenValidation.VALID
        } else {
            LxnsTokenValidation.EMPTY_TOKEN
        }
    }

    fun hasBoundAccount(userToken: String): Boolean = normalizeToken(userToken).isNotBlank()

    fun displayNameForBoundAccount(playerName: String, friendCode: Long): String =
        playerName.ifBlank { friendCode.toString() }

    fun formatBoundSummary(account: LxnsBoundAccount): String =
        "${displayNameForBoundAccount(account.playerName, account.friendCode)}（Rating ${account.rating}）"

    fun createPendingSyncAccount(
        userToken: String,
        pendingName: String = PENDING_SYNC_PLAYER_NAME
    ): LxnsBoundAccount = LxnsBoundAccount(
        userToken = normalizeToken(userToken),
        friendCode = 0L,
        playerName = pendingName,
        rating = 0
    )

    fun shouldRefreshAfterUpload(includesLxnsTarget: Boolean, currentToken: String): Boolean =
        includesLxnsTarget && normalizeToken(currentToken).isNotBlank()

    fun buildApiErrorMessage(statusCode: Int, apiMessage: String?): String {
        val detail = apiMessage?.takeIf { it.isNotBlank() }
        return when (statusCode) {
            401 ->
                "落雪个人 API 密钥无效或已过期（401）${detail?.let { ": $it" } ?: ""}"

            403 ->
                "落雪个人 API 权限拒绝（403）${detail?.let { ": $it" } ?: ""}"

            404 -> when {
                detail?.contains("player", ignoreCase = true) == true ->
                    "未找到落雪玩家档案（404: $detail）：请先在落雪网页同步一次数据"

                else ->
                    "落雪接口返回 404（${detail ?: "Not Found"}）：该接口可能未对个人 API 开放或尚未建档"
            }

            429 ->
                "落雪接口请求过于频繁（429），请稍后再试"

            400 ->
                "请求参数或 HTML 格式有误（400）${detail?.let { ": $it" } ?: ""}"

            else ->
                "落雪接口请求失败（HTTP $statusCode）${detail?.let { ": $it" } ?: ""}"
        }
    }
}
