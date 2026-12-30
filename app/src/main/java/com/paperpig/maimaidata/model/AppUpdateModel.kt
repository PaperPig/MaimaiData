package com.paperpig.maimaidata.model

import com.google.gson.annotations.SerializedName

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
    fun hasAppUpdate(installedVersion: String): Boolean {
        if (url.isNullOrBlank()) return false
        val latest = version?.let(::versionParts) ?: return false
        val installed = versionParts(installedVersion) ?: return false
        for (index in 0 until maxOf(latest.size, installed.size)) {
            val latestPart = latest.getOrElse(index) { 0 }
            val installedPart = installed.getOrElse(index) { 0 }
            if (latestPart != installedPart) return latestPart > installedPart
        }
        return false
    }

    /** 忽略发布标签常见的 v 前缀，并拒绝无法比较的版本号。 */
    private fun versionParts(value: String): List<Int>? =
        value.trim().removePrefix("v").split('.').map { part ->
            part.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        }
}