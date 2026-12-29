package com.paperpig.maimaidata.model

enum class FriendSource(val wireKey: String) {
    DIVING_FISH("diving_fish"),
    LXNS("lxns");

    companion object {
        fun fromWireKey(raw: String?): FriendSource? {
            val normalized = raw?.trim()?.lowercase() ?: return null
            return entries.firstOrNull { it.wireKey == normalized }
        }
    }
}

/**
 * 统一本地好友账号模型（仅保存轻后端签发的专属只读 viewToken，不保存任何上游 Token）。
 */
data class FriendAccount(
    val id: String,
    val source: FriendSource,
    val displayName: String,
    val identifier: String,
    val rating: Int = 0,
    val recordCount: Int = 0,
    val viewToken: String = "",
    val addedAtEpochMs: Long = 0L,
    val lastSyncedAtEpochMs: Long = 0L,
    val scoreSyncedAtEpochMs: Long = 0L,
    val scoreAccessRevoked: Boolean = false
) {
    val effectiveDisplayName: String
        get() = displayName.ifBlank {
            identifier.ifBlank {
                if (source == FriendSource.LXNS) "落雪好友" else "水鱼好友"
            }
        }
}

/**
 * 本人在轻后端完成 OAuth 授权后持有的管理凭证（仅存 ownerToken，不存上游 Token）。
 */
data class OwnerShareGrant(
    val source: FriendSource,
    val ownerToken: String,
    val displayName: String = "",
    val identifier: String = "",
    val rating: Int = 0,
    val recordCount: Int = 0,
    val updatedAtEpochMs: Long = 0L
) {
    val effectiveDisplayName: String
        get() = displayName.ifBlank {
            identifier.ifBlank {
                if (source == FriendSource.LXNS) "我的落雪账号" else "我的水鱼账号"
            }
        }
}
