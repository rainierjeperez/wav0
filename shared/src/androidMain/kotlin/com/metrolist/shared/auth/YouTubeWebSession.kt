package com.metrolist.shared.auth

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.metrolist.shared.youtube.playback.AndroidContextProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** WAV0: renews the YouTube cookies with the Google sign-in the login WebView left on this device. */
object YouTubeWebSession {
    private const val YOUTUBE_MUSIC_URL = "https://music.youtube.com"
    private const val SIGN_IN_URL = "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"

    /** Returns the renewed cookie header, or null when Google asks for the password again or the page cannot load. */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun refreshCookies(): String? =
        withContext(Dispatchers.Main.immediate) {
            val cookies = CookieManager.getInstance()
            // Without a web sign-in (token login) Google would only show its login form.
            if (!hasSupportedYouTubeAuthCookie(cookies.getCookie(YOUTUBE_MUSIC_URL).orEmpty())) return@withContext null
            val view = WebView(AndroidContextProvider.applicationContext)
            try {
                val signedIn = CompletableDeferred<Boolean>()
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
                        override fun onPageFinished(
                            view: WebView,
                            url: String?,
                        ) {
                            if (url != null && Uri.parse(url).host == "music.youtube.com") signedIn.complete(true)
                        }

                        override fun onReceivedError(
                            view: WebView,
                            request: WebResourceRequest,
                            error: WebResourceError,
                        ) {
                            if (request.isForMainFrame) signedIn.complete(false)
                        }

                        override fun onRenderProcessGone(
                            view: WebView,
                            detail: RenderProcessGoneDetail,
                        ): Boolean {
                            signedIn.complete(false)
                            return true
                        }
                    }
                view.loadUrl(SIGN_IN_URL)
                if (withTimeoutOrNull(20.seconds) { signedIn.await() } != true) return@withContext null
                // The page rotates the short-lived Google cookies from its own scripts after loading.
                delay(2.seconds)
                cookies.flush()
                cookies.getCookie(YOUTUBE_MUSIC_URL)
            } finally {
                withContext(NonCancellable) {
                    view.stopLoading()
                    view.destroy()
                }
            }
        }
}
