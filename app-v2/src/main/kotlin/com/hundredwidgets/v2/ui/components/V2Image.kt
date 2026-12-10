package com.hundredwidgets.v2.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.get
import com.hundredwidgets.v2.ui.motion.V2Motion
import com.hundredwidgets.v2.ui.theme.LocalReducedMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Decodes bundled images off the main thread and keeps recent ones, so a grid of cards decodes
 * each image once (V1 learned that decoding on the main thread made lists feel heavy).
 */
object V2Images {
    private val cache = object : LruCache<Int, ImageBitmap>(96 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: ImageBitmap) = value.width * value.height * 4
    }

    /**
     * Full-size wallpapers, kept apart so they don't push the grid out. Decoded at the screen's
     * width (about 10 MB each on a 1080 px phone instead of 18 MB); the last few stay, so the
     * Featured card and the preview don't decode again on every visit.
     */
    private val large = object : LruCache<Int, ImageBitmap>(40 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: ImageBitmap) = value.width * value.height * 4
    }

    fun cached(@DrawableRes res: Int): ImageBitmap? = cache.get(res)

    fun cachedLarge(@DrawableRes res: Int): ImageBitmap? = large.get(res)

    suspend fun load(context: Context, @DrawableRes res: Int): ImageBitmap =
        cache.get(res) ?: decode(context, res, screenWidth = false).also { cache.put(res, it) }

    suspend fun loadLarge(context: Context, @DrawableRes res: Int): ImageBitmap =
        large.get(res) ?: decode(context, res, screenWidth = true).also { large.put(res, it) }

    /**
     * Whether the area behind a lock-screen clock (top centre) is light, so text over it should be
     * dark, as Android's own lock screen does. Reads the small thumbnail, which the grid has
     * usually decoded already.
     */
    suspend fun isLightBehindClock(context: Context, @DrawableRes thumb: Int): Boolean {
        val bitmap = load(context, thumb).asAndroidBitmap()
        return withContext(Dispatchers.Default) {
            val w = bitmap.width
            val h = bitmap.height
            var sum = 0.0
            var n = 0
            for (y in (h * 0.08).toInt() until (h * 0.35).toInt() step 6) {
                for (x in (w * 0.2).toInt() until (w * 0.8).toInt() step 6) {
                    val c = bitmap[x, y]
                    sum += 0.2126 * AndroidColor.red(c) + 0.7152 * AndroidColor.green(c) + 0.0722 * AndroidColor.blue(c)
                    n++
                }
            }
            // Measured on all 25 wallpapers: the light ones sit at 0.63 and up, the rest at 0.57 and below.
            n > 0 && sum / n / 255 > 0.6
        }
    }

    private suspend fun decode(context: Context, res: Int, screenWidth: Boolean): ImageBitmap = withContext(Dispatchers.IO) {
        val options = BitmapFactory.Options()
        if (screenWidth) {
            // Hardware bitmaps upload to the GPU here, on the IO thread, instead of on the first
            // frame that draws them (the preview logged slow bitmap uploads mid-swipe).
            options.inPreferredConfig = Bitmap.Config.HARDWARE
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, res, bounds)
            val target = context.resources.displayMetrics.widthPixels
            if (bounds.outWidth > target) {
                options.inScaled = true
                options.inDensity = bounds.outWidth
                options.inTargetDensity = target
            }
        }
        BitmapFactory.decodeResource(context.resources, res, options).asImageBitmap()
    }
}

/** A bundled image that fills its bounds; one that wasn't already in memory fades in. */
@Composable
fun V2Image(
    @DrawableRes res: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fullSize: Boolean = false,
) {
    val context = LocalContext.current
    val ready = if (fullSize) V2Images.cachedLarge(res) else V2Images.cached(res)
    val wasCached = remember(res) { ready != null }
    val image by produceState(ready, res) {
        if (value == null) value = if (fullSize) V2Images.loadLarge(context, res) else V2Images.load(context, res)
    }
    val reduced = LocalReducedMotion.current
    val alpha by animateFloatAsState(
        targetValue = if (image != null) 1f else 0f,
        animationSpec = if (wasCached || reduced) snap() else tween(V2Motion.QUICK),
        label = "imageIn",
    )
    Box(modifier) {
        image?.let {
            Image(
                bitmap = it,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha },
            )
        }
    }
}
