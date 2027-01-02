package com.paperpig.maimaidata.shared.account

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DivingFishLoginUiState(
    val username: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoggingIn: Boolean = false,
    val pendingLoginUsername: String? = null,
    val isAccountSheetVisible: Boolean = false,
    val pendingDeleteAccount: ManagedDivingFishAccount? = null,
    val managedAccounts: List<ManagedDivingFishAccount> = emptyList()
)

data class DivingFishLoginSavedState(
    val username: String,
    val password: String,
    val isPasswordVisible: Boolean,
    val isAccountSheetVisible: Boolean,
    val pendingDeleteUsername: String?
)

class DivingFishLoginCoordinator(
    private val store: DivingFishAccountStore,
    private val authClient: DivingFishAuthClient,
    initialSavedState: DivingFishLoginSavedState? = null
) {
    private var loginJob: Job? = null
    private var activeLoginRequestId: Long = 0L

    private val _uiState = MutableStateFlow(buildInitialState(initialSavedState))
    val uiState: StateFlow<DivingFishLoginUiState> = _uiState.asStateFlow()

    private fun buildInitialState(saved: DivingFishLoginSavedState?): DivingFishLoginUiState {
        val managedAccounts = loadManagedAccounts()
        if (saved == null) {
            return DivingFishLoginUiState(
                username = store.getCurrentUsername(),
                password = store.getCurrentPassword(),
                managedAccounts = managedAccounts
            )
        }
        val restoredPendingDelete = saved.pendingDeleteUsername?.let { target ->
            managedAccounts.firstOrNull { it.username == target }
        }
        return DivingFishLoginUiState(
            username = saved.username,
            password = saved.password,
            isPasswordVisible = saved.isPasswordVisible,
            isLoggingIn = false,
            pendingLoginUsername = null,
            isAccountSheetVisible = saved.isAccountSheetVisible,
            pendingDeleteAccount = restoredPendingDelete,
            managedAccounts = managedAccounts
        )
    }

    private fun loadManagedAccounts(): List<ManagedDivingFishAccount> =
        DivingFishAccountRules.buildManagedAccounts(
            currentUsername = store.getCurrentUsername(),
            savedAccounts = store.getSavedAccounts()
        )

    fun exportSavedState(): DivingFishLoginSavedState {
        val current = _uiState.value
        return DivingFishLoginSavedState(
            username = current.username,
            password = current.password,
            isPasswordVisible = current.isPasswordVisible,
            isAccountSheetVisible = current.isAccountSheetVisible,
            pendingDeleteUsername = current.pendingDeleteAccount?.username
        )
    }

    fun onUsernameChange(value: String) {
        _uiState.update { it.copy(username = value) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun openAccountSheet() {
        val accounts = loadManagedAccounts()
        _uiState.update {
            it.copy(
                managedAccounts = accounts,
                isAccountSheetVisible = true
            )
        }
    }

    fun dismissAccountSheet() {
        _uiState.update {
            it.copy(
                isAccountSheetVisible = false,
                pendingDeleteAccount = null
            )
        }
    }

    fun selectAccount(username: String) {
        val accounts = loadManagedAccounts()
        if (accounts.none { it.username == username }) return
        val password = DivingFishAccountRules.resolvePassword(
            selectedUsername = username,
            currentUsername = store.getCurrentUsername(),
            currentPassword = store.getCurrentPassword(),
            savedAccounts = store.getSavedAccounts()
        ) ?: return
        _uiState.update {
            it.copy(
                username = username,
                password = password,
                managedAccounts = accounts,
                isAccountSheetVisible = false,
                pendingDeleteAccount = null
            )
        }
    }

    fun requestDeleteAccount(account: ManagedDivingFishAccount) {
        _uiState.update { state ->
            if (state.pendingDeleteAccount != null) {
                state
            } else {
                state.copy(pendingDeleteAccount = account)
            }
        }
    }

    fun cancelDeleteAccount() {
        _uiState.update { it.copy(pendingDeleteAccount = null) }
    }

    fun confirmDeleteAccount(onMessage: (DivingFishAccountMessage) -> Unit) {
        val target = _uiState.value.pendingDeleteAccount ?: return
        val currentAccounts = loadManagedAccounts()
        if (currentAccounts.none { it.username == target.username }) {
            _uiState.update {
                it.copy(
                    managedAccounts = currentAccounts,
                    pendingDeleteAccount = null
                )
            }
            return
        }

        val result = store.removeAccount(target.username)
        val updatedAccounts = loadManagedAccounts()
        if (!result.removed) {
            _uiState.update {
                it.copy(
                    managedAccounts = updatedAccounts,
                    pendingDeleteAccount = null
                )
            }
            return
        }

        val stateBefore = _uiState.value
        val shouldCancelLogin = DivingFishAccountRules.shouldCancelPendingLoginOnDelete(
            signedOut = result.signedOut,
            pendingLoginUsername = stateBefore.pendingLoginUsername,
            deletedUsername = target.username
        )
        if (shouldCancelLogin) {
            activeLoginRequestId++
            loginJob?.cancel()
            loginJob = null
        }

        val shouldClearForm = DivingFishAccountRules.shouldClearFormOnDelete(
            signedOut = result.signedOut,
            formUsername = stateBefore.username,
            deletedUsername = target.username
        )

        _uiState.update { state ->
            state.copy(
                username = if (shouldClearForm) "" else state.username,
                password = if (shouldClearForm) "" else state.password,
                isLoggingIn = if (shouldCancelLogin) false else state.isLoggingIn,
                pendingLoginUsername = if (shouldCancelLogin) null else state.pendingLoginUsername,
                isAccountSheetVisible = false,
                pendingDeleteAccount = null,
                managedAccounts = updatedAccounts
            )
        }
        onMessage(
            DivingFishAccountMessage.AccountRemoved(
                username = target.username,
                signedOut = result.signedOut
            )
        )
    }

    fun submitLogin(
        scope: CoroutineScope,
        onSuccess: () -> Unit,
        onMessage: (DivingFishAccountMessage) -> Unit
    ) {
        val current = _uiState.value
        val username = current.username
        val password = current.password
        if (DivingFishAccountRules.validateLoginInput(username, password) != DivingFishLoginValidation.VALID) {
            onMessage(DivingFishAccountMessage.MissingCredentials)
            return
        }

        loginJob?.cancel()
        val requestId = ++activeLoginRequestId
        _uiState.update {
            it.copy(
                isLoggingIn = true,
                pendingLoginUsername = username
            )
        }

        loginJob = scope.launch {
            val result = try {
                authClient.login(username, password)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                DivingFishLoginResult.NetworkError(e.message)
            }

            if (activeLoginRequestId != requestId) return@launch
            loginJob = null

            when (result) {
                is DivingFishLoginResult.Success -> {
                    store.saveLoginSession(username, password, result.cookie)
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            pendingLoginUsername = null,
                            managedAccounts = loadManagedAccounts()
                        )
                    }
                    onSuccess()
                }

                is DivingFishLoginResult.ServerError -> {
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            pendingLoginUsername = null
                        )
                    }
                    val message = result.message?.takeIf { it.isNotBlank() }
                    if (message != null) {
                        onMessage(DivingFishAccountMessage.ServerError(message))
                    } else {
                        onMessage(DivingFishAccountMessage.LoginFailed)
                    }
                }

                is DivingFishLoginResult.NetworkError,
                DivingFishLoginResult.MissingCookie -> {
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            pendingLoginUsername = null
                        )
                    }
                    onMessage(DivingFishAccountMessage.LoginFailed)
                }
            }
        }
    }

    fun cancelLogin() {
        activeLoginRequestId++
        loginJob?.cancel()
        loginJob = null
        _uiState.update {
            it.copy(
                isLoggingIn = false,
                pendingLoginUsername = null
            )
        }
    }
}
