package com.metrolist.shared.db

import com.metrolist.shared.db.entities.DeviceSyncState
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.HistoryProvenance
import com.metrolist.shared.db.entities.HistorySnapshot
import com.metrolist.shared.db.entities.SpeedDialItem
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.deviceconnect.DEVICE_CONNECT_MAX_SYNCED_PINS
import com.metrolist.shared.deviceconnect.DEVICE_CONNECT_PLAYS_PER_PAGE
import com.metrolist.shared.deviceconnect.DEVICE_CONNECT_REMOTE_PLAYS_PER_PAGE
import com.metrolist.shared.deviceconnect.DcLibraryMessage
import com.metrolist.shared.deviceconnect.DeviceCrypto
import com.metrolist.shared.deviceconnect.SyncedPin
import com.metrolist.shared.deviceconnect.SyncedPins
import com.metrolist.shared.deviceconnect.SyncedPlay
import com.metrolist.shared.deviceconnect.SyncedPlaySnapshot
import com.metrolist.shared.deviceconnect.SyncedRemotePlay
import com.metrolist.shared.deviceconnect.SyncedRemotePlays
import com.metrolist.shared.deviceconnect.insertAfterPredecessors
import com.metrolist.shared.deviceconnect.mergeSyncedPins
import com.metrolist.shared.deviceconnect.replacesRemotePlays
import com.metrolist.shared.model.BuiltinPlaylist
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.speedDialItemId
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

private const val DEVICE_PLAY_SOURCE = "DEVICE_SYNC"
private const val MAX_QUERY_IDS = 500
private const val MAX_CLOCK_LEAD_MS = 24 * 60 * 60 * 1000L
private val PIN_TYPES = setOf("SONG", "ALBUM", "ARTIST", "PLAYLIST", "LOCAL_PLAYLIST", "PODCAST")

/**
 * Binds this device's pins and plays to [account] and returns the time from which they belong to it. The first account
 * owns everything already stored. After an account change only newer changes are shared, so two accounts never mix.
 */
internal suspend fun MusicDatabase.deviceSyncStart(account: String): Long =
    withDatabaseTransaction {
        val dao = speedDialDao()
        val bound = dao.syncState(DeviceSyncState.KIND_ACCOUNT, DeviceSyncState.SINGLE_ITEM)
        if (bound?.value == account) return@withDatabaseTransaction bound.updatedAt
        val since = if (bound == null) 0L else Clock.System.now().toEpochMilliseconds()
        dao.putSyncState(DeviceSyncState(DeviceSyncState.KIND_ACCOUNT, DeviceSyncState.SINGLE_ITEM, since, value = account))
        since
    }

/** Playlists and files that exist only on this device cannot open on another one. */
private fun SpeedDialItem.isShareable(): Boolean =
    BuiltinPlaylist.fromId(id) != null ||
        (type in PIN_TYPES && type != "LOCAL_PLAYLIST" && id.isNotBlank() && !id.startsWith("LP") && !id.startsWith("local_"))

private fun SpeedDialItem.withoutDeviceFiles(): SpeedDialItem =
    if (BuiltinPlaylist.fromId(id) != null || thumbnailUrl?.startsWith("http") == true) this else copy(thumbnailUrl = null)

internal suspend fun MusicDatabase.syncedPins(sinceMs: Long): SyncedPins = withDatabaseTransaction { readSyncedPins(sinceMs) }

private suspend fun MusicDatabase.readSyncedPins(sinceMs: Long): SyncedPins {
    val dao = speedDialDao()
    val (orderStates, pinStates) = dao.pinSyncStates().partition { it.kind == DeviceSyncState.KIND_PIN_ORDER }
    val changes = pinStates.associateBy { it.itemId }
    val pins =
        dao
            .getAllOnce()
            .filter { it.isShareable() }
            .map { SyncedPin(it.withoutDeviceFiles(), changes[speedDialItemId(it.id)]?.updatedAt ?: it.createDate) }
            .distinctBy { it.key }
            .filter { it.updatedAt >= sinceMs }
    return SyncedPins(
        pins = pins,
        removed = pinStates.filter { it.removed && it.updatedAt >= sinceMs }.associate { it.itemId to it.updatedAt },
        orderUpdatedAt = orderStates.maxOfOrNull { it.updatedAt }?.takeIf { it >= sinceMs } ?: 0L,
    )
}

