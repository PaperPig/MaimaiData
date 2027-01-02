package com.paperpig.maimaidata.shared.checklist

object ChecklistCatalog {
    val LEVELS: List<String> = listOf(
        "1", "2", "3", "4", "5", "6",
        "7", "7+", "8", "8+", "9", "9+",
        "10", "10+", "11", "11+", "12", "12+",
        "13", "13+", "14", "14+", "15"
    )

    val VERSIONS: List<VersionSpec> = listOf(
        VersionSpec("maimai", "maimai", listOf(VersionPlateSpec("真", "maimai_plus", hasSss = false))),
        VersionSpec("maimai PLUS", "maimai_plus", listOf(VersionPlateSpec("真", "maimai_plus", hasSss = false))),
        VersionSpec("maimai GreeN", "maimai_green", listOf(VersionPlateSpec("超", "maimai_green"))),
        VersionSpec("maimai GreeN PLUS", "maimai_green_plus", listOf(VersionPlateSpec("檄", "maimai_green_plus"))),
        VersionSpec("maimai ORANGE", "maimai_orange", listOf(VersionPlateSpec("橙", "maimai_orange"))),
        VersionSpec("maimai ORANGE PLUS", "maimai_orange_plus", listOf(VersionPlateSpec("暁", "maimai_orange_plus"))),
        VersionSpec("maimai PiNK", "maimai_pink", listOf(VersionPlateSpec("桃", "maimai_pink"))),
        VersionSpec("maimai PiNK PLUS", "maimai_pink_plus", listOf(VersionPlateSpec("櫻", "maimai_pink_plus"))),
        VersionSpec("maimai MURASAKi", "maimai_murasaki", listOf(VersionPlateSpec("紫", "maimai_murasaki"))),
        VersionSpec("maimai MURASAKi PLUS", "maimai_murasaki_plus", listOf(VersionPlateSpec("菫", "maimai_murasaki_plus"))),
        VersionSpec("maimai MiLK", "maimai_milk", listOf(VersionPlateSpec("白", "maimai_milk"))),
        VersionSpec("maimai MiLK PLUS", "maimai_milk_plus", listOf(VersionPlateSpec("雪", "maimai_milk_plus"))),
        VersionSpec("maimai FiNALE", "maimai_finale", listOf(VersionPlateSpec("輝", "maimai_finale"))),
        VersionSpec(
            "舞萌DX",
            "maimaidx_cn",
            listOf(
                VersionPlateSpec("熊", "maimaidx"),
                VersionPlateSpec("華", "maimaidx_plus")
            )
        ),
        VersionSpec(
            "舞萌DX 2021",
            "maimaidx_2021",
            listOf(
                VersionPlateSpec("爽", "maimaidx_splash"),
                VersionPlateSpec("煌", "maimaidx_splash_plus")
            )
        ),
        VersionSpec(
            "舞萌DX 2022",
            "maimaidx_2022",
            listOf(
                VersionPlateSpec("宙", "maimaidx_universe"),
                VersionPlateSpec("星", "maimaidx_universe_plus")
            )
        ),
        VersionSpec(
            "舞萌DX 2023",
            "maimaidx_2023",
            listOf(
                VersionPlateSpec("祭", "maimaidx_festival"),
                VersionPlateSpec("祝", "maimaidx_festival_plus")
            )
        ),
        VersionSpec(
            "舞萌DX 2024",
            "maimaidx_2024",
            listOf(
                VersionPlateSpec("双", "maimaidx_buddies"),
                VersionPlateSpec("宴", "maimaidx_buddies_plus")
            )
        ),
        VersionSpec("舞萌DX 2025", "maimaidx_2025", listOf(VersionPlateSpec("鏡", "maimaidx_prism"))),
        VersionSpec("舞萌DX 2026", "maimaidx_2026", listOf(VersionPlateSpec("彩", "maimaidx_prism_plus"))),
        VersionSpec("舞萌DX 2027", "maimaidx_2027", emptyList())
    )
}
