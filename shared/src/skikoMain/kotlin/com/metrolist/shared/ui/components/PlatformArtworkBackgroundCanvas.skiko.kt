package com.metrolist.shared.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import coil3.toBitmap
import com.metrolist.shared.ui.utils.softwareRendering
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.Picture
import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import org.jetbrains.skia.impl.use
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import org.jetbrains.skia.Canvas as SkiaCanvas
import org.jetbrains.skia.ColorFilter as SkiaColorFilter
import org.jetbrains.skia.ColorMatrix as SkiaColorMatrix


private data class TextureKey(
    val image: Image,
    val radius: Int,
    val liquid: Boolean,
)

private class BlurredTexture(
    val image: Image,
) : AutoCloseable {
    val shader = image.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)

    override fun close() {
        shader.close()
        image.close()
    }
}

private class ArtworkShaderRenderer : RememberObserver {
    private val effect = runCatching { RuntimeEffect.makeForShader(artworkBackgroundShader) }.getOrNull()
    private val builder = effect?.let { RuntimeShaderBuilder(it) }
    private val paint = Paint()
    private val textures = mutableListOf<Pair<TextureKey, BlurredTexture>>()
    private var snapshot: Image? = null
    private var picture: Picture? = null
    private var snapshotSource: Image? = null
    private var snapshotPrevious: Image? = null
    private var snapshotKey: List<Any?>? = null
    var available by mutableStateOf(builder != null)
        private set

