package com.metrolist.shared.api.lastfm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LastFmGalleryTest {
    private val own = "a".repeat(32)
    private val other = "b".repeat(32)

    private fun image(hash: String) = """<img src="https://lastfm.freetls.fastly.net/i/u/avatar170s/$hash" alt="">"""

    private fun galleryItem(
        slug: String,
        hash: String,
    ) = """<li class="image-list-item-wrapper"><a class="image-list-item" href="/music/$slug/+images/$hash">${image(hash)}</a></li>"""

    @Test
    fun emptyGalleryIgnoresSimilarArtists() {
        val html = """<ul class="image-list"></ul><div class="similar"><a href="/music/Lila+Naay">${image(other)}</a></div>"""

        assertTrue(LastFM.extractGalleryPhotos(html, "Jezzy El Chef").isEmpty())
    }

    @Test
    fun keepsOnlyTheArtistsOwnPhotos() {
        val html = galleryItem("Jezzy+El+Chef", own) + galleryItem("Lila+Naay", other)
        val photos = LastFM.extractGalleryPhotos(html, "Jezzy el chef")

        assertEquals(1, photos.size)
        assertTrue(own in photos.single())
    }

    @Test
    fun acceptsTheSpellingLastFmRedirectsTo() {
        val html = """<link rel="canonical" href="https://www.last.fm/music/Beyonc%C3%A9/+images">""" + galleryItem("Beyonc%C3%A9", own)

        assertEquals(1, LastFM.extractGalleryPhotos(html, "Beyonce").size)
    }
}
