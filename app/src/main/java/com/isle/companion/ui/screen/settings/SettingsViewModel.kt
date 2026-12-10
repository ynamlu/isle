package com.isle.companion.ui.screen.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.isle.companion.data.prefs.AiSettings
import com.isle.companion.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Success(val message: String) : ConnectionTestState
    data class Error(val message: String) : ConnectionTestState
}

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<AiSettings> =
        container.settingsRepository.settings
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                AiSettings()
            )

    fun updateApiKey(value: String) = viewModelScope.launch {
        container.settingsRepository.updateApiKey(value.trim())
        clearTransientResults()
    }

    fun updateBaseUrl(value: String) = viewModelScope.launch {
        container.settingsRepository.updateBaseUrl(value.trim())
        clearTransientResults()
    }

    fun updateModel(value: String) = viewModelScope.launch {
        container.settingsRepository.updateModel(value.trim())
        clearTransientResults()
    }

    fun updateTemperature(value: Double) = viewModelScope.launch {
        container.settingsRepository.updateTemperature(value)
    }

    fun updateMaxTokens(value: Int) = viewModelScope.launch {
        container.settingsRepository.updateMaxTokens(value)
    }

    private val _testState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val testState: StateFlow<ConnectionTestState> = _testState.asStateFlow()

    private val _models = MutableStateFlow<List<String>>(emptyList())
    val models: StateFlow<List<String>> = _models.asStateFlow()

    private val _loadingModels = MutableStateFlow(false)
    val loadingModels: StateFlow<Boolean> = _loadingModels.asStateFlow()

    private val _modelListError = MutableStateFlow<String?>(null)
    val modelListError: StateFlow<String?> = _modelListError.asStateFlow()

    private fun clearTransientResults() {
        if (_testState.value !is ConnectionTestState.Testing) {
            _testState.value = ConnectionTestState.Idle
        }
        _modelListError.value = null
    }

    /** 从当前地址拉取 /models，供设置页点选切换。 */
    fun loadModels(
        overrideApiKey: String? = null,
        overrideBaseUrl: String? = null,
        overrideModel: String? = null
    ) {
        if (_loadingModels.value) return
        viewModelScope.launch {
            val base = settings.value
            val current = base.copy(
                apiKey = overrideApiKey?.trim() ?: base.apiKey,
                baseUrl = overrideBaseUrl?.trim() ?: base.baseUrl,
                model = overrideModel?.trim() ?: base.model
            )
            if (current.effectiveBaseUrl.isBlank()) {
                _modelListError.value = "请先填写 API 地址"
                return@launch
            }
            if (current.requiresApiKey && current.effectiveApiKey.isBlank()) {
                _modelListError.value = "请先填写 API Key"
                return@launch
            }
            _loadingModels.value = true
            _modelListError.value = null
            container.openAiClient.listModels(current)
                .onSuccess { list ->
                    _models.value = list
                    if (list.isEmpty()) _modelListError.value = "服务没有返回可用模型"
                }
                .onFailure { error ->
                    _models.value = emptyList()
                    _modelListError.value = error.message ?: "获取模型列表失败"
                }
            _loadingModels.value = false
        }
    }

    fun applyPreset(baseUrl: String, model: String) {
        viewModelScope.launch {
            container.settingsRepository.updateBaseUrl(baseUrl)
            container.settingsRepository.updateModel(model)
            _models.value = emptyList()
            _modelListError.value = null
            _testState.value = ConnectionTestState.Idle
        }
    }

    fun testConnection(
        overrideApiKey: String? = null,
        overrideBaseUrl: String? = null,
        overrideModel: String? = null
    ) {
        if (_testState.value is ConnectionTestState.Testing) return
        viewModelScope.launch {
            val base = settings.value
            val current = base.copy(
                apiKey = overrideApiKey?.trim() ?: base.apiKey,
                baseUrl = overrideBaseUrl?.trim() ?: base.baseUrl,
                model = overrideModel?.trim() ?: base.model
            )
            if (current.effectiveBaseUrl.isBlank()) {
                _testState.value = ConnectionTestState.Error("请先填写 API 地址")
                return@launch
            }
            if (current.requiresApiKey && current.effectiveApiKey.isBlank()) {
                _testState.value = ConnectionTestState.Error("请先填写 API Key")
                return@launch
            }
            _testState.value = ConnectionTestState.Testing
            val result = container.openAiClient.testConnection(current)
            _testState.value = result.fold(
                onSuccess = { ConnectionTestState.Success(it) },
                onFailure = { ConnectionTestState.Error(it.message ?: "连接失败，请检查地址与 Key") }
            )
        }
    }

    /** 演示数据：恢复演示角色、记忆与示例对话。 */
    fun resetDemoData(onDone: () -> Unit = {}) = viewModelScope.launch {
        container.demoDataSeeder.reset()
        onDone()
    }
}
