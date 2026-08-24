package com.rinplayer.app.service

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.rinplayer.app.AppTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 悬浮字幕窗：
 * - 拖动柄（左上角）拖动整个窗口
 * - 中间显示当前字幕
 * - 回到应用按钮 + 右上角关闭按钮（加大点击热区）
 * - 字体颜色跟随当前主题主色
 * 用普通 View 构建（Service 内直接 addView 到 WindowManager）。
 */
class FloatingSubtitleOverlay(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var rootView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var subtitleTextView: TextView? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var currentPrimaryArgb: Int = 0xFF1B5E20.toInt()

    val isShowing: Boolean get() = rootView != null

    fun show(text: String?) {
        if (rootView == null) {
            val view = buildView()
            rootView = view
            layoutParams = buildLayoutParams().also {
                windowManager.addView(view, it)
            }
            // 订阅主题主色变化，实时更新字体颜色
            scope.launch {
                AppTheme.primaryArgb.collect { argb ->
                    currentPrimaryArgb = argb
                    applyThemeColor()
                }
            }
        }
        subtitleTextView?.text = text ?: ""
        applyThemeColor()
    }

    fun updateText(text: String?) {
        subtitleTextView?.text = text ?: ""
    }

    fun dismiss() {
        scope.cancel()
        rootView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        rootView = null
        layoutParams = null
    }

    private fun applyThemeColor() {
        subtitleTextView?.setTextColor(currentPrimaryArgb)
    }

    private fun buildLayoutParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 120
        }
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    private fun buildView(): LinearLayout {
        val density = context.resources.displayMetrics.density

        // 拖动柄（加大点击/拖动热区）
        val dragHandle = TextView(context).apply {
            text = "⋮⋮"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }

        // 字幕文本
        val subtitle = TextView(context).apply {
            textSize = 16f
            setTextColor(currentPrimaryArgb)
            maxLines = 2
            gravity = Gravity.CENTER_VERTICAL
        }
        subtitleTextView = subtitle

        // 回到应用按钮（大热区）
        val openButton = TextView(context).apply {
            text = "◉"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setOnClickListener {
                val intent = Intent(context, com.rinplayer.app.MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                runCatching { context.startActivity(intent) }
            }
        }

        // 关闭按钮（大热区）
        val closeButton = TextView(context).apply {
            text = "✕"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setOnClickListener { dismiss() }
        }

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(4), dp(4))
            addView(
                dragHandle,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
            )
            addView(
                subtitle,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
            )
            addView(
                openButton,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(4) }
            )
            addView(
                closeButton,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }

        val background = GradientDrawable().apply {
            cornerRadius = (14 * density)
            setColor(0xCC111111.toInt())
        }
        row.background = background

        // 拖动柄拖动整个窗口
        var startX = 0
        var startY = 0
        var startTouchRawX = 0f
        var startTouchRawY = 0f
        dragHandle.setOnTouchListener { _, event ->
            val params = layoutParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    startTouchRawX = event.rawX
                    startTouchRawY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - startTouchRawX).toInt()
                    params.y = startY + (event.rawY - startTouchRawY).toInt()
                    runCatching { windowManager.updateViewLayout(row, params) }
                    true
                }
                else -> true
            }
        }

        // 阴影增强可读性
        row.elevation = (6 * density)

        return row
    }
}