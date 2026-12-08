package com.example.auth

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.authSessionDataStore by preferencesDataStore(name = "auth_session_prefs")

data class SessionPrefsState(
    val rememberMe: Boolean = true,
    val explicitlySignedOut: Boolean = false
)

class SessionPreferences(private val context: Context) {
    private val keyRememberMe = booleanPreferencesKey("remember_me")
    private val keyExplicitlySignedOut = booleanPreferencesKey("explicitly_signed_out")

    val stateFlow: Flow<SessionPrefsState> = context.authSessionDataStore.data.map { prefs ->
        SessionPrefsState(
            rememberMe = prefs[keyRememberMe] ?: true,
            explicitlySignedOut = prefs[keyExplicitlySignedOut] ?: false
        )
    }

    suspend fun getState(): SessionPrefsState = stateFlow.first()

    suspend fun setSessionState(rememberMe: Boolean, explicitlySignedOut: Boolean) {
        context.authSessionDataStore.edit { prefs ->
            prefs[keyRememberMe] = rememberMe
            prefs[keyExplicitlySignedOut] = explicitlySignedOut
        }
    }

    suspend fun setRememberMe(rememberMe: Boolean) {
        context.authSessionDataStore.edit { prefs ->
            prefs[keyRememberMe] = rememberMe
        }
    }

    suspend fun setExplicitlySignedOut(signedOut: Boolean) {
        context.authSessionDataStore.edit { prefs ->
            prefs[keyExplicitlySignedOut] = signedOut
        }
    }
}
