package com.paperpig.maimaidata.model

import androidx.annotation.DrawableRes

data class Version(
    /**
     * 版本名称
     */
    val versionName: String,

    /**
     * 用于显示版本图片的drawable资源
     */
    @DrawableRes val res: Int,
    /** 同一国服版本可能对应两组姓名框。 */
    val plates: List<Plate>,
    /** 国服获取状态未经核实时，牌面按预览展示。 */
    val plateReleaseConfirmed: Boolean = true
) {
    /** 用对应的版本资源名标识一组牌面，真代没有将牌。 */
    data class Plate(
        val prefix: String,
        val assetVersion: String,
        val hasSss: Boolean = true
    )
}
