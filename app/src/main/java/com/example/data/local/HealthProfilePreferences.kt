package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.healthAlertDataStore by preferencesDataStore(name = "health_alert_profile")

data class HealthAlertProfile(
  val alertUnhealthyQuality: Boolean = true,
  val alertCeliacGluten: Boolean = true,
  val alertDiabetesSugar: Boolean = true,
  val alertHypertensionSalt: Boolean = true,
  val alertLactose: Boolean = false,
  val alertNuts: Boolean = false,
) {
  val activeCount: Int
    get() =
      listOf(
        alertUnhealthyQuality,
        alertCeliacGluten,
        alertDiabetesSugar,
        alertHypertensionSalt,
        alertLactose,
        alertNuts,
      ).count { it }
}

data class NamedHealthProfile(
  val id: String,
  val name: String,
  val profile: HealthAlertProfile,
)

data class HealthProfilesState(
  val profiles: List<NamedHealthProfile> = listOf(
    NamedHealthProfile(id = "default", name = "Principal", profile = HealthAlertProfile())
  ),
  val activeProfileId: String = "default",
  val familyModeEnabled: Boolean = false,
) {
  val selectedProfile: NamedHealthProfile
    get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.first()

  val effectiveProfile: HealthAlertProfile
    get() =
      if (familyModeEnabled && profiles.isNotEmpty()) {
        HealthAlertProfile(
          alertUnhealthyQuality = profiles.any { it.profile.alertUnhealthyQuality },
          alertCeliacGluten = profiles.any { it.profile.alertCeliacGluten },
          alertDiabetesSugar = profiles.any { it.profile.alertDiabetesSugar },
          alertHypertensionSalt = profiles.any { it.profile.alertHypertensionSalt },
          alertLactose = profiles.any { it.profile.alertLactose },
          alertNuts = profiles.any { it.profile.alertNuts },
        )
      } else {
        selectedProfile.profile
      }
}

class HealthProfilePreferences(private val context: Context) {
  private object Keys {
    val UNHEALTHY = booleanPreferencesKey("alert_unhealthy")
    val CELIAC = booleanPreferencesKey("alert_celiac_gluten")
    val DIABETES = booleanPreferencesKey("alert_diabetes_sugar")
    val HYPERTENSION = booleanPreferencesKey("alert_hypertension_salt")
    val LACTOSE = booleanPreferencesKey("alert_lactose")
    val NUTS = booleanPreferencesKey("alert_nuts")
    val PROFILES_JSON = stringPreferencesKey("named_profiles_json")
    val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
    val FAMILY_MODE = booleanPreferencesKey("family_mode_enabled")
  }

  val profilesStateFlow: Flow<HealthProfilesState> =
    context.healthAlertDataStore.data.map { prefs ->
      parseState(prefs)
    }

  val profileFlow: Flow<HealthAlertProfile> =
    profilesStateFlow.map { it.effectiveProfile }

  private fun parseState(prefs: androidx.datastore.preferences.core.Preferences): HealthProfilesState {
    val legacy =
      HealthAlertProfile(
        alertUnhealthyQuality = prefs[Keys.UNHEALTHY] ?: true,
        alertCeliacGluten = prefs[Keys.CELIAC] ?: true,
        alertDiabetesSugar = prefs[Keys.DIABETES] ?: true,
        alertHypertensionSalt = prefs[Keys.HYPERTENSION] ?: true,
        alertLactose = prefs[Keys.LACTOSE] ?: false,
        alertNuts = prefs[Keys.NUTS] ?: false,
      )
    val rawJson = prefs[Keys.PROFILES_JSON]
    val parsedList =
      if (!rawJson.isNullOrBlank()) {
        try {
          val arr = JSONArray(rawJson)
          buildList {
            for (i in 0 until arr.length()) {
              val obj = arr.optJSONObject(i) ?: continue
              val id = obj.optString("id").ifBlank { continue }
              val name = obj.optString("name").ifBlank { "Perfil" }
              add(
                NamedHealthProfile(
                  id = id,
                  name = name,
                  profile =
                    HealthAlertProfile(
                      alertUnhealthyQuality = obj.optBoolean("unhealthy", true),
                      alertCeliacGluten = obj.optBoolean("celiac", false),
                      alertDiabetesSugar = obj.optBoolean("diabetes", false),
                      alertHypertensionSalt = obj.optBoolean("hypertension", false),
                      alertLactose = obj.optBoolean("lactose", false),
                      alertNuts = obj.optBoolean("nuts", false),
                    ),
                )
              )
            }
          }
        } catch (_: Exception) {
          emptyList()
        }
      } else {
        emptyList()
      }

    val profiles =
      parsedList.ifEmpty {
        listOf(NamedHealthProfile(id = "default", name = "Principal", profile = legacy))
      }
    val activeId =
      prefs[Keys.ACTIVE_PROFILE_ID]?.takeIf { id -> profiles.any { it.id == id } }
        ?: profiles.first().id
    val familyMode = prefs[Keys.FAMILY_MODE] ?: false

    return HealthProfilesState(
      profiles = profiles,
      activeProfileId = activeId,
      familyModeEnabled = familyMode,
    )
  }

