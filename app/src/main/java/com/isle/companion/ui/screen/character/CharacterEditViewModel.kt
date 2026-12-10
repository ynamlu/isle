package com.isle.companion.ui.screen.character

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.isle.companion.data.local.entity.CharacterEntity
import com.isle.companion.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CharacterEditState(
    val id: Long = 0,
    val name: String = "",
    // 默认使用中性关系类型；「恋人」定位已从产品中下线
    val relationType: String = "bestie",
    val personality: String = "",
    val bio: String = "",
    val speakingStyle: String = "",
    val greeting: String = "",
    val avatarPath: String? = null,
    val isDefault: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isDirty: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false
) {
    val isNew: Boolean get() = id == 0L
    val canSave: Boolean get() = name.isNotBlank() && !isSaving && !isLoading
    val canDelete: Boolean get() = id > 0 && !isDefault && !isSaving
}

class CharacterEditViewModel(
    private val container: AppContainer,
    private val characterId: Long
) : ViewModel() {

    private var initialSnapshot = CharacterEditState(id = characterId)
    private val _state = MutableStateFlow(CharacterEditState(id = characterId, isLoading = characterId > 0))
    val state: StateFlow<CharacterEditState> = _state.asStateFlow()

    init {
        if (characterId > 0) {
            viewModelScope.launch {
                val loaded = container.characterRepository.get(characterId)?.let { entity ->
                    CharacterEditState(
                        id = entity.id,
                        name = entity.name,
                        relationType = entity.relationType,
                        personality = entity.personality,
                        bio = entity.bio,
                        speakingStyle = entity.speakingStyle,
                        greeting = entity.greeting,
                        avatarPath = entity.avatarPath,
                        isDefault = entity.isDefault,
                        isLoading = false
                    )
                } ?: CharacterEditState(id = 0L, isLoading = false)
                initialSnapshot = loaded
                _state.value = loaded
            }
        }
    }

    private fun updateField(transform: (CharacterEditState) -> CharacterEditState) {
        _state.update { current ->
            val next = transform(current)
            next.copy(isDirty = hasChanges(next, initialSnapshot))
        }
    }

    private fun hasChanges(a: CharacterEditState, b: CharacterEditState): Boolean =
        a.name != b.name ||
            a.relationType != b.relationType ||
            a.personality != b.personality ||
            a.bio != b.bio ||
            a.speakingStyle != b.speakingStyle ||
            a.greeting != b.greeting ||
            a.avatarPath != b.avatarPath

    fun updateName(value: String) = updateField { it.copy(name = value) }
    fun updateRelationType(value: String) = updateField { it.copy(relationType = value) }
    fun updatePersonality(value: String) = updateField { it.copy(personality = value) }
    fun updateBio(value: String) = updateField { it.copy(bio = value) }
    fun updateSpeakingStyle(value: String) = updateField { it.copy(speakingStyle = value) }
    fun updateGreeting(value: String) = updateField { it.copy(greeting = value) }

    fun importAvatar(uri: Uri) {
        viewModelScope.launch {
            val path = container.avatarStorage.importFromUri(uri) ?: return@launch
            val old = _state.value.avatarPath
            if (old != null && old != path && old != initialSnapshot.avatarPath) {
                container.avatarStorage.delete(old)
            }
            updateField { it.copy(avatarPath = path) }
        }
    }

    fun clearAvatar() {
        val old = _state.value.avatarPath
        if (old != null && old != initialSnapshot.avatarPath) {
            container.avatarStorage.delete(old)
        }
        updateField { it.copy(avatarPath = null) }
    }

    fun save() {
        val current = _state.value
        if (!current.canSave) return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            runCatching {
                container.characterRepository.save(
                    CharacterEntity(
                        id = current.id,
                        name = current.name.trim(),
                        relationType = current.relationType,
                        personality = current.personality.trim(),
                        bio = current.bio.trim(),
                        speakingStyle = current.speakingStyle.trim(),
                        greeting = current.greeting.trim(),
                        avatarPath = current.avatarPath,
                        isDefault = current.isDefault
                    )
                )
            }.onSuccess {
                _state.update { it.copy(isSaving = false, isDirty = false, saved = true) }
            }.onFailure {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    fun delete() {
        val current = _state.value
        if (!current.canDelete) return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val entity = container.characterRepository.get(current.id)
            if (entity != null) {
                container.characterRepository.delete(entity)
                _state.update { it.copy(isSaving = false, isDirty = false, deleted = true) }
            } else {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }
}
