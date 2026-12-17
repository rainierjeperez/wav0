package com.metrolist.android.ui

import android.view.ViewConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.ViewConfigurationCompat
import com.metrolist.shared.ui.utils.MouseScrollFactors

@Composable
internal fun rememberMouseScrollFactors(): MouseScrollFactors {
    val context = LocalContext.current
    return remember(context) {
        val configuration = ViewConfiguration.get(context)
        MouseScrollFactors(
            ViewConfigurationCompat.getScaledHorizontalScrollFactor(configuration, context),
            ViewConfigurationCompat.getScaledVerticalScrollFactor(configuration, context),
        )
    }
}
