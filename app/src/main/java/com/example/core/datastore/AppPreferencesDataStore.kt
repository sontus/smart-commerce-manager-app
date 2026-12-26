package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.common.AppLanguage
import com.example.core.common.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.appPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "scm_app_preferences",
)

data class AppPreferences(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val activeBusinessId: String? = null,
    val activeBranchId: String? = null,
    val pendingFcmToken: String? = null,
)

interface AppPreferencesRepository {
    val preferencesFlow: Flow<AppPreferences>
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setThemeMode(themeMode: ThemeMode)
    suspend fun setActiveBusinessAndBranch(businessId: String?, branchId: String?)
    suspend fun setPendingFcmToken(token: String?)
    suspend fun clearTenantSelection()
}

@Singleton
class AppPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppPreferencesRepository {

    override val preferencesFlow: Flow<AppPreferences> = context.appPreferencesDataStore.data.map { prefs ->
        AppPreferences(
            language = AppLanguage.fromTag(prefs[KEY_LANGUAGE]),
            themeMode = ThemeMode.fromKey(prefs[KEY_THEME_MODE]),
            activeBusinessId = prefs[KEY_ACTIVE_BUSINESS_ID],
            activeBranchId = prefs[KEY_ACTIVE_BRANCH_ID],
            pendingFcmToken = prefs[KEY_PENDING_FCM_TOKEN],
        )
    }

    override suspend fun setLanguage(language: AppLanguage) {
        context.appPreferencesDataStore.edit { prefs ->
            prefs[KEY_LANGUAGE] = language.tag
        }
    }

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        context.appPreferencesDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = themeMode.storageKey
        }
    }

    override suspend fun setActiveBusinessAndBranch(businessId: String?, branchId: String?) {
        context.appPreferencesDataStore.edit { prefs ->
            if (businessId.isNullOrBlank()) {
                prefs.remove(KEY_ACTIVE_BUSINESS_ID)
            } else {
                prefs[KEY_ACTIVE_BUSINESS_ID] = businessId
            }
            if (branchId.isNullOrBlank()) {
                prefs.remove(KEY_ACTIVE_BRANCH_ID)
            } else {
                prefs[KEY_ACTIVE_BRANCH_ID] = branchId
            }
        }
    }

    override suspend fun setPendingFcmToken(token: String?) {
        context.appPreferencesDataStore.edit { prefs ->
            if (token.isNullOrBlank()) {
                prefs.remove(KEY_PENDING_FCM_TOKEN)
            } else {
                prefs[KEY_PENDING_FCM_TOKEN] = token
            }
        }
    }

    override suspend fun clearTenantSelection() {
        context.appPreferencesDataStore.edit { prefs ->
            prefs.remove(KEY_ACTIVE_BUSINESS_ID)
            prefs.remove(KEY_ACTIVE_BRANCH_ID)
        }
    }

    private companion object {
        val KEY_LANGUAGE = stringPreferencesKey("app_language")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_ACTIVE_BUSINESS_ID = stringPreferencesKey("active_business_id")
        val KEY_ACTIVE_BRANCH_ID = stringPreferencesKey("active_branch_id")
        val KEY_PENDING_FCM_TOKEN = stringPreferencesKey("pending_fcm_token")
    }
}
