package com.paperpig.maimaidata.shared.account

object DivingFishAccountRules {
    const val PROBER_GITHUB_URL = "https://github.com/Diving-Fish/maimaidx-prober"

    /**
     * 将当前登录账号放在首位（兼容旧版历史记录缺失但仍处于登录态的情况），
     * 随后按原顺序追加未重复的非空白历史账号。
     */
    fun buildManagedAccounts(
        currentUsername: String,
        savedAccounts: List<DivingFishCredentials>
    ): List<ManagedDivingFishAccount> {
        val result = ArrayList<ManagedDivingFishAccount>()
        val seen = HashSet<String>()
        if (currentUsername.isNotBlank()) {
            seen.add(currentUsername)
            result.add(ManagedDivingFishAccount(username = currentUsername, isCurrent = true))
        }
        for (account in savedAccounts) {
            val username = account.username
            if (username.isNotBlank() && seen.add(username)) {
                result.add(ManagedDivingFishAccount(username = username, isCurrent = false))
            }
        }
        return result
    }

    fun resolvePassword(
        selectedUsername: String,
        currentUsername: String,
        currentPassword: String,
        savedAccounts: List<DivingFishCredentials>
    ): String? {
        if (selectedUsername.isBlank()) return null
        if (selectedUsername == currentUsername) return currentPassword
        return savedAccounts.firstOrNull { it.username == selectedUsername }?.password
    }

    fun addAccountToHistory(
        history: List<DivingFishCredentials>,
        username: String,
        password: String
    ): List<DivingFishCredentials> {
        if (username.isBlank()) return history
        val existingIndex = history.indexOfFirst { it.username == username }
        return if (existingIndex >= 0) {
            history.toMutableList().apply {
                set(existingIndex, DivingFishCredentials(username = username, password = password))
            }
        } else {
            history + DivingFishCredentials(username = username, password = password)
        }
    }

    fun removeAccount(
        currentUsername: String,
        history: List<DivingFishCredentials>,
        targetUsername: String
    ): Pair<List<DivingFishCredentials>, RemoveDivingFishAccountResult> {
        if (targetUsername.isBlank()) {
            return history to RemoveDivingFishAccountResult(removed = false, signedOut = false)
        }
        val wasCurrent = targetUsername == currentUsername
        val updatedHistory = history.filterNot { it.username == targetUsername }
        if (!wasCurrent && updatedHistory.size == history.size) {
            return history to RemoveDivingFishAccountResult(removed = false, signedOut = false)
        }
        return updatedHistory to RemoveDivingFishAccountResult(
            removed = true,
            signedOut = wasCurrent
        )
    }

    fun validateLoginInput(username: String, password: String): DivingFishLoginValidation =
        if (username.isEmpty() || password.isEmpty()) {
            DivingFishLoginValidation.MISSING_CREDENTIALS
        } else {
            DivingFishLoginValidation.VALID
        }

    fun shouldCancelPendingLoginOnDelete(
        signedOut: Boolean,
        pendingLoginUsername: String?,
        deletedUsername: String
    ): Boolean = signedOut || pendingLoginUsername == deletedUsername

    fun shouldClearFormOnDelete(
        signedOut: Boolean,
        formUsername: String,
        deletedUsername: String
    ): Boolean = signedOut || formUsername == deletedUsername

    fun extractCookie(setCookieHeader: String?): String? =
        setCookieHeader?.takeIf { it.isNotBlank() }
}
