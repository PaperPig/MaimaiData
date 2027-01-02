package com.paperpig.maimaidata.shared.account

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LxnsBindUiState(
    val isVisible: Boolean = false,
    val tokenInput: String = "",
    val isTokenVisible: Boolean = false,
    val hasBoundAccount: Boolean = false,
    val isBinding: Boolean = false,
    val error: LxnsBindError? = null
)

data class LxnsBindSavedState(
    val isVisible: Boolean,
    val tokenInput: String,
    val isTokenVisible: Boolean,
    val errorType: String?,
    val errorMessage: String?
)

class LxnsBindCoordinator(
    private val store: LxnsAccountStore,
    private val client: LxnsAccountClient,
    initialSavedState: LxnsBindSavedState? = null
) {
    private var bindJob: Job? = null
    private var silentRefreshJob: Job? = null
    private var activeBindRequestId: Long = 0L

    private val _uiState = MutableStateFlow(buildInitialState(initialSavedState))
    val uiState: StateFlow<LxnsBindUiState> = _uiState.asStateFlow()

    private fun buildInitialState(saved: LxnsBindSavedState?): LxnsBindUiState {
        val existing = store.getAccount()
        val hasBound = existing != null && LxnsAccountRules.hasBoundAccount(existing.userToken)
        if (saved == null) {
            return LxnsBindUiState(
                tokenInput = existing?.userToken.orEmpty(),
                hasBoundAccount = hasBound
            )
        }
        return LxnsBindUiState(
            isVisible = saved.isVisible,
            tokenInput = saved.tokenInput,
            isTokenVisible = saved.isTokenVisible,
            hasBoundAccount = hasBound,
            isBinding = false,
            error = decodeError(saved.errorType, saved.errorMessage)
        )
    }

    fun exportSavedState(): LxnsBindSavedState {
        val current = _uiState.value
        val (errorType, errorMessage) = when (val error = current.error) {
            null -> null to null
            LxnsBindError.InvalidTokenInput -> ERROR_TYPE_INVALID_INPUT to null
            LxnsBindError.GenericBindFailure -> ERROR_TYPE_GENERIC to null
            is LxnsBindError.Message -> ERROR_TYPE_MESSAGE to error.text
        }
        return LxnsBindSavedState(
            isVisible = current.isVisible,
            tokenInput = current.tokenInput,
            isTokenVisible = current.isTokenVisible,
            errorType = errorType,
            errorMessage = errorMessage
        )
    }

    fun open() {
        activeBindRequestId++
        bindJob?.cancel()
        bindJob = null
        val existing = store.getAccount()
        val hasBound = existing != null && LxnsAccountRules.hasBoundAccount(existing.userToken)
        _uiState.value = LxnsBindUiState(
            isVisible = true,
            tokenInput = existing?.userToken.orEmpty(),
            isTokenVisible = false,
            hasBoundAccount = hasBound,
            isBinding = false,
            error = null
        )
    }

    fun dismiss() {
        activeBindRequestId++
        bindJob?.cancel()
        bindJob = null
        _uiState.update {
            it.copy(
                isVisible = false,
                isBinding = false,
                error = null
            )
        }
    }

    fun onTokenInputChange(value: String) {
        _uiState.update {
            it.copy(
                tokenInput = value,
                error = if (it.error != null) null else it.error
            )
        }
    }

    fun toggleTokenVisibility() {
        _uiState.update { it.copy(isTokenVisible = !it.isTokenVisible) }
    }

    fun submitBind(
        scope: CoroutineScope,
        onBound: () -> Unit,
        onMessage: (LxnsAccountMessage) -> Unit
    ) {
        val trimmed = LxnsAccountRules.normalizeToken(_uiState.value.tokenInput)
        if (LxnsAccountRules.validateToken(trimmed) != LxnsTokenValidation.VALID) {
            _uiState.update { it.copy(error = LxnsBindError.InvalidTokenInput) }
            return
        }

        bindJob?.cancel()
        val requestId = ++activeBindRequestId
        _uiState.update {
            it.copy(
                isBinding = true,
                error = null
            )
        }

        bindJob = scope.launch {
            val result = try {
                client.fetchPlayer(trimmed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                LxnsPlayerLookupResult.Error(e.message)
            }

            if (activeBindRequestId != requestId) return@launch
            bindJob = null

            when (result) {
                is LxnsPlayerLookupResult.Success -> {
                    val player = result.player
                    store.saveAccount(
                        LxnsBoundAccount(
                            userToken = trimmed,
                            friendCode = player.friendCode,
                            playerName = player.name,
                            rating = player.rating
                        )
                    )
                    _uiState.update {
                        it.copy(
                            isVisible = false,
                            tokenInput = trimmed,
                            hasBoundAccount = true,
                            isBinding = false,
                            error = null
                        )
                    }
                    onMessage(LxnsAccountMessage.BindSuccess(player.name, player.rating))
                    onBound()
                }

                LxnsPlayerLookupResult.PlayerNotFound -> {
                    store.saveAccount(LxnsAccountRules.createPendingSyncAccount(trimmed))
                    _uiState.update {
                        it.copy(
                            isVisible = false,
                            tokenInput = trimmed,
                            hasBoundAccount = true,
                            isBinding = false,
                            error = null
                        )
                    }
                    onMessage(LxnsAccountMessage.BindPendingSync)
                    onBound()
                }

                is LxnsPlayerLookupResult.Error -> {
                    val error = result.message
                        ?.takeIf { it.isNotBlank() }
                        ?.let { LxnsBindError.Message(it) }
                        ?: LxnsBindError.GenericBindFailure
                    _uiState.update {
                        it.copy(
                            isBinding = false,
                            error = error
                        )
                    }
                }
            }
        }
    }

    fun unbind(
        onUnbound: () -> Unit,
        onMessage: (LxnsAccountMessage) -> Unit
    ) {
        if (_uiState.value.isBinding) return
        activeBindRequestId++
        bindJob?.cancel()
        bindJob = null
        store.clearAccount()
        _uiState.update {
            it.copy(
                isVisible = false,
                tokenInput = "",
                isTokenVisible = false,
                hasBoundAccount = false,
                isBinding = false,
                error = null
            )
        }
        onMessage(LxnsAccountMessage.UnbindSuccess)
        onUnbound()
    }

    fun refreshBoundPlayerSilently(
        scope: CoroutineScope,
        includesLxnsTarget: Boolean,
        onUpdated: () -> Unit
    ) {
        val currentToken = LxnsAccountRules.normalizeToken(store.getAccount()?.userToken.orEmpty())
        if (!LxnsAccountRules.shouldRefreshAfterUpload(includesLxnsTarget, currentToken)) return

        silentRefreshJob?.cancel()
        silentRefreshJob = scope.launch {
            val result = try {
                client.fetchPlayer(currentToken)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                return@launch
            }
            if (result !is LxnsPlayerLookupResult.Success) return@launch
            val latestToken = LxnsAccountRules.normalizeToken(store.getAccount()?.userToken.orEmpty())
            if (latestToken != currentToken) return@launch

            val player = result.player
            store.saveAccount(
                LxnsBoundAccount(
                    userToken = currentToken,
                    friendCode = player.friendCode,
                    playerName = player.name,
                    rating = player.rating
                )
            )
            onUpdated()
        }
    }

    fun cancelActiveRequests() {
        activeBindRequestId++
        bindJob?.cancel()
        bindJob = null
        silentRefreshJob?.cancel()
        silentRefreshJob = null
        _uiState.update { it.copy(isBinding = false) }
    }

    private fun decodeError(errorType: String?, errorMessage: String?): LxnsBindError? =
        when (errorType) {
            ERROR_TYPE_INVALID_INPUT -> LxnsBindError.InvalidTokenInput
            ERROR_TYPE_GENERIC -> LxnsBindError.GenericBindFailure
            ERROR_TYPE_MESSAGE -> errorMessage?.takeIf { it.isNotBlank() }?.let {
                LxnsBindError.Message(it)
            }

            else -> null
        }

    companion object {
        private const val ERROR_TYPE_INVALID_INPUT = "invalid_input"
        private const val ERROR_TYPE_GENERIC = "generic"
        private const val ERROR_TYPE_MESSAGE = "message"
    }
}
