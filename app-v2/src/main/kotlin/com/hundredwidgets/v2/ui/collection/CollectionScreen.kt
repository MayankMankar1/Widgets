package com.hundredwidgets.v2.ui.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.data.MotionWidgets
import com.hundredwidgets.v2.data.Wallpapers
import com.hundredwidgets.v2.ui.components.EmptyState
import com.hundredwidgets.v2.ui.components.NavClearance
import com.hundredwidgets.v2.ui.components.PrimaryButton
import com.hundredwidgets.v2.ui.components.SectionHeader
import com.hundredwidgets.v2.ui.components.Segmented
import com.hundredwidgets.v2.ui.components.WidgetCard
import com.hundredwidgets.v2.ui.theme.LocalAccent
import com.hundredwidgets.v2.ui.theme.Radii
import com.hundredwidgets.v2.ui.theme.V2Colors
import com.hundredwidgets.v2.ui.theme.V2Type
import com.hundredwidgets.v2.ui.wallpapers.WallpaperTile
import com.hundredwidgets.v2.ui.widgets.SavedViewModel

private enum class Show { ALL, WIDGETS, WALLPAPERS }

/** Everything the person has hearted, widgets and wallpapers, with quick access to Customize. */
@Composable
fun CollectionScreen(
    onOpenWidget: (String) -> Unit,
    onOpenWallpaper: (String) -> Unit,
    onBrowse: () -> Unit,
    viewModel: SavedViewModel = hiltViewModel(),
) {
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    var show by rememberSaveable { mutableStateOf(Show.ALL) }
    val widgets = MotionWidgets.gallery.filter { it.favoriteKey in saved }
    val wallpapers = Wallpapers.all.filter { it.favoriteKey in saved }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 20.dp, bottom = NavClearance),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize().background(V2Colors.Bg),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.collection_title), style = V2Type.HeadingMain, color = V2Colors.Text)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Stat(widgets.size, stringResource(R.string.collection_widgets), Modifier.weight(1f))
                    Stat(wallpapers.size, stringResource(R.string.collection_wallpapers), Modifier.weight(1f))
                }
                Segmented(
                    options = listOf(
                        Show.ALL to stringResource(R.string.collection_all),
                        Show.WIDGETS to stringResource(R.string.collection_widgets),
                        Show.WALLPAPERS to stringResource(R.string.collection_wallpapers),
                    ),
                    selected = show,
                    onSelect = { show = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        val showWidgets = show != Show.WALLPAPERS && widgets.isNotEmpty()
        val showWallpapers = show != Show.WIDGETS && wallpapers.isNotEmpty()
        if (!showWidgets && !showWallpapers) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    EmptyState(stringResource(R.string.collection_empty_title), stringResource(R.string.collection_empty_body), R.drawable.ic_v2_bookmark)
                    PrimaryButton(stringResource(R.string.widgets_title), onBrowse, Modifier.fillMaxWidth(), icon = R.drawable.ic_v2_grid)
                }
            }
        }
        if (showWidgets) {
            item(key = "widgetsHeader", span = { GridItemSpan(maxLineSpan) }) { SectionHeader(stringResource(R.string.collection_widgets)) }
            items(widgets, key = { "w" + it.id }, span = { GridItemSpan(if (it.wide) maxLineSpan else 1) }) { w ->
                WidgetCard(w, saved = true, onToggleSave = { viewModel.toggle(w.favoriteKey) }, onOpen = { onOpenWidget(w.id) }, modifier = Modifier.animateItem())
            }
        }
        if (showWallpapers) {
            item(key = "wallpapersHeader", span = { GridItemSpan(maxLineSpan) }) { SectionHeader(stringResource(R.string.collection_wallpapers)) }
            items(wallpapers, key = { "p" + it.id }) { wp ->
                WallpaperTile(wp, saved = true, onToggleSave = { viewModel.toggle(wp.favoriteKey) }, tall = true, onOpen = { onOpenWallpaper(wp.id) }, modifier = Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun Stat(value: Int, label: String, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(Radii.l))
            .background(V2Colors.Surface)
            .border(1.dp, V2Colors.Border, RoundedCornerShape(Radii.l))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("%02d".format(value), style = V2Type.DotDisplay.copy(fontSize = 38.sp, lineHeight = 40.sp), color = LocalAccent.current)
        Text(label, style = V2Type.Meta, color = V2Colors.Text2)
    }
}
