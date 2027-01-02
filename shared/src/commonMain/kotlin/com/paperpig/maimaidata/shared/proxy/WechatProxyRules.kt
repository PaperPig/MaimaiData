package com.paperpig.maimaidata.shared.proxy

/**
 * 微信代理传分纯规则：校验、摘要、日志格式化、代理链接生成与落雪 HTML 任务规划。
 */
object WechatProxyRules {
    const val UTAGE_DIFFICULTY = 10
    val DEFAULT_DIFFICULTIES: Set<Int> = setOf(2, 3, 4)

    private val STANDARD_DIFFICULTIES = 0..4
    private const val NET_BASE_URL = "https://maimai.wahlap.com/maimai-mobile/"
    private const val PROXY_LINK_PREFIX = "http://127.0.0.2:8284/"
    private const val PROXY_LINK_TOKEN_LENGTH = 10
    private const val PROXY_LINK_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"

    private val LXNS_DIFF_NAME_MAP = mapOf(
        0 to "Basic",
        1 to "Advance",
        2 to "Expert",
        3 to "Master",
        4 to "Re:Master"
    )

    fun validateBeforeStart(
        target: SharedProberUploadTarget,
        hasDivingFishAccount: Boolean,
        hasLxnsBound: Boolean
    ): ProxyStartValidation {
        val missingDivingFish = target.includesDivingFish() && !hasDivingFishAccount
        val missingLxns = target.includesLxns() && !hasLxnsBound
        return when {
            missingDivingFish && missingLxns -> ProxyStartValidation.MISSING_BOTH
            missingDivingFish -> ProxyStartValidation.MISSING_DIVING_FISH
            missingLxns -> ProxyStartValidation.MISSING_LXNS
            else -> ProxyStartValidation.READY
        }
    }

    fun summarizeSelectedDifficulties(selectedDifficulties: Set<Int>): ProxyDifficultySummary {
        val ordered = ProxyDifficultyOption.entries.filter { selectedDifficulties.contains(it.difficultyId) }
        return when {
            ordered.isEmpty() -> ProxyDifficultySummary.None
            ordered.size == ProxyDifficultyOption.entries.size ->
                ProxyDifficultySummary.All(ProxyDifficultyOption.entries.size)
            else -> ProxyDifficultySummary.Selected(ordered.map { it.label })
        }
    }

    fun formatLogLine(timestamp: String, text: String): String {
        return "[$timestamp] $text"
    }

    fun generateProxyLink(nextInt: (Int) -> Int): String {
        val token = buildString(PROXY_LINK_TOKEN_LENGTH) {
            repeat(PROXY_LINK_TOKEN_LENGTH) {
                append(PROXY_LINK_CHARS[nextInt(PROXY_LINK_CHARS.length)])
            }
        }
        return "$PROXY_LINK_PREFIX$token"
    }

    /**
     * 过滤落雪支持的难度列表（BASIC~Re:MASTER 以及宴会场 10）。
     */
    fun filterSupportedLxnsDifficulties(difficulties: Set<Int>): Set<Int> {
        return difficulties.filter { it in STANDARD_DIFFICULTIES || it == UTAGE_DIFFICULTY }.toSet()
    }

    /**
     * 按落雪官方 HTML 上传接口要求生成待抓取的 NET 页面任务。
     */
    fun buildLxnsPageTasks(difficulties: Set<Int>): List<SharedLxnsPageTask> {
        val tasks = mutableListOf(
            SharedLxnsPageTask(
                url = "${NET_BASE_URL}friend/userFriendCode/",
                displayName = "玩家信息",
                expectScoreChanges = false
            ),
            SharedLxnsPageTask(
                url = "${NET_BASE_URL}record/",
                displayName = "最近游玩记录",
                expectScoreChanges = true
            )
        )

        difficulties
            .filter { it in STANDARD_DIFFICULTIES }
            .sorted()
            .forEach { diff ->
                val diffName = LXNS_DIFF_NAME_MAP[diff] ?: "难度$diff"
                tasks.add(
                    SharedLxnsPageTask(
                        url = "${NET_BASE_URL}record/musicSort/search/?search=V&sort=1&playCheck=on&diff=$diff",
                        displayName = "$diffName 最佳成绩",
                        expectScoreChanges = true
                    )
                )
            }

        if (difficulties.contains(UTAGE_DIFFICULTY)) {
            tasks.add(
                SharedLxnsPageTask(
                    url = "${NET_BASE_URL}record/musicGenre/search/?genre=99&diff=$UTAGE_DIFFICULTY",
                    displayName = "宴会场",
                    expectScoreChanges = true
                )
            )
        }

        return tasks
    }
}
