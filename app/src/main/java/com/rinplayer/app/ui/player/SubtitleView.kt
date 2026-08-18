package com.rinplayer.app.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rinplayer.app.subtitle.SubtitleIndex
import com.rinplayer.app.subtitle.model.SubtitleLine
import kotlin.math.abs

/**
 * 滚动字幕显示区：当前句高亮放大、非当前句淡化。支持垂直滚动查看上下文。
 */
@Composable
fun SubtitleView(
    lines: List<SubtitleLine>,
    positionMs: Long,
    offsetMs: Long = 0L,
    fontSizeScale: Float = 1f,
    textColor: Color = Color.White,
    bgAlpha: Float = 0f,
    modifier: Modifier = Modifier,
    onLineClick: ((SubtitleLine) -> Unit)? = null
) {
    if (lines.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(com.rinplayer.app.R.string.player_no_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = textColor.copy(alpha = 0.6f)
            )
        }
        return
    }

    val listState = rememberLazyListState()
    val currentIndex = remember(lines, positionMs, offsetMs) {
        SubtitleIndex.findCurrentIndex(lines, positionMs, offsetMs)
    }
    val isUserScrolling by remember {
        derivedStateOf { listState.isScrollInProgress }
    }

    LaunchedEffect(currentIndex, isUserScrolling) {
        if (currentIndex in lines.indices && !isUserScrolling) {
            listState.animateScrollToItem(currentIndex.coerceAtLeast(0))
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val background = if (bgAlpha > 0f) {
            Color.Black.copy(alpha = bgAlpha.coerceIn(0f, 1f))
        } else Color.Transparent
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(background, RoundedCornerShape(12.dp))
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(vertical = 120.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            itemsIndexed(lines) { index, line ->
                val isActive = index == currentIndex
                val distance = abs(index - currentIndex)
                val scale by animateFloatAsState(
                    targetValue = if (isActive) 1.15f else 0.92f,
                    animationSpec = spring(stiffness = 200f),
                    label = "subtitle_scale"
                )
                val alpha by animateFloatAsState(
                    targetValue = when {
                        isActive -> 1f
                        distance <= 1 -> 0.55f
                        else -> 0.35f
                    },
                    label = "subtitle_alpha"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = line.text,
                        color = if (isActive) textColor else textColor.copy(alpha = alpha),
                        fontSize = (18 * fontSizeScale).sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        lineHeight = (26 * fontSizeScale).sp
                    )
                }
            }
        }
    }
}

@Composable
fun SubtitleContainer(
    position: String,
    lines: List<SubtitleLine>,
    positionMs: Long,
    offsetMs: Long = 0L,
    fontSizeScale: Float = 1f,
    textColor: Color = Color.White,
    bgAlpha: Float = 0f,
    modifier: Modifier = Modifier,
    onLineClick: ((SubtitleLine) -> Unit)? = null
) {
    val content: @Composable (Modifier) -> Unit = { m ->
        SubtitleView(
            lines = lines,
            positionMs = positionMs,
            offsetMs = offsetMs,
            fontSizeScale = fontSizeScale,
            textColor = textColor,
            bgAlpha = bgAlpha,
            modifier = m,
            onLineClick = onLineClick
        )
    }
    when (position) {
        "top" -> Box(modifier.fillMaxWidth()) { content(Modifier.fillMaxWidth().fillMaxSize()) }
        "center" -> Box(modifier, contentAlignment = Alignment.Center) { content(Modifier.fillMaxWidth()) }
        else -> Box(modifier, contentAlignment = Alignment.BottomCenter) { content(Modifier.fillMaxWidth()) }
    }
}