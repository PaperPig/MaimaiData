package com.paperpig.maimaidata.crawler

import com.paperpig.maimaidata.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Test

class WahlapRecordPageParserTest {

    @Test
    fun parseRecentRecords_extractsTitleDiffScoreFcAndCover() {
        val sampleHtml = """
            <div class="p_10 t_l f_0 v_b">
              <div class="playlog_top_container p_r">
                <img src="https://maimai.wahlap.com/maimai-mobile/img/diff_master.png" class="playlog_diff v_b"/>
                <div class="sub_title t_c f_r f_11">
                  <span class="red f_b v_b">TRACK 01</span>
                  <span class="v_b">2027/01/01 22:15</span>
                </div>
              </div>
              <div class="playlog_master_container">
                <div class="basic_block m_5 p_5 p_l_10 f_13 break">系ぎて</div>
                <div class="p_r f_0">
                  <img loading="lazy" src="/maimai-mobile/img/Music/abcdef1234.png" class="music_img m_5 m_r_0 f_l"/>
                  <img src="https://maimai.wahlap.com/maimai-mobile/img/music_dx.png" class="playlog_music_kind_icon"/>
                  <div class="playlog_result_block m_t_5 f_l">
                    <div class="playlog_achievement_txt t_r">100<span class="f_20">.5234%</span></div>
                    <img src="https://maimai.wahlap.com/maimai-mobile/img/playlog_ap.png" class="h_35 m_5 f_l"/>
                    <img src="https://maimai.wahlap.com/maimai-mobile/img/playlog_fsd.png" class="h_35 m_5 f_l"/>
                  </div>
                </div>
              </div>
            </div>
            <div class="p_10 t_l f_0 v_b">
              <div class="playlog_top_container p_r">
                <img src="https://maimai.wahlap.com/maimai-mobile/img/diff_remaster.png" class="playlog_diff v_b"/>
                <div class="sub_title t_c f_r f_11">
                  <span class="red f_b v_b">TRACK 02</span>
                  <span class="v_b">2027/01/01 22:10</span>
                </div>
              </div>
              <div class="playlog_remaster_container">
                <div class="basic_block m_5 p_5 p_l_10 f_13 break">QZKago &amp; Requiem</div>
                <div class="p_r f_0">
                  <img loading="lazy" src="https://maimai.wahlap.com/maimai-mobile/img/Music/998877.png" class="music_img m_5 m_r_0 f_l"/>
                  <img src="https://maimai.wahlap.com/maimai-mobile/img/music_standard.png" class="playlog_music_kind_icon"/>
                  <div class="playlog_result_block m_t_5 f_l">
                    <div class="playlog_achievement_txt t_r">99<span class="f_20">.8120%</span></div>
                    <img src="https://maimai.wahlap.com/maimai-mobile/img/playlog_fcplus.png" class="h_35 m_5 f_l"/>
                  </div>
                </div>
              </div>
            </div>
        """.trimIndent()

        val parsed = WahlapRecordPageParser.parse(sampleHtml)
        assertEquals(2, parsed.size)

        val first = parsed[0]
        assertEquals("系ぎて", first.title)
        assertEquals(3, first.levelIndex)
        assertEquals(Constants.CHART_TYPE_DX, first.chartType)
        assertEquals(100.5234, first.achievements, 0.00001)
        assertEquals("ap", first.fc)
        assertEquals("fsd", first.fs)
        assertEquals("https://maimai.wahlap.com/maimai-mobile/img/Music/abcdef1234.png", first.coverUrl)
        assertEquals("2027/01/01 22:15", first.playDate)
        assertEquals(WahlapRecordPageParser.parseWahlapDateMillis("2027/01/01 22:15"), first.playedAtMillis)

        val second = parsed[1]
        assertEquals("QZKago & Requiem", second.title)
        assertEquals(4, second.levelIndex)
        assertEquals(Constants.CHART_TYPE_SD, second.chartType)
        assertEquals(99.8120, second.achievements, 0.00001)
        assertEquals("fcp", second.fc)
        assertEquals("", second.fs)
        assertEquals("https://maimai.wahlap.com/maimai-mobile/img/Music/998877.png", second.coverUrl)
    }

