package com.rinplayer.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.rinplayer.app.util.CoverArt
import com.rinplayer.app.util.CoverArtColorCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun rememberAudioCover(uri: String?, color: Boolean = false): CoverArt? {
    val context = LocalContext.current.applicationContext
    var result by remember(uri, color) { mutableStateOf<CoverArt?>(null) }
    LaunchedEffect(uri, color) {
        if (uri != null) result = withContext(Dispatchers.IO) { CoverArtColorCache.load(context, uri, color) }
    }
    return result
}
