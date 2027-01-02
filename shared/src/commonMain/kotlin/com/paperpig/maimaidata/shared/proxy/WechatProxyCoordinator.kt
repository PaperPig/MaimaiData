package com.paperpig.maimaidata.shared.proxy

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 微信代理传分状态协调器，管理目标、难度选择、运行状态、日志与弹窗状态。
 */
class WechatProxyCoordinator(
    private val preferencesStore: WechatProxyPreferencesStore,
    isSupported: Boolean
) {
    private val _uiState = MutableStateFlow(
        WechatProxyUiState(
            isSupported = isSupported,
            uploadTarget = preferencesStore.getUploadTarget(),
            selectedDifficulties = preferencesStore.getSelectedDifficulties()
        )
    )
    val uiState: StateFlow<WechatProxyUiState> = _uiState.asStateFlow()

    fun refreshPreferences() {
        _uiState.update { state ->
            state.copy(
                uploadTarget = preferencesStore.getUploadTarget(),
                selectedDifficulties = preferencesStore.getSelectedDifficulties()
            )
        }
    }

    fun selectUploadTarget(target: SharedProberUploadTarget) {
        preferencesStore.setUploadTarget(target)
        _uiState.update { it.copy(uploadTarget = target) }
    }

    fun toggleDifficultyExpanded() {
        _uiState.update { it.copy(isDifficultyExpanded = !it.isDifficultyExpanded) }
    }

    fun toggleDifficulty(difficultyId: Int) {
        val current = _uiState.value.selectedDifficulties
        val updated = if (current.contains(difficultyId)) {
            current - difficultyId
        } else {
            current + difficultyId
        }
        preferencesStore.setSelectedDifficulties(updated)
        _uiState.update { it.copy(selectedDifficulties = updated) }
    }

    fun onProxyStatusChanged(isRunning: Boolean) {
        _uiState.update { it.copy(isRunning = isRunning) }
    }

    fun onStartAuth() {
        _uiState.update {
            it.copy(
                latestStatusText = "",
                isStatusVisible = true,
                isProgressVisible = true
            )
        }
    }

    fun onLogReceived(timestamp: String, logString: String) {
        val formatted = WechatProxyRules.formatLogLine(timestamp, logString)
        _uiState.update { state ->
            state.copy(logLines = state.logLines + formatted)
        }
    }

    fun onMessageReceived(timestamp: String, message: String) {
        val formatted = WechatProxyRules.formatLogLine(timestamp, message)
        _uiState.update { state ->
            state.copy(
                logLines = state.logLines + formatted,
                latestStatusText = formatted
            )
        }
    }

    fun onFinishUpdate() {
        _uiState.update { it.copy(isProgressVisible = false) }
    }

    fun onError(timestamp: String, errorMessage: String) {
        val formatted = WechatProxyRules.formatLogLine(timestamp, errorMessage)
        _uiState.update { state ->
            state.copy(
                logLines = state.logLines + formatted,
                latestStatusText = formatted,
                isStatusVisible = true,
                isProgressVisible = false
            )
        }
    }

    fun openLogSheet() {
        _uiState.update { it.copy(isLogSheetVisible = true) }
    }

    fun dismissLogSheet() {
        _uiState.update { it.copy(isLogSheetVisible = false) }
    }

    fun openHelpDialog() {
        _uiState.update { it.copy(isHelpDialogVisible = true) }
    }

    fun dismissHelpDialog() {
        _uiState.update { it.copy(isHelpDialogVisible = false) }
    }

    fun showVpnAuthFailedDialog() {
        _uiState.update { it.copy(isVpnAuthFailedDialogVisible = true) }
    }

    fun dismissVpnAuthFailedDialog() {
        _uiState.update { it.copy(isVpnAuthFailedDialogVisible = false) }
    }
}
