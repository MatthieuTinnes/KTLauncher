/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data.local

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Author of the Unsplash photo used as wallpaper, credited on the wallpaper page. */
data class UnsplashAuthor(val username: String, val link: String)

data class LauncherSettings(
    val use24HourTimeFormat: Boolean = true,
    val appHighlightAnimationEnabled: Boolean = true,
    val gradientUuid: String? = null,
    val unsplashAuthor: UnsplashAuthor? = null,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {

    val settings: Flow<LauncherSettings> = context.dataStore.data.map { prefs ->
        val username = prefs[UNSPLASH_USERNAME]
        val link = prefs[UNSPLASH_LINK]
        LauncherSettings(
            use24HourTimeFormat = prefs[USE_24_HOUR_TIME_FORMAT] ?: true,
            appHighlightAnimationEnabled = prefs[APP_HIGHLIGHT_ANIMATION_ENABLED] ?: true,
            gradientUuid = prefs[GRADIENT_UUID],
            unsplashAuthor = if (username != null && link != null) UnsplashAuthor(username, link) else null,
        )
    }

    suspend fun setUse24HourTimeFormat(value: Boolean) = edit { it[USE_24_HOUR_TIME_FORMAT] = value }

    suspend fun setAppHighlightAnimationEnabled(value: Boolean) =
        edit { it[APP_HIGHLIGHT_ANIMATION_ENABLED] = value }

    suspend fun setGradientUuid(value: String) = edit { it[GRADIENT_UUID] = value }

    suspend fun setUnsplashAuthor(author: UnsplashAuthor?) = edit {
        if (author == null) {
            it.remove(UNSPLASH_USERNAME)
            it.remove(UNSPLASH_LINK)
        } else {
            it[UNSPLASH_USERNAME] = author.username
            it[UNSPLASH_LINK] = author.link
        }
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }

    private companion object {
        val USE_24_HOUR_TIME_FORMAT: Preferences.Key<Boolean> = booleanPreferencesKey("use_24_hour_time_format")
        val APP_HIGHLIGHT_ANIMATION_ENABLED = booleanPreferencesKey("app_highlight_animation_enabled")
        val GRADIENT_UUID = stringPreferencesKey("gradient_uuid")
        val UNSPLASH_USERNAME = stringPreferencesKey("unsplash_author_username")
        val UNSPLASH_LINK = stringPreferencesKey("unsplash_author_link")
    }
}