    @Test
    fun parseRecentRecords_handlesUtageNestedDivAndEntities() {
        val sampleHtml = """
            <div class="p_10 t_l f_0 v_b">
              <div class="playlog_top_container p_r">
                <img src="/maimai-mobile/img/diff_utage.png" class="playlog_diff v_b"/>
                <div class="sub_title t_c f_r f_11">
                  <span class="v_b">2027/01/02 01:10</span>
                </div>
              </div>
              <div class="playlog_utage_container">
                <div class="basic_block m_5 p_5 p_l_10 f_13 break">
                  <span class="playlog_music_effect_icon">[协]</span>
                  <div>Xaleid&middot;scopiX &#x2605;</div>
                </div>
                <div class="p_r f_0">
                  <img src="/img/Music/utage_01.png" class="music_img"/>
                  <div class="playlog_result_block">
                    <div class="playlog_achievement_txt">101<span class="f_20">.0000%</span></div>
                    <img src="/maimai-mobile/img/playlog_applus.png"/>
                  </div>
                </div>
              </div>
            </div>
        """.trimIndent()

        val parsed = WahlapRecordPageParser.parse(sampleHtml)
        assertEquals(1, parsed.size)
        val item = parsed[0]
        assertEquals("Xaleid·scopiX ★", item.title)
        assertEquals(LxnsHtmlUploader.UTAGE_DIFFICULTY, item.levelIndex)
        assertEquals(101.0, item.achievements, 0.00001)
        assertEquals("app", item.fc)
        assertEquals("https://maimai.wahlap.com/maimai-mobile/img/Music/utage_01.png", item.coverUrl)
    }

    @Test
    fun parseRecentRecords_parsesRealPlaylogSlashFcAndDxStar() {
        val sampleHtml = """
            <div class="p_10 t_l f_0 v_b">
              <div class="playlog_top_container p_r">
                <img src="https://maimai.wahlap.com/maimai-mobile/img/diff_master.png" class="playlog_diff v_b"/>
                <div class="sub_title t_c f_r f_11"><span class="v_b">2027/01/02 20:10</span></div>
              </div>
              <div class="playlog_master_container">
                <div class="basic_block m_5 p_5 p_l_10 f_13 break">Real Track 1</div>
                <div class="p_r f_0">
                  <img src="/maimai-mobile/img/music_dx.png"/>
                  <div class="playlog_achievement_txt">100<span class="f_20">.7500%</span></div>
                  <div class="playlog_result_innerblock">
                    <div class="playlog_score_block"><img src="/maimai-mobile/img/dxstar_4.png"/>2,580 / 2,700</div>
                    <img src="https://maimai.wahlap.com/maimai-mobile/img/playlog/fcplus.png"/>
                    <img src="https://maimai.wahlap.com/maimai-mobile/img/playlog/fs_dummy.png"/>
                  </div>
                </div>
              </div>
            </div>
            <div class="p_10 t_l f_0 v_b">
              <div class="playlog_top_container p_r">
                <img src="https://maimai.wahlap.com/maimai-mobile/img/diff_expert.png" class="playlog_diff v_b"/>
                <div class="sub_title t_c f_r f_11"><span class="v_b">2027/01/02 20:05</span></div>
              </div>
              <div class="playlog_expert_container">
                <div class="basic_block m_5 p_5 p_l_10 f_13 break">Real Track 2</div>
                <div class="p_r f_0">
                  <img src="/maimai-mobile/img/music_standard.png"/>
                  <div class="playlog_achievement_txt">99<span class="f_20">.1000%</span></div>
                  <div class="playlog_result_innerblock">
                    <div class="playlog_score_block">2,640 / 2,700</div>
                    <img src="https://maimai.wahlap.com/maimai-mobile/img/playlog/fc_dummy.png"/>
                  </div>
                </div>
              </div>
            </div>
        """.trimIndent()

        val parsed = WahlapRecordPageParser.parse(sampleHtml)
        assertEquals(2, parsed.size)
        assertEquals("fcp", parsed[0].fc)
        assertEquals("", parsed[0].fs)
        assertEquals(4, parsed[0].dxStar)

        assertEquals("", parsed[1].fc)
        assertEquals(5, parsed[1].dxStar)
    }

    @Test
    fun parseRecentRecords_stripsPlaylogLevelIconDivBeforeTitle() {
        val sampleHtml = """
            <div class="p_10 t_l f_0 v_b">
              <div class="playlog_top_container p_r">
                <img src="https://maimai.wahlap.com/maimai-mobile/img/diff_expert.png" class="playlog_diff v_b"/>
                <div class="sub_title t_c f_r f_11"><span class="v_b">2027/01/02 18:18</span></div>
              </div>
              <div class="playlog_expert_container">
                <div class="basic_block m_5 p_5 p_l_10 f_13 break">
                  <div class="playlog_level_icon f_l t_c">12+</div>
                  BLACK SWAN
                </div>
                <div class="p_r f_0">
                  <img src="https://maimai.wahlap.com/maimai-mobile/img/Music/58d3f2aeccf6a09d.png" class="music_img"/>
                  <img src="https://maimai.wahlap.com/maimai-mobile/img/music_dx.png"/>
                  <div class="playlog_achievement_txt">100<span class="f_20">.4926%</span></div>
                </div>
              </div>
            </div>
        """.trimIndent()

        val parsed = WahlapRecordPageParser.parse(sampleHtml)
        assertEquals(1, parsed.size)
        assertEquals("BLACK SWAN", parsed[0].title)
        assertEquals("12+", parsed[0].level)
        assertEquals(2, parsed[0].levelIndex)
    }
}
