package com.rinplayer.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import com.rinplayer.app.ui.LocalAnimationsEnabled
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
    modifier: Modifier = Modifier,
    onValueChangeStarted: (Float) -> Unit = {},
    onValueChangeCanceled: () -> Unit = {}
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    val thumbColor = MaterialTheme.colorScheme.primary

    var isDragging by remember { mutableStateOf(false) }
    // 在暂停、拖动和关闭动效时退出无限动画，避免空闲帧回调。
    val phase = if (isPlaying && !isDragging && LocalAnimationsEnabled.current) {
        rememberInfiniteTransition(label = "wave").animateFloat(
            initialValue = 0f,
            targetValue = 2f * Math.PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = WAVE_ANIMATION_DURATION, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_phase"
        )
    } else null
    val wavePath = remember { Path() }

    // 用 rememberUpdatedState 保持 pointerInput 键稳定，避免父级重组时
    // 回调引用变化导致 pointerInput 重启、拖动被取消。
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val currentOnValueChangeStarted by rememberUpdatedState(onValueChangeStarted)
    val currentOnValueChangeCanceled by rememberUpdatedState(onValueChangeCanceled)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        if (size.width > 0) {
                            val startValue = (offset.x / size.width).coerceIn(0f, 1f)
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
                        if (size.width > 0) {
                            val newValue = (change.position.x / size.width).coerceIn(0f, 1f)
                            currentOnValueChange(newValue)
                        }
                    }
                )
            }
    ) {
        val centerY = size.height / 2
        val progressPx = value.coerceIn(0f, 1f) * size.width
        val angle = phase?.value
        if (angle == null) {
            val thumb = Offset(progressPx, centerY)
            drawLine(inactiveColor, Offset(0f, centerY), Offset(size.width, centerY), 4f, StrokeCap.Round)
            drawLine(activeColor, Offset(0f, centerY), thumb, 6f, StrokeCap.Round)
            drawCircle(thumbColor, 16f, thumb)
            return@Canvas
        }

        // 仅在绘制阶段读取相位，复用路径并减少每帧的正弦计算。
        wavePath.reset()
        wavePath.moveTo(0f, centerY + sin(angle) * WAVE_AMPLITUDE)
        for (x in 2..size.width.toInt() + 1 step 2) {
            wavePath.lineTo(x.toFloat(), centerY + sin(x * WAVE_FREQUENCY + angle) * WAVE_AMPLITUDE)
        }

        drawPath(
            path = wavePath,
            color = inactiveColor,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f, cap = StrokeCap.Round)
        )

        clipRect(right = progressPx) {
            drawPath(
                path = wavePath,
                color = activeColor,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 6f, cap = StrokeCap.Round)
            )
        }

        val thumbY = centerY + sin(progressPx * WAVE_FREQUENCY + angle) * WAVE_AMPLITUDE
        drawCircle(
            color = thumbColor,
            radius = 16f,
            center = Offset(progressPx, thumbY)
        )
    }
}
