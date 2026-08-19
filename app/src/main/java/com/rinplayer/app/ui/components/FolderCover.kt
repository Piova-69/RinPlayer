package com.rinplayer.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.rinplayer.app.util.MediaMetadataHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 文件夹封面：
 * - coverUri 为音频 content uri 时提取嵌入式封面
 * - coverUri 为图片 file uri 时用 Coil 加载
 * - 无封面时显示文件夹图标
 */
@Composable
fun FolderCover(
    coverUri: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Int = 10,
    iconSize: Int = 40
) {
    val context = LocalContext.current
    var audioCover by remember(coverUri) { mutableStateOf<Bitmap?>(null) }
    val isAudioUri = coverUri?.startsWith("content://") == true

    LaunchedEffect(coverUri) {
        audioCover = null
        if (isAudioUri && coverUri != null) {
            audioCover = withContext(Dispatchers.IO) {
                MediaMetadataHelper.extractCoverFromUri(context, android.net.Uri.parse(coverUri))
            }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        when {
            isAudioUri && audioCover != null -> {
                Image(
                    bitmap = audioCover!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            isAudioUri -> {
                // 音频无封面
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(iconSize.dp)
                )
            }
            coverUri != null -> {
                AsyncImage(
                    model = coverUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(iconSize.dp)
                )
            }
        }
    }
}