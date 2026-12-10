package com.isle.companion.ui.component

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * 图片选择器：支持「相册」与「拍照」两种来源。
 * 返回一个可调用的函数，调用后弹出选择对话框。
 */
@Composable
fun rememberImagePicker(
    title: String = "选择头像来源",
    onPicked: (Uri) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDialog by remember { mutableStateOf(false) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }

    val pickMedia = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onPicked) }

    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uriStr = pendingCameraUriString
        pendingCameraUriString = null
        if (success && uriStr != null) {
            onPicked(Uri.parse(uriStr))
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(title) },
            text = { Text("从相册选择，或使用相机拍摄。") },
            confirmButton = {
                TextButton(onClick = {
                    showDialog = false
                    runCatching {
                        pickMedia.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }.onFailure {
                        Toast.makeText(context, "无法打开系统相册", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("相册") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDialog = false
                    scope.launch {
                        val uri = withContext(Dispatchers.IO) {
                            val captureDir = File(context.cacheDir, "captures").apply { mkdirs() }
                            val now = System.currentTimeMillis()
                            captureDir.listFiles()?.forEach { old ->
                                if (now - old.lastModified() > 24 * 60 * 60 * 1000L) old.delete()
                            }
                            val file = File(captureDir, "cap_${UUID.randomUUID()}.jpg")
                            FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                        }
                        pendingCameraUriString = uri.toString()
                        runCatching {
                            takePicture.launch(uri)
                        }.onFailure {
                            pendingCameraUriString = null
                            Toast.makeText(context, "未找到可用的相机应用", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text("拍照") }
            }
        )
    }

    return { showDialog = true }
}
