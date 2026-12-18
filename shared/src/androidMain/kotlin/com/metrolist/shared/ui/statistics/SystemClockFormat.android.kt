package com.metrolist.shared.ui.statistics

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun systemUses24HourClock(): Boolean = DateFormat.is24HourFormat(LocalContext.current)
