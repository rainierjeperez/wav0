package com.metrolist.shared.viewmodels

import androidx.compose.runtime.Immutable
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Album
import com.metrolist.shared.db.entities.Artist
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

private const val HOME_LIBRARY_SHELF_ITEMS = 30

/** What Home's record shelves take from the listener's own library instead of the YouTube Music feed. */
@Immutable
data class HomeLibraryShelves(
    val artists: List<ArtistItem> = emptyList(),
    val downloads: List<SongItem> = emptyList(),
    val albums: List<AlbumItem> = emptyList(),
    val mostPlayed: List<SongItem> = emptyList(),
)

internal fun homeLibraryShelves(database: MusicDatabase): Flow<HomeLibraryShelves> {
    val dao = database.dao()
    return combine(
        dao.artistsByPlayTimeAsc(),
        dao.downloadedSongsByCreateDateAsc(),
        dao.albumsLikedByCreateDateAsc(),
        dao.mostPlayedSongs(fromTimeStamp = 0, limit = HOME_LIBRARY_SHELF_ITEMS),
    ) { artists, downloads, albums, mostPlayed ->
        val blocked = BlockedContent.snapshot()
        val mostHeard =
            artists
                .asReversed()
                .filterNot { it.artist.isLocal || it.artist.isPodcastChannel || it.artist.thumbnailUrl.isNullOrBlank() }
                .take(HOME_LIBRARY_SHELF_ITEMS)
        val newestDownloads = downloads.takeLast(HOME_LIBRARY_SHELF_ITEMS).asReversed()
        HomeLibraryShelves(
            artists = BlockedContent.filterItems(mostHeard.map(Artist::toShelfItem)).filterIsInstance<ArtistItem>(),
            downloads = BlockedContent.filterSongs(newestDownloads.map { it.toSongItem() }, blocked),
            albums = albums.takeLast(HOME_LIBRARY_SHELF_ITEMS).asReversed().map(Album::toShelfItem),
            mostPlayed = BlockedContent.filterSongs(mostPlayed.map { it.toSongItem() }, blocked),
        )
    }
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

private fun Artist.toShelfItem() = ArtistItem(id = artist.id, title = artist.name, thumbnail = artist.thumbnailUrl)
