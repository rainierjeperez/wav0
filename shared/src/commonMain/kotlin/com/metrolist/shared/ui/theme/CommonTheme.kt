/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:Suppress("FunctionName")

package com.metrolist.shared.ui.theme

import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.MaterialTheme
import com.metrolist.shared.settings.Settings
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.hct.Hct
import com.materialkolor.material3.dynamicColorScheme
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.score.Score
import com.metrolist.shared.ui.haptics.MetrolistHapticsProvider
import com.metrolist.shared.ui.settings.IosAppearanceProvider
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.artworkColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// WAV0: a neutral gray seed, so nothing falls back to Material purple.
val DefaultThemeColor = Color(0xFF8A8A86)

val LocalPlayerDarkThemeColorScheme = staticCompositionLocalOf<ColorScheme?> { null }

// Used when the artwork has no usable colour; gray keeps the player black and white.
val ArtworkFallbackSeedColor = Color(0xFF8A8A87)

/** WAV0: the cover's colour while "Song artwork colours" is on; only the full player uses it. */
val LocalPlayerArtworkSeedColor = compositionLocalOf<Color?> { null }

/** WAV0: the full player's colours taken from the cover, or null to keep the app's grays. */
@Composable
fun rememberPlayerArtworkColorScheme(isDark: Boolean): ColorScheme? {
    val seed = LocalPlayerArtworkSeedColor.current ?: return null
    return remember(seed, isDark) { themeColorScheme(seed, isDark, seedFromArtwork = true) }
}

/** WAV0: true inside [ArtworkColorsTheme] while it is using the cover's colours. */
val LocalArtworkTinted = staticCompositionLocalOf { false }

/**
 * WAV0: the mini player and the navigation bar take the playing song's cover colours when
 * "Cover colours" and its mini player switch are on. Without a song it keeps the app's colours.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ArtworkColorsTheme(content: @Composable () -> Unit) {
    val enabled = Settings.shared.playerArtworkColors && Settings.shared.miniPlayerArtworkColors
    val scheme = if (enabled) rememberPlayerArtworkColorScheme(MaterialTheme.colorScheme.surface.luminance() < 0.5f) else null
    // WAV0: one wrapper always, so the content keeps its state, and colours blend from song to song.
    val animated = animateColorScheme(scheme ?: MaterialTheme.colorScheme, MaterialTheme.motionScheme)
    MaterialTheme(colorScheme = animated) {
        CompositionLocalProvider(LocalArtworkTinted provides (scheme != null), content = content)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MetrolistTheme(
    darkTheme: Boolean = false,
    pureBlack: Boolean = false,
    playerArtworkSeed: Color? = null,
    colorScheme: ColorScheme? = null,
    playerDarkColorScheme: ColorScheme? = null,
    content: @Composable () -> Unit,
) {
    val baseColorScheme = colorScheme ?: rememberDynamicColorScheme(DefaultThemeColor, darkTheme)
    val darkPlayerColorScheme = playerDarkColorScheme ?: rememberDynamicColorScheme(DefaultThemeColor, true)

    val colorScheme =
        remember(baseColorScheme, pureBlack, darkTheme) {
            if (darkTheme && pureBlack) {
                baseColorScheme.pureBlack()
            } else {
                baseColorScheme
            }
        }

    val motionScheme = remember { MotionScheme.expressive() }
    val animatedColorScheme = animateColorScheme(colorScheme, motionScheme)

    CompositionLocalProvider(
        LocalPlayerDarkThemeColorScheme provides darkPlayerColorScheme,
        LocalPlayerArtworkSeedColor provides playerArtworkSeed,
    ) {
        IosAppearanceProvider {
            MaterialExpressiveTheme(
                colorScheme = animatedColorScheme,
                typography = MetrolistTypography(),
                shapes = MetrolistShapes,
                motionScheme = motionScheme,
                content = { MetrolistHapticsProvider(content) },
            )
        }
    }
}

@Composable
fun rememberDynamicColorScheme(
    seedColor: Color,
    isDark: Boolean,
    seedFromArtwork: Boolean = false,
): ColorScheme =
    remember(seedColor, isDark, seedFromArtwork) {
        themeColorScheme(seedColor, isDark, seedFromArtwork = seedFromArtwork)
    }

/** WAV0: the app is always black and white; only a cover's colour (in the full player) brings in colour. */
fun themeColorScheme(
    seedColor: Color,
    isDark: Boolean,
    contrastLevel: Double = 0.0,
    seedFromArtwork: Boolean = false,
): ColorScheme {
    val seed = if (seedColor.isOpaqueAndFinite()) seedColor else seedColor.copy(alpha = 1f).takeIf { it.isOpaqueAndFinite() }
    val contrast = contrastLevel.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 0.0
    val style = if (seedFromArtwork) dynamicArtworkPaletteStyle(seed ?: DefaultThemeColor) else PaletteStyle.Monochrome
    val scheme = generatedColorScheme(seed ?: DefaultThemeColor, isDark, style, contrast)
    if (seed == DefaultThemeColor || scheme.isLegible(isDark)) return scheme
    Logger.w("Theme", "Generated artwork palette is illegible; using the default seed")
    return generatedColorScheme(DefaultThemeColor, isDark, PaletteStyle.Monochrome, contrast)
}

