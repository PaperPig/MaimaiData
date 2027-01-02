package com.paperpig.maimaidata.shared.update

data class AppUpdateInfo(
    val version: String,
    val downloadUrl: String,
    val releaseNotes: String?
)

data class SongDataUpdateInfo(
    val installedVersion: String,
    val latestVersion: String,
    val downloadUrl: String
)

sealed interface SongDataUpdateProgress {
    data class Downloading(
        val percent: Int? = null,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long? = null
    ) : SongDataUpdateProgress

    data object Applying : SongDataUpdateProgress
}

sealed interface StartupUpdatePrompt {
    data class AppUpdate(
        val appUpdate: AppUpdateInfo,
        val followUpDataUpdate: SongDataUpdateInfo? = null
    ) : StartupUpdatePrompt

    data class DataUpdate(val dataUpdate: SongDataUpdateInfo) : StartupUpdatePrompt

    data object None : StartupUpdatePrompt
}

object AppUpdateChecker {
    private const val KB_BYTES = 1_000L
    private const val MB_BYTES = 1_000_000L
    private const val GB_BYTES = 1_000_000_000L

    fun hasAppUpdate(
        latestVersion: String?,
        downloadUrl: String?,
        installedVersion: String
    ): Boolean {
        if (downloadUrl.isNullOrBlank()) return false
        val latest = latestVersion?.let(::parseVersionParts) ?: return false
        val installed = parseVersionParts(installedVersion) ?: return false
        for (index in 0 until maxOf(latest.size, installed.size)) {
            val latestPart = latest.getOrElse(index) { 0 }
            val installedPart = installed.getOrElse(index) { 0 }
            if (latestPart != installedPart) return latestPart > installedPart
        }
        return false
    }

    fun hasDataUpdate(
        installedDataVersion: String,
        latestDataVersion: String?,
        latestDataUrl: String?
    ): Boolean {
        val url = latestDataUrl?.takeIf { it.isNotBlank() } ?: return false
        val version = latestDataVersion?.trim()?.takeIf { it.isNotBlank() } ?: return false
        return url.isNotBlank() && installedDataVersion.trim() < version
    }

    fun resolveStartupPrompt(
        installedAppVersion: String,
        latestAppVersion: String?,
        latestAppUrl: String?,
        appReleaseNotes: String?,
        isAppVersionIgnored: (String) -> Boolean,
        installedDataVersion: String,
        latestDataVersion: String?,
        latestDataUrl: String?
    ): StartupUpdatePrompt {
        val dataUpdate = if (hasDataUpdate(installedDataVersion, latestDataVersion, latestDataUrl)) {
            SongDataUpdateInfo(
                installedVersion = installedDataVersion,
                latestVersion = latestDataVersion.orEmpty().trim(),
                downloadUrl = latestDataUrl.orEmpty().trim()
            )
        } else {
            null
        }
        val trimmedAppVersion = latestAppVersion.orEmpty().trim()
        if (
            hasAppUpdate(latestAppVersion, latestAppUrl, installedAppVersion) &&
            !isAppVersionIgnored(trimmedAppVersion)
        ) {
            return StartupUpdatePrompt.AppUpdate(
                appUpdate = AppUpdateInfo(
                    version = trimmedAppVersion,
                    downloadUrl = latestAppUrl.orEmpty().trim(),
                    releaseNotes = appReleaseNotes
                ),
                followUpDataUpdate = dataUpdate
            )
        }
        return if (dataUpdate != null) {
            StartupUpdatePrompt.DataUpdate(dataUpdate)
        } else {
            StartupUpdatePrompt.None
        }
    }

    fun formatReleaseNotes(rawInfo: String?, defaultContent: String): String =
        (rawInfo ?: defaultContent).replace("\\n", "\n")

    /** 使用 SI 十进制单位（1000）格式化短文件大小，小于 100 保留一位小数，半入。 */
    fun formatShortByteSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < KB_BYTES -> "$safe B"
            safe < MB_BYTES -> formatScaledByteSize(safe, KB_BYTES, "KB")
            safe < GB_BYTES -> formatScaledByteSize(safe, MB_BYTES, "MB")
            else -> formatScaledByteSize(safe, GB_BYTES, "GB")
        }
    }

    private fun formatScaledByteSize(bytes: Long, unitSize: Long, unit: String): String {
        val whole = bytes / unitSize
        val remainder = bytes % unitSize
        if (whole < 100L) {
            val rawTenths = (remainder * 10L + unitSize / 2L) / unitSize
            val scaledWhole = whole + rawTenths / 10L
            val fraction = rawTenths % 10L
            return if (scaledWhole < 100L) {
                "$scaledWhole.$fraction $unit"
            } else {
                "$scaledWhole $unit"
            }
        }
        val rounded = whole + if (remainder * 2L >= unitSize) 1L else 0L
        return "$rounded $unit"
    }

    private fun parseVersionParts(value: String): List<Int>? =
        value.trim().removePrefix("v").split('.').map { part ->
            part.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        }
}
