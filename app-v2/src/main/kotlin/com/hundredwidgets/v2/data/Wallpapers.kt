package com.hundredwidgets.v2.data

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.hundredwidgets.v2.R

enum class WallpaperCollection(@StringRes val title: Int) {
    LANDSCAPES(R.string.wp_landscapes),
    GLASS(R.string.wp_glass),
    CLAY(R.string.wp_clay),
    CLAY_NIGHT(R.string.wp_clay_night),
    COMIC(R.string.wp_comic),
}

/**
 * A bundled wallpaper. The image files are V1's (`wp_*` full size, `wpt_*` thumbnail), copied in at
 * build time by app-v2's build script, so both apps ship the same set.
 */
data class Wallpaper(
    val id: String,
    val collection: WallpaperCollection,
    @DrawableRes val image: Int,
    @DrawableRes val thumb: Int,
    @StringRes val name: Int? = null,
    val number: Int = 0,
) {
    val favoriteKey: String get() = "wp:$id"
}

@Composable
fun Wallpaper.title(): String =
    name?.let { stringResource(it) } ?: stringResource(R.string.wallpapers_item_title, stringResource(collection.title), number)

object Wallpapers {
    private fun numbered(collection: WallpaperCollection, prefix: String, images: List<Pair<Int, Int>>) =
        images.mapIndexed { i, (image, thumb) -> Wallpaper("${prefix}_%02d".format(i + 1), collection, image, thumb, number = i + 1) }

    private fun scape(id: String, image: Int, thumb: Int, name: Int) = Wallpaper(id, WallpaperCollection.LANDSCAPES, image, thumb, name)

    private val landscapes = listOf(
        scape("scape_cherry_lake", R.drawable.wp_scape_cherry_lake, R.drawable.wpt_scape_cherry_lake, R.string.wallpaper_cherry_lake),
        scape("scape_floating_castle", R.drawable.wp_scape_floating_castle, R.drawable.wpt_scape_floating_castle, R.string.wallpaper_floating_castle),
        scape("scape_autumn_road", R.drawable.wp_scape_autumn_road, R.drawable.wpt_scape_autumn_road, R.string.wallpaper_autumn_road),
        scape("scape_moonlit_dunes", R.drawable.wp_scape_moonlit_dunes, R.drawable.wpt_scape_moonlit_dunes, R.string.wallpaper_moonlit_dunes),
        scape("scape_concrete_sunset", R.drawable.wp_scape_concrete_sunset, R.drawable.wpt_scape_concrete_sunset, R.string.wallpaper_concrete_sunset),
        scape("scape_red_valley", R.drawable.wp_scape_red_valley, R.drawable.wpt_scape_red_valley, R.string.wallpaper_red_valley),
    )
    private val glass = numbered(
        WallpaperCollection.GLASS, "glass",
        listOf(
            R.drawable.wp_glass_01 to R.drawable.wpt_glass_01, R.drawable.wp_glass_02 to R.drawable.wpt_glass_02,
            R.drawable.wp_glass_03 to R.drawable.wpt_glass_03, R.drawable.wp_glass_04 to R.drawable.wpt_glass_04,
            R.drawable.wp_glass_05 to R.drawable.wpt_glass_05, R.drawable.wp_glass_06 to R.drawable.wpt_glass_06,
        ),
    )
    private val clay = numbered(
        WallpaperCollection.CLAY, "clay",
        listOf(
            R.drawable.wp_clay_01 to R.drawable.wpt_clay_01, R.drawable.wp_clay_02 to R.drawable.wpt_clay_02,
            R.drawable.wp_clay_03 to R.drawable.wpt_clay_03, R.drawable.wp_clay_04 to R.drawable.wpt_clay_04,
            R.drawable.wp_clay_05 to R.drawable.wpt_clay_05, R.drawable.wp_clay_06 to R.drawable.wpt_clay_06,
        ),
    )
    private val clayNight = numbered(
        WallpaperCollection.CLAY_NIGHT, "clay_night",
        listOf(
            R.drawable.wp_clay_night_01 to R.drawable.wpt_clay_night_01, R.drawable.wp_clay_night_02 to R.drawable.wpt_clay_night_02,
            R.drawable.wp_clay_night_03 to R.drawable.wpt_clay_night_03, R.drawable.wp_clay_night_04 to R.drawable.wpt_clay_night_04,
            R.drawable.wp_clay_night_05 to R.drawable.wpt_clay_night_05, R.drawable.wp_clay_night_06 to R.drawable.wpt_clay_night_06,
        ),
    )
    private val comic = Wallpaper("comic", WallpaperCollection.COMIC, R.drawable.wp_comic, R.drawable.wpt_comic, R.string.wallpaper_comic)

    /** Grid order: one from each collection in turn, so neighbouring tiles look different. */
    val all: List<Wallpaper> = buildList {
        val sources = listOf(landscapes, glass, clay, clayNight)
        for (i in 0 until sources.maxOf { it.size }) {
            sources.forEach { source -> source.getOrNull(i)?.let(::add) }
            if (i == 2) add(comic)
        }
    }

    val featured: Wallpaper = landscapes.first()

    fun find(id: String): Wallpaper? = all.firstOrNull { it.id == id }

    fun inCollection(collection: WallpaperCollection?): List<Wallpaper> =
        if (collection == null) all else all.filter { it.collection == collection }
}
