package com.metrolist.shared.viewmodels

import androidx.compose.runtime.Immutable
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Album
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.entities.toPlaylistItem
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.canonicalHomeItemId
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

private const val HOME_LIBRARY_SHELF_ITEMS = 30

/** What Home's record shelves take from the listener's own library instead of the YouTube Music feed. */
@Immutable
data class HomeLibraryShelves(
    val playlists: List<PlaylistItem> = emptyList(),
    val downloads: List<SongItem> = emptyList(),
    val albums: List<AlbumItem> = emptyList(),
    val mostPlayed: List<SongItem> = emptyList(),
)

internal fun homeLibraryShelves(database: MusicDatabase): Flow<HomeLibraryShelves> {
    val dao = database.dao()
    return combine(
        dao.playlistsByUpdatedDateAsc(),
        dao.downloadedSongsByCreateDateAsc(),
        dao.albumsLikedByCreateDateAsc(),
        dao.mostPlayedSongs(fromTimeStamp = 0, limit = HOME_LIBRARY_SHELF_ITEMS),
    ) { playlists, downloads, albums, mostPlayed ->
        val blocked = BlockedContent.snapshot()
        val newestDownloads = downloads.takeLast(HOME_LIBRARY_SHELF_ITEMS).asReversed()
        HomeLibraryShelves(
            playlists = playlists.asReversed().ownPlaylists(),
            downloads = BlockedContent.filterSongs(newestDownloads.map { it.toSongItem() }, blocked),
            albums = albums.takeLast(HOME_LIBRARY_SHELF_ITEMS).asReversed().map(Album::toShelfItem),
            mostPlayed = BlockedContent.filterSongs(mostPlayed.map { it.toSongItem() }, blocked),
        )
    }
}

/** Saved playlists belong to the account they were synced from, so another account's are left out. */
private fun List<Playlist>.ownPlaylists(): List<PlaylistItem> {
    val settings = Settings.shared
    val account = libraryAccountKey(settings.dataSyncId, settings.accountEmail, settings.innerTubeAuthUser)
    val isCurrentAccount = settings.lastLibraryRefreshAccount == account
    return filter { it.playlist.isLocal || isCurrentAccount }
        .map { it.playlist.toPlaylistItem(it.songCount) }
        .filterNot { canonicalHomeItemId(it) in setOf("LM", "SE") }
        .distinctBy(::canonicalHomeItemId)
        .take(HOME_LIBRARY_SHELF_ITEMS)
}

private fun Album.toShelfItem() =
    AlbumItem(
        id = album.id,
        title = album.title,
        thumbnail = album.thumbnailUrl,
        artists = artists.map { ArtistTiny(it.id.takeUnless { _ -> it.isLocal }, it.name, it.thumbnailUrl) },
        year = album.year?.toString(),
        playlistId = album.playlistId,
        isExplicit = album.explicit,
    )
