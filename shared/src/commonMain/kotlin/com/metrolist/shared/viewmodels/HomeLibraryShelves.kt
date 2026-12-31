package com.metrolist.shared.viewmodels

import androidx.compose.runtime.Immutable
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Album
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.utils.getCurrentTimeMillis
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

private const val HOME_LIBRARY_SHELF_ITEMS = 30

/** Songs asked for, well above the few Home shows, so blocked ones and ties at the end of the list do not leave gaps. */
private const val HOME_REPEATED_SONGS = 60
private const val MIN_REPEATED_SONGS = 4
private const val REPEAT_WINDOW_MS = 30L * 24 * 60 * 60 * 1000

/** A song next to how many times it was played. */
@Immutable
data class RepeatedSong(
    val song: SongItem,
    val plays: Int,
)

/** What Home's record sections take from the listener's own library instead of the YouTube Music feed. */
@Immutable
data class HomeLibraryShelves(
    val downloads: List<SongItem> = emptyList(),
    val albums: List<AlbumItem> = emptyList(),
    val repeats: List<RepeatedSong> = emptyList(),
    /** Whether [repeats] counts the last 30 days, or everything ever played because those days have too little. */
    val repeatsAreRecent: Boolean = true,
)

internal fun homeLibraryShelves(database: MusicDatabase): Flow<HomeLibraryShelves> {
    val dao = database.dao()
    return combine(
        dao.downloadedSongsByCreateDateAsc(),
        dao.albumsLikedByCreateDateAsc(),
        repeatedSongs(database, getCurrentTimeMillis() - REPEAT_WINDOW_MS),
        repeatedSongs(database, 0L),
    ) { downloads, albums, recentRepeats, allRepeats ->
        val newestDownloads = downloads.takeLast(HOME_LIBRARY_SHELF_ITEMS).asReversed()
        val enoughRecent = recentRepeats.size >= MIN_REPEATED_SONGS
        HomeLibraryShelves(
            downloads = BlockedContent.filterSongs(newestDownloads.map { it.toSongItem() }),
            albums = albums.takeLast(HOME_LIBRARY_SHELF_ITEMS).asReversed().map(Album::toShelfItem),
            repeats = if (enoughRecent) recentRepeats else allRepeats,
            repeatsAreRecent = enoughRecent,
        )
    }
}

private fun repeatedSongs(
    database: MusicDatabase,
    since: Long,
): Flow<List<RepeatedSong>> =
    combine(
        database.dao().mostRepeatedSongs(since, HOME_REPEATED_SONGS),
        database.dao().songPlayCounts(since, HOME_REPEATED_SONGS),
    ) { songs, counts ->
        val plays = counts.associate { it.songId to it.plays }
        BlockedContent
            .filterSongs(songs.map { it.toSongItem() })
            .filterNot { it.isPodcast }
            .mapNotNull { song -> plays[song.id]?.let { RepeatedSong(song, it) } }
            .sortedByDescending(RepeatedSong::plays)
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
