/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.matthieu.ktlauncher.AppContainer
import app.matthieu.ktlauncher.data.AppsState
import app.matthieu.ktlauncher.data.LauncherGradient
import app.matthieu.ktlauncher.data.local.LauncherSettings
import app.matthieu.ktlauncher.data.model.App
import app.matthieu.ktlauncher.data.model.Category
import app.matthieu.ktlauncher.data.model.CategorySort
import app.matthieu.ktlauncher.data.model.CategoryType
import app.matthieu.ktlauncher.data.remote.CommonsPhoto
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the screens read and do; shared by every screen through [LocalLauncher]. */
class LauncherViewModel(private val container: AppContainer) : ViewModel() {
    private val apps = container.appsRepository
    private val system = container.systemApps
    private val settingsStore = container.settingsStore
    private val wallpapers = container.wallpaperRepository

    val appsState: StateFlow<AppsState> = apps.state
    val settings: StateFlow<LauncherSettings> =
        settingsStore.settings.stateIn(viewModelScope, SharingStarted.Eagerly, LauncherSettings())
    val wallpaper: StateFlow<Bitmap?> = wallpapers.wallpaper

    // region System

    fun launchApp(app: App) = system.launchApp(app.packageName)
    fun openAppInfo(app: App) = system.openAppInfo(app.packageName)
    fun uninstallApp(app: App) = system.uninstallApp(app.packageName)
    fun openAndroidSettings() = system.openSettings()
    fun openQuickSettings() = system.openQuickSettings()
    fun isDefaultLauncher() = system.isDefaultLauncher()
    fun startAmbientMode() = system.startAmbientMode()
    fun isImagePickerAvailable() = system.isGetContentAvailable()

    // endregion

    // region Apps and categories

    fun hideApplication(app: App) = launchAction { apps.hideApplication(app) }
    fun unhideApplication(app: App) = launchAction { apps.unhideApplication(app) }
    fun addToCategory(app: App, category: Category) = launchAction { apps.addToCategory(app, category) }
    fun removeFromCategory(app: App, category: Category) = launchAction { apps.removeFromCategory(app, category) }
    fun reorderApplication(category: Category, oldIndex: Int, newIndex: Int) =
        apps.reorderApplication(category, oldIndex, newIndex)

    fun saveOrderInCategory(category: Category) = launchAction { apps.saveOrderInCategory(category) }
    fun addCategory(name: String) = launchAction { apps.addCategory(name) }
    fun renameCategory(category: Category, name: String) = launchAction { apps.renameCategory(category, name) }
    fun deleteCategory(category: Category) = launchAction { apps.deleteCategory(category) }
    fun moveCategory(oldIndex: Int, newIndex: Int) = launchAction { apps.moveCategory(oldIndex, newIndex) }
    fun setCategoryType(category: Category, type: CategoryType) = launchAction { apps.setCategoryType(category, type) }
    fun setCategorySort(category: Category, sort: CategorySort) = launchAction { apps.setCategorySort(category, sort) }
    fun setCategoryColumnsCount(category: Category, count: Int) =
        launchAction { apps.setCategoryColumnsCount(category, count) }

    fun setCategoryRowHeight(category: Category, height: Int) = launchAction { apps.setCategoryRowHeight(category, height) }

    // endregion

    // region Settings and wallpaper

    fun setUse24HourTimeFormat(value: Boolean) = launchAction { settingsStore.setUse24HourTimeFormat(value) }
    fun setAppHighlightAnimationEnabled(value: Boolean) = launchAction { settingsStore.setAppHighlightAnimationEnabled(value) }
    fun setGradient(gradient: LauncherGradient) = launchAction { wallpapers.setGradient(gradient) }

    suspend fun setWallpaperFromUri(uri: Uri) = wallpapers.setFromUri(uri)
    suspend fun randomFromBing() = wallpapers.randomFromBing()
    suspend fun randomPictureOfTheDay() = wallpapers.randomPictureOfTheDay()
    suspend fun randomFromCommons(topic: String) = wallpapers.randomFromCommons(topic)
    suspend fun searchCommons(query: String): List<CommonsPhoto> = wallpapers.searchCommons(query)
    suspend fun setFromCommons(photo: CommonsPhoto) = wallpapers.setFromCommons(photo)
    suspend fun commonsThumbnail(photo: CommonsPhoto): Bitmap? = wallpapers.thumbnail(photo)

    // endregion

    private fun launchAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }.onFailure { Log.e(TAG, "Action failed", it) }
        }
    }

    companion object {
        private const val TAG = "LauncherViewModel"

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { LauncherViewModel(container) }
        }
    }
}

val LocalLauncher = staticCompositionLocalOf<LauncherViewModel> { error("No LauncherViewModel provided") }
