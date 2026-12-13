/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher

import android.app.Application
import android.content.Context
import android.util.Log
import app.matthieu.ktlauncher.data.AppsRepository
import app.matthieu.ktlauncher.data.DefaultCategoryNames
import app.matthieu.ktlauncher.data.WallpaperRepository
import app.matthieu.ktlauncher.data.local.LauncherDatabase
import app.matthieu.ktlauncher.data.local.SettingsStore
import app.matthieu.ktlauncher.data.remote.BingClient
import app.matthieu.ktlauncher.data.remote.Http
import app.matthieu.ktlauncher.data.remote.WikimediaClient
import app.matthieu.ktlauncher.data.system.SystemApps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KtLauncherApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** The services of the launcher, created once for the whole process. */
class AppContainer(context: Context) {
    /** Lives as long as the process: the apps are watched even when the activity is recreated. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val systemApps = SystemApps(context)
    val settingsStore = SettingsStore(context)

    /** Wikimedia asks clients to name themselves and say where to reach their authors. */
    private val http = Http("KTLauncher/${BuildConfig.VERSION_NAME} (https://github.com/MatthieuTinnes/KTLauncher)")

    val appsRepository = AppsRepository(
        database = LauncherDatabase(context),
        source = systemApps,
        defaultCategoryNames = DefaultCategoryNames(
            tvApplications = context.getString(R.string.tv_applications),
            nonTvApplications = context.getString(R.string.non_tv_applications),
        ),
    )

    val wallpaperRepository = WallpaperRepository(
        context = context,
        settings = settingsStore,
        http = http,
        bing = BingClient(http),
        wikimedia = WikimediaClient(http),
    )

    private var started = false

    /** Starts reading the apps and the wallpaper; called by the activity, only once. */
    fun start() {
        if (started) return
        started = true
        appsRepository.start(scope)
        scope.launch {
            runCatching { wallpaperRepository.load() }
                .onFailure { Log.w("KTLauncher", "Cannot read the wallpaper", it) }
        }
    }
}

