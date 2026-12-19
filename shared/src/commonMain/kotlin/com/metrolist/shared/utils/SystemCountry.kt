package com.metrolist.shared.utils

internal expect fun systemCountryCode(): String

/** The ISO country of the device's time zone, or blank when the platform cannot tell. */
internal expect fun timeZoneCountryCode(): String
