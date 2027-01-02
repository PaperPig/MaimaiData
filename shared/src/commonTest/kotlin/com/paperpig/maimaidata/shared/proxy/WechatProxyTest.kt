package com.paperpig.maimaidata.shared.proxy

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WechatProxyTest {

    private class FakePreferencesStore(
        var target: SharedProberUploadTarget = SharedProberUploadTarget.DIVING_FISH,
        var difficulties: Set<Int> = WechatProxyRules.DEFAULT_DIFFICULTIES
    ) : WechatProxyPreferencesStore {
        override fun getUploadTarget(): SharedProberUploadTarget = target
        override fun setUploadTarget(target: SharedProberUploadTarget) {
            this.target = target
        }

        override fun getSelectedDifficulties(): Set<Int> = difficulties
        override fun setSelectedDifficulties(difficulties: Set<Int>) {
            this.difficulties = difficulties
        }
    }

    @Test
    fun uploadTarget_flagsAndParsing() {
        assertTrue(SharedProberUploadTarget.DIVING_FISH.includesDivingFish())
        assertFalse(SharedProberUploadTarget.DIVING_FISH.includesLxns())

        assertFalse(SharedProberUploadTarget.LXNS.includesDivingFish())
        assertTrue(SharedProberUploadTarget.LXNS.includesLxns())

        assertTrue(SharedProberUploadTarget.BOTH.includesDivingFish())
        assertTrue(SharedProberUploadTarget.BOTH.includesLxns())

        assertEquals(SharedProberUploadTarget.LXNS, SharedProberUploadTarget.fromPrefValue("lxns"))
        assertEquals(SharedProberUploadTarget.BOTH, SharedProberUploadTarget.fromPrefValue("both"))
        assertEquals(SharedProberUploadTarget.DIVING_FISH, SharedProberUploadTarget.fromPrefValue("diving_fish"))
        assertEquals(SharedProberUploadTarget.DIVING_FISH, SharedProberUploadTarget.fromPrefValue("unknown"))
        assertEquals(SharedProberUploadTarget.DIVING_FISH, SharedProberUploadTarget.fromPrefValue(null))
    }

    @Test
    fun validateBeforeStart_coversAllTargets() {
        assertEquals(
            ProxyStartValidation.MISSING_DIVING_FISH,
            WechatProxyRules.validateBeforeStart(SharedProberUploadTarget.DIVING_FISH, false, false)
        )
        assertEquals(
            ProxyStartValidation.READY,
            WechatProxyRules.validateBeforeStart(SharedProberUploadTarget.DIVING_FISH, true, false)
        )
        assertEquals(
            ProxyStartValidation.MISSING_LXNS,
            WechatProxyRules.validateBeforeStart(SharedProberUploadTarget.LXNS, false, false)
        )
        assertEquals(
            ProxyStartValidation.READY,
            WechatProxyRules.validateBeforeStart(SharedProberUploadTarget.LXNS, false, true)
        )
        assertEquals(
            ProxyStartValidation.MISSING_BOTH,
            WechatProxyRules.validateBeforeStart(SharedProberUploadTarget.BOTH, false, false)
        )
        assertEquals(
            ProxyStartValidation.MISSING_DIVING_FISH,
            WechatProxyRules.validateBeforeStart(SharedProberUploadTarget.BOTH, false, true)
        )
        assertEquals(
            ProxyStartValidation.MISSING_LXNS,
            WechatProxyRules.validateBeforeStart(SharedProberUploadTarget.BOTH, true, false)
        )
        assertEquals(
            ProxyStartValidation.READY,
            WechatProxyRules.validateBeforeStart(SharedProberUploadTarget.BOTH, true, true)
        )
    }

    @Test
    fun summarizeSelectedDifficulties_ordersCorrectly() {
        assertEquals(
            ProxyDifficultySummary.None,
            WechatProxyRules.summarizeSelectedDifficulties(emptySet())
        )
        assertEquals(
            ProxyDifficultySummary.All(6),
            WechatProxyRules.summarizeSelectedDifficulties(setOf(0, 1, 2, 3, 4, 10))
        )
        assertEquals(
            ProxyDifficultySummary.Selected(listOf("BASIC", "EXPERT", "宴会场")),
            WechatProxyRules.summarizeSelectedDifficulties(setOf(10, 2, 0, 99))
        )
    }

    @Test
    fun formatLogLine_and_generateProxyLink() {
        assertEquals("[12:34:56] hello", WechatProxyRules.formatLogLine("12:34:56", "hello"))

        var index = 0
        val link = WechatProxyRules.generateProxyLink { bound ->
            val result = index % bound
            index++
            result
        }
        assertEquals("http://127.0.0.2:8284/ABCDEFGHIJ", link)
    }

    @Test
    fun lxnsTaskPlanning_filtersAndSortsCorrectly() {
        val filtered = WechatProxyRules.filterSupportedLxnsDifficulties(setOf(-1, 0, 3, 5, 10, 99))
        assertEquals(setOf(0, 3, 10), filtered)

        val tasks = WechatProxyRules.buildLxnsPageTasks(setOf(10, 4, 2, 99))
        assertEquals(5, tasks.size)
        assertEquals("https://maimai.wahlap.com/maimai-mobile/friend/userFriendCode/", tasks[0].url)
        assertFalse(tasks[0].expectScoreChanges)
        assertEquals("https://maimai.wahlap.com/maimai-mobile/record/", tasks[1].url)
        assertTrue(tasks[1].expectScoreChanges)
        assertEquals(
            "https://maimai.wahlap.com/maimai-mobile/record/musicSort/search/?search=V&sort=1&playCheck=on&diff=2",
            tasks[2].url
        )
        assertEquals("Expert 最佳成绩", tasks[2].displayName)
        assertEquals(
            "https://maimai.wahlap.com/maimai-mobile/record/musicSort/search/?search=V&sort=1&playCheck=on&diff=4",
            tasks[3].url
        )
        assertEquals("Re:Master 最佳成绩", tasks[3].displayName)
        assertEquals(
            "https://maimai.wahlap.com/maimai-mobile/record/musicGenre/search/?genre=99&diff=10",
            tasks[4].url
        )
        assertEquals("宴会场", tasks[4].displayName)
    }

    @Test
    fun coordinator_updatesPreferencesLogsAndModals() {
        val store = FakePreferencesStore()
        val coordinator = WechatProxyCoordinator(preferencesStore = store, isSupported = false)
        assertFalse(coordinator.uiState.value.isSupported)
        assertEquals(SharedProberUploadTarget.DIVING_FISH, coordinator.uiState.value.uploadTarget)
        assertEquals(setOf(2, 3, 4), coordinator.uiState.value.selectedDifficulties)

        coordinator.selectUploadTarget(SharedProberUploadTarget.BOTH)
        assertEquals(SharedProberUploadTarget.BOTH, store.target)
        assertEquals(SharedProberUploadTarget.BOTH, coordinator.uiState.value.uploadTarget)

        coordinator.toggleDifficultyExpanded()
        assertTrue(coordinator.uiState.value.isDifficultyExpanded)

        coordinator.toggleDifficulty(2)
        coordinator.toggleDifficulty(WechatProxyRules.UTAGE_DIFFICULTY)
        assertEquals(setOf(3, 4, 10), store.difficulties)
        assertEquals(setOf(3, 4, 10), coordinator.uiState.value.selectedDifficulties)

        store.target = SharedProberUploadTarget.LXNS
        store.difficulties = setOf(0, 1)
        coordinator.refreshPreferences()
        assertEquals(SharedProberUploadTarget.LXNS, coordinator.uiState.value.uploadTarget)
        assertEquals(setOf(0, 1), coordinator.uiState.value.selectedDifficulties)

        coordinator.onProxyStatusChanged(true)
        assertTrue(coordinator.uiState.value.isRunning)

        coordinator.onStartAuth()
        assertTrue(coordinator.uiState.value.isStatusVisible)
        assertTrue(coordinator.uiState.value.isProgressVisible)
        assertEquals("", coordinator.uiState.value.latestStatusText)

        coordinator.onLogReceived("10:00:01", "log1")
        assertEquals(listOf("[10:00:01] log1"), coordinator.uiState.value.logLines)
        assertEquals("", coordinator.uiState.value.latestStatusText)

        coordinator.onMessageReceived("10:00:02", "msg1")
        assertEquals(
            listOf("[10:00:01] log1", "[10:00:02] msg1"),
            coordinator.uiState.value.logLines
        )
        assertEquals("[10:00:02] msg1", coordinator.uiState.value.latestStatusText)

        coordinator.onFinishUpdate()
        assertTrue(coordinator.uiState.value.isStatusVisible)
        assertFalse(coordinator.uiState.value.isProgressVisible)

        coordinator.onError("10:00:03", "boom")
        assertTrue(coordinator.uiState.value.isStatusVisible)
        assertFalse(coordinator.uiState.value.isProgressVisible)
        assertEquals("[10:00:03] boom", coordinator.uiState.value.latestStatusText)
        assertEquals(3, coordinator.uiState.value.logLines.size)

        coordinator.openLogSheet()
        assertTrue(coordinator.uiState.value.isLogSheetVisible)
        coordinator.dismissLogSheet()
        assertFalse(coordinator.uiState.value.isLogSheetVisible)

        coordinator.openHelpDialog()
        assertTrue(coordinator.uiState.value.isHelpDialogVisible)
        coordinator.dismissHelpDialog()
        assertFalse(coordinator.uiState.value.isHelpDialogVisible)

        coordinator.showVpnAuthFailedDialog()
        assertTrue(coordinator.uiState.value.isVpnAuthFailedDialogVisible)
        coordinator.dismissVpnAuthFailedDialog()
        assertFalse(coordinator.uiState.value.isVpnAuthFailedDialogVisible)
    }
}
