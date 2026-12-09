package com.hundredwidgets.v2.nav

import kotlinx.serialization.Serializable

@Serializable
object WidgetsRoute

@Serializable
object WallpapersRoute

@Serializable
object CollectionRoute

@Serializable
object SettingsRoute

@Serializable
data class CustomizeRoute(val widgetId: String)

/** [collection] is the filter the preview was opened from ("" = all), so swiping stays inside it. */
@Serializable
data class WallpaperRoute(val wallpaperId: String, val collection: String = "")
