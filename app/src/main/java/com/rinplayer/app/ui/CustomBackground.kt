@file:Suppress("DEPRECATION")

package com.rinplayer.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.renderscript.Allocation
import android.renderscript.Element
import android.renderscript.RenderScript
import android.renderscript.ScriptIntrinsicBlur
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.net.toUri
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Size
import coil.transform.Transformation
import com.rinplayer.app.R

/** 自定义背景（照搬示例 CustomBackground） */
@Composable
fun CustomBackground(
    imageUri: String?,
    blur: Float,
    alpha: Float,
    modifier: Modifier = Modifier
) {
    if (imageUri != null) {
        val context = LocalContext.current
        val backgroundBaseColor = MaterialTheme.colorScheme.background
        val legacyBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0f else blur

        val imageRequest = remember(context, imageUri, legacyBlur) {
            ImageRequest.Builder(context)
                .data(imageUri.toUri())
                .crossfade(false)
                .diskCachePolicy(CachePolicy.ENABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .transformations(
                    if (legacyBlur > 0f) {
                        listOf(BlurTransformation(context, radius = legacyBlur))
                    } else {
                        emptyList()
                    }
                )
                .build()
        }

        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(backgroundBaseColor)
            )
            AsyncImage(
                model = imageRequest,
                contentDescription = context.getString(R.string.cd_app_background),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .let { base ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blur > 0f) {
                            base.blur(blur.dp)
                        } else {
                            base
                        }
                    }
                    .alpha(alpha)
            )
        }
    }
}

/** RenderScript 高斯模糊的 Coil Transformation（照搬示例） */
class BlurTransformation(
    private val context: Context,
    private val radius: Float,
) : Transformation {

    override val cacheKey: String = "${this::class.java.name}-$radius"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        var rs: RenderScript? = null
        var inputAllocation: Allocation? = null
        var outputAllocation: Allocation? = null
        var script: ScriptIntrinsicBlur? = null
        try {
            rs = RenderScript.create(context)
            val strength = radius.coerceAtLeast(0f)
            if (strength <= 0f) return input

            val maxRadius = 25f
            val scaleFactor = (strength / maxRadius).coerceAtLeast(1f).coerceAtMost(20f)
            val targetBitmap = if (scaleFactor > 1f) {
                val targetWidth = (input.width / scaleFactor).toInt().coerceAtLeast(1)
                val targetHeight = (input.height / scaleFactor).toInt().coerceAtLeast(1)
                input.scale(targetWidth, targetHeight, true)
            } else {
                input
            }

            inputAllocation = Allocation.createFromBitmap(rs, targetBitmap)
            outputAllocation = Allocation.createTyped(rs, inputAllocation.type)

            script = ScriptIntrinsicBlur.create(rs, Element.U8_4(rs))

            script.setRadius(strength.coerceIn(0.1f, maxRadius))
            script.setInput(inputAllocation)
            script.forEach(outputAllocation)

            val baseConfig = input.config ?: Bitmap.Config.ARGB_8888
            val intermediate = createBitmap(targetBitmap.width, targetBitmap.height, baseConfig)
            outputAllocation.copyTo(intermediate)

            return if (scaleFactor > 1f) {
                intermediate.scale(input.width, input.height, true)
            } else {
                intermediate
            }
        } finally {
            script?.destroy()
            outputAllocation?.destroy()
            inputAllocation?.destroy()
            rs?.destroy()
        }
    }
}