package com.rinplayer.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.sin

private const val WAVE_AMPLITUDE = 6f   // 波浪的振幅
private const val WAVE_FREQUENCY = 0.08f // 波浪的频率
private const val WAVE_ANIMATION_DURATION = 2000 // 波浪滚动一周的时间

/** 播放进度条（照搬示例项目 WaveformSlider：动画波形 + 拖拽 seek）。 */
@Composable
fun WaveformSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    isPlaying: Boolean,
    onValueChangeStarted: (Float) -> Unit = {},
    onValueChangeCanceled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    val thumbColor = MaterialTheme.colorScheme.primary

    val infiniteTransition = rememberInfiniteTransition(label = "wave_phase")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = WAVE_ANIMATION_DURATION, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase_animation"
    )

    var isDragging by remember { mutableStateOf(false) }

    // 用 rememberUpdatedState 保持 pointerInput 键稳定，避免父级重组时
    // 回调引用变化导致 pointerInput 重启、拖动被取消。
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val currentOnValueChangeStarted by rememberUpdatedState(onValueChangeStarted)
    val currentOnValueChangeCanceled by rememberUpdatedState(onValueChangeCanceled)

    val animatedAmplitude by animateFloatAsState(
        targetValue = if (isPlaying && !isDragging) WAVE_AMPLITUDE else 0f,
        animationSpec = tween(durationMillis = 500, easing = LinearEasing),
        label = "amplitude_animation"
    )

    var canvasWidth by remember { mutableFloatStateOf(0f) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        if (canvasWidth > 0f) {
                            val startValue = (offset.x / canvasWidth).coerceIn(0f, 1f)
                            currentOnValueChangeStarted(startValue)
                        }
                    },
                    onDragEnd = {
                        isDragging = false
                        currentOnValueChangeFinished()
                    },
                    onDragCancel = {
                        isDragging = false
                        currentOnValueChangeCanceled()
                    },
                    onDrag = { change, _ ->
                        if (canvasWidth > 0) {
                            val newValue = (change.position.x / canvasWidth).coerceIn(0f, 1f)
                            currentOnValueChange(newValue)
                        }
                    }
                )
            }
    ) {
        canvasWidth = size.width
        val centerY = size.height / 2
        val progressPx = value * size.width

        val path = Path().apply {
            moveTo(0f, centerY)
            for (x in 0..size.width.toInt()) {
                val angle = x * WAVE_FREQUENCY + phase
                val y = centerY + sin(angle) * animatedAmplitude
                lineTo(x.toFloat(), y)
            }
        }

        drawPath(
            path = path,
            color = inactiveColor,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f, cap = StrokeCap.Round)
        )

        clipRect(right = progressPx) {
            drawPath(
                path = path,
                color = activeColor,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 6f, cap = StrokeCap.Round)
            )
        }

        val thumbY = centerY + sin(progressPx * WAVE_FREQUENCY + phase) * animatedAmplitude
        drawCircle(
            color = thumbColor,
            radius = 16f,
            center = Offset(progressPx, thumbY)
        )
    }
}
