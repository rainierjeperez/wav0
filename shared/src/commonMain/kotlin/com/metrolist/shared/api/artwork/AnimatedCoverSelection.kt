package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.AnimatedCoverResolution
import io.ktor.http.Url

enum class CanvasArtworkState {
    NOT_REQUESTED,
    LOADING,
    UNAVAILABLE,
    AVAILABLE,
}

/** WAV0: the app picks the source itself, Spotify Canvas first, then the Apple Music animated cover. */
enum class CanvasContentSource {
    SPOTIFY_CANVAS,
    APPLE_MUSIC,
}

fun CanvasContentSource.isEnabled(
    canvasEnabled: Boolean,
    animatedCoversEnabled: Boolean,
): Boolean = if (this == CanvasContentSource.APPLE_MUSIC) animatedCoversEnabled else canvasEnabled

fun animatedCoverCacheQuality(
    resolution: AnimatedCoverResolution,
    tall: Boolean,
): String = if (tall) "$resolution:tall" else resolution.toString()

fun selectAnimatedCoverUrl(
    canvasUrl: String?,
    animatedCoverUrl: String?,
    canvasState: CanvasArtworkState,
    canvasEnabled: Boolean,
    animatedCoversEnabled: Boolean,
    failedUrls: Set<String> = emptySet(),
    pendingSources: Set<CanvasContentSource> = emptySet(),
): String? {
    for (source in CanvasContentSource.entries) {
        if (!source.isEnabled(canvasEnabled, animatedCoversEnabled)) continue
        val url =
            when (source) {
                CanvasContentSource.SPOTIFY_CANVAS -> canvasUrl.takeIf { canvasState == CanvasArtworkState.AVAILABLE }
                CanvasContentSource.APPLE_MUSIC -> animatedCoverUrl
            }
        url?.takeUnless { it in failedUrls }?.let { return it }
        if (source in pendingSources) return null
    }
    return null
}

fun isHlsArtworkUrl(url: String): Boolean = runCatching { Url(url).encodedPath.endsWith(".m3u8", ignoreCase = true) }.getOrDefault(false)

fun animatedArtworkSource(
    url: String,
    spotifyUrl: String?,
): CanvasContentSource =
    when (url) {
        spotifyUrl -> CanvasContentSource.SPOTIFY_CANVAS
        else -> CanvasContentSource.APPLE_MUSIC
    }
