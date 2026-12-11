package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AudioPreset
import com.example.model.ConnectedAudioDevice
import com.example.model.DeviceAudioProfile
import com.example.model.OutputMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.clearBoostDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "clearboost_device_profiles"
)

data class StoredAppState(
    val boostEnabled: Boolean = false,
    val profiles: Map<String, DeviceAudioProfile> = emptyMap(),
    val lastActiveDeviceId: String = ConnectedAudioDevice.BUILTIN_SPEAKER.deviceId
)

class DeviceProfileRepository(private val context: Context) {

    private object Keys {
        val BOOST_ENABLED = booleanPreferencesKey("boost_enabled")
        val DEVICE_PROFILES_JSON = stringPreferencesKey("device_profiles_json")
        val LAST_ACTIVE_DEVICE_ID = stringPreferencesKey("last_active_device_id")
    }

    val stateFlow: Flow<StoredAppState> = context.clearBoostDataStore.data.map { prefs ->
        val profilesJson = prefs[Keys.DEVICE_PROFILES_JSON]
        val parsedProfiles = parseProfiles(profilesJson)
        StoredAppState(
            boostEnabled = prefs[Keys.BOOST_ENABLED] ?: false,
            profiles = parsedProfiles,
            lastActiveDeviceId = prefs[Keys.LAST_ACTIVE_DEVICE_ID]
                ?: ConnectedAudioDevice.BUILTIN_SPEAKER.deviceId
        )
    }

    suspend fun setBoostEnabled(enabled: Boolean) {
        context.clearBoostDataStore.edit { prefs ->
            prefs[Keys.BOOST_ENABLED] = enabled
        }
    }

    suspend fun setLastActiveDeviceId(deviceId: String) {
        context.clearBoostDataStore.edit { prefs ->
            prefs[Keys.LAST_ACTIVE_DEVICE_ID] = deviceId
        }
    }

    suspend fun saveProfile(profile: DeviceAudioProfile) {
        context.clearBoostDataStore.edit { prefs ->
            val current = parseProfiles(prefs[Keys.DEVICE_PROFILES_JSON]).toMutableMap()
            current[profile.deviceId] = profile.copy(updatedAtMillis = System.currentTimeMillis())
            prefs[Keys.DEVICE_PROFILES_JSON] = serializeProfiles(current.values.toList())
        }
    }

    suspend fun deleteProfile(deviceId: String) {
        context.clearBoostDataStore.edit { prefs ->
            val current = parseProfiles(prefs[Keys.DEVICE_PROFILES_JSON]).toMutableMap()
            current.remove(deviceId)
            prefs[Keys.DEVICE_PROFILES_JSON] = serializeProfiles(current.values.toList())
        }
    }

    companion object {
        fun serializeProfiles(profiles: List<DeviceAudioProfile>): String {
            val array = JSONArray()
            profiles.sortedByDescending { it.updatedAtMillis }.forEach { profile ->
                val obj = JSONObject().apply {
                    put("deviceId", profile.deviceId)
                    put("deviceName", profile.deviceName)
                    put("outputMode", profile.outputMode.name)
                    put("boostPercent", profile.boostPercent)
                    put("cautionModeUnlocked", profile.cautionModeUnlocked)
                    put("preset", profile.preset.name)
                    put("noiseReductionEnabled", profile.noiseReductionEnabled)
                    put("autoApplyEnabled", profile.autoApplyEnabled)
                    put("updatedAtMillis", profile.updatedAtMillis)
                }
                array.put(obj)
            }
            return array.toString()
        }

        fun parseProfiles(json: String?): Map<String, DeviceAudioProfile> {
            if (json.isNullOrBlank()) return emptyMap()
            return try {
                val array = JSONArray(json)
                val map = LinkedHashMap<String, DeviceAudioProfile>()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val deviceId = obj.optString("deviceId").takeIf { it.isNotBlank() } ?: continue
                    val deviceName = obj.optString("deviceName", "Audio Device")
                    val outputMode = runCatching {
                        OutputMode.valueOf(obj.optString("outputMode", OutputMode.SPEAKER.name))
                    }.getOrDefault(OutputMode.SPEAKER)
                    val cautionUnlocked = obj.optBoolean("cautionModeUnlocked", false)
                    val maxBoost = if (cautionUnlocked) {
                        DeviceAudioProfile.CAUTION_BOOST_MAX
                    } else {
                        DeviceAudioProfile.SAFE_BOOST_MAX
                    }
                    val boostPercent = obj.optInt("boostPercent", DeviceAudioProfile.DEFAULT_SAFE_BOOST)
                        .coerceIn(0, maxBoost)
                    val preset = runCatching {
                        AudioPreset.valueOf(obj.optString("preset", AudioPreset.NORMAL.name))
                    }.getOrDefault(AudioPreset.NORMAL)
                    val noiseReduction = obj.optBoolean("noiseReductionEnabled", true)
                    val autoApply = obj.optBoolean("autoApplyEnabled", true)
                    val updatedAt = obj.optLong("updatedAtMillis", System.currentTimeMillis())

                    map[deviceId] = DeviceAudioProfile(
                        deviceId = deviceId,
                        deviceName = deviceName,
                        outputMode = outputMode,
                        boostPercent = boostPercent,
                        cautionModeUnlocked = cautionUnlocked,
                        preset = preset,
                        noiseReductionEnabled = noiseReduction,
                        autoApplyEnabled = autoApply,
                        updatedAtMillis = updatedAt
                    )
                }
                map
            } catch (_: Exception) {
                emptyMap()
            }
        }
    }
}
