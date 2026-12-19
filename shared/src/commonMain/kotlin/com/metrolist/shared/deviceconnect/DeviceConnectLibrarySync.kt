package com.metrolist.shared.deviceconnect

import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.applySyncedPins
import com.metrolist.shared.db.deviceSyncStart
import com.metrolist.shared.db.importDevicePlays
import com.metrolist.shared.db.mergeRemotePlays
import com.metrolist.shared.db.playCursor
import com.metrolist.shared.db.playsAfter
import com.metrolist.shared.db.remotePlayPages
import com.metrolist.shared.db.syncedPins
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

enum class DeviceConnectSyncStatus { SYNCING, SYNCED, FAILED }

/**
 * Keeps pins and plays equal on the paired devices of one account. Each connected device gets one job that handles its
 * messages in order; every message can be repeated or lost without duplicating or dropping stored data.
 */
internal class DeviceConnectLibrarySync(
    private val scope: CoroutineScope,
    private val database: () -> MusicDatabase?,
    private val youTubeAccountKey: () -> String?,
    private val send: suspend (deviceId: String, message: DcLibraryMessage) -> Boolean,
) {
    private class Peer(
        val connectionId: String,
        val incoming: Channel<DcLibraryMessage>,
        val job: Job,
    )

    private val mutex = Mutex()
    private val peers = mutableMapOf<String, Peer>()
    private val _status = MutableStateFlow<Map<String, DeviceConnectSyncStatus>>(emptyMap())
    val status: StateFlow<Map<String, DeviceConnectSyncStatus>> = _status.asStateFlow()

    suspend fun onPeerConnected(
        deviceId: String,
        connectionId: String,
        account: String,
        sharesRemotePlays: Boolean,
    ) {
        mutex.withLock {
            if (peers[deviceId]?.connectionId == connectionId) return
            peers.remove(deviceId)?.job?.cancel()
            val musicDatabase = database() ?: return
            val incoming = Channel<DcLibraryMessage>(INCOMING_CAPACITY)
            _status.update { it + (deviceId to DeviceConnectSyncStatus.SYNCING) }
            val job =
                scope.launch {
                    try {
                        PeerSync(deviceId, musicDatabase, musicDatabase.deviceSyncStart(account), sharesRemotePlays, incoming).run()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Logger.w(TAG, "Library sync stopped: ${error::class.simpleName}: ${error.message}")
                        _status.update { it + (deviceId to DeviceConnectSyncStatus.FAILED) }
                    }
                }
            peers[deviceId] = Peer(connectionId, incoming, job)
        }
    }

    /** Returns false when the peer sends faster than its messages can be stored. */
    suspend fun onMessage(
        deviceId: String,
        message: DcLibraryMessage,
    ): Boolean =
        mutex.withLock {
            val peer = peers[deviceId]
            peer == null || !peer.job.isActive || peer.incoming.trySend(message).isSuccess
        }

    suspend fun onPeerDisconnected(
        deviceId: String,
        connectionId: String,
    ) {
        mutex.withLock {
            val peer = peers[deviceId]?.takeIf { it.connectionId == connectionId } ?: return
            peer.job.cancel()
            peers.remove(deviceId)
            _status.update { it - deviceId }
        }
    }

    private inner class PeerSync(
        private val deviceId: String,
        private val database: MusicDatabase,
        private val sinceMs: Long,
        private val sharesRemotePlays: Boolean,
        private val incoming: Channel<DcLibraryMessage>,
    ) {
        private val pinsMutex = Mutex()
        private var lastSentPins: SyncedPins? = null
        private var awaitingPlays = false
        private var playsChanged = false
        private var attempts = 0

        @OptIn(FlowPreview::class)
        suspend fun run() {
            coroutineScope {
                launch {
                    database
                        .speedDialDao()
                        .pinChanges()
                        .distinctUntilChanged()
                        .debounce(PIN_DEBOUNCE_MS.milliseconds)
                        .collect { sendPins(database.syncedPins(sinceMs)) }
                }
                launch {
                    database
                        .dao()
                        .lastDevicePlayId()
                        .distinctUntilChanged()
                        .drop(1)
                        .debounce(PLAY_DEBOUNCE_MS.milliseconds)
                        .collect { send(deviceId, DcLibraryMessage.PlaysChanged) }
                }
                if (sharesRemotePlays) {
                    launch {
                        database
                            .dao()
                            .remotePlayChanges()
                            .distinctUntilChanged()
                            .debounce(PLAY_DEBOUNCE_MS.milliseconds)
                            .collect {
                                database.remotePlayPages(sinceMs, youTubeAccountKey()).forEach { send(deviceId, it) }
                            }
                    }
                }
                requestPlays()
                receiveMessages()
            }
        }

        private suspend fun receiveMessages() {
            while (true) {
                val message =
                    if (awaitingPlays) {
                        withTimeoutOrNull(REPLY_TIMEOUT_MS.milliseconds) { incoming.receive() }
                    } else {
                        incoming.receive()
                    }
                if (message != null) {
                    handle(message)
                } else {
                    check(++attempts < MAX_ATTEMPTS) { "No reply from the paired device" }
                    requestPlays()
                }
            }
        }

        private suspend fun handle(message: DcLibraryMessage) {
            when (message) {
                is DcLibraryMessage.Pins -> {
                    val merged = database.applySyncedPins(message.state, sinceMs)
                    if (!merged.sameAs(message.state)) sendPins(merged)
                }

                is DcLibraryMessage.PlaysRequest -> {
                    send(deviceId, database.playsAfter(message, sinceMs))
                }

                is DcLibraryMessage.Plays -> {
                    if (!awaitingPlays) return
                    database.importDevicePlays(deviceId, message)
                    attempts = 0
                    awaitingPlays = false
                    if (message.more || playsChanged) {
                        playsChanged = false
                        requestPlays()
                    } else {
                        _status.update { it + (deviceId to DeviceConnectSyncStatus.SYNCED) }
                    }
                }

                is DcLibraryMessage.RemotePlays -> {
                    database.mergeRemotePlays(message, sinceMs, youTubeAccountKey())
                }

                is DcLibraryMessage.PlaysChanged -> {
                    if (awaitingPlays) playsChanged = true else requestPlays()
                }
            }
        }

        private suspend fun requestPlays() {
            awaitingPlays = true
            send(deviceId, database.playCursor(deviceId))
        }

        // Never repeats a state, so two devices that filter pins differently cannot keep answering each other.
        private suspend fun sendPins(state: SyncedPins) {
            pinsMutex.withLock {
                if (lastSentPins?.sameAs(state) != true && send(deviceId, DcLibraryMessage.Pins(state))) lastSentPins = state
            }
        }
    }

    private companion object {
        const val TAG = "DeviceConnectSync"
        const val INCOMING_CAPACITY = 64
        const val PIN_DEBOUNCE_MS = 300L
        const val PLAY_DEBOUNCE_MS = 1_000L
        const val REPLY_TIMEOUT_MS = 30_000L
        const val MAX_ATTEMPTS = 3
    }
}
