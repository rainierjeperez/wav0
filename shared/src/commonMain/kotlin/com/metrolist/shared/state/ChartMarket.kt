package com.metrolist.shared.state

import com.metrolist.shared.BuildConfig
import com.metrolist.shared.deviceconnect.AccountIdentity
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.systemCountryCode
import com.metrolist.shared.utils.timeZoneCountryCode

/**
 * WAV0: the country whose charts Search shows. It never comes from the app or content language: an English phone
 * in the Dominican Republic still gets the Dominican charts. The content country setting wins, then the country of
 * the device's time zone, then the system region.
 */
object ChartMarket {
    fun countryCode(): String =
        resolveChartMarket(
            contentCountry = Settings.shared.contentCountry,
            timeZoneCountry = timeZoneCountryCode(),
            systemCountry = systemCountryCode(),
        )

    /** Saved chart data is valid only for the same app version, account, market and content language. */
    fun cacheKey(): String =
        listOf(
            BuildConfig.APP_VERSION,
            AccountIdentity.snapshot().fingerprint,
            countryCode(),
            GlobalYouTube.contentLocale.hl,
        ).joinToString("|")
}

internal fun resolveChartMarket(
    contentCountry: String,
    timeZoneCountry: String,
    systemCountry: String,
): String = listOf(contentCountry, timeZoneCountry, systemCountry).firstOrNull { it in contentCountryCodes }.orEmpty()
