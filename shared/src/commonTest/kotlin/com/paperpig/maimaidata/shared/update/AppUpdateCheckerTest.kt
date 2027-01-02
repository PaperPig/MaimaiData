package com.paperpig.maimaidata.shared.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppUpdateCheckerTest {

    private val validUrl = "https://example.com/maimaidata.apk"

    @Test
    fun hasAppUpdate_comparesNumericSegments() {
        assertTrue(AppUpdateChecker.hasAppUpdate("2.10.0", validUrl, "2.9.0"))
        assertTrue(AppUpdateChecker.hasAppUpdate("2.8.2", validUrl, "2.8.1"))
        assertTrue(AppUpdateChecker.hasAppUpdate("2.8.1.1", validUrl, "2.8.1"))
    }

    @Test
    fun hasAppUpdate_returnsFalseForEqualOrOlderVersions() {
        assertFalse(AppUpdateChecker.hasAppUpdate("2.8.1", validUrl, "2.8.1"))
        assertFalse(AppUpdateChecker.hasAppUpdate("2.8.1.0", validUrl, "2.8.1"))
        assertFalse(AppUpdateChecker.hasAppUpdate("2.8.0", validUrl, "2.8.1"))
    }

    @Test
    fun hasAppUpdate_handlesPrefixAndWhitespace() {
        assertTrue(AppUpdateChecker.hasAppUpdate(" v2.9.0 ", validUrl, "2.8.1"))
        assertFalse(AppUpdateChecker.hasAppUpdate("v2.8.1", validUrl, "v2.8.1"))
    }

    @Test
    fun hasAppUpdate_returnsFalseForMissingUrl() {
        assertFalse(AppUpdateChecker.hasAppUpdate("2.9.0", null, "2.8.1"))
        assertFalse(AppUpdateChecker.hasAppUpdate("2.9.0", "   ", "2.8.1"))
    }

    @Test
    fun hasAppUpdate_returnsFalseForInvalidVersions() {
        assertFalse(AppUpdateChecker.hasAppUpdate(null, validUrl, "2.8.1"))
        assertFalse(AppUpdateChecker.hasAppUpdate("", validUrl, "2.8.1"))
        assertFalse(AppUpdateChecker.hasAppUpdate("2.a.0", validUrl, "2.8.1"))
        assertFalse(AppUpdateChecker.hasAppUpdate("2.-1.0", validUrl, "2.8.1"))
        assertFalse(AppUpdateChecker.hasAppUpdate("2..1", validUrl, "2.8.1"))
    }

    @Test
    fun formatReleaseNotes_handlesFallbackAndEscapedNewlines() {
        assertEquals("BUG修复", AppUpdateChecker.formatReleaseNotes(null, "BUG修复"))
        assertEquals("line1\nline2", AppUpdateChecker.formatReleaseNotes("line1\\nline2", "BUG修复"))
        assertEquals("", AppUpdateChecker.formatReleaseNotes("", "BUG修复"))
    }

    @Test
    fun hasDataUpdate_checksVersionAndUrl() {
        val dataUrl = "https://example.com/data.json"
        assertTrue(AppUpdateChecker.hasDataUpdate("20260101", "20260102", dataUrl))
        assertFalse(AppUpdateChecker.hasDataUpdate("20260102", "20260102", dataUrl))
        assertFalse(AppUpdateChecker.hasDataUpdate("20260103", "20260102", dataUrl))
        assertFalse(AppUpdateChecker.hasDataUpdate("20260101", "20260102", null))
        assertFalse(AppUpdateChecker.hasDataUpdate("20260101", "20260102", "  "))
        assertFalse(AppUpdateChecker.hasDataUpdate("20260101", null, dataUrl))
        assertFalse(AppUpdateChecker.hasDataUpdate("20260101", "  ", dataUrl))
    }

    @Test
    fun resolveStartupPrompt_handlesAppAndDataCombinations() {
        val dataUrl = "https://example.com/data.json"

        // App + Data available, not ignored
        val appAndData = AppUpdateChecker.resolveStartupPrompt(
            installedAppVersion = "2.8.1",
            latestAppVersion = " 2.9.0 ",
            latestAppUrl = " $validUrl ",
            appReleaseNotes = "notes",
            isAppVersionIgnored = { false },
            installedDataVersion = "20260101",
            latestDataVersion = " 20260102 ",
            latestDataUrl = " $dataUrl "
        )
        assertEquals(
            StartupUpdatePrompt.AppUpdate(
                appUpdate = AppUpdateInfo("2.9.0", validUrl, "notes"),
                followUpDataUpdate = SongDataUpdateInfo("20260101", "20260102", dataUrl)
            ),
            appAndData
        )

        // App only
        val appOnly = AppUpdateChecker.resolveStartupPrompt(
            installedAppVersion = "2.8.1",
            latestAppVersion = "2.9.0",
            latestAppUrl = validUrl,
            appReleaseNotes = null,
            isAppVersionIgnored = { false },
            installedDataVersion = "20260102",
            latestDataVersion = "20260102",
            latestDataUrl = dataUrl
        )
        assertEquals(
            StartupUpdatePrompt.AppUpdate(
                appUpdate = AppUpdateInfo("2.9.0", validUrl, null),
                followUpDataUpdate = null
            ),
            appOnly
        )

        // App ignored -> falls back to Data
        val ignoredToData = AppUpdateChecker.resolveStartupPrompt(
            installedAppVersion = "2.8.1",
            latestAppVersion = "2.9.0",
            latestAppUrl = validUrl,
            appReleaseNotes = "notes",
            isAppVersionIgnored = { it == "2.9.0" },
            installedDataVersion = "20260101",
            latestDataVersion = "20260102",
            latestDataUrl = dataUrl
        )
        assertEquals(
            StartupUpdatePrompt.DataUpdate(SongDataUpdateInfo("20260101", "20260102", dataUrl)),
            ignoredToData
        )

        // App ignored -> no Data -> None
        val ignoredToNone = AppUpdateChecker.resolveStartupPrompt(
            installedAppVersion = "2.8.1",
            latestAppVersion = "2.9.0",
            latestAppUrl = validUrl,
            appReleaseNotes = "notes",
            isAppVersionIgnored = { it == "2.9.0" },
            installedDataVersion = "20260102",
            latestDataVersion = "20260102",
            latestDataUrl = dataUrl
        )
        assertEquals(StartupUpdatePrompt.None, ignoredToNone)

        // Data only
        val dataOnly = AppUpdateChecker.resolveStartupPrompt(
            installedAppVersion = "2.9.0",
            latestAppVersion = "2.9.0",
            latestAppUrl = validUrl,
            appReleaseNotes = "notes",
            isAppVersionIgnored = { false },
            installedDataVersion = "20260101",
            latestDataVersion = "20260102",
            latestDataUrl = dataUrl
        )
        assertEquals(
            StartupUpdatePrompt.DataUpdate(SongDataUpdateInfo("20260101", "20260102", dataUrl)),
            dataOnly
        )

        // None
        val none = AppUpdateChecker.resolveStartupPrompt(
            installedAppVersion = "2.9.0",
            latestAppVersion = "2.9.0",
            latestAppUrl = validUrl,
            appReleaseNotes = null,
            isAppVersionIgnored = { false },
            installedDataVersion = "20260102",
            latestDataVersion = "20260102",
            latestDataUrl = dataUrl
        )
        assertEquals(StartupUpdatePrompt.None, none)
    }

    @Test
    fun formatShortByteSize_formatsSiUnitsWithHalfUpRounding() {
        assertEquals("0 B", AppUpdateChecker.formatShortByteSize(-10L))
        assertEquals("0 B", AppUpdateChecker.formatShortByteSize(0L))
        assertEquals("512 B", AppUpdateChecker.formatShortByteSize(512L))
        assertEquals("1.0 KB", AppUpdateChecker.formatShortByteSize(1_000L))
        assertEquals("12.3 KB", AppUpdateChecker.formatShortByteSize(12_300L))
        assertEquals("12.4 KB", AppUpdateChecker.formatShortByteSize(12_350L))
        assertEquals("100 KB", AppUpdateChecker.formatShortByteSize(99_950L))
        assertEquals("120 KB", AppUpdateChecker.formatShortByteSize(120_000L))
        assertEquals("12.3 MB", AppUpdateChecker.formatShortByteSize(12_300_000L))
        assertEquals("28.7 MB", AppUpdateChecker.formatShortByteSize(28_700_000L))
        assertEquals("1.5 GB", AppUpdateChecker.formatShortByteSize(1_500_000_000L))
    }
}
