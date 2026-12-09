package com.hundredwidgets.v2.ui.wallpapers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.data.Wallpaper
import com.hundredwidgets.v2.data.WallpaperCollection
import com.hundredwidgets.v2.data.Wallpapers
import com.hundredwidgets.v2.data.title
import com.hundredwidgets.v2.ui.components.Chip
import com.hundredwidgets.v2.ui.components.HeartButton
import com.hundredwidgets.v2.ui.components.NavClearance
import com.hundredwidgets.v2.ui.components.V2Image
import com.hundredwidgets.v2.ui.motion.HeroKeys
import com.hundredwidgets.v2.ui.motion.hero
import com.hundredwidgets.v2.ui.motion.pressable
import com.hundredwidgets.v2.ui.theme.LocalAccent
import com.hundredwidgets.v2.ui.theme.Radii
import com.hundredwidgets.v2.ui.theme.V2Colors
import com.hundredwidgets.v2.ui.theme.V2Type
import com.hundredwidgets.v2.ui.widgets.SavedViewModel

val TileShape = RoundedCornerShape(Radii.l)

/** Wallpapers: filters, a featured hero, then a staggered grid of tall tiles. */
@Composable
fun WallpapersScreen(onOpen: (id: String, collection: String) -> Unit, viewModel: SavedViewModel = hiltViewModel()) {
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val collection = filter?.let { name -> WallpaperCollection.entries.firstOrNull { it.name == name } }
    val list = Wallpapers.inCollection(collection)
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val featured = Wallpapers.featured

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 12.dp, bottom = NavClearance),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 12.dp,
        modifier = Modifier.fillMaxSize().background(V2Colors.Bg),
    ) {
        item(key = "header", span = StaggeredGridItemSpan.FullLine) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.wallpapers_title), style = V2Type.HeadingMain, color = V2Colors.Text)
                Text(
                    pluralStringResource(R.plurals.wallpapers_count, Wallpapers.all.size, Wallpapers.all.size),
                    style = V2Type.Body, color = V2Colors.Text2,
                )
            }
        }
        item(key = "filters", span = StaggeredGridItemSpan.FullLine) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                item { Chip(stringResource(R.string.wallpapers_all), filter == null, { filter = null }) }
                items(WallpaperCollection.entries) { c -> Chip(stringResource(c.title), filter == c.name, { filter = c.name }) }
            }
        }
        if (collection == null) {
            item(key = "featured", span = StaggeredGridItemSpan.FullLine) {
                FeaturedHero(featured, featured.favoriteKey in saved, { viewModel.toggle(featured.favoriteKey) }) { onOpen(featured.id, "") }
            }
        }
        itemsIndexed(list.filter { collection != null || it != featured }, key = { _, w -> w.id }) { index, wp ->
            WallpaperTile(
                wp, saved = wp.favoriteKey in saved, onToggleSave = { viewModel.toggle(wp.favoriteKey) },
                tall = index % 3 != 1, onOpen = { onOpen(wp.id, filter ?: "") },
            )
        }
    }
}

@Composable
private fun FeaturedHero(wp: Wallpaper, saved: Boolean, onToggleSave: () -> Unit, onOpen: () -> Unit) {
    val title = wp.title()
    val shape = RoundedCornerShape(Radii.hero)
    Box(
        Modifier
            .fillMaxWidth()
            .height(300.dp)
            .pressable(title, onClick = onOpen)
            .hero(HeroKeys.wallpaper(wp.id), shape)
            .clip(shape),
    ) {
        V2Image(wp.image, title, Modifier.fillMaxSize(), fullSize = true)
        Text(
            stringResource(R.string.wallpapers_featured).uppercase(), style = V2Type.Overline, color = V2Colors.OnAccent,
            modifier = Modifier.padding(14.dp).clip(CircleShape).background(LocalAccent.current).padding(horizontal = 10.dp, vertical = 5.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(14.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xB80A0A0B))
                .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = V2Type.CardTitle, color = V2Colors.Text)
                Text(stringResource(wp.collection.title), style = V2Type.Meta, color = V2Colors.Text2)
            }
            HeartButton(saved, stringResource(if (saved) R.string.fav_remove else R.string.fav_add, title), onToggleSave, size = 40.dp, iconSize = 20.dp, idleTint = V2Colors.Text)
        }
    }
}

@Composable
fun WallpaperTile(wp: Wallpaper, saved: Boolean, onToggleSave: () -> Unit, tall: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val title = wp.title()
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(if (tall) 9f / 16f else 9f / 12f)
            .pressable(title, onClick = onOpen)
            .hero(HeroKeys.wallpaper(wp.id), TileShape)
            .clip(TileShape),
    ) {
        V2Image(wp.thumb, title, Modifier.fillMaxSize())
        HeartButton(
            saved, stringResource(if (saved) R.string.fav_remove else R.string.fav_add, title), onToggleSave,
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp), size = 34.dp, background = Color(0x8C0A0A0B), idleTint = V2Colors.Text,
        )
    }
}
