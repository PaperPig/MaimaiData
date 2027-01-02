package com.paperpig.maimaidata.ui.maimaidxprober

import com.google.gson.Gson
import com.paperpig.maimaidata.model.ResponseErrorBody
import com.paperpig.maimaidata.network.MaimaiDataRequests
import com.paperpig.maimaidata.shared.account.DivingFishAccountRules
import com.paperpig.maimaidata.shared.account.DivingFishAccountStore
import com.paperpig.maimaidata.shared.account.DivingFishAuthClient
import com.paperpig.maimaidata.shared.account.DivingFishCredentials
import com.paperpig.maimaidata.shared.account.DivingFishLoginResult
import com.paperpig.maimaidata.shared.account.RemoveDivingFishAccountResult
import com.paperpig.maimaidata.utils.SpUtil
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class AndroidDivingFishAccountStore : DivingFishAccountStore {
    override fun getCurrentUsername(): String = SpUtil.getUserName()

    override fun getCurrentPassword(): String = SpUtil.getPassword()

    override fun getSavedAccounts(): List<DivingFishCredentials> =
        SpUtil.getAccountHistory().map { DivingFishCredentials(it.first, it.second) }

    override fun saveLoginSession(username: String, password: String, cookie: String) {
        SpUtil.putLoginInfo(username, password, cookie)
    }

    override fun removeAccount(username: String): RemoveDivingFishAccountResult =
        SpUtil.removeDivingFishAccount(username)
}

class AndroidDivingFishAuthClient : DivingFishAuthClient {
    private val gson = Gson()

    override suspend fun login(username: String, password: String): DivingFishLoginResult =
        suspendCancellableCoroutine { continuation ->
            val disposable = MaimaiDataRequests.login(username, password)
                .subscribe({ response ->
                    if (!continuation.isActive) return@subscribe
                    if (response.code() == 200) {
                        val cookie = DivingFishAccountRules.extractCookie(response.headers()["set-cookie"])
                        if (cookie != null) {
                            continuation.resume(DivingFishLoginResult.Success(cookie))
                        } else {
                            continuation.resume(DivingFishLoginResult.MissingCookie)
                        }
                    } else {
                        val message = runCatching {
                            val errorString = response.errorBody()?.string()
                            gson.fromJson(errorString, ResponseErrorBody::class.java)?.message
                        }.getOrNull()
                        continuation.resume(DivingFishLoginResult.ServerError(message))
                    }
                }, { error ->
                    if (!continuation.isActive) return@subscribe
                    continuation.resume(DivingFishLoginResult.NetworkError(error.message))
                })

            continuation.invokeOnCancellation {
                disposable.dispose()
            }
        }
}
