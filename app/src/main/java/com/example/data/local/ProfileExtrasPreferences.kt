package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.profileExtrasDataStore by preferencesDataStore(name = "profile_extras_prefs")

data class ProfileExtras(
    val profession: String = "",
    val gender: String = "",
    val dateOfBirth: String = ""
)

class ProfileExtrasPreferences(private val context: Context) {

    fun observe(userId: String): Flow<ProfileExtras> {
        val profKey = stringPreferencesKey("profession_$userId")
        val genderKey = stringPreferencesKey("gender_$userId")
        val dobKey = stringPreferencesKey("dob_$userId")
        return context.profileExtrasDataStore.data.map { prefs ->
            ProfileExtras(
                profession = prefs[profKey] ?: "",
                gender = prefs[genderKey] ?: "",
                dateOfBirth = prefs[dobKey] ?: ""
            )
        }
    }

    suspend fun save(userId: String, extras: ProfileExtras) {
        val profKey = stringPreferencesKey("profession_$userId")
        val genderKey = stringPreferencesKey("gender_$userId")
        val dobKey = stringPreferencesKey("dob_$userId")
        context.profileExtrasDataStore.edit { prefs ->
            prefs[profKey] = extras.profession.trim()
            prefs[genderKey] = extras.gender.trim()
            prefs[dobKey] = extras.dateOfBirth.trim()
        }
    }
}
