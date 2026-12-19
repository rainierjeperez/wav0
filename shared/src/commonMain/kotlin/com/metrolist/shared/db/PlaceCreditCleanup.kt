package com.metrolist.shared.db

import com.metrolist.shared.api.isPlaceCreditName
import com.metrolist.shared.settings.Settings

/**
 * WAV0: removes country credits (such as "Republica Dominicana") saved on songs before the YouTube
 * reader started dropping them. Only secondary credits are touched, so every song keeps its main
 * artist. Runs once.
 */
suspend fun cleanUpSavedPlaceCredits(database: MusicDatabase) {
    if (Settings.shared.placeCreditsCleaned) return
    val dao = database.dao()
    dao
        .secondaryArtistCredits()
        .filter { isPlaceCreditName(it.name) }
        .forEach { dao.removeSongArtist(it.songId, it.artistId) }
    Settings.shared.placeCreditsCleaned = true
}
