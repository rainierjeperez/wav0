package com.metrolist.shared.model

import com.metrolist.shared.settings.ArtistNameAliases
import com.metrolist.shared.utils.normalizeForSearch

enum class CollectionSort {
    NEWEST,
    OLDEST,
    TITLE,
    ARTIST,
    SIZE,
    LAST_USED,
    MOST_PLAYED,
    MANUAL,
    DURATION,
}

data class CollectionMeta(
    val timestamp: Long,
    val fileSize: Long,
    val lastAccessed: Long? = null,
    val playCount: Int = 0,
)

fun CollectionSort.allowsReordering(): Boolean = this == CollectionSort.MANUAL

fun CollectionSort.isReordering(
    locked: Boolean,
    editable: Boolean,
): Boolean = !locked && editable && allowsReordering()

fun List<SongItem>.presentCollection(
    query: String,
    sort: CollectionSort,
    direction: SortDirection = sort.defaultDirection,
    artistAliases: Map<String, String> = if (sort == CollectionSort.ARTIST) ArtistNameAliases.aliases else emptyMap(),
    meta: (SongItem) -> CollectionMeta?,
): List<SongItem> {
    val normalized = query.trim().normalizeForSearch()
    val filtered =
        if (normalized.isEmpty()) {
            this
        } else {
            filter { song ->
                song.matchesNormalizedSongQuery(normalized)
            }
        }
    val sorted =
        when (sort) {
            CollectionSort.NEWEST -> {
                filtered.sortedByDescending { meta(it)?.timestamp ?: 0L }
            }

            CollectionSort.OLDEST -> {
                filtered.sortedBy { meta(it)?.timestamp ?: Long.MAX_VALUE }
            }

            CollectionSort.TITLE -> {
                filtered.sortedBy { it.title.lowercase() }
            }

            CollectionSort.ARTIST -> {
                filtered.sortedBy { song ->
                    song.artists
                        .firstOrNull()
                        ?.let { ArtistNameAliases.resolve(artistAliases, it.id, it.name).lowercase() }
                        .orEmpty()
                }
            }

            CollectionSort.DURATION -> {
                return filtered.sortedForPlaylist(PlaylistSongSort.DURATION, direction)
            }

            CollectionSort.SIZE -> {
                filtered.sortedByDescending { meta(it)?.fileSize ?: 0L }
            }

            CollectionSort.MOST_PLAYED -> {
                filtered.sortedByDescending { meta(it)?.playCount ?: 0 }
            }

            CollectionSort.LAST_USED -> {
                filtered.sortedByDescending { meta(it)?.lastAccessed ?: 0L }
            }

            CollectionSort.MANUAL -> {
                filtered
            }
        }
    return if (direction == sort.defaultDirection) sorted else sorted.asReversed()
}

val CollectionSort.defaultDirection: SortDirection
    get() =
        if (this in
            setOf(CollectionSort.TITLE, CollectionSort.ARTIST, CollectionSort.OLDEST, CollectionSort.MANUAL)
        ) {
            SortDirection.ASCENDING
        } else {
            SortDirection.DESCENDING
        }
