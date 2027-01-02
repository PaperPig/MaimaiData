package com.paperpig.maimaidata.shared.account

data class LxnsBoundAccount(
    val userToken: String,
    val friendCode: Long,
    val playerName: String,
    val rating: Int
)

data class LxnsPlayerSummary(
    val name: String,
    val rating: Int,
    val friendCode: Long
)

enum class LxnsTokenValidation {
    VALID,
    EMPTY_TOKEN
}

sealed interface LxnsPlayerLookupResult {
    data class Success(val player: LxnsPlayerSummary) : LxnsPlayerLookupResult
    data object PlayerNotFound : LxnsPlayerLookupResult
    data class Error(val message: String?) : LxnsPlayerLookupResult
}

sealed interface LxnsBindError {
    data object InvalidTokenInput : LxnsBindError
    data class Message(val text: String) : LxnsBindError
    data object GenericBindFailure : LxnsBindError
}

sealed interface LxnsAccountMessage {
    data class BindSuccess(val playerName: String, val rating: Int) : LxnsAccountMessage
    data object BindPendingSync : LxnsAccountMessage
    data object UnbindSuccess : LxnsAccountMessage
}

interface LxnsAccountStore {
    fun getAccount(): LxnsBoundAccount?
    fun saveAccount(account: LxnsBoundAccount)
    fun clearAccount()
}

interface LxnsAccountClient {
    suspend fun fetchPlayer(userToken: String): LxnsPlayerLookupResult
}
