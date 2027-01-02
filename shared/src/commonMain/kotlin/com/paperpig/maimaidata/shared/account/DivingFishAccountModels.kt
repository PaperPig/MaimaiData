package com.paperpig.maimaidata.shared.account

data class DivingFishCredentials(
    val username: String,
    val password: String
)

data class ManagedDivingFishAccount(
    val username: String,
    val isCurrent: Boolean
)

data class RemoveDivingFishAccountResult(
    val removed: Boolean,
    val signedOut: Boolean
)

enum class DivingFishLoginValidation {
    VALID,
    MISSING_CREDENTIALS
}

sealed interface DivingFishLoginResult {
    data class Success(val cookie: String) : DivingFishLoginResult
    data class ServerError(val message: String?) : DivingFishLoginResult
    data class NetworkError(val message: String?) : DivingFishLoginResult
    data object MissingCookie : DivingFishLoginResult
}

sealed interface DivingFishAccountMessage {
    data object MissingCredentials : DivingFishAccountMessage
    data class AccountRemoved(val username: String, val signedOut: Boolean) : DivingFishAccountMessage
    data class ServerError(val message: String) : DivingFishAccountMessage
    data object LoginFailed : DivingFishAccountMessage
}

interface DivingFishAccountStore {
    fun getCurrentUsername(): String
    fun getCurrentPassword(): String
    fun getSavedAccounts(): List<DivingFishCredentials>
    fun saveLoginSession(username: String, password: String, cookie: String)
    fun removeAccount(username: String): RemoveDivingFishAccountResult
}

interface DivingFishAuthClient {
    suspend fun login(username: String, password: String): DivingFishLoginResult
}
