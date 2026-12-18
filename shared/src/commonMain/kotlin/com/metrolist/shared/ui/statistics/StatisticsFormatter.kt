package com.metrolist.shared.ui.statistics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.ui.theme.currentAppLocaleList
import kotlinx.datetime.LocalDate

internal expect class StatisticsFormatter(
    languageTag: String? = null,
    use24Hour: Boolean = true,
) {
    /** WAV0: follows the phone's 12/24-hour setting, not the app language. */
    val use24Hour: Boolean

    fun number(value: Long): String

    fun date(value: LocalDate): String

    fun weekday(value: LocalDate): String

    fun month(value: LocalDate): String

    fun hour(value: Int): String
}

@Composable
internal fun rememberStatisticsFormatter(): StatisticsFormatter {
    val language = Settings.shared.appLanguage
    val languageTag =
        if (language.isBlank() || language.equals(GlobalYouTube.SYSTEM, ignoreCase = true)) {
            null
        } else {
            currentAppLocaleList()[0].toLanguageTag()
        }
    val use24Hour = systemUses24HourClock()
    return remember(LocalLocale.current, languageTag, use24Hour) { StatisticsFormatter(languageTag, use24Hour) }
}

/** WAV0: the phone's own 12/24-hour clock setting. */
@Composable
internal expect fun systemUses24HourClock(): Boolean

/** A short hour for the chart axis: 0–23 on a 24-hour phone, 1–12 on a 12-hour one. */
internal fun StatisticsFormatter.axisHour(hour: Int): String =
    if (use24Hour) number(hour.toLong()) else number(((hour + 11) % 12 + 1).toLong())
