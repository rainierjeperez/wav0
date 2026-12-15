/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import com.metrolist.shared.ui.theme.MetrolistTypography

/** WAV0 uses IBM Plex Sans everywhere; the shared typography already applies it. */
@Composable
fun getAppTypography(): Typography = MetrolistTypography()
