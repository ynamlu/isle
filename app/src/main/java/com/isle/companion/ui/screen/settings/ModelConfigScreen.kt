package com.isle.companion.ui.screen.settings

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.isle.companion.di.appContainer
import com.isle.companion.ui.component.keyboardRetryOnFocus
import com.isle.companion.ui.theme.GlassCard
import com.isle.companion.ui.theme.IsleRadius
import com.isle.companion.ui.theme.isleBackground
import com.isle.companion.ui.theme.liquidGlass
import com.isle.companion.ui.theme.liquidGlassSource
import com.isle.companion.ui.theme.rememberLiquidGlassState
import kotlinx.coroutines.delay

/**
 * 二级页面：模型服务配置（API Key / 地址 / 模型）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelConfigScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val container = context.appContainer
    val viewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory { initializer { SettingsViewModel(container) } }
    )
    val settings by viewModel.settings.collectAsState()
    val testState by viewModel.testState.collectAsState()
    val models by viewModel.models.collectAsState()
    val loadingModels by viewModel.loadingModels.collectAsState()
    val modelListError by viewModel.modelListError.collectAsState()
    var apiKeyVisible by remember { mutableStateOf(false) }

    // 本地草稿态：输入时不立即 trim 或异步覆写 DataStore，避免中文输入法下跳光标。
    var initialized by remember { mutableStateOf(false) }
    var apiKeyDraft by remember { mutableStateOf("") }
    var baseUrlDraft by remember { mutableStateOf("") }
    var modelDraft by remember { mutableStateOf("") }
    var maxTokensText by remember { mutableStateOf(settings.maxTokens.toString()) }

    LaunchedEffect(settings) {
        if (!initialized && (settings.apiKey.isNotEmpty() || settings.baseUrl.isNotEmpty() || settings.model.isNotEmpty() || settings.maxTokens != 1024)) {
            apiKeyDraft = settings.apiKey
            baseUrlDraft = settings.baseUrl
            modelDraft = settings.model
            maxTokensText = settings.maxTokens.toString()
            initialized = true
        }
    }
    LaunchedEffect(Unit) {
        delay(80)
        if (!initialized) {
            apiKeyDraft = settings.apiKey
            baseUrlDraft = settings.baseUrl
            modelDraft = settings.model
            maxTokensText = settings.maxTokens.toString()
            initialized = true
        }
    }

    LaunchedEffect(apiKeyDraft, initialized) {
        if (!initialized) return@LaunchedEffect
        if (apiKeyDraft.trim() == settings.apiKey) return@LaunchedEffect
        delay(350)
        viewModel.updateApiKey(apiKeyDraft)
    }

    LaunchedEffect(baseUrlDraft, initialized) {
        if (!initialized) return@LaunchedEffect
        if (baseUrlDraft.trim() == settings.baseUrl) return@LaunchedEffect
        delay(350)
        viewModel.updateBaseUrl(baseUrlDraft)
    }

    LaunchedEffect(modelDraft, initialized) {
        if (!initialized) return@LaunchedEffect
        if (modelDraft.trim() == settings.model) return@LaunchedEffect
        delay(350)
        viewModel.updateModel(modelDraft)
    }

    fun flushDrafts() {
        if (!initialized) return
        if (apiKeyDraft.trim() != settings.apiKey) viewModel.updateApiKey(apiKeyDraft)
        if (baseUrlDraft.trim() != settings.baseUrl) viewModel.updateBaseUrl(baseUrlDraft)
        if (modelDraft.trim() != settings.model) viewModel.updateModel(modelDraft)
        maxTokensText.toIntOrNull()?.takeIf { it in 128..8192 }?.let { value ->
            if (value != settings.maxTokens) viewModel.updateMaxTokens(value)
        }
    }

    DisposableEffect(Unit) {
        onDispose { flushDrafts() }
    }

    var showModelPicker by remember { mutableStateOf(false) }
    var modelQuery by remember { mutableStateOf("") }

    val baseUrlTrimmed = baseUrlDraft.trim()
    val baseUrlInvalid = baseUrlTrimmed.isNotEmpty() &&
        !baseUrlTrimmed.startsWith("http://") &&
        !baseUrlTrimmed.startsWith("https://")
    val parsedMaxTokens = maxTokensText.toIntOrNull()
    val maxTokensInvalid = maxTokensText.isNotEmpty() && (parsedMaxTokens == null || parsedMaxTokens !in 128..8192)
    val testing = testState is ConnectionTestState.Testing

    val hazeState = rememberLiquidGlassState()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                modifier = Modifier.liquidGlass(hazeState),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("模型服务") },
                navigationIcon = {
                    IconButton(onClick = {
                        flushDrafts()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .isleBackground()
                .liquidGlassSource(hazeState)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 12.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("接口配置", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "兼容 OpenAI 协议的任意服务：OpenAI / DeepSeek / 通义千问 / 本地 Ollama 等；配置仅保存在本机",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        shape = IsleRadius.field,
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        label = { Text("API Key") },
                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                        singleLine = true,
                        visualTransformation = if (apiKeyVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (apiKeyDraft.isEmpty()) {
                                    IconButton(onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val pasted = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                                        if (!pasted.isNullOrBlank()) {
                                            apiKeyDraft = pasted
                                            viewModel.updateApiKey(pasted)
                                        } else {
                                            Toast.makeText(context, "剪贴板为空", Toast.LENGTH_SHORT).show()
                                        }
                                    }) {
                                        Icon(Icons.Filled.ContentPaste, contentDescription = "粘贴 API Key")
                                    }
                                } else {
                                    IconButton(onClick = {
                                        apiKeyDraft = ""
                                        viewModel.updateApiKey("")
                                    }) {
                                        Icon(Icons.Filled.Close, contentDescription = "清空 API Key")
                                    }
                                }
                                IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                                    Icon(
                                        imageVector = if (apiKeyVisible) {
                                            Icons.Filled.VisibilityOff
                                        } else {
                                            Icons.Filled.Visibility
                                        },
                                        contentDescription = if (apiKeyVisible) "隐藏 API Key" else "显示 API Key"
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().keyboardRetryOnFocus()
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        shape = IsleRadius.field,
                        value = baseUrlDraft,
                        onValueChange = { baseUrlDraft = it },
                        label = { Text("API 地址") },
                        placeholder = { Text("https://api.openai.com/v1") },
                        singleLine = true,
                        isError = baseUrlInvalid,
                        supportingText = {
                            Text(
                                if (baseUrlInvalid) {
                                    "地址需以 https:// 或 http:// 开头"
                                } else {
                                    "填到 /v1 即可；也支持完整 .../chat/completions 地址；本地服务可用 http://"
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth().keyboardRetryOnFocus()
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        shape = IsleRadius.field,
                        value = modelDraft,
                        onValueChange = { modelDraft = it },
                        label = { Text("模型 ID") },
                        singleLine = true,
                        placeholder = { Text("gpt-4o-mini / deepseek-v4.1-flash-1017") },
                        modifier = Modifier.fillMaxWidth().keyboardRetryOnFocus()
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        shape = IsleRadius.field,
                        value = maxTokensText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(4)
                            maxTokensText = digits
                            digits.toIntOrNull()?.let { value ->
                                if (value in 128..8192) viewModel.updateMaxTokens(value)
                            }
                        },
                        label = { Text("最大回复 tokens") },
                        singleLine = true,
                        isError = maxTokensInvalid,
                        supportingText = {
                            Text(
                                if (maxTokensInvalid) "请输入 128 ~ 8192 之间的数值" else "有效范围 128 ~ 8192（默认 1024）"
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().keyboardRetryOnFocus()
                    )

                    Spacer(Modifier.height(8.dp))

                    val effectiveUrlPreview = baseUrlTrimmed.ifBlank { settings.effectiveBaseUrl }
                    val effectiveModelPreview = modelDraft.trim().ifBlank { settings.effectiveModel }
                    Text(
                        text = "当前生效：$effectiveUrlPreview · $effectiveModelPreview",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(16.dp))
                    Text("快速切换服务", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(providerPresets) { preset ->
                            val selected = effectiveUrlPreview.trimEnd('/')
                                .equals(preset.baseUrl.trimEnd('/'), ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    baseUrlDraft = preset.baseUrl
                                    modelDraft = preset.model
                                    viewModel.applyPreset(preset.baseUrl, preset.model)
                                },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "切换服务后请确认 Key 与新地址匹配；本地服务通常可留空 Key。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(14.dp))
                    Text("可用模型", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                flushDrafts()
                                viewModel.loadModels(apiKeyDraft, baseUrlDraft, modelDraft)
                            },
                            enabled = !loadingModels && !baseUrlInvalid
                        ) {
                            if (loadingModels) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (loadingModels) "获取中…" else "获取模型列表")
                        }
                    }
                    if (models.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(onClick = { showModelPicker = true }) {
                                Text("选择模型")
                            }
                            Text(
                                text = "当前：$effectiveModelPreview",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    modelListError?.let { message ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                flushDrafts()
                                viewModel.testConnection(apiKeyDraft, baseUrlDraft, modelDraft)
                            },
                            enabled = !testing && !baseUrlInvalid
                        ) {
                            if (testing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (testing) "测试中…" else "测试连接")
                        }
                    }

                    when (val state = testState) {
                        is ConnectionTestState.Success -> {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        is ConnectionTestState.Error -> {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        else -> Unit
                    }

                    if (settings.usingBuiltInKey) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "API Key 使用 local.properties 注入的内置配置，可直接开始对话；填写自己的 Key 后将优先使用你的配置。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Text(
                text = "提示：API Key 属于敏感信息，请勿分享给他人。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }

    if (showModelPicker) {
        val filtered = remember(models, modelQuery) {
            val q = modelQuery.trim()
            if (q.isBlank()) models else models.filter { it.contains(q, ignoreCase = true) }
        }
        AlertDialog(
            onDismissRequest = { showModelPicker = false },
            title = { Text("选择模型") },
            text = {
                Column {
                    OutlinedTextField(
                        value = modelQuery,
                        onValueChange = { modelQuery = it },
                        singleLine = true,
                        label = { Text("搜索模型") },
                        trailingIcon = if (modelQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { modelQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "清空搜索")
                                }
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth().keyboardRetryOnFocus()
                    )
                    Spacer(Modifier.height(8.dp))
                    if (filtered.isEmpty()) {
                        Text("没有匹配的模型", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                            items(filtered, key = { it }) { id ->
                                TextButton(
                                    onClick = {
                                        modelDraft = id
                                        viewModel.updateModel(id)
                                        showModelPicker = false
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = id,
                                        color = if (id == modelDraft.trim().ifBlank { settings.effectiveModel }) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showModelPicker = false }) { Text("关闭") }
            }
        )
    }
}

private data class ProviderPreset(
    val label: String,
    val baseUrl: String,
    val model: String
)

private val providerPresets = listOf(
    ProviderPreset("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
    ProviderPreset("DeepSeek", "https://api.deepseek.com/v1", "deepseek-flash"),
    ProviderPreset("通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen-plus"),
    ProviderPreset("千问 MaaS", "https://maas.qianwenaiapi.com/compatible-mode/v1", "deepseek-v4.1-flash-1017"),
    ProviderPreset("本地 Ollama", "http://10.0.2.2:11434/v1", "llama3.1")
)
