package com.hundredwidgets.v2.ui.wallpapers

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import androidx.annotation.DrawableRes
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class WallpaperTarget { HOME, LOCK, BOTH }

/** Sets a bundled wallpaper (the same approach as V1's WallpaperApplier, which stays untouched). */
class WallpaperApplier @Inject constructor(@ApplicationContext private val context: Context) {
    // wp_* are WebP files in drawable-nodpi, so openRawResource streams the original bytes.
    @SuppressLint("ResourceType")
    suspend fun apply(@DrawableRes resId: Int, target: WallpaperTarget) {
        val which = when (target) {
            WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
            WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
            WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        }
        withContext(Dispatchers.IO) {
            context.resources.openRawResource(resId).use { stream ->
                WallpaperManager.getInstance(context).setStream(stream, null, true, which)
            }
        }
    }
}