private fun dynamicArtworkPaletteStyle(seedColor: Color): PaletteStyle {
    if (seedColor == ArtworkFallbackSeedColor) return PaletteStyle.Monochrome
    val chroma = Hct.fromInt(seedColor.toArgb()).chroma
    return when {
        chroma < 24.0 -> PaletteStyle.Neutral
        chroma < 48.0 -> PaletteStyle.TonalSpot
        else -> PaletteStyle.Vibrant
    }
}

private fun generatedColorScheme(
    seedColor: Color,
    isDark: Boolean,
    style: PaletteStyle,
    contrastLevel: Double,
): ColorScheme =
    dynamicColorScheme(
        seedColor = seedColor,
        isDark = isDark,
        style = style,
        contrastLevel = contrastLevel,
        specVersion = ColorSpec.SpecVersion.SPEC_2025,
    )

fun ColorScheme.pureBlack() =
    copy(
        surface = Color.Black,
        background = Color.Black,
        surfaceDim = Color.Black,
        surfaceBright = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color.Black,
        surfaceContainer = Color.Black,
        surfaceContainerHigh = Color.Black,
        surfaceContainerHighest = Color.Black,
        surfaceVariant = Color.Black,
        // Tonal elevation blends surfaceTint over surface; black keeps raised surfaces black.
        surfaceTint = Color.Black,
    )

expect class ThemeColorExtractor() {
    fun extractSeedColor(image: Any): Color

    fun isArtworkBright(image: Any): Boolean
}

fun Color.toHsv(): FloatArray {
    val r = red
    val g = green
    val b = blue
    val max = maxOf(r, maxOf(g, b))
    val min = minOf(r, minOf(g, b))
    val d = max - min
    val h =
        when (max) {
            min -> 0f
            r -> (g - b) / d + (if (g < b) 6 else 0)
            g -> (b - r) / d + 2
            else -> (r - g) / d + 4
        }
    val s = if (max == 0f) 0f else d / max

    val normalizedH = (h * 60f + 360f) % 360f
    return floatArrayOf(normalizedH, s, max)
}

/**
 * WAV0: reads the cover as a map of its main colours instead of exact pixels. The cover is grouped
 * into up to 64 colours, each weighted by the area it covers. A colour only leads when it fills a
 * real part of the cover, so a small red detail no longer turns the whole player red, and a mostly
 * grey or black cover stays neutral.
 */