  private fun encodeProfiles(profiles: List<NamedHealthProfile>): String {
    val arr = JSONArray()
    profiles.forEach { item ->
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("name", item.name)
          put("unhealthy", item.profile.alertUnhealthyQuality)
          put("celiac", item.profile.alertCeliacGluten)
          put("diabetes", item.profile.alertDiabetesSugar)
          put("hypertension", item.profile.alertHypertensionSalt)
          put("lactose", item.profile.alertLactose)
          put("nuts", item.profile.alertNuts)
        }
      )
    }
    return arr.toString()
  }

  suspend fun updateProfile(transform: (HealthAlertProfile) -> HealthAlertProfile) {
    context.healthAlertDataStore.edit { prefs ->
      val state = parseState(prefs)
      val targetId = state.selectedProfile.id
      val updatedProfiles =
        state.profiles.map { named ->
          if (named.id == targetId) named.copy(profile = transform(named.profile))
          else named
        }
      prefs[Keys.PROFILES_JSON] = encodeProfiles(updatedProfiles)
      prefs[Keys.ACTIVE_PROFILE_ID] = targetId
    }
  }

  suspend fun selectProfile(profileId: String) {
    context.healthAlertDataStore.edit { prefs ->
      val state = parseState(prefs)
      if (state.profiles.any { it.id == profileId }) {
        prefs[Keys.PROFILES_JSON] = encodeProfiles(state.profiles)
        prefs[Keys.ACTIVE_PROFILE_ID] = profileId
      }
    }
  }

  suspend fun setFamilyMode(enabled: Boolean) {
    context.healthAlertDataStore.edit { prefs ->
      val state = parseState(prefs)
      prefs[Keys.PROFILES_JSON] = encodeProfiles(state.profiles)
      prefs[Keys.ACTIVE_PROFILE_ID] = state.activeProfileId
      prefs[Keys.FAMILY_MODE] = enabled
    }
  }

  suspend fun addProfile(
    name: String,
    preset: HealthAlertProfile = HealthAlertProfile(
      alertUnhealthyQuality = true,
      alertCeliacGluten = false,
      alertDiabetesSugar = false,
      alertHypertensionSalt = false,
    ),
  ) {
    val cleanName = name.trim().take(28)
    if (cleanName.isEmpty()) return
    context.healthAlertDataStore.edit { prefs ->
      val state = parseState(prefs)
      val newId = "p_${UUID.randomUUID().toString().take(8)}"
      val updated = state.profiles + NamedHealthProfile(id = newId, name = cleanName, profile = preset)
      prefs[Keys.PROFILES_JSON] = encodeProfiles(updated)
      prefs[Keys.ACTIVE_PROFILE_ID] = newId
    }
  }

  suspend fun deleteProfile(profileId: String) {
    context.healthAlertDataStore.edit { prefs ->
      val state = parseState(prefs)
      if (state.profiles.size <= 1) return@edit
      val remaining = state.profiles.filterNot { it.id == profileId }
      if (remaining.isEmpty()) return@edit
      prefs[Keys.PROFILES_JSON] = encodeProfiles(remaining)
      if (state.activeProfileId == profileId) {
        prefs[Keys.ACTIVE_PROFILE_ID] = remaining.first().id
      }
    }
  }
}
