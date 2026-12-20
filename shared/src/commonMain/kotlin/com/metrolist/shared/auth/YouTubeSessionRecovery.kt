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

/**
 * WAV0: Google rotates its session cookies, so the copy saved at login stops working while the sign-in itself is
 * still valid. A rejected session is renewed here before the user is asked to sign in again.
 */
object YouTubeSessionRecovery {
    /** Set by the platform that keeps a web sign-in; returns a renewed cookie header or null. */
    @Volatile
    var refreshWebCookies: (suspend () -> String?)? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = ReentrantLock()
    private var running = false
    private var noticeRequested = false
    private var lastRenewal: TimeMark? = null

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
        val refresh = refreshWebCookies ?: return false
        val cookie = rejected.cookie
        if (innerTube !== GlobalInnerTube.instance || cookie.isNullOrBlank() || Settings.shared.innerTubeCookie != cookie) return false
        lock.withLock {
            if (running) {
                noticeRequested = noticeRequested || publishNotice
                return true
            }
            // A session rejected again right after its renewal is not a stale cookie.
            if (lastRenewal?.let { it.elapsedNow() < renewalInterval } == true) return false
            running = true
            noticeRequested = publishNotice
        }
        scope.launch {
            val renewed =
                try {
                    AuthManager().renewSession(cookie, refresh)
                } catch (error: Exception) {
                    // Includes a session change during the check; this scope itself is never cancelled.
                    YtLogger.e("YouTubeAuth", "Session renewal failed type=${error::class.simpleName}")
                    false
                }
            val notify =
                lock.withLock {
                    running = false
                    if (renewed) lastRenewal = TimeSource.Monotonic.markNow()
                    noticeRequested
                }
            YtLogger.w("YouTubeAuth", "Session renewal finished renewed=$renewed")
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