fun selectArtworkSeedColor(
    width: Int,
    height: Int,
    pixelAt: (x: Int, y: Int) -> Int,
): Color {
    if (width <= 0 || height <= 0) return DefaultThemeColor
    val sampleWidth = minOf(width, 112)
    val sampleHeight = minOf(height, 112)
    val pixels = IntArray(sampleWidth * sampleHeight)
    var opaque = 0
    for (index in pixels.indices) {
        val pixel = pixelAt((index % sampleWidth) * width / sampleWidth, (index / sampleWidth) * height / sampleHeight)
        if (pixel ushr 24 < 128) continue
        pixels[opaque++] = pixel or 0xFF000000.toInt()
    }
    if (opaque == 0) return ArtworkFallbackSeedColor
    val colorMap = QuantizerCelebi.quantize(pixels.copyOf(opaque), 64)
    if (colorMap.isEmpty()) return ArtworkFallbackSeedColor
    val total = colorMap.values.sum().toDouble()
    val shades = colorMap.map { (argb, count) -> Hct.fromInt(argb) to count / total }
    val colourful = shades.filter { (hct, _) -> hct.chroma >= MIN_SEED_CHROMA && hct.tone in 12.0..92.0 }
    // Mostly black, white or grey covers keep the neutral palette.
    if (colourful.sumOf { it.second } < MIN_COLOURFUL_SHARE) return ArtworkFallbackSeedColor

    fun shareNear(hue: Double) =
        colourful.sumOf { (hct, share) ->
            val distance = kotlin.math.abs(hct.hue - hue).let { minOf(it, 360.0 - it) }
            if (distance <= HUE_FAMILY_DEGREES) share else 0.0
        }

    val candidates = Score.score(colorMap, 4, ArtworkFallbackSeedColor.toArgb(), true)
    val ranked = candidates.map { argb -> argb to shareNear(Hct.fromInt(argb).hue) }
    val chosen =
        ranked.firstOrNull { (argb, share) -> argb != ArtworkFallbackSeedColor.toArgb() && share >= MIN_LEADING_SHARE }?.first
            ?: colourful.maxByOrNull { (hct, share) -> share * (0.5 + minOf(hct.chroma, 60.0) / 60.0) }?.first?.toInt()
            ?: return ArtworkFallbackSeedColor
    return Color(chosen)
}

private const val MIN_SEED_CHROMA = 12.0
private const val MIN_COLOURFUL_SHARE = 0.08
private const val MIN_LEADING_SHARE = 0.12
private const val HUE_FAMILY_DEGREES = 20.0

internal fun isArtworkBright(argbPixels: List<Int>): Boolean {
    if (argbPixels.isEmpty()) return false
    val opaque = argbPixels.filter { it ushr 24 and 0xFF >= 128 }
    if (opaque.isEmpty()) return false
    return opaque
        .map { pixel ->
            val red = pixel ushr 16 and 0xFF
            val green = pixel ushr 8 and 0xFF
            val blue = pixel and 0xFF
            (red * 299 + green * 587 + blue * 114) / 1_000
        }.average() >= 160.0
}

fun getGradientColors(accentColor: Color): List<Color> {
    val hsv = accentColor.toHsv()
    val c1 = Color.hsv(hsv[0], hsv[1].coerceAtLeast(0.7f), 0.4f)
    val c2 = Color.hsv((hsv[0] + 30f) % 360f, hsv[1].coerceIn(0.4f, 0.6f), 0.2f)
    val c3 = Color.hsv((hsv[0] - 30f + 360f) % 360f, hsv[1].coerceIn(0.3f, 0.5f), 0.1f)
    return listOf(c1, c2, c3, Color.Black)
}

@Composable
fun rememberArtworkSeedColor(url: String?): Color? {
    val context = LocalPlatformContext.current
    var color by remember(url) { mutableStateOf<Color?>(null) }
    LaunchedEffect(url) {
        color =
            url?.let {
                runCatching {
                    val request =
                        ImageRequest
                            .Builder(context)
                            .artworkColors(it)
                            .build()
                    val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult
                    val bitmap = (result?.image as? BitmapImage)?.bitmap
                    withContext(Dispatchers.Default) { bitmap?.let(ThemeColorExtractor()::extractSeedColor) }
                }.getOrNull()
            }
    }
    return color
}
