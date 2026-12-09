package com.hundredwidgets.v2.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hundredwidgets.core.data.FavoritesRepository
import com.hundredwidgets.core.model.DesignId
import com.hundredwidgets.v2.R
import com.hundredwidgets.v2.data.MotionWidgets
import com.hundredwidgets.v2.ui.components.NavClearance
import com.hundredwidgets.v2.ui.components.RoundIconButton
import com.hundredwidgets.v2.ui.components.V2Icon
import com.hundredwidgets.v2.ui.components.WidgetCard
import com.hundredwidgets.v2.ui.theme.LocalAccent
import com.hundredwidgets.v2.ui.theme.Radii
import com.hundredwidgets.v2.ui.theme.V2Colors
import com.hundredwidgets.v2.ui.theme.V2Type
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SavedViewModel @Inject constructor(private val favorites: FavoritesRepository) : ViewModel() {
    val saved: StateFlow<Set<String>> = favorites.favorites
        .map { set -> set.map { it.value }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun toggle(key: String) {
        viewModelScope.launch { favorites.toggle(DesignId(key)) }
    }
}

/** The first screen: only widgets (owner's call, 9 Dec). Header, search, then the gallery. */
@Composable
fun WidgetsScreen(onOpen: (String) -> Unit, onOpenSaved: () -> Unit, viewModel: SavedViewModel = hiltViewModel()) {
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val resources = LocalResources.current
    val visible = remember(query, resources) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) MotionWidgets.gallery
        else MotionWidgets.gallery.filter { w ->
            resources.getString(w.title).lowercase().contains(q) || resources.getString(w.category.title).lowercase().contains(q)
        }
    }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 12.dp, bottom = NavClearance),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize().background(V2Colors.Bg),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.weight(1f)) {
                        Text("100", style = V2Type.DotLabel, color = LocalAccent.current)
                        Text(stringResource(R.string.widgets_title), style = V2Type.CardTitle, color = V2Colors.Text, modifier = Modifier.padding(start = 6.dp))
                    }
                    RoundIconButton(R.drawable.ic_v2_heart, stringResource(R.string.widgets_saved), onOpenSaved)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.widgets_title), style = V2Type.HeadingMain, color = V2Colors.Text)
                    Text(
                        pluralStringResource(R.plurals.widgets_count, MotionWidgets.all.size, MotionWidgets.all.size),
                        style = V2Type.Body, color = V2Colors.Text2,
                    )
                }
                SearchField(query, { query = it })
            }
        }
        items(visible, key = { it.id }, span = { GridItemSpan(if (it.wide) maxLineSpan else 1) }) { widget ->
            WidgetCard(
                widget = widget,
                saved = widget.favoriteKey in saved,
                onToggleSave = { viewModel.toggle(widget.favoriteKey) },
                onOpen = { onOpen(widget.id) },
                modifier = Modifier.animateItem(),
            )
        }
        if (visible.isEmpty()) {
            item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.widgets_none, query.trim()), style = V2Type.Body, color = V2Colors.Text2,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    val hint = stringResource(R.string.widgets_search)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(Radii.m))
            .background(V2Colors.Surface2)
            .padding(horizontal = 16.dp),
    ) {
        V2Icon(R.drawable.ic_v2_search, V2Colors.Text2, size = 20.dp)
        Box(Modifier.weight(1f).padding(start = 12.dp)) {
            if (value.isEmpty()) Text(hint, style = V2Type.Body, color = V2Colors.Text3)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = V2Type.Body.copy(color = V2Colors.Text),
                cursorBrush = SolidColor(LocalAccent.current),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
            )
        }
    }
}
