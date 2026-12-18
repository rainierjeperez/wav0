package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.QUEUE_SOURCE_ADDED_MANUALLY
import com.metrolist.shared.playback.isRecommendationGeneratedQueueSource

internal fun enqueueSongs(
    queue: MusicQueue,
    songs: List<SongItem>,
    playNext: Boolean,
) {
    val prepared =
        songs.map { song ->
            if (playNext && song.queueSourceTitle.isRecommendationGeneratedQueueSource()) {
                song.copy(queueSourceTitle = QUEUE_SOURCE_ADDED_MANUALLY)
            } else if (!playNext && !song.queueSourceTitle.isRecommendationGeneratedQueueSource()) {
                song.copy(queueSourceTitle = song.queueSourceTitle ?: QUEUE_SOURCE_ADDED_MANUALLY)
            } else {
                song
            }
        }
    if (playNext) {
        queue.playNext(prepared)
    } else {
        val (recommended, manual) = prepared.partition { it.queueSourceTitle.isRecommendationGeneratedQueueSource() }
        val insertIndex =
            queue.items.value.indices.firstOrNull {
                it > queue.currentIndex.value &&
                    queue.items.value[it]
                        .queueSourceTitle
                        .isRecommendationGeneratedQueueSource()
            }
        queue.addToQueue(manual, insertIndex = insertIndex)
        queue.addToQueue(recommended)
    }
}
