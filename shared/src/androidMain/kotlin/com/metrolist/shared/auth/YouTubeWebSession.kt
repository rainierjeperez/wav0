package com.metrolist.shared.auth

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.metrolist.shared.youtube.playback.AndroidContextProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** WAV0: repeats the login screen's sign-in without showing it, using the Google session its WebView left on the device. */
object YouTubeWebSession : YouTubeWebSignInSource {
    private const val YOUTUBE_MUSIC_URL = "https://music.youtube.com"
    private const val SIGN_IN_URL = "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"
    private val pageTimeout = 20.seconds
    private val pollInterval = 400.milliseconds
    private val pageJson = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class PageState(
        val page: String = "",
        val loggedIn: Boolean? = null,
        val visitorData: String? = null,
        val dataSyncId: String? = null,
        val authUser: String? = null,
    )

    override suspend fun storedCookie(): String? =
        withContext(Dispatchers.Main.immediate) {
            CookieManager.getInstance().getCookie(YOUTUBE_MUSIC_URL)?.takeIf(::hasSupportedYouTubeAuthCookie)
        }

    @SuppressLint("SetJavaScriptEnabled")
    override suspend fun signIn(): YouTubeWebSignInResult =
        withContext(Dispatchers.Main.immediate) {
            var rendererGone = false
            val view = WebView(AndroidContextProvider.applicationContext)
            try {
                view.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    mediaPlaybackRequiresUserGesture = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                }
                view.webViewClient =
                    object : WebViewClient() {
                        override fun onRenderProcessGone(
                            view: WebView,
                            detail: RenderProcessGoneDetail,
                        ): Boolean {
                            rendererGone = true
                            return true
                        }
                    }

                suspend fun load(
                    url: String,
                    stopWhenSignedOut: Boolean,
                ): PageState {
                    view.loadUrl(url)
                    val started = TimeSource.Monotonic.markNow()
                    var last = PageState()
                    while (!rendererGone && started.elapsedNow() < pageTimeout) {
                        delay(pollInterval)
                        last = view.readState() ?: continue
                        if (last.loggedIn == true || (stopWhenSignedOut && last.loggedIn == false)) break
                    }
                    return last
                }

                var state = load(YOUTUBE_MUSIC_URL, stopWhenSignedOut = true)
                if (state.loggedIn != true && !rendererGone) state = load(SIGN_IN_URL, stopWhenSignedOut = false)
                if (rendererGone) return@withContext YouTubeWebSignInResult.Failed("renderer")
                if (state.loggedIn != true) return@withContext YouTubeWebSignInResult.Failed("page ${state.page}")
                // Google rotates its short-lived cookies from the page's own scripts shortly after it loads.
                delay(2.seconds)
                val cookies = CookieManager.getInstance()
                cookies.flush()
                val cookie = storedCookie() ?: return@withContext YouTubeWebSignInResult.Failed("cookie")
                YouTubeWebSignInResult.SignedIn(
                    cookie = cookie,
                    visitorData = state.visitorData.orEmpty(),
                    dataSyncId = state.dataSyncId.orEmpty(),
                    authUser = state.authUser.orEmpty(),
                )
            } finally {
                withContext(NonCancellable) {
                    view.stopLoading()
                    view.destroy()
                }
            }
        }

    // Only the host and path are reported, never the query, which can carry account details.
    private suspend fun WebView.readState(): PageState? {
        val result =
            suspendCancellableCoroutine { continuation ->
                evaluateJavascript(
                    """
                    (() => {
                        const page = location.hostname + location.pathname;
                        const config = location.origin === 'https://music.youtube.com' && window.yt && window.yt.config_;
                        if (!config || config.LOGGED_IN === undefined) return JSON.stringify({ page });
                        const text = (value) => value === undefined || value === null ? null : String(value);
                        return JSON.stringify({
                            page,
                            loggedIn: !!config.LOGGED_IN,
                            visitorData: text(config.VISITOR_DATA),
                            dataSyncId: text(config.DATASYNC_ID),
                            authUser: text(config.SESSION_INDEX),
                        });
                    })()
                    """.trimIndent(),
                ) { value -> if (continuation.isActive) continuation.resume(value) }
            }
        return runCatching { pageJson.decodeFromString<PageState>(pageJson.decodeFromString<String>(result)) }.getOrNull()
    }
}
