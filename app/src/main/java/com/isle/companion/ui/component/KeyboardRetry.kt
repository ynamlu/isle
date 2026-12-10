package com.isle.companion.ui.component

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.delay

/**
 * 部分第三方输入法（例如懒加载的插件式输入法）在第一次获得焦点时
 * 可能没有及时弹出键盘。这里在键盘尚未出现时做温和重试，
 * 一旦系统 IME 可见即停止，避免用户主动收起键盘后再次被强行弹出。
 */
@OptIn(ExperimentalLayoutApi::class)
fun Modifier.keyboardRetryOnFocus(): Modifier = composed {
    val keyboard = LocalSoftwareKeyboardController.current
    val imeVisible by rememberUpdatedState(WindowInsets.isImeVisible)
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(focused) {
        if (!focused) return@LaunchedEffect
        for (waitMs in longArrayOf(120L, 300L, 600L)) {
            delay(waitMs)
            if (imeVisible) break
            keyboard?.show()
        }
    }

    onFocusChanged { focused = it.isFocused }
}
