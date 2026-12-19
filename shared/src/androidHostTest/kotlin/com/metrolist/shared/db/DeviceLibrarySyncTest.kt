package com.metrolist.shared.db

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.metrolist.shared.db.entities.SpeedDialItem
import com.metrolist.shared.deviceconnect.DcJson
import com.metrolist.shared.deviceconnect.DcLibraryMessage
import com.metrolist.shared.deviceconnect.DeviceConnectLibrarySync
import com.metrolist.shared.deviceconnect.DeviceConnectSyncStatus
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class DeviceLibrarySyncTest {
    private val phone = openDatabase()
    private val tablet = openDatabase()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @After
    fun close() {
        scope.cancel()
        phone.close()
        tablet.close()
    }

    private fun openDatabase(): MusicDatabase =
        Room
            .inMemoryDatabaseBuilder<MusicDatabase>(RuntimeEnvironment.getApplication())
            .setDriver(AndroidSQLiteDriver())
            .build()

    private fun song(id: String) = SongItem(id = id, title = "Song $id", thumbnail = null, artists = listOf(ArtistTiny("artist", "Artist")), album = null)

    private fun pin(id: String) = SpeedDialItem(id = id, title = id, type = "ALBUM", createDate = 1L)

    private suspend fun MusicDatabase.pinIds() = speedDialDao().getAllOnce().map { it.id }

    private suspend fun MusicDatabase.playCount() = dao().eventCount().first()

    private suspend fun connect(connectionId: String): Pair<DeviceConnectLibrarySync, DeviceConnectLibrarySync> {
        lateinit var phoneSync: DeviceConnectLibrarySync
        lateinit var tabletSync: DeviceConnectLibrarySync

        // Every message crosses the wire format.
        fun copy(message: DcLibraryMessage) = DcJson.decodeFromString<DcLibraryMessage>(DcJson.encodeToString(message))
        phoneSync = DeviceConnectLibrarySync(scope, { phone }) { _, message -> tabletSync.onMessage("phone", copy(message)) }
        tabletSync = DeviceConnectLibrarySync(scope, { tablet }) { _, message -> phoneSync.onMessage("tablet", copy(message)) }
        phoneSync.onPeerConnected("tablet", connectionId, "account")
        tabletSync.onPeerConnected("phone", connectionId, "account")
        return phoneSync to tabletSync
    }

    private suspend fun waitUntil(condition: suspend () -> Boolean) = withTimeout(20_000) { while (!condition()) delay(50) }

    @Test
    fun connectedDevicesKeepTheirDataAndConverge() =
        runBlocking<Unit> {
            repeat(150) { phone.recordHistoryPlay(song("shared"), 1_000_000L + it, playTimeMs = 30_000) }
            tablet.recordHistoryPlay(song("shared"), 1_000_000L, playTimeMs = 30_000)
            tablet.recordHistoryPlay(song("tablet"), 2_000_000L, playTimeMs = 60_000)
            phone.speedDialDao().pin(pin("a"))
            phone.speedDialDao().pin(pin("b"))
            phone.speedDialDao().pin(pin("LPlocal123").copy(type = "LOCAL_PLAYLIST"))
            tablet.speedDialDao().pin(pin("c"))

            val (phoneSync, tabletSync) = connect("first")
            waitUntil {
                phone.playCount() == 151 && tablet.playCount() == 151 &&
                    phone.pinIds().filter { it.length == 1 } == tablet.pinIds() && tablet.pinIds().size == 3
            }
            assertEquals(4, phone.pinIds().size)
            waitUntil { phoneSync.status.value["tablet"] == DeviceConnectSyncStatus.SYNCED }
            waitUntil { tabletSync.status.value["phone"] == DeviceConnectSyncStatus.SYNCED }
            assertEquals(
                150 * 30_000L,
                tablet
                    .dao()
                    .getSongById("shared")
                    ?.song
                    ?.totalPlayTime,
            )

            tablet.speedDialDao().unpin("a")
            tablet.speedDialDao().moveEarlier(tablet.pinIds().last())
            phone.recordHistoryPlay(song("later"), 3_000_000L, playTimeMs = 1_000)
            waitUntil {
                tablet.playCount() == 152 && "a" !in phone.pinIds() && phone.pinIds().filter { it.length == 1 } == tablet.pinIds()
            }
        }

    @Test
    fun deletedPlaysDoNotComeBackAndAnotherAccountDoesNotMix() =
        runBlocking<Unit> {
            phone.recordHistoryPlay(song("one"), 1_000_000L, playTimeMs = 30_000)
            phone.recordHistoryPlay(song("two"), 2_000_000L, playTimeMs = 30_000)
            assertEquals(0L, phone.deviceSyncStart("account"))
            val page = phone.playsAfter(DcLibraryMessage.PlaysRequest(), 0L)
            tablet.importDevicePlays("phone", page)
            assertEquals(2, tablet.playCount())

            tablet.deleteHistoryEntries(setOf(tablet.history().first { it.songId == "one" }.id))
            tablet.importDevicePlays("phone", page)
            assertEquals(listOf("two"), tablet.history().map { it.songId })
            assertEquals(emptyList(), tablet.playsAfter(DcLibraryMessage.PlaysRequest(), 0L).plays)

            assertEquals(emptyList(), phone.playsAfter(tablet.playCursor("phone"), 0L).plays)
            // A cursor from another copy of the database starts over.
            assertEquals(2, phone.playsAfter(DcLibraryMessage.PlaysRequest(2L, "other|1"), 0L).plays.size)

            val since = phone.deviceSyncStart("other account")
            assertEquals(emptyList(), phone.playsAfter(DcLibraryMessage.PlaysRequest(), since).plays)
            assertEquals(2, phone.playCount())
        }
}
