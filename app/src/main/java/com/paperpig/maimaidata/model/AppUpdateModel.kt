package com.paperpig.maimaidata.model

import com.google.gson.annotations.SerializedName
import com.paperpig.maimaidata.shared.update.AppUpdateChecker

/**
 * @author BBS
 * @since  2021/9/6
 */
data class AppUpdateModel(
    /**
     * apk version string
     */
    @SerializedName("apk_version")
    var version: String? = null,

    /**
     * newest apk url
     */
    @SerializedName("apk_url")
    var url: String? = null,

    /**
     * update info
     */
    @SerializedName("apk_info")
    var info: String? = null,

    /**
     * dx2024 json data version string
     */
    @SerializedName("data_version_2")
    var dataVersion2: String? = null,

    /**
     * dx2024 json url
     */
    @SerializedName("data_url_2")
    var dataUrl2: String? = null,

    /**
     * dx2025 json data version string
     */
    @SerializedName("data_version_3")
    var dataVersion3: String? = null,

    /**
     * dx2025 json url
     */
    @SerializedName("data_url_3")
    var dataUrl3: String? = null,

    /**
     * dx2026 json data version string
     */
    @SerializedName("data_version_4")
    var dataVersion4: String? = null,

    /**
     * dx2026 json url
     */
    @SerializedName("data_url_4")
    var dataUrl4: String? = null,

    /**
     * dx2027 json data version string
     */
    @SerializedName("data_version_5")
    var dataVersion5: String? = null,

    /**
     * dx2027 json url
     */
    @SerializedName("data_url_5")
    var dataUrl5: String? = null


) {
    /** 按数字比较版本段，确保 2.10.0 能正确识别为比 2.9.0 更新。 */
    fun hasAppUpdate(installedVersion: String): Boolean =
        AppUpdateChecker.hasAppUpdate(version, url, installedVersion)
}