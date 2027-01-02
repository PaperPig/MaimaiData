package com.paperpig.maimaidata.shared.songlist

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongListRulesTest {

    private fun item(id: Int, isLatestUpdate: Boolean = false) = SongListItem(
        id = id,
        matchedChartIndex = null,
        title = "song$id",
        artist = "artist",
        genre = "舞萌",
        imageUrl = "",
        isDx = true,
        isLatestUpdate = isLatestUpdate,
        isUtage = false,
        levelLabels = listOf("3.0", "5.0", "7.0", "10.0"),
        utageLevel = "",
        utageKanji = "",
        utageComment = "",
        hasBuddy = false
    )

    @Test
    fun formatDs_keepsOneDecimalLikeDoubleToString() {
        assertEquals("13.0", SongListRules.formatDs(13.0))
        assertEquals("13.7", SongListRules.formatDs(13.7))
        assertEquals("0.0", SongListRules.formatDs(0.0))
        assertEquals("1.1", SongListRules.formatDs(1.1))
        assertEquals("15.0", SongListRules.formatDs(14.999999999))
    }

    @Test
    fun formatDs_fallsBackForValuesBeyondOneDecimal() {
        assertEquals("13.75", SongListRules.formatDs(13.75))
    }

    @Test
    fun arrange_movesLatestSongsFirstAndKeepsRelativeOrder() {
        val items = listOf(item(1), item(2, true), item(3), item(4, true), item(5))
        val arranged = SongListRules.arrange(items, prioritizeNewSongs = true, hasExplicitSearchSort = false)
        assertEquals(listOf(2, 4, 1, 3, 5), arranged.map { it.id })
    }

    @Test
    fun arrange_keepsOriginalOrderWhenDisabledOrSearchSortIsExplicit() {
        val items = listOf(item(1), item(2, true), item(3))
        assertEquals(
            listOf(1, 2, 3),
            SongListRules.arrange(items, prioritizeNewSongs = false, hasExplicitSearchSort = false).map { it.id }
        )
        assertEquals(
            listOf(1, 2, 3),
            SongListRules.arrange(items, prioritizeNewSongs = true, hasExplicitSearchSort = true).map { it.id }
        )
    }

    @Test
    fun scrollToTopJumpIndex_onlyJumpsWhenFarFromTop() {
        assertNull(SongListRules.scrollToTopJumpIndex(0))
        assertNull(SongListRules.scrollToTopJumpIndex(18))
        assertEquals(18, SongListRules.scrollToTopJumpIndex(19))
        assertEquals(18, SongListRules.scrollToTopJumpIndex(500))
    }

    @Test
    fun layoutTransitionDelay_staggersAndCaps() {
        assertEquals(0, SongListRules.layoutTransitionDelayMillis(3, 5))
        assertEquals(0, SongListRules.layoutTransitionDelayMillis(5, 5))
        assertEquals(22, SongListRules.layoutTransitionDelayMillis(6, 5))
        assertEquals(88, SongListRules.layoutTransitionDelayMillis(9, 5))
        assertEquals(160, SongListRules.layoutTransitionDelayMillis(30, 5))
    }

    @Test
    fun genreStyle_mapsKnownGenresAndFallsBackToGekichuni() {
        assertEquals(SongGenreStyle.Pop, SongGenreStyle.fromGenre("流行&动漫"))
        assertEquals(SongGenreStyle.Vocal, SongGenreStyle.fromGenre("niconico & VOCALOID"))
        assertEquals(SongGenreStyle.Touhou, SongGenreStyle.fromGenre("东方Project"))
        assertEquals(SongGenreStyle.Variety, SongGenreStyle.fromGenre("其他游戏"))
        assertEquals(SongGenreStyle.Maimai, SongGenreStyle.fromGenre("舞萌"))
        assertEquals(SongGenreStyle.Utage, SongGenreStyle.fromGenre("宴会場"))
        assertEquals(SongGenreStyle.Gekichuni, SongGenreStyle.fromGenre("中二节奏"))
        assertEquals(SongGenreStyle.Gekichuni, SongGenreStyle.fromGenre(""))
    }

    @Test
    fun hasRemaster_dependsOnFiveLevels() {
        assertEquals(false, item(1).hasRemaster)
        assertEquals(true, item(1).copy(levelLabels = listOf("3", "5", "7", "10", "12")).hasRemaster)
    }

    @Test
    fun fastScrollMath_mapsScrollToThumbAndBack() {
        val maxScroll = FastScrollMath.maxScroll(totalItems = 100, averageItemHeight = 200f, viewportHeight = 1000f)
        assertEquals(19_000f, maxScroll)
        assertEquals(0f, FastScrollMath.maxScroll(3, 100f, 1000f))

        val offset = FastScrollMath.scrollOffset(firstVisibleIndex = 47, firstVisibleOffset = 100, averageItemHeight = 200f)
        assertEquals(9_500f, offset)
        assertEquals(0.5f, FastScrollMath.fraction(offset, maxScroll))
        assertEquals(0f, FastScrollMath.fraction(10f, 0f))
        assertEquals(1f, FastScrollMath.fraction(99_999f, maxScroll))

        assertEquals(450f, FastScrollMath.thumbTop(0.5f, trackHeight = 1000f, thumbHeight = 100f))
        assertEquals(0f, FastScrollMath.thumbTop(0.5f, trackHeight = 50f, thumbHeight = 100f))

        assertEquals(
            1_900f,
            FastScrollMath.scrollDeltaForThumbDelta(thumbDelta = 90f, trackHeight = 1000f, thumbHeight = 100f, maxScroll = maxScroll)
        )
        assertEquals(0f, FastScrollMath.scrollDeltaForThumbDelta(10f, 100f, 100f, 5_000f))
    }

    @Test
    fun fastScrollMath_locatesItemAndClampsToBounds() {
        assertEquals(FastScrollLocation(47, 100), FastScrollMath.locate(9_500f, 200f, 100))
        assertEquals(FastScrollLocation(0, 0), FastScrollMath.locate(-50f, 200f, 100))
        assertEquals(FastScrollLocation(99, 0), FastScrollMath.locate(1_000_000f, 200f, 100).copy(offset = 0))
        assertEquals(FastScrollLocation(0, 0), FastScrollMath.locate(100f, 0f, 100))
        assertEquals(FastScrollLocation(0, 0), FastScrollMath.locate(100f, 200f, 0))
    }

    @Test
    fun incomingCardStartY_collapsingNormalToCompactStaysStrictlyMonotonic() {
        // 4 old Normal cards (step 240) -> 9 new Compact cards (step 90)
        val oldOffsets = (0..3).associateWith { it * 240f }
        val newYs = (0..8).map { it * 90f }
        val startYs = (0..8).map { i ->
            SongListRules.incomingCardStartY(
                index = i,
                newY = newYs[i],
                oldOffset = oldOffsets[i],
                firstOldIndex = 0,
                firstOldTop = 0f,
                lastOldIndex = 3,
                lastOldBottom = 4 * 240f,
                oldCardStepPx = 240f,
                slideDistancePx = 120f
            )
        }
        val sampleTimes = listOf(0, 50, 100, 150, 200, 300, 460)
        for (t in sampleTimes) {
            val ys = (0..8).map { i ->
                val delay = SongListRules.layoutTransitionDelayMillis(i, 0)
                val p = ((t - delay) / 300f).coerceIn(0f, 1f)
                startYs[i] + (newYs[i] - startYs[i]) * p
            }
            for (i in 0 until ys.lastIndex) {
                kotlin.test.assertTrue(
                    ys[i] < ys[i + 1],
                    "Expected y[$i]=${ys[i]} < y[${i + 1}]=${ys[i + 1]} at t=$t"
                )
            }
        }
    }

    @Test
    fun disappearingGhostEndY_expandingCompactToNormalStaysStrictlyMonotonic() {
        // 9 old Compact cards (step 90) -> 4 staying Normal cards (step 240) + 5 disappearing (staggered 22ms, 300ms)
        val oldYs = (0..8).map { it * 90f }
        val newOffsets = (0..3).associateWith { it * 240f }
        val endYs = (0..8).map { i ->
            newOffsets[i] ?: SongListRules.disappearingGhostEndY(
                sortIndex = i,
                oldOffset = oldYs[i],
                firstNewIndex = 0,
                firstNewTop = 0f,
                lastNewIndex = 3,
                lastNewBottom = 4 * 240f,
                newCardStepPx = 240f,
                disappearDistancePx = 140f
            )
        }
        val sampleTimes = listOf(0, 50, 100, 150, 200, 300, 460)
        for (t in sampleTimes) {
            val ys = (0..8).map { i ->
                val delay = SongListRules.layoutTransitionDelayMillis(i, 0)
                val p = ((t - delay) / 300f).coerceIn(0f, 1f)
                oldYs[i] + (endYs[i] - oldYs[i]) * p
            }
            for (i in 0 until ys.lastIndex) {
                kotlin.test.assertTrue(
                    ys[i] < ys[i + 1],
                    "Expected y[$i]=${ys[i]} < y[${i + 1}]=${ys[i + 1]} at t=$t"
                )
            }
        }
    }

    @Test
    fun incomingCardStartY_collapsingAtBottomEntersFromAboveMonotonically() {
        // Old visible indices 96..99 (Normal, top 0..960), new visible indices 91..99 (Compact, 0..810)
        val firstOldIndex = 96
        val oldOffsets = (96..99).associateWith { (it - firstOldIndex) * 240f }
        val newYs = (91..99).map { (it - 91) * 90f }
        val startYs = (91..99).mapIndexed { pos, index ->
            SongListRules.incomingCardStartY(
                index = index,
                newY = newYs[pos],
                oldOffset = oldOffsets[index],
                firstOldIndex = firstOldIndex,
                firstOldTop = 0f,
                lastOldIndex = 99,
                lastOldBottom = 4 * 240f,
                oldCardStepPx = 240f,
                slideDistancePx = 120f
            )
        }
        val sampleTimes = listOf(0, 50, 100, 150, 200, 300, 460)
        for (t in sampleTimes) {
            val ys = (91..99).mapIndexed { pos, index ->
                val delay = SongListRules.layoutTransitionDelayMillis(index, 91)
                val p = ((t - delay) / 300f).coerceIn(0f, 1f)
                startYs[pos] + (newYs[pos] - startYs[pos]) * p
            }
            for (i in 0 until ys.lastIndex) {
                kotlin.test.assertTrue(
                    ys[i] < ys[i + 1],
                    "Expected y[$i]=${ys[i]} < y[${i + 1}]=${ys[i + 1]} at t=$t"
                )
            }
        }
    }
}
