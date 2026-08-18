package com.rinplayer.app.ui.navigation

sealed class Destinations(val route: String) {
    data object Home : Destinations("home")
    data object Settings : Destinations("settings")

    data object FolderDetail : Destinations("folder/{folderId}") {
        fun createRoute(folderId: Long) = "folder/$folderId"
    }
    data object Playlists : Destinations("playlists")
    data object PlaylistDetail : Destinations("playlist/{playlistId}") {
        fun createRoute(playlistId: Long) = "playlist/$playlistId"
    }
    data object Favorites : Destinations("favorites")
    data object Recent : Destinations("recent")
}