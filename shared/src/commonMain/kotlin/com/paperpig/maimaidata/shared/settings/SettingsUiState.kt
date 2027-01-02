package com.paperpig.maimaidata.shared.settings

enum class SettingsDestination {
    SETTINGS,
    ABOUT
}

data class AppSettingsValues(
    val enableShowAlias: Boolean = true,
    val enableAliasSearch: Boolean = true,
    val enableCharterSearch: Boolean = false,
    val enableDivingFishNickname: Boolean = true,
    val nickname: String = ""
)

data class AboutInfo(
    val appVersion: String,
    val localDataVersion: String,
    val chartStatsUpdatedAt: String,
    val projectUrl: String = PROJECT_URL,
    val feedbackUrl: String = FEEDBACK_URL
) {
    companion object {
        const val PROJECT_URL = "https://github.com/PaperPig/MaimaiData"
        const val FEEDBACK_URL = "https://github.com/PaperPig/MaimaiData/issues"
    }
}