/** Merges [remote] into this device's pins and returns the merged state. Nothing is written when nothing changed. */
internal suspend fun MusicDatabase.applySyncedPins(
    remote: SyncedPins,
    sinceMs: Long,
): SyncedPins {
    require(remote.pins.size <= DEVICE_CONNECT_MAX_SYNCED_PINS) { "Too many pins" }
    // A device with a wrong clock must not decide every later conflict.
    val latest = Clock.System.now().toEpochMilliseconds() + MAX_CLOCK_LEAD_MS
    val accepted =
        SyncedPins(
            pins =
                remote.pins
                    .filter { it.item.isShareable() }
                    .map { SyncedPin(it.item.withoutDeviceFiles(), it.updatedAt.coerceIn(0L, latest)) }
                    .distinctBy { it.key },
            removed = remote.removed.mapValues { it.value.coerceIn(0L, latest) },
            orderUpdatedAt = remote.orderUpdatedAt.coerceIn(0L, latest),
        )
    return withDatabaseTransaction {
        val local = readSyncedPins(sinceMs)
        val merged = mergeSyncedPins(local, accepted)
        if (!merged.sameAs(local)) writeSyncedPins(local, merged)
        merged
    }
}

private suspend fun MusicDatabase.writeSyncedPins(
    local: SyncedPins,
    merged: SyncedPins,
) {
    val dao = speedDialDao()
    val stored = dao.getAllOnce()
    val storedByKey = stored.associateBy { speedDialItemId(it.id) }
    val localChanges = local.pins.associate { it.key to it.updatedAt }
    val mergedByKey = merged.pins.associateBy { it.key }
    val deletedKeys = (localChanges.keys + merged.removed.keys) - mergedByKey.keys
    val order =
        insertAfterPredecessors(
            merged.pins.map { it.key },
            stored.map { speedDialItemId(it.id) }.filter { it !in deletedKeys },
        )
    val items =
        order.mapNotNull { key ->
            val pin = mergedByKey[key]
            val current = storedByKey[key]
            if (pin == null || (current != null && localChanges[key] == pin.updatedAt)) current else pin.item
        }
    val keptIds = items.mapTo(mutableSetOf()) { it.id }
    stored.filter { it.id !in keptIds }.forEach { dao.delete(it.id) }
    items.forEachIndexed { index, item -> dao.insert(item.copy(index = index)) }
    merged.pins.forEach { dao.putSyncState(DeviceSyncState(DeviceSyncState.KIND_PIN, it.key, it.updatedAt)) }
    merged.removed.forEach { (key, removedAt) ->
        dao.putSyncState(DeviceSyncState(DeviceSyncState.KIND_PIN, key, removedAt, removed = true))
    }
    if (merged.orderUpdatedAt > local.orderUpdatedAt) {
        dao.putSyncState(DeviceSyncState(DeviceSyncState.KIND_PIN_ORDER, DeviceSyncState.SINGLE_ITEM, merged.orderUpdatedAt))
    }
}

internal suspend fun MusicDatabase.playCursor(deviceId: String): DcLibraryMessage.PlaysRequest =
    speedDialDao()
        .syncState(DeviceSyncState.KIND_PLAY_CURSOR, deviceId)
        ?.let { DcLibraryMessage.PlaysRequest(it.updatedAt, it.value) }
        ?: DcLibraryMessage.PlaysRequest()

/** The next page of plays recorded on this device. A cursor that no longer matches this database starts over. */
internal suspend fun MusicDatabase.playsAfter(
    request: DcLibraryMessage.PlaysRequest,
    sinceMs: Long,
): DcLibraryMessage.Plays =
    withDatabaseTransaction {
        val dao = dao()
        val afterId = request.afterId.takeIf { it > 0 && request.afterKey != null && dao.playKey(it) == request.afterKey } ?: 0L
        val events = dao.ownPlaysAfter(afterId, sinceMs, DEVICE_PLAY_SOURCE, DEVICE_CONNECT_PLAYS_PER_PAGE)
        val songs = dao.getSongsByIds(events.map { it.songId }.distinct()).associate { it.id to it.toSongItem() }
        val snapshots = dao.historySnapshots(events.map { it.id }).associateBy { it.eventId }
        val lastId = events.lastOrNull()?.id ?: afterId
        DcLibraryMessage.Plays(
            plays = events.mapNotNull { event -> songs[event.songId]?.let { event.toSyncedPlay(it, snapshots[event.id]) } },
            lastId = lastId,
            lastKey = if (lastId > 0) dao.playKey(lastId) else null,
            more = events.size == DEVICE_CONNECT_PLAYS_PER_PAGE,
        )
    }

private fun Event.toSyncedPlay(
    song: SongItem,
    snapshot: HistorySnapshot?,
): SyncedPlay =
    SyncedPlay(
        song = song.forOtherDevices(),
        playedAt = timestamp.toInstant(TimeZone.UTC).toEpochMilliseconds(),
        playTimeMs = playTime.takeIf { playTimeKnown },
        utcOffsetMinutes = utcOffsetMinutes,
        playlistId = playlistId?.takeUnless { it.startsWith("LP") && BuiltinPlaylist.fromId(it) == null },
        snapshot = snapshot?.toSynced(),
    )

