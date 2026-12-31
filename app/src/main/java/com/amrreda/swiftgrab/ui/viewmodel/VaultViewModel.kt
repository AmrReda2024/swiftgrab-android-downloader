package com.amrreda.swiftgrab.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amrreda.swiftgrab.SwiftGrabApp
import com.amrreda.swiftgrab.data.local.DownloadTaskEntity
import com.amrreda.swiftgrab.data.local.TaskWithSegments
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VaultViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SwiftGrabApp
    private val settingsRepository = app.settingsRepository
    private val repository = app.repository

    val vaultTasks: StateFlow<List<TaskWithSegments>> = repository.observeVaultTasks()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _isChangingPin = MutableStateFlow(false)
    val isChangingPin: StateFlow<Boolean> = _isChangingPin.asStateFlow()

    fun unlockWithBiometrics() {
        _authError.value = null
        _isUnlocked.value = true
    }

    fun lock() {
        _isUnlocked.value = false
        _isChangingPin.value = false
        _authError.value = null
    }

    fun startChangePin() {
        _isChangingPin.value = true
        _authError.value = null
    }

    fun cancelChangePin() {
        _isChangingPin.value = false
        _authError.value = null
    }

    fun verifyPin(pin: String, errorText: String) {
        viewModelScope.launch {
            if (settingsRepository.verifyVaultPin(pin)) {
                _authError.value = null
                _isUnlocked.value = true
            } else {
                _authError.value = errorText
            }
        }
    }

    fun saveNewPin(pin: String) {
        viewModelScope.launch {
            settingsRepository.setVaultPin(pin)
            _authError.value = null
            _isChangingPin.value = false
            _isUnlocked.value = true
        }
    }

    suspend fun getCompletedPublicTasks(): List<DownloadTaskEntity> {
        return repository.getCompletedPublicTasks()
    }

    fun importTaskToVault(taskId: Long, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repository.moveTaskToVault(taskId)
            onDone(ok)
        }
    }
}
