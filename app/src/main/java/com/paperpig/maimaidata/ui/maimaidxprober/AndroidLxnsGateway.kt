package com.paperpig.maimaidata.ui.maimaidxprober

import com.paperpig.maimaidata.network.lxns.LxnsApiException
import com.paperpig.maimaidata.network.lxns.LxnsClient
import com.paperpig.maimaidata.shared.account.LxnsAccountClient
import com.paperpig.maimaidata.shared.account.LxnsAccountStore
import com.paperpig.maimaidata.shared.account.LxnsBoundAccount
import com.paperpig.maimaidata.shared.account.LxnsPlayerLookupResult
import com.paperpig.maimaidata.shared.account.LxnsPlayerSummary
import com.paperpig.maimaidata.utils.SpUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidLxnsAccountStore : LxnsAccountStore {
    override fun getAccount(): LxnsBoundAccount? {
        val token = SpUtil.getLxnsUserToken()
        if (token.isBlank()) return null
        return LxnsBoundAccount(
            userToken = token,
            friendCode = SpUtil.getLxnsFriendCode(),
            playerName = SpUtil.getLxnsPlayerName(),
            rating = SpUtil.getLxnsRating()
        )
    }

    override fun saveAccount(account: LxnsBoundAccount) {
        SpUtil.saveLxnsAccount(
            userToken = account.userToken,
            friendCode = account.friendCode,
            playerName = account.playerName,
            rating = account.rating
        )
    }

    override fun clearAccount() {
        SpUtil.clearLxnsAccount()
    }
}

class AndroidLxnsAccountClient(
    private val lxnsClient: LxnsClient = LxnsClient.instance,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : LxnsAccountClient {
    override suspend fun fetchPlayer(userToken: String): LxnsPlayerLookupResult =
        withContext(ioDispatcher) {
            try {
                val player = lxnsClient.fetchUserPlayer(userToken)
                LxnsPlayerLookupResult.Success(
                    LxnsPlayerSummary(
                        name = player.name,
                        rating = player.rating,
                        friendCode = player.friendCode
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: LxnsApiException) {
                if (e.statusCode == 404) {
                    LxnsPlayerLookupResult.PlayerNotFound
                } else {
                    LxnsPlayerLookupResult.Error(e.message)
                }
            } catch (e: Exception) {
                LxnsPlayerLookupResult.Error(e.message)
            }
        }
}
