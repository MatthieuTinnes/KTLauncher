/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data.local

import android.content.Context
import app.matthieu.ktlauncher.data.remote.PhotoCredit
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class LauncherSettings(
    val use24HourTimeFormat: Boolean = true,
    val appHighlightAnimationEnabled: Boolean = true,
    val gradientUuid: String? = null,
    /** Credit of the online photo used as wallpaper, shown on the wallpaper page. */
    val photoCredit: PhotoCredit? = null,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {

    val settings: Flow<LauncherSettings> = context.dataStore.data.map { prefs ->
        val creditText = prefs[PHOTO_CREDIT_TEXT]
        val creditLink = prefs[PHOTO_CREDIT_LINK]
        LauncherSettings(
            use24HourTimeFormat = prefs[USE_24_HOUR_TIME_FORMAT] ?: true,
            appHighlightAnimationEnabled = prefs[APP_HIGHLIGHT_ANIMATION_ENABLED] ?: true,
            gradientUuid = prefs[GRADIENT_UUID],
            photoCredit = if (creditText != null && creditLink != null) PhotoCredit(creditText, creditLink) else null,
        )
    }

    suspend fun setUse24HourTimeFormat(value: Boolean) = edit { it[USE_24_HOUR_TIME_FORMAT] = value }

    suspend fun setAppHighlightAnimationEnabled(value: Boolean) =
        edit { it[APP_HIGHLIGHT_ANIMATION_ENABLED] = value }

    suspend fun setGradientUuid(value: String) = edit { it[GRADIENT_UUID] = value }

    suspend fun setPhotoCredit(credit: PhotoCredit?) = edit {
        // Left by the Unsplash wallpapers of the first versions.
        it.remove(LEGACY_UNSPLASH_USERNAME)
        it.remove(LEGACY_UNSPLASH_LINK)
        if (credit == null) {
            it.remove(PHOTO_CREDIT_TEXT)
            it.remove(PHOTO_CREDIT_LINK)
        } else {
            it[PHOTO_CREDIT_TEXT] = credit.text
            it[PHOTO_CREDIT_LINK] = credit.link
        }
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }

    private companion object {
        val USE_24_HOUR_TIME_FORMAT: Preferences.Key<Boolean> = booleanPreferencesKey("use_24_hour_time_format")
        val APP_HIGHLIGHT_ANIMATION_ENABLED = booleanPreferencesKey("app_highlight_animation_enabled")
        val GRADIENT_UUID = stringPreferencesKey("gradient_uuid")
        val PHOTO_CREDIT_TEXT = stringPreferencesKey("photo_credit_text")
        val PHOTO_CREDIT_LINK = stringPreferencesKey("photo_credit_link")
        val LEGACY_UNSPLASH_USERNAME = stringPreferencesKey("unsplash_author_username")
        val LEGACY_UNSPLASH_LINK = stringPreferencesKey("unsplash_author_link")
    }
}
