package com.mantramilestone.zen.zen

import androidx.compose.runtime.Immutable
import com.mantramilestone.zen.data.EmergencyContact
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class ZenSessionSnapshot(
    val isZenActive: Boolean = false,
    val activeContact: EmergencyContact = EmergencyContact(),
    val isEmergencyBypassActive: Boolean = false,
    val lastBypassSource: String? = null
)

object ZenSessionState {

    private val _state = MutableStateFlow(ZenSessionSnapshot())
    val state: StateFlow<ZenSessionSnapshot> = _state.asStateFlow()

    val isZenActive: Boolean
        get() = _state.value.isZenActive

    val activeContact: EmergencyContact
        get() = _state.value.activeContact

    fun setZenActive(active: Boolean, contact: EmergencyContact) {
        _state.update {
            it.copy(
                isZenActive = active,
                activeContact = contact,
                isEmergencyBypassActive = if (!active) false else it.isEmergencyBypassActive,
                lastBypassSource = if (!active) null else it.lastBypassSource
            )
        }
    }

    fun updateContact(contact: EmergencyContact) {
        _state.update { it.copy(activeContact = contact) }
    }

    fun setEmergencyBypass(active: Boolean, source: String? = null) {
        _state.update {
            it.copy(
                isEmergencyBypassActive = active,
                lastBypassSource = if (active) source else null
            )
        }
    }
}
