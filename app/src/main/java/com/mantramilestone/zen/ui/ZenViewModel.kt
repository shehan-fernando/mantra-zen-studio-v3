package com.mantramilestone.zen.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mantramilestone.zen.MantraZenApp
import com.mantramilestone.zen.data.EmergencyContact
import com.mantramilestone.zen.zen.PermissionChecker
import com.mantramilestone.zen.zen.ZenForegroundService
import com.mantramilestone.zen.zen.ZenPermissionStatus
import com.mantramilestone.zen.zen.ZenSessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ZenUiState(
    val isZenActive: Boolean = false,
    val emergencyContact: EmergencyContact = EmergencyContact(),
    val permissions: ZenPermissionStatus = ZenPermissionStatus(),
    val showSettingsSheet: Boolean = false,
    val showOnboardingSheet: Boolean = false,
    val isWebLoading: Boolean = true,
    val statusBannerMessage: String? = null
)

class ZenViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MantraZenApp
    private val repository = app.preferencesRepository

    private val _uiState = MutableStateFlow(ZenUiState())
    val uiState: StateFlow<ZenUiState> = _uiState.asStateFlow()

    init {
        app.zenPolicyController.restoreDndIfOrphaned()
        refreshPermissions()

        viewModelScope.launch {
            combine(
                repository.emergencyContactFlow,
                repository.onboardingDismissedFlow,
                ZenSessionState.state
            ) { contact, onboardingDismissed, session ->
                Triple(contact, onboardingDismissed, session)
            }.collect { (contact, onboardingDismissed, session) ->
                ZenSessionState.updateContact(contact)
                val perms = PermissionChecker.getStatus(app)
                _uiState.update { current ->
                    current.copy(
                        isZenActive = session.isZenActive,
                        emergencyContact = contact,
                        permissions = perms,
                        showOnboardingSheet = current.showOnboardingSheet ||
                            (!onboardingDismissed && !perms.allCoreGranted)
                    )
                }
            }
        }
    }

    fun refreshPermissions() {
        val perms = PermissionChecker.getStatus(app)
        _uiState.update { it.copy(permissions = perms) }
    }

    fun enterZenMode(overridePhone: String? = null, overrideName: String? = null) {
        viewModelScope.launch {
            val saved = repository.getEmergencyContact()
            val effectiveContact = EmergencyContact(
                name = overrideName?.takeIf { it.isNotBlank() } ?: saved.name,
                phoneNumber = overridePhone?.takeIf { it.isNotBlank() } ?: saved.phoneNumber
            )
            ZenForegroundService.start(app, effectiveContact)
            _uiState.update {
                it.copy(
                    isZenActive = true,
                    showSettingsSheet = false,
                    statusBannerMessage = null
                )
            }
        }
    }

    fun exitZenMode() {
        ZenForegroundService.stop(app)
        _uiState.update { it.copy(isZenActive = false) }
    }

    fun saveEmergencyContact(name: String, phone: String) {
        viewModelScope.launch {
            repository.saveEmergencyContact(name, phone)
            _uiState.update {
                it.copy(statusBannerMessage = "Allowed emergency contact saved.")
            }
        }
    }

    fun clearEmergencyContact() {
        viewModelScope.launch {
            repository.clearEmergencyContact()
            _uiState.update {
                it.copy(statusBannerMessage = "Emergency contact cleared. All calls will be silenced in Zen Mode.")
            }
        }
    }

    fun openSettingsSheet() {
        refreshPermissions()
        _uiState.update { it.copy(showSettingsSheet = true, statusBannerMessage = null) }
    }

    fun closeSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = false) }
    }

    fun openOnboardingSheet() {
        refreshPermissions()
        _uiState.update { it.copy(showOnboardingSheet = true, showSettingsSheet = false) }
    }

    fun dismissOnboardingSheet() {
        viewModelScope.launch {
            repository.setOnboardingDismissed(true)
            _uiState.update { it.copy(showOnboardingSheet = false) }
        }
    }

    fun setWebLoading(loading: Boolean) {
        _uiState.update { it.copy(isWebLoading = loading) }
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ZenViewModel(application) as T
                }
            }
    }
}