/** Edited titles, library tokens and download details stay on the device that has them. */
private fun SongItem.forOtherDevices(): SongItem =
    SongItem(
        id = id,
        title = canonicalTitle ?: title,
        thumbnail = thumbnail?.takeIf { it.startsWith("http") },
        artists = canonicalArtists ?: artists,
        album = album,
        duration = duration,
        isExplicit = isExplicit,
        musicVideoType = musicVideoType,
    )

private fun HistorySnapshot.toSynced(): SyncedPlaySnapshot =
    SyncedPlaySnapshot(title, artists, album, duration, thumbnailUrl, artistNamesJson, albumId)

private fun SyncedPlaySnapshot.toEntity(
    eventId: Long,
    token: String? = null,
): HistorySnapshot = HistorySnapshot(eventId, title, artists, album, duration, thumbnailUrl, token, artistNamesJson, albumId)

/**
 * Adds another device's plays and moves its cursor in one transaction. A play is identified by its song and the
 * millisecond it was recorded, so receiving it again, from any device, or after deleting it here changes nothing.
 */
internal suspend fun MusicDatabase.importDevicePlays(
    deviceId: String,
    page: DcLibraryMessage.Plays,
) {
    require(page.plays.size <= DEVICE_CONNECT_PLAYS_PER_PAGE) { "Too many plays" }
    withDatabaseTransaction {
        val dao = dao()
        val latest = Clock.System.now().toEpochMilliseconds() + MAX_CLOCK_LEAD_MS
        val plays = page.plays.filter { it.song.id.isNotBlank() && it.playedAt in 1..latest }
        val known = dao.getSongsByIds(plays.map { it.song.id }.distinct()).mapTo(mutableSetOf()) { it.id }
        dao.upsertHistorySongs(plays.map { it.song }.filter { it.id !in known }.distinctBy { it.id })
        plays.forEach { play ->
            val key = devicePlayId(play.song.id, play.playedAt)
            if (dao.historyProvenance(DEVICE_PLAY_SOURCE, key) != null) return@forEach
            val eventId = if (dao.hasDevicePlay(play.song.id, play.playedAt)) null else insertDevicePlay(play)
            dao.insert(HistoryProvenance(DEVICE_PLAY_SOURCE, key, play.song.id, play.playedAt, null, eventId))
        }
        speedDialDao().putSyncState(
            DeviceSyncState(DeviceSyncState.KIND_PLAY_CURSOR, deviceId, page.lastId, value = page.lastKey),
        )
    }
}

private suspend fun MusicDatabase.insertDevicePlay(play: SyncedPlay): Long {
    val dao = dao()
    val playTimeMs = play.playTimeMs?.coerceAtLeast(0L)
    val eventId =
        dao.insert(
            Event(
                songId = play.song.id,
                timestamp = Instant.fromEpochMilliseconds(play.playedAt).toLocalDateTime(TimeZone.UTC),
                playTime = playTimeMs ?: 0L,
                playTimeKnown = playTimeMs != null,
                utcOffsetMinutes = play.utcOffsetMinutes,
                playlistId = play.playlistId,
            ),
        )
    check(eventId > 0) { "Failed to store a play from another device" }
    if (playTimeMs != null && playTimeMs > 0) dao.incrementTotalPlayTime(play.song.id, playTimeMs)
    play.snapshot?.let { dao.insert(it.toEntity(eventId)) }
    return eventId
}

private fun LocalDateTime.epochMs(): Long = toInstant(TimeZone.UTC).toEpochMilliseconds()

private fun monthOf(epochMs: Long): Int =
    Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.UTC).let { it.year * 12 + it.month.ordinal }

/** Every YouTube history row of the account, newest month first, split into pages. */
internal suspend fun MusicDatabase.remotePlayPages(
    sinceMs: Long,
    accountKey: String?,
): List<DcLibraryMessage.RemotePlays> =
    withDatabaseTransaction {
        val dao = dao()
        val events = dao.remotePlays(sinceMs, accountKey)
        val snapshots = events.map { it.id }.chunked(MAX_QUERY_IDS).flatMap { dao.historySnapshots(it) }.associateBy { it.eventId }
        val songs =
            events.map { it.songId }.distinct().chunked(MAX_QUERY_IDS).flatMap { dao.getSongsByIds(it) }.associate { it.id to it.toSongItem() }
        val pages = mutableListOf<DcLibraryMessage.RemotePlays>()
        var groups = mutableListOf<SyncedRemotePlays>()
        var rows = 0
        events
            .groupBy { monthOf(it.timestamp.epochMs()) to it.songId }
            .entries
            .sortedByDescending { it.key.first }
            .forEach { (key, plays) ->
                val song = songs[key.second] ?: return@forEach
                groups += SyncedRemotePlays(song.forOtherDevices(), plays.map { it.toSyncedRemotePlay(snapshots[it.id]) })
                rows += plays.size
                if (rows >= DEVICE_CONNECT_REMOTE_PLAYS_PER_PAGE) {
                    pages += DcLibraryMessage.RemotePlays(groups)
                    groups = mutableListOf()
                    rows = 0
                }
            }
        if (groups.isNotEmpty()) pages += DcLibraryMessage.RemotePlays(groups)
        pages
    }

