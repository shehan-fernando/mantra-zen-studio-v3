package com.mantramilestone.zen.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.zenDataStore: DataStore<Preferences> by preferencesDataStore(name = "mantra_zen_prefs")

@Immutable
data class EmergencyContact(
    val name: String = "",
    val phoneNumber: String = ""
) {
    val isConfigured: Boolean
        get() = phoneNumber.isNotBlank() || name.isNotBlank()
}

@Immutable
data class SavedDndSnapshot(
    val hasSnapshot: Boolean = false,
    val interruptionFilter: Int = -1,
    val priorityCategories: Int = 0,
    val priorityCallSenders: Int = 0,
    val priorityMessageSenders: Int = 0,
    val suppressedVisualEffects: Int = 0
)

class ZenPreferencesRepository(private val context: Context) {

    private object Keys {
        val CONTACT_NAME = stringPreferencesKey("allowed_contact_name")
        val CONTACT_PHONE = stringPreferencesKey("allowed_contact_phone")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")

        val HAS_DND_SNAPSHOT = booleanPreferencesKey("has_dnd_snapshot")
        val PREV_INTERRUPTION_FILTER = intPreferencesKey("prev_interruption_filter")
        val PREV_PRIORITY_CATEGORIES = intPreferencesKey("prev_priority_categories")
        val PREV_PRIORITY_CALL_SENDERS = intPreferencesKey("prev_priority_call_senders")
        val PREV_PRIORITY_MESSAGE_SENDERS = intPreferencesKey("prev_priority_message_senders")
        val PREV_SUPPRESSED_VISUALS = intPreferencesKey("prev_suppressed_visuals")
    }

    val emergencyContactFlow: Flow<EmergencyContact> = context.zenDataStore.data.map { prefs ->
        EmergencyContact(
            name = prefs[Keys.CONTACT_NAME].orEmpty(),
            phoneNumber = prefs[Keys.CONTACT_PHONE].orEmpty()
        )
    }

    val onboardingDismissedFlow: Flow<Boolean> = context.zenDataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_DISMISSED] ?: false
    }

    suspend fun getEmergencyContact(): EmergencyContact = emergencyContactFlow.first()

    suspend fun saveEmergencyContact(name: String, phoneNumber: String) {
        context.zenDataStore.edit { prefs ->
            prefs[Keys.CONTACT_NAME] = name.trim()
            prefs[Keys.CONTACT_PHONE] = phoneNumber.trim()
        }
    }

    suspend fun clearEmergencyContact() {
        context.zenDataStore.edit { prefs ->
            prefs[Keys.CONTACT_NAME] = ""
            prefs[Keys.CONTACT_PHONE] = ""
        }
    }

    suspend fun setOnboardingDismissed(dismissed: Boolean) {
        context.zenDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DISMISSED] = dismissed
        }
    }

    suspend fun saveDndSnapshot(snapshot: SavedDndSnapshot) {
        context.zenDataStore.edit { prefs ->
            prefs[Keys.HAS_DND_SNAPSHOT] = snapshot.hasSnapshot
            prefs[Keys.PREV_INTERRUPTION_FILTER] = snapshot.interruptionFilter
            prefs[Keys.PREV_PRIORITY_CATEGORIES] = snapshot.priorityCategories
            prefs[Keys.PREV_PRIORITY_CALL_SENDERS] = snapshot.priorityCallSenders
            prefs[Keys.PREV_PRIORITY_MESSAGE_SENDERS] = snapshot.priorityMessageSenders
            prefs[Keys.PREV_SUPPRESSED_VISUALS] = snapshot.suppressedVisualEffects
        }
    }

    suspend fun getDndSnapshot(): SavedDndSnapshot {
        val prefs = context.zenDataStore.data.first()
        return SavedDndSnapshot(
            hasSnapshot = prefs[Keys.HAS_DND_SNAPSHOT] ?: false,
            interruptionFilter = prefs[Keys.PREV_INTERRUPTION_FILTER] ?: -1,
            priorityCategories = prefs[Keys.PREV_PRIORITY_CATEGORIES] ?: 0,
            priorityCallSenders = prefs[Keys.PREV_PRIORITY_CALL_SENDERS] ?: 0,
            priorityMessageSenders = prefs[Keys.PREV_PRIORITY_MESSAGE_SENDERS] ?: 0,
            suppressedVisualEffects = prefs[Keys.PREV_SUPPRESSED_VISUALS] ?: 0
        )
    }

    suspend fun clearDndSnapshot() {
        context.zenDataStore.edit { prefs ->
            prefs[Keys.HAS_DND_SNAPSHOT] = false
        }
    }
}
