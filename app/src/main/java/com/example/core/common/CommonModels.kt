package com.example.core.common

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Inject
import javax.inject.Singleton

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    BENGALI("bn");

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: ENGLISH
    }
}

enum class ThemeMode(val storageKey: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: SYSTEM
    }
}

interface DispatcherProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}

@Singleton
class DefaultDispatcherProvider @Inject constructor() : DispatcherProvider {
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
    override val main: CoroutineDispatcher = Dispatchers.Main
}

/**
 * Evaluates backend-provided permission grants for UI visibility only.
 * The Laravel 13 backend always remains the sole authoritative permission enforcer.
 */
object PermissionChecker {
    fun hasPermission(grantedPermissions: Set<String>, required: String?): Boolean {
        if (required.isNullOrBlank()) return true
        if (grantedPermissions.contains("*")) return true
        if (grantedPermissions.contains(required)) return true
        val modulePrefix = required.substringBefore('.', missingDelimiterValue = "")
        return modulePrefix.isNotEmpty() && grantedPermissions.contains("$modulePrefix.*")
    }

    fun hasAnyPermission(grantedPermissions: Set<String>, required: Collection<String>): Boolean {
        if (required.isEmpty()) return true
        return required.any { hasPermission(grantedPermissions, it) }
    }
}
