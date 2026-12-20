package com.metrolist.shared.auth

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.atomicfu.locks.ReentrantLock
import kotlinx.atomicfu.locks.withLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** The Google sign-in a platform keeps outside the app's own credentials. */
interface YouTubeWebSignInSource {
    /** The cookie header as it is now, or null when nobody is signed in there. */
    suspend fun storedCookie(): String?

    /** Opens YouTube Music in the background, which renews the cookies. */
    suspend fun signIn(): YouTubeWebSignInResult
}

sealed interface YouTubeWebSignInResult {
    data class SignedIn(
        val cookie: String,
        val visitorData: String,
        val dataSyncId: String,
        val authUser: String,
    ) : YouTubeWebSignInResult

    data class Failed(
        val reason: String,
    ) : YouTubeWebSignInResult
}

/**
 * WAV0: Google rotates its session cookies, so the copy saved at login stops working while the sign-in itself is
 * still valid. A rejected session is renewed here before the user is asked to sign in again.
 */
object YouTubeSessionRecovery {
    /** Set by the platform that keeps a web sign-in. */
    @Volatile
    var source: YouTubeWebSignInSource? = null

    /** Why the last renewal failed, shown with the notice so a report names the cause. */
    @Volatile
    var failureReason: String? = null
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = ReentrantLock()
    private var running = false
    private var noticeRequested = false
    private var lastRenewal: TimeMark? = null
    private var lastRenewalOpenedPage = false

    /**
     * Returns true when a renewal owns the rejected session. [onFailed] then runs if it cannot be renewed, with
     * whether any rejected request wanted the user to be told.
     */
    internal fun recover(
        innerTube: InnerTube,
        rejected: InnerTube.SessionSnapshot,
        publishNotice: Boolean,
        onFailed: (InnerTube.SessionSnapshot, Boolean) -> Unit,
    ): Boolean {
        val webSignIn = source ?: return false
        val cookie = rejected.cookie
        if (innerTube !== GlobalInnerTube.instance || cookie.isNullOrBlank() || Settings.shared.innerTubeCookie != cookie) return false
        val openPage =
            lock.withLock {
                if (running) {
                    noticeRequested = noticeRequested || publishNotice
                    return true
                }
                // The copied cookies can be stale too, so a second rejection opens the page. A third is not a stale cookie.
                val rejectedAgain = lastRenewal?.let { it.elapsedNow() < renewalInterval } == true
                if (rejectedAgain && lastRenewalOpenedPage) {
                    failureReason = "rejected-again"
                    return false
                }
                running = true
                noticeRequested = publishNotice
                rejectedAgain
            }
        scope.launch {
            var openedPage = openPage
            val failure =
                try {
                    AuthManager().renewSession(cookie, webSignIn, openPage) { openedPage = true }
                } catch (error: Exception) {
                    // Includes a session change during the check; this scope itself is never cancelled.
                    YtLogger.e("YouTubeAuth", "Session renewal failed type=${error::class.simpleName}")
                    error::class.simpleName ?: "error"
                }
            val renewed = failure == null
            failureReason = failure
            val notify =
                lock.withLock {
                    running = false
                    if (renewed) {
                        lastRenewal = TimeSource.Monotonic.markNow()
                        lastRenewalOpenedPage = openedPage
                    }
                    noticeRequested
                }
            YtLogger.w("YouTubeAuth", "Session renewal finished failure=$failure")
            if (renewed) {
                AuthManager().refreshAccountAfterRenewal()
            } else {
                // Visitor or brand data may have been published meanwhile; a different cookie means a new sign-in.
                innerTube.sessionSnapshot().takeIf { it.cookie == cookie }?.let { onFailed(it, notify) }
            }
        }
        return true
    }

    private val renewalInterval = 5.minutes
}