    private fun texture(
        image: Image,
        radius: Int,
        liquid: Boolean,
    ): BlurredTexture {
        val key = TextureKey(image, radius, liquid)
        // Native Image hashes change on close; compare source identity without hash keys.
        val index =
            textures.indexOfFirst { (cached, _) ->
                cached.image === image && cached.radius == radius && cached.liquid == liquid
            }
        if (index >= 0) {
            val cached = textures.removeAt(index)
            textures.add(cached)
            return cached.second
        }
        val pad = ARTWORK_TEXTURE_PADDING.toFloat()
        val size = ARTWORK_TEXTURE_SIZE.toFloat()
        val side = ARTWORK_TEXTURE_SIZE + ARTWORK_TEXTURE_PADDING * 2
        val result =
            Surface.makeRasterN32Premul(side, side).use { surface ->
                surface.canvas.clear(0)
                Paint().use { layer ->
                    if (liquid) {
                        val matrix = ComposeColorMatrix().apply { setToSaturation(2.5f) }
                        layer.colorFilter = SkiaColorFilter.makeMatrix(SkiaColorMatrix(matrix.values))
                    }
                    if (!liquid) {
                        image.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR).use { shader ->
                            layer.shader = shader
                            surface.canvas.save()
                            surface.canvas.translate(pad, pad)
                            surface.canvas.scale(size / image.width, size / image.height)
                            surface.canvas.drawPaint(layer)
                            surface.canvas.restore()
                            layer.shader = null
                        }
                    } else {
                        surface.canvas.drawImageRect(
                            image,
                            Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
                            Rect.makeXYWH(pad, pad, size, size),
                            SamplingMode.LINEAR,
                            layer,
                            true,
                        )
                    }
                    layer.colorFilter?.close()
                    layer.colorFilter = null
                }
                surface.makeImageSnapshot().use { source ->
                    surface.canvas.clear(0)
                    ImageFilter
                        .makeBlur(
                            radius.toFloat() * image.height / image.width,
                            radius.toFloat(),
                            FilterTileMode.CLAMP,
                        ).use { filter ->
                            Paint().use { blur ->
                                blur.imageFilter = filter
                                surface.canvas.drawImage(source, 0f, 0f, blur)
                            }
                        }
                    BlurredTexture(surface.makeImageSnapshot())
                }
            }
        if (textures.size >= 4) textures.removeAt(0).second.close()
        textures.add(key to result)
        return result
    }

    fun draw(
        scope: DrawScope,
        active: Image,
        previous: Image?,
        alpha: Float,
        time: Long,
        style: ArtworkBackdropStyle? = null,
    ): Boolean {
        if (builder == null || !available || scope.size.width <= 0f || scope.size.height <= 0f) return false
        val w = scope.size.width
        val h = scope.size.height
        return drawShader(w, h, active, previous, alpha, time, style) { shaderPaint ->
            scope.drawIntoCanvas { it.skiaCanvas.drawRect(Rect.makeWH(w, h), shaderPaint) }
        }
        // Window repaints such as seek bar ticks replay the last snapshot; the shader reruns only when this key changes.
        val key = listOf(w, h, style, alpha, time, softwareRendering)
        if (snapshotSource !== active || snapshotPrevious !== previous || snapshotKey != key) {
            releaseSnapshot()
            if (softwareRendering) {
                Surface.makeRasterN32Premul(ceil(w).toInt(), ceil(h).toInt()).use { surface ->
                    val drawn = drawShader(w, h, active, previous, alpha, time, style) { surface.canvas.drawRect(Rect.makeWH(w, h), it) }
                    if (!drawn) return false
                    snapshot = surface.makeImageSnapshot()
                }
            } else {
                // Skia's GPU backend renders a picture shader into a texture once and reuses it by picture ID.
                // shortcut: Skia caps that texture at 4 MP, so larger windows get a bilinear upscale of the blurred output.
                PictureRecorder().use { recorder ->
                    val canvas = recorder.beginRecording(Rect.makeWH(w, h))
                    val drawn = drawShader(w, h, active, previous, alpha, time, style) { canvas.drawRect(Rect.makeWH(w, h), it) }
                    if (!drawn) return false
                    picture = recorder.finishRecordingAsPicture()
                }
            }
            snapshotSource = active
            snapshotPrevious = previous
            snapshotKey = key
        }
        scope.drawIntoCanvas { canvas ->
            snapshot?.let { canvas.skiaCanvas.drawImage(it, 0f, 0f) }
            picture?.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, FilterMode.LINEAR)?.use { shader ->
                paint.shader = shader
                canvas.skiaCanvas.drawRect(Rect.makeWH(w, h), paint)
                paint.shader = null
            }
        }
        return true
    }

    private fun releaseSnapshot() {
        snapshot?.close()
        snapshot = null
        picture?.close()
        picture = null
        snapshotSource = null
        snapshotPrevious = null
        snapshotKey = null
    }

    private inline fun drawShader(
        w: Float,
        h: Float,
        active: Image,
        previous: Image?,
        alpha: Float,
        time: Long,
        style: ArtworkBackdropStyle?,
        drawRect: (Paint) -> Unit,
    ): Boolean {
        val builder = builder ?: return false
        return try {
            val ratio = active.width.toFloat() / active.height
            val crop = artworkCrop(w, h, ratio, style ?: ArtworkBackdropStyle(0f))
            val radius = if (style == null) 11 else artworkBlurBucket(style.blurRadiusPx, crop[3])
            val activeTexture = texture(active, radius, style == null)
            val previousTexture =
                previous?.let { texture(it, radius, style == null) } ?: activeTexture
            builder.child("artwork", activeTexture.shader)
            builder.child("previous", previousTexture.shader)
            builder.uniform("viewport", w, h)
            builder.uniform("ratios", ratio, previous?.let { it.width.toFloat() / it.height } ?: ratio)
            val angles = liquidRotationAngles(time)
            builder.uniform("cosines", cos(angles[0]), cos(angles[1]), cos(angles[2]))
            builder.uniform("sines", sin(angles[0]), sin(angles[1]), sin(angles[2]))
            builder.uniform("crossfade", if (previous == null) 1f else alpha)
            builder.uniform("liquid", if (style == null) 1f else 0f)
            builder.uniform("crop", crop)
            builder.uniform("treatment", style?.scrimAlpha ?: 0f, if (style?.lyricsGradient == true) 1f else 0f, 0f, 0f)
            builder.uniform("mirror", (style?.mirrorSeam ?: 0f) * h, (style?.mirrorFadeStart ?: 0f) * h)
            builder.makeShader().use { shader ->
                paint.shader = shader
                drawRect(paint)
                paint.shader = null
            }
            true
        } catch (_: Exception) {
            available = false
            false
        }
    }

    override fun onRemembered() = Unit

    override fun onForgotten() = close()

    override fun onAbandoned() = close()

    private fun close() {
        releaseSnapshot()
        textures.forEach { it.second.close() }
        textures.clear()
        paint.close()
        builder?.close()
        effect?.close()
    }
}

@Composable
internal actual fun PlatformArtworkBackgroundCanvas(
    artwork: ImageBitmap,
    modifier: Modifier,
    style: ArtworkBackdropStyle,
) {
    val renderer = remember { ArtworkShaderRenderer() }
    val image = remember(artwork) { artwork.asSkiaBitmap().let { Image.makeFromBitmap(it) } }
    DisposableEffect(image) { onDispose { image.close() } }
    if (renderer.available) {
        Canvas(modifier.fillMaxSize()) { renderer.draw(this, image, null, 1f, 0L, style) }
    } else {
        LegacyArtworkBackground(artwork, modifier, style)
    }
}
