package com.metrolist.android.onboarding

internal fun shouldApplyTvContinuePlaybackDefault(
    hasLegacyInstallation: Boolean,
    onboardingComplete: Boolean,
    migrationApplied: Boolean,
): Boolean = false
