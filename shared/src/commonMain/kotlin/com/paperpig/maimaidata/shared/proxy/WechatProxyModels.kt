package com.paperpig.maimaidata.shared.proxy

/**
 * 微信代理传分同步目标。
 */
enum class SharedProberUploadTarget(val prefValue: String) {
    DIVING_FISH("diving_fish"),
    LXNS("lxns"),
    BOTH("both");

    fun includesDivingFish(): Boolean = this == DIVING_FISH || this == BOTH

    fun includesLxns(): Boolean = this == LXNS || this == BOTH

    companion object {
        fun fromPrefValue(value: String?): SharedProberUploadTarget {
            return entries.firstOrNull { it.prefValue == value } ?: DIVING_FISH
        }
    }
}

/**
 * 代理上传可选难度项。
 */
enum class ProxyDifficultyOption(val difficultyId: Int, val label: String) {
    BASIC(0, "BASIC"),
    ADVANCED(1, "ADVANCED"),
    EXPERT(2, "EXPERT"),
    MASTER(3, "MASTER"),
    REMASTER(4, "RE:MASTER"),
    UTAGE(WechatProxyRules.UTAGE_DIFFICULTY, "宴会场")
}

/**
 * 开启微信代理传分前的账号校验结果。
 */
enum class ProxyStartValidation {
    READY,
    MISSING_DIVING_FISH,
    MISSING_LXNS,
    MISSING_BOTH
}

/**
 * 难度选择摘要状态，由共享 UI 层根据语言资源渲染。
 */
sealed interface ProxyDifficultySummary {
    data object None : ProxyDifficultySummary
    data class All(val totalCount: Int) : ProxyDifficultySummary
    data class Selected(val labels: List<String>) : ProxyDifficultySummary
}

/**
 * 落雪查分器单个待抓取与上传的 NET 页面描述。
 */
data class SharedLxnsPageTask(
    val url: String,
    val displayName: String,
    val expectScoreChanges: Boolean
)

/**
 * 微信代理传分卡片与弹窗的统一 UI 状态。
 */
data class WechatProxyUiState(
    val isSupported: Boolean = true,
    val uploadTarget: SharedProberUploadTarget = SharedProberUploadTarget.DIVING_FISH,
    val selectedDifficulties: Set<Int> = WechatProxyRules.DEFAULT_DIFFICULTIES,
    val isDifficultyExpanded: Boolean = false,
    val isRunning: Boolean = false,
    val isStatusVisible: Boolean = false,
    val isProgressVisible: Boolean = false,
    val latestStatusText: String = "",
    val logLines: List<String> = emptyList(),
    val isLogSheetVisible: Boolean = false,
    val isHelpDialogVisible: Boolean = false,
    val isVpnAuthFailedDialogVisible: Boolean = false
)

/**
 * 微信代理传分偏好存储接口（由各平台注入）。
 */
interface WechatProxyPreferencesStore {
    fun getUploadTarget(): SharedProberUploadTarget
    fun setUploadTarget(target: SharedProberUploadTarget)
    fun getSelectedDifficulties(): Set<Int>
    fun setSelectedDifficulties(difficulties: Set<Int>)
}
