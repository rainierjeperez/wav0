package com.metrolist.shared.deviceconnect

import com.metrolist.shared.db.entities.SpeedDialItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.speedDialItemId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

internal const val DEVICE_CONNECT_PLAYS_PER_PAGE = 100
internal const val DEVICE_CONNECT_REMOTE_PLAYS_PER_PAGE = 500
internal const val DEVICE_CONNECT_MAX_SYNCED_PINS = 500

/** Pins and plays shared between two paired devices of one account. */
@Serializable
internal sealed interface DcLibraryMessage {
    @Serializable
    @SerialName("pins")
    data class Pins(
        val state: SyncedPins,
    ) : DcLibraryMessage

    /** Asks for plays after [afterId]. [afterKey] proves the id still means the same play on the other device. */
    @Serializable
    @SerialName("plays_request")
    data class PlaysRequest(
        val afterId: Long = 0L,
        val afterKey: String? = null,
    ) : DcLibraryMessage

    @Serializable
    @SerialName("plays")
    data class Plays(
        val plays: List<SyncedPlay>,
        val lastId: Long,
        val lastKey: String?,
        val more: Boolean,
    ) : DcLibraryMessage

    @Serializable
    @SerialName("plays_changed")
    data object PlaysChanged : DcLibraryMessage

    /** The account's YouTube history rows as this device has them. Needs library sync version 2. */
    @Serializable
    @SerialName("remote_plays")
    data class RemotePlays(
        val groups: List<SyncedRemotePlays>,
    ) : DcLibraryMessage
}

@Serializable
internal data class SyncedPlay(
    val song: SongItem,
    val playedAt: Long,
    val playTimeMs: Long? = null,
    val utcOffsetMinutes: Int? = null,
    val playlistId: String? = null,
    val snapshot: SyncedPlaySnapshot? = null,
)

/** One song's YouTube history rows in one calendar month (UTC). */
@Serializable
internal data class SyncedRemotePlays(
    val song: SongItem,
    val plays: List<SyncedRemotePlay>,
)

@Serializable
internal data class SyncedRemotePlay(
    val startMs: Long,
    val dateLabel: String? = null,
    val order: Int = 0,
    val token: String? = null,
    val snapshot: SyncedPlaySnapshot? = null,
)

/**
 * Whether [other] replaces [current] as a song's rows for one month. YouTube only gives date groups, so two devices can
 * hold the same play at different times and adding both up would count it twice. The side with more rows wins, then the
 * one with the more precise dates. Both devices reach the same answer.
 */
internal fun replacesRemotePlays(
    current: List<SyncedRemotePlay>,
    other: List<SyncedRemotePlay>,
): Boolean {
    if (current.size != other.size) return other.size > current.size
    val order = compareByDescending<SyncedRemotePlay> { it.startMs }.thenByDescending { it.snapshot?.duration ?: 0L }
    return current
        .sortedWith(order)
        .zip(other.sortedWith(order))
        .firstNotNullOfOrNull { (mine, theirs) -> order.compare(theirs, mine).takeIf { it != 0 } }
        ?.let { it < 0 } ?: false
}

/** The names a play was recorded with, when the device stored them apart from the song. */
@Serializable
internal data class SyncedPlaySnapshot(
    val title: String,
    val artists: String,
    val album: String? = null,
    val duration: Long? = null,
    val thumbnailUrl: String? = null,
    val artistNamesJson: String? = null,
    val albumId: String? = null,
)

@Serializable
internal data class SyncedPin(
    val item: SpeedDialItem,
    val updatedAt: Long,
) {
    val key: String get() = speedDialItemId(item.id)
}

/** [pins] are in display order. [removed] maps the id of an unpinned item to when it was unpinned. */
@Serializable
internal data class SyncedPins(
    val pins: List<SyncedPin> = emptyList(),
    val removed: Map<String, Long> = emptyMap(),
    val orderUpdatedAt: Long = 0L,
) {
    /** Titles and artwork are refreshed on each device by itself, so they do not make two states differ. */
    fun sameAs(other: SyncedPins): Boolean =
        orderUpdatedAt == other.orderUpdatedAt && removed == other.removed &&
            pins.map { it.key to it.updatedAt } == other.pins.map { it.key to it.updatedAt }
}

/**
 * Merges two devices' pins. The result does not depend on which device runs it: the latest change to each item wins,
 * a removal wins a tie, and the latest reorder decides the order. Items only the other side has go after the item
 * they followed there.
 */
internal fun mergeSyncedPins(
    first: SyncedPins,
    second: SyncedPins,
): SyncedPins {
    val removed =
        (first.removed.keys + second.removed.keys).associateWith { maxOf(first.removed[it] ?: 0L, second.removed[it] ?: 0L) }
    val kept =
        (first.pins + second.pins)
            .groupBy { it.key }
            .mapValues { (_, versions) -> versions.maxWith(compareBy({ it.updatedAt }, { it.item.toString() })) }
            .filter { (key, pin) -> removed[key]?.let { pin.updatedAt > it } ?: true }
    val ordering = compareBy<SyncedPins>({ it.orderUpdatedAt }, { state -> state.pins.joinToString("|") { it.key } })
    val (leading, following) = if (ordering.compare(first, second) >= 0) first to second else second to first
    val order = insertAfterPredecessors(leading.pins.map { it.key }, following.pins.map { it.key })
    return SyncedPins(
        pins = order.mapNotNull { kept[it] },
        removed = removed.filterKeys { it !in kept },
        orderUpdatedAt = maxOf(first.orderUpdatedAt, second.orderUpdatedAt),
    )
}

/** [leading] keeps its order; each item only [following] has goes right after the item it followed there. */
internal fun insertAfterPredecessors(
    leading: List<String>,
    following: List<String>,
): List<String> {
    val result = leading.distinct().toMutableList()
    var predecessor: String? = null
    following.forEach { key ->
        if (key !in result) result.add(predecessor?.let { result.indexOf(it) + 1 } ?: 0, key)
        predecessor = key
    }
    return result
}
