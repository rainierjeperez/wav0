/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.settings.AndroidRefreshRateMode
import com.metrolist.shared.settings.AnimatedCoverResolution
import com.metrolist.shared.settings.DensityScale
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemeMode
import com.metrolist.shared.settings.normalizeDefaultOpenTab
import com.metrolist.shared.settings.updateDefaultOpenTab
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun SettingsUiRegistryBuilder.registerAppearanceSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val themeChoices =
        listOf(
            SettingsChoice(
                ThemeMode.AUTO.name,
                stringResource(Res.string.audio_quality_auto),
                preview = { ThemeModePreview(ThemeMode.AUTO) },
            ),
            SettingsChoice(
                ThemeMode.LIGHT.name,
                stringResource(Res.string.theme_mode_light),
                preview = { ThemeModePreview(ThemeMode.LIGHT) },
            ),
            SettingsChoice(
                ThemeMode.DARK.name,
                stringResource(Res.string.theme_mode_dark),
                preview = { ThemeModePreview(ThemeMode.DARK) },
            ),
            SettingsChoice(
                ThemeMode.PURE_BLACK.name,
                stringResource(Res.string.pure_black),
                preview = { ThemeModePreview(ThemeMode.PURE_BLACK) },
            ),
        )
    val selectedThemeMode = settings.themeMode
    page(
        id = SettingsPageId.APPEARANCE,
        title = stringResource(Res.string.appearance_title),
        icon = MetrolistIcons.Outlined.Palette,
        tone = SettingsTone.ORANGE,
        subtitle = stringResource(Res.string.settings_appearance_overview),
    ) {
        group("theme", stringResource(Res.string.appearance_theme)) {
            choice(
                id = "themeMode",
                title = stringResource(Res.string.theme_mode),
                valueLabel = themeChoices.first { it.id == selectedThemeMode.name }.label,
                choices = themeChoices,
                selectedChoiceId = selectedThemeMode.name,
            ) { id ->
                settings.themeMode = ThemeMode.valueOf(id)
            }
            val appIconChoices = host.hostChoices[SettingsHostChoice.APP_ICON].orEmpty()
            if (appIconChoices.isNotEmpty()) {
                val selectedIconLabel = appIconChoices.firstOrNull { it.id == settings.appIcon }?.label
                val onAppIconClick = host.onAppIconClick
                if (onAppIconClick != null) {
                    action(
                        id = "appIcon",
                        title = stringResource(Res.string.appearance_app_icon),
                        valueLabel = selectedIconLabel,
                        choices = appIconChoices,
                        onClick = onAppIconClick,
                    )
                } else {
                    choice(
                        id = "appIcon",
                        title = stringResource(Res.string.appearance_app_icon),
                        description = stringResource(Res.string.appearance_app_icon_credit),
                        valueLabel = selectedIconLabel,
                        choices = appIconChoices,
                        selectedChoiceId = settings.appIcon,
                    ) { host.onHostChoiceSelected(SettingsHostChoice.APP_ICON, it) }
                }
            }
            // WAV0: the app is always black and white; this colours only the full player with the cover.
            switch(
                id = "playerArtworkColors",
                title = stringResource(Res.string.song_artwork_colors),
                description = stringResource(Res.string.wav0_player_artwork_colors_description),
                checked = settings.playerArtworkColors,
            ) { settings.playerArtworkColors = it }
            if (SettingsPageId.FONTS in host.availablePages) {
                navigation(
                    id = "fonts",
                    title = stringResource(Res.string.fonts),
                    destination = SettingsPageId.FONTS,
                    description = stringResource(Res.string.settings_fonts_overview),
                )
            }
        }
        group("listAppearance", stringResource(Res.string.appearance_misc)) {
            switch(
                id = "multilineSongTitles",
                title = stringResource(Res.string.multiline_song_titles),
                description = stringResource(Res.string.multiline_song_titles_description),
                checked = settings.multilineSongTitles,
            ) { settings.multilineSongTitles = it }
        }
        if (host.platform == SettingsPlatform.ANDROID || host.platform == SettingsPlatform.IOS
        ) {
            val densityChoices =
                DensityScale.entries.map { scale ->
                    SettingsChoice(
                        scale.name,
                        stringResource(
                            when (scale) {
                                DensityScale.MASSIVE -> Res.string.density_massive
                                DensityScale.HUGE -> Res.string.density_huge
                                DensityScale.EXTRA_LARGE -> Res.string.density_extra_large
                                DensityScale.LARGE -> Res.string.density_large
                                DensityScale.SLIGHTLY_LARGE -> Res.string.density_slightly_large
                                DensityScale.NATIVE -> Res.string.density_native
                                DensityScale.SLIGHTLY_COMPACT -> Res.string.density_slightly_compact
                                DensityScale.COMPACT -> Res.string.density_compact
                                DensityScale.VERY_COMPACT -> Res.string.density_very_compact
                                DensityScale.ULTRA_COMPACT -> Res.string.density_ultra_compact
                            },
                        ),
                    )
                }
            val selectedDensity = DensityScale.fromValue(settings.densityScaleFactor)
            group("displayDensity", stringResource(Res.string.display_settings)) {
                if (host.platform == SettingsPlatform.ANDROID) {
                    val refreshRateChoices =
                        listOf(
                            SettingsChoice(AndroidRefreshRateMode.SYSTEM.name, stringResource(Res.string.refresh_rate_system)),
                            SettingsChoice(AndroidRefreshRateMode.MAXIMUM.name, stringResource(Res.string.refresh_rate_maximum)),
                            SettingsChoice(AndroidRefreshRateMode.HZ_90.name, stringResource(Res.string.refresh_rate_90)),
                            SettingsChoice(AndroidRefreshRateMode.HZ_120.name, stringResource(Res.string.refresh_rate_120)),
                            SettingsChoice(AndroidRefreshRateMode.HZ_144.name, stringResource(Res.string.refresh_rate_144)),
                            SettingsChoice(AndroidRefreshRateMode.HZ_165.name, stringResource(Res.string.refresh_rate_165)),
                            SettingsChoice(AndroidRefreshRateMode.HZ_185.name, stringResource(Res.string.refresh_rate_185)),
                        )
                    val selectedRefreshRate = settings.androidRefreshRateMode
                    choice(
                        id = "androidRefreshRate",
                        title = stringResource(Res.string.refresh_rate_title),
                        valueLabel = refreshRateChoices.first { it.id == selectedRefreshRate.name }.label,
                        choices = refreshRateChoices,
                        selectedChoiceId = selectedRefreshRate.name,
                        description = stringResource(Res.string.refresh_rate_description),
                    ) { settings.androidRefreshRateMode = AndroidRefreshRateMode.valueOf(it) }
                }
                choice(
                    id = "densityScaleFactor",
                    title = stringResource(Res.string.display_density),
                    valueLabel = densityChoices.first { it.id == selectedDensity.name }.label,
                    choices = densityChoices,
                    selectedChoiceId = selectedDensity.name,
                    description = stringResource(Res.string.settings_interface_density_summary),
                ) { settings.densityScaleFactor = DensityScale.valueOf(it).value }
                if (host.platform == SettingsPlatform.ANDROID) {
                    switch(
                        id = "enableLandscapeScaling",
                        title = stringResource(Res.string.enable_landscape_scaling),
                        description = stringResource(Res.string.enable_landscape_scaling_desc),
                        checked = settings.enableLandscapeScaling,
                    ) { settings.enableLandscapeScaling = it }
                }
            }
        }
        group("playerAppearance", stringResource(Res.string.appearance_player)) {
            if (SettingsPageId.PLAYER_STYLE in host.availablePages) {
                navigation(
                    id = "playerStyle",
                    title = stringResource(Res.string.appearance_player_style),
                    destination = SettingsPageId.PLAYER_STYLE,
                    description = stringResource(Res.string.appearance_player_style_description),
                )
            }
            if (SettingsPageId.PLAYER_ARTWORK in host.availablePages) {
                navigation(
                    id = "playerArtwork",
                    title = stringResource(Res.string.artwork),
                    destination = SettingsPageId.PLAYER_ARTWORK,
                    description = stringResource(Res.string.settings_artwork_overview),
                )
            }
            switch(
                id = "playVideosInMiniPlayer",
                title = stringResource(Res.string.appearance_play_videos_in_mini_player),
                description = stringResource(Res.string.appearance_play_videos_in_mini_player_desc),
                checked = settings.playVideosInMiniPlayer,
            ) { settings.playVideosInMiniPlayer = it }
        }
        group("tabs", stringResource(Res.string.appearance_navigation_tabs)) {
            switch(
                id = "showHomeTab",
                title = stringResource(Res.string.appearance_show_home_tab),
                checked = settings.showBottomNavHome,
            ) {
                settings.showBottomNavHome = it
                settings.defaultOpenTab =
                    normalizeDefaultOpenTab(settings.defaultOpenTab, it, settings.showBottomNavSearch, settings.showBottomNavLibrary)
            }
            switch(
                id = "showSearchTab",
                title = stringResource(Res.string.appearance_show_search_tab),
                checked = settings.showBottomNavSearch,
            ) {
                settings.showBottomNavSearch = it
                settings.defaultOpenTab =
                    normalizeDefaultOpenTab(settings.defaultOpenTab, settings.showBottomNavHome, it, settings.showBottomNavLibrary)
            }
            switch(
                id = "showLibraryTab",
                title = stringResource(Res.string.appearance_show_library_tab),
                checked = settings.showBottomNavLibrary,
            ) {
                settings.showBottomNavLibrary = it
                settings.defaultOpenTab =
                    normalizeDefaultOpenTab(settings.defaultOpenTab, settings.showBottomNavHome, settings.showBottomNavSearch, it)
            }
            val tabChoices =
                buildList {
                    if (settings.showBottomNavHome) add(SettingsChoice("HOME", stringResource(Res.string.home)))
                    if (settings.showBottomNavSearch) add(SettingsChoice("SEARCH", stringResource(Res.string.search)))
                    if (settings.showBottomNavLibrary) {
                        add(SettingsChoice("LIBRARY", stringResource(Res.string.library)))
                        if (host.platform == SettingsPlatform.ANDROID) {
                            add(SettingsChoice("TRACKS", stringResource(Res.string.tracks)))
                            add(SettingsChoice("FAVORITES", stringResource(Res.string.favorites)))
                        }
                        add(SettingsChoice("DOWNLOADS", stringResource(Res.string.downloads)))
                        add(SettingsChoice("ARTISTS", stringResource(Res.string.artists)))
                        add(SettingsChoice("ALBUMS", stringResource(Res.string.albums)))
                        add(SettingsChoice("PLAYLISTS", stringResource(Res.string.playlists)))
                        if (!settings.hidePodcasts) {
                            add(SettingsChoice("PODCASTS", stringResource(Res.string.podcasts)))
                        }
                    }
                    if (isEmpty()) add(SettingsChoice("MYSTERIOUS", stringResource(Res.string.mysterious_fourth_tab)))
                }
            val normalized =
                normalizeDefaultOpenTab(
                    settings.defaultOpenTab,
                    settings.showBottomNavHome,
                    settings.showBottomNavSearch,
                    settings.showBottomNavLibrary,
                    settings.hidePodcasts,
                )
            choice(
                id = "defaultOpenTab",
                title = stringResource(Res.string.appearance_default_open_tab),
                valueLabel = tabChoices.firstOrNull { it.id == normalized }?.label,
                choices = tabChoices,
                selectedChoiceId = normalized,
                description = stringResource(Res.string.settings_initial_tab_summary),
            ) { settings.updateDefaultOpenTab(it) }
            if (host.platform == SettingsPlatform.ANDROID) {
                switch(
                    id = "voiceSearch",
                    title = stringResource(Res.string.voice_search),
                    description = stringResource(Res.string.voice_search_setting_desc),
                    checked = settings.voiceSearchEnabled,
                ) { settings.voiceSearchEnabled = it }
            }
        }
        group("misc", stringResource(Res.string.appearance_misc)) {
            switch(
                id = "haptics",
                title = stringResource(Res.string.appearance_enable_haptic_feedback),
                description = stringResource(Res.string.appearance_enable_haptic_feedback_description),
                checked = settings.enableHapticFeedback,
            ) { settings.enableHapticFeedback = it }
        }
    }

    if (SettingsPageId.FONTS in host.availablePages && (host.fontPrimaryActions.isNotEmpty() || host.fontDownloadActions.isNotEmpty())) {
        page(
            id = SettingsPageId.FONTS,
            title = stringResource(Res.string.fonts),
            subtitle = stringResource(Res.string.settings_fonts_overview),
            icon = MetrolistIcons.Outlined.Tune,
            tone = SettingsTone.ORANGE,
        ) {
            if (host.fontPrimaryActions.isNotEmpty()) {
                group("fonts", stringResource(Res.string.fonts)) {
                    host.fontPrimaryActions.forEach { item ->
                        action(
                            item.id,
                            item.title,
                            item.description,
                            confirmationMessage = item.confirmationMessage,
                            enabled = item.enabled,
                            onClick = item.onClick,
                        )
                    }
                }
            }
            if (host.fontDownloadActions.isNotEmpty()) {
                group("downloads", stringResource(Res.string.app_font_downloads)) {
                    host.fontDownloadActions.forEach { item ->
                        action(
                            item.id,
                            item.title,
                            item.description,
                            confirmationMessage = item.confirmationMessage,
                            enabled = item.enabled,
                            onClick = item.onClick,
                        )
                    }
                }
            }
        }
    }

    if (SettingsPageId.PLAYER_STYLE in host.availablePages) {
        val thumbnailChoices =
            listOf(
                SettingsChoice(PlayerThumbnailStyle.COMPACT.name, stringResource(Res.string.compact_rounded)),
                SettingsChoice(PlayerThumbnailStyle.FULLSCREEN.name, stringResource(Res.string.full_screen)),
            )
        val selectedThumbnailStyle =
            settings.playerThumbnailStyle.takeIf { style -> thumbnailChoices.any { it.id == style.name } }
                ?: PlayerThumbnailStyle.COMPACT
        val playerBackgroundChoices =
            buildList {
                add(SettingsChoice(PlayerBackgroundStyle.BLURRED_ARTWORK.name, stringResource(Res.string.blurred_artwork)))
                add(SettingsChoice(PlayerBackgroundStyle.SOLID.name, stringResource(Res.string.settings_solid)))
                add(SettingsChoice(PlayerBackgroundStyle.GRADIENT.name, stringResource(Res.string.gradient)))
            }
        val selectedBackground =
            settings.playerBackgroundStyle.takeIf { style -> playerBackgroundChoices.any { it.id == style.name } }
                ?: PlayerBackgroundStyle.SOLID
        page(
            id = SettingsPageId.PLAYER_STYLE,
            title = stringResource(Res.string.appearance_player_style),
            subtitle = stringResource(Res.string.appearance_player_style_description),
            icon = MetrolistIcons.Outlined.Tune,
            tone = SettingsTone.ROSE,
        ) {
            group("layout", stringResource(Res.string.layout)) {
                switch(
                    id = "showPlayerCastButton",
                    title = stringResource(Res.string.show_player_cast_button),
                    checked = settings.showPlayerCastButton,
                    enabled = settings.castEnabled,
                    description = stringResource(Res.string.settings_player_control_summary),
                ) { settings.showPlayerCastButton = it }
                switch(
                    id = "showPlayerVideoButton",
                    title = stringResource(Res.string.show_player_video_button),
                    checked = settings.showPlayerVideoButton,
                    description = stringResource(Res.string.settings_player_control_summary),
                ) { settings.showPlayerVideoButton = it }
                if (host.platform != SettingsPlatform.IOS) videoPlaybackSettings()

                choice(
                    id = "playerThumbnailStyle",
                    title = stringResource(Res.string.player_thumbnail_style),
                    valueLabel = thumbnailChoices.first { it.id == selectedThumbnailStyle.name }.label,
                    choices = thumbnailChoices,
                    selectedChoiceId = selectedThumbnailStyle.name,
                    description = stringResource(Res.string.settings_thumbnail_shape_summary),
                ) { selected ->
                    val style = PlayerThumbnailStyle.valueOf(selected)
                    settings.playerThumbnailStyle = style
                }
                // WAV0: a fullscreen cover is the background, so the choice only opens up with the compact cover.
                // The pick is kept either way and comes back when switching to compact again.
                choice(
                    id = "playerBackground",
                    title = stringResource(Res.string.player_background_style),
                    valueLabel = playerBackgroundChoices.first { it.id == selectedBackground.name }.label,
                    choices = playerBackgroundChoices,
                    selectedChoiceId = selectedBackground.name,
                    enabled = selectedThumbnailStyle != PlayerThumbnailStyle.FULLSCREEN,
                ) { settings.playerBackgroundStyle = PlayerBackgroundStyle.valueOf(it) }
                // The desktop player has its own layout.
                switch(
                    id = "immersivePlayer",
                    title = stringResource(Res.string.immersive_player),
                    description = stringResource(Res.string.immersive_player_description),
                    checked = settings.immersivePlayer,
                ) { settings.immersivePlayer = it }
            }
        }
    }

    if (SettingsPageId.PLAYER_ARTWORK in host.availablePages) {
        val resolutionChoices =
            AnimatedCoverResolution.entries.map { resolution ->
                SettingsChoice(
                    resolution.name,
                    stringResource(
                        when (resolution) {
                            AnimatedCoverResolution.LOW_360 -> Res.string.animated_cover_resolution_low
                            AnimatedCoverResolution.MEDIUM_720 -> Res.string.animated_cover_resolution_medium
                            AnimatedCoverResolution.HIGH_1080 -> Res.string.animated_cover_resolution_high
                            AnimatedCoverResolution.ORIGINAL -> Res.string.animated_cover_resolution_original
                        },
                    ),
                )
            }
        page(
            id = SettingsPageId.PLAYER_ARTWORK,
            title = stringResource(Res.string.artwork),
            subtitle = stringResource(Res.string.settings_artwork_overview),
            icon = MetrolistIcons.Outlined.Palette,
            tone = SettingsTone.ROSE,
        ) {
            val isAndroid = host.platform == SettingsPlatform.ANDROID
            val canvasEnabled = settings.isCanvasEnabled
            group("animatedCovers", stringResource(Res.string.settings_playback)) {
                if (isAndroid) {
                    switch(
                        id = "playerCanvasEnabled",
                        title = stringResource(Res.string.canvas),
                        description = stringResource(Res.string.player_canvas_desc),
                        checked = settings.playerCanvasEnabled,
                    ) { settings.playerCanvasEnabled = it }
                }
                switch(
                    id = "animatedCovers",
                    title = stringResource(Res.string.enable_animated_covers),
                    description = stringResource(Res.string.enable_animated_covers_desc),
                    checked = settings.enableAnimatedCovers,
                ) { settings.enableAnimatedCovers = it }
                switch(
                    id = "disableAnimatedArtworkOnMobileData",
                    title = stringResource(Res.string.disable_animated_artwork_on_mobile_data),
                    description = stringResource(Res.string.disable_animated_artwork_on_mobile_data_desc),
                    checked = settings.disableAnimatedArtworkOnMobileData,
                ) { settings.disableAnimatedArtworkOnMobileData = it }
                choice(
                    id = "animatedCoverResolution",
                    title = stringResource(Res.string.animated_cover_resolution),
                    description = stringResource(Res.string.animated_cover_resolution_desc),
                    valueLabel = resolutionChoices.first { it.id == settings.animatedCoverResolution.name }.label,
                    choices = resolutionChoices,
                    selectedChoiceId = settings.animatedCoverResolution.name,
                    enabled = settings.enableAnimatedCovers,
                ) { settings.animatedCoverResolution = AnimatedCoverResolution.valueOf(it) }
            }
        }
    }
}

@Composable
private fun SettingsGroupRegistryBuilder.videoPlaybackSettings() {
    val settings = Settings.shared
    val musicVideoQualityChoices =
        MusicVideoQuality.entries.map { quality ->
            SettingsChoice(
                quality.name,
                if (quality == MusicVideoQuality.AUTO) {
                    stringResource(Res.string.music_video_quality_auto)
                } else {
                    stringResource(Res.string.music_video_quality_resolution, quality.name.drop(1))
                },
            )
        }
    choice(
        id = "musicVideoQuality",
        title = stringResource(Res.string.music_video_quality),
        description = stringResource(Res.string.music_video_quality_desc),
        valueLabel = musicVideoQualityChoices.firstOrNull { it.id == settings.musicVideoQuality.name }?.label,
        choices = musicVideoQualityChoices,
        selectedChoiceId = settings.musicVideoQuality.name,
    ) { choiceId ->
        runCatching { MusicVideoQuality.valueOf(choiceId) }.getOrNull()?.let {
            settings.musicVideoQuality = it
        }
    }
}