private fun Event.toSyncedRemotePlay(snapshot: HistorySnapshot?): SyncedRemotePlay =
    SyncedRemotePlay(
        startMs = timestamp.epochMs(),
        dateLabel = remoteDateLabel,
        order = remoteOrder,
        token = snapshot?.remoteFeedbackToken ?: remoteFeedbackToken,
        snapshot = snapshot?.toSynced(),
    )

/** Makes this device's YouTube history rows equal to the paired device's wherever [replacesRemotePlays] prefers them. */
internal suspend fun MusicDatabase.mergeRemotePlays(
    page: DcLibraryMessage.RemotePlays,
    sinceMs: Long,
    accountKey: String?,
) {
    withDatabaseTransaction {
        val dao = dao()
        val latest = Clock.System.now().toEpochMilliseconds() + MAX_CLOCK_LEAD_MS
        val removedTokens = speedDialDao().syncStateItems(DeviceSyncState.KIND_REMOVED_REMOTE_PLAY).toSet()
        val localEvents = dao.remotePlays(sinceMs, accountKey)
        val localById = localEvents.associateBy { it.id }
        val localGroups = localEvents.groupBy { monthOf(it.timestamp.epochMs()) to it.songId }
        val movedIds = mutableSetOf<Long>()
        for (group in page.groups) {
            val month = group.plays.firstOrNull()?.let { monthOf(it.startMs) } ?: continue
            if (group.song.id.isBlank() || group.plays.any { it.startMs !in 1..latest || monthOf(it.startMs) != month }) continue
            val current = localGroups[month to group.song.id].orEmpty().filter { it.id !in movedIds }
            val currentIds = current.map { it.id }
            val owners = mutableSetOf<Long>()
            val seenTokens = mutableSetOf<String>()
            val plays =
                group.plays.filter { play ->
                    val token = play.token ?: return@filter true
                    if (token in removedTokens || !seenTokens.add(token)) return@filter false
                    val owner = dao.eventIdForToken(token) ?: dao.snapshotEventIdForToken(token)
                    if (owner == null || owner in currentIds) return@filter true
                    // The same play under an earlier, less precise date moves here; a later date stays.
                    val moves = localById[owner]?.let { it.timestamp.epochMs() < play.startMs } == true
                    if (moves) owners += owner
                    moves
                }
            val snapshots = currentIds.chunked(MAX_QUERY_IDS).flatMap { dao.historySnapshots(it) }.associateBy { it.eventId }
            if (!replacesRemotePlays(current.map { it.toSyncedRemotePlay(snapshots[it.id]) }, plays)) continue
            movedIds += owners
            (currentIds + owners).chunked(MAX_QUERY_IDS).forEach { dao.deleteHistoryIds(it) }
            if (dao.getSongsByIds(listOf(group.song.id)).isEmpty()) dao.upsertHistorySong(group.song)
            plays.forEach { insertRemotePlay(group.song.id, it, accountKey) }
        }
    }
}

private suspend fun MusicDatabase.insertRemotePlay(
    songId: String,
    play: SyncedRemotePlay,
    accountKey: String?,
) {
    val eventId =
        dao().insert(
            Event(
                songId = songId,
                timestamp = Instant.fromEpochMilliseconds(play.startMs).toLocalDateTime(TimeZone.UTC),
                playTime = 0L,
                playTimeKnown = false,
                source = "YOUTUBE",
                remoteFeedbackToken = play.token,
                remoteSynced = true,
                remoteDateLabel = play.dateLabel,
                remoteAccountKey = accountKey,
                remoteOrder = play.order,
            ),
        )
    check(eventId > 0) { "Failed to store YouTube history from another device" }
    play.snapshot?.let { dao().insert(it.toEntity(eventId, play.token)) }
}

private fun devicePlayId(
    songId: String,
    playedAt: Long,
): Long =
    DeviceCrypto
        .sha256("$songId|$playedAt".encodeToByteArray())
        .take(Long.SIZE_BYTES)
        .fold(0L) { id, byte -> (id shl 8) or (byte.toLong() and 0xFF) }
