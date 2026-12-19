package com.metrolist.shared.utils

import android.icu.util.TimeZone

internal actual fun timeZoneCountryCode(): String =
    try {
        // Zones without a country, such as UTC, report "001".
        TimeZone.getRegion(TimeZone.getDefault().id).takeIf { it.length == 2 }.orEmpty()
    } catch (_: IllegalArgumentException) {
        ""
    }
