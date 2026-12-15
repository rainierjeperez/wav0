package com.metrolist.shared.utils

/**
 * WAV0 never sends crash reports. The Sentry project configured in this codebase belongs to
 * upstream Metrolist, so reporting stays off until WAV0 has its own project.
 */
@Suppress("UNUSED_PARAMETER")
fun isCrashReportingAvailable(appVersion: String = ""): Boolean = false
