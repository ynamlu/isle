package com.isle.companion.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * 液态玻璃：真实背景模糊（backdrop blur）+ 磨砂颗粒。
 * 在 Android 12 以下或低内存设备上自动降级为高不透明度半透明底色，保证清晰度与帧率。
 *
 * 用法：
 *   1. 内容容器加 `Modifier.liquidGlassSource(state)`（作为模糊来源）
 *   2. 悬浮在内容之上的栏（顶栏 / 输入栏）加 `Modifier.liquidGlass(state)`
 */
@Composable
fun rememberLiquidGlassState(): HazeState = rememberHazeState()

fun Modifier.liquidGlassSource(state: HazeState): Modifier = hazeSource(state = state)

@Composable
private fun rememberSupportsHardwareBlur(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            false
        } else {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.isLowRamDevice != true
        }
    }
}

/**
 * 缓存磨砂玻璃样式，避免每次重组重建对象；16dp 模糊半径在清晰度与 60fps 滚动间更均衡。
 */
@Composable
fun glassStyle(): HazeBlurStyle {
    val dark = isSystemInDarkTheme()
    return remember(dark) {
        HazeBlurStyle {
            blurRadius(16.dp)
            noiseFactor(0.05f)
            backgroundColor(
                if (dark) Color(0xFF1B1824).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.26f)
            )
        }
    }
}

@Composable
fun Modifier.liquidGlass(state: HazeState): Modifier {
    val dark = isSystemInDarkTheme()
    return if (rememberSupportsHardwareBlur()) {
        hazeBlur(
            input = HazeInput.Backdrop(state),
            style = glassStyle()
        )
    } else {
        background(
            if (dark) Color(0xFF1B1824).copy(alpha = 0.90f) else Color(0xFFF9F7FF).copy(alpha = 0.90f)
        )
    }
}
