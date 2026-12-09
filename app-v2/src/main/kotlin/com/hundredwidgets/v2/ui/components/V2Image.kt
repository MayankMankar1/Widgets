package com.hundredwidgets.v2.ui.components

import android.content.Context
import android.graphics.BitmapFactory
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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

    fun cached(@DrawableRes res: Int): ImageBitmap? = cache.get(res)

    suspend fun load(context: Context, @DrawableRes res: Int): ImageBitmap =
        cache.get(res) ?: decode(context, res).also { cache.put(res, it) }

    /** Full-size wallpapers (about 18 MB each) skip the cache so they don't push the grid out. */
    suspend fun loadUncached(context: Context, @DrawableRes res: Int): ImageBitmap = decode(context, res)

    private suspend fun decode(context: Context, res: Int): ImageBitmap = withContext(Dispatchers.IO) {
        BitmapFactory.decodeResource(context.resources, res).asImageBitmap()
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
    val wasCached = remember(res) { V2Images.cached(res) != null }
    val image by produceState(if (fullSize) null else V2Images.cached(res), res) {
        if (value == null) value = if (fullSize) V2Images.loadUncached(context, res) else V2Images.load(context, res)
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
