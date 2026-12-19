package com.metrolist.shared.db.entities

import androidx.room3.Entity

/**
 * What cross-device sync needs to remember: when each pin was added or removed, when the pins were last reordered,
 * which account this device's pins and plays belong to, how far it has read each paired device's plays,
 * and which YouTube history rows were deleted here.
 */
@Entity(tableName = "device_sync_state", primaryKeys = ["kind", "itemId"])
data class DeviceSyncState(
    val kind: String,
    val itemId: String,
    val updatedAt: Long,
    val removed: Boolean = false,
    val value: String? = null,
) {
    companion object {
        const val KIND_PIN = "pin"
        const val KIND_PIN_ORDER = "pin-order"
        const val KIND_ACCOUNT = "account"
        const val KIND_PLAY_CURSOR = "play-cursor-2"
        const val KIND_REMOVED_REMOTE_PLAY = "removed-remote-play"
        const val SINGLE_ITEM = "current"
    }
}
