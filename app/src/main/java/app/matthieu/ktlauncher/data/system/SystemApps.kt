/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import app.matthieu.ktlauncher.data.model.App
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.io.ByteArrayOutputStream

/** A change of the installed packages, reported by [LauncherApps]. */
sealed interface PackageEvent {
    /** Apps added, updated or made available again (e.g. an SD card mounted). */
    data class Changed(val apps: List<App>) : PackageEvent
    data class Removed(val packageName: String) : PackageEvent
}

/**
 * Everything the launcher asks from the system: the installed apps, launching them, and the
 * system screens. This is what FLauncher's platform channel (MainActivity.kt) did.
 */
class SystemApps(context: Context) : AppsSource {
    private val context = context.applicationContext
    private val packageManager: PackageManager = context.packageManager
    private val launcherApps = context.getSystemService(LauncherApps::class.java)

    /** Every launchable app: TV (Leanback) apps first, then the phone-only ("sideloaded") ones. */
    override fun getApplications(): List<App> {
        val tvActivities = queryLauncherActivities(sideloaded = false)
        val tvPackages = tvActivities.mapTo(HashSet()) { it.packageName }
        val nonTvActivities = queryLauncherActivities(sideloaded = true)
            .filter { it.packageName !in tvPackages }
            .distinctBy { it.packageName }
        return tvActivities.distinctBy { it.packageName }.mapNotNull { buildApp(it, sideloaded = false) } +
            nonTvActivities.mapNotNull { buildApp(it, sideloaded = true) }
    }

    fun getApplication(packageName: String): App? {
        packageManager.getLeanbackLaunchIntentForPackage(packageName)
            ?.resolveActivityInfo(packageManager, 0)
            ?.let { return buildApp(it, sideloaded = false) }
        return packageManager.getLaunchIntentForPackage(packageName)
            ?.resolveActivityInfo(packageManager, 0)
            ?.let { buildApp(it, sideloaded = true) }
    }

    /** True if the package is still installed, even if disabled or not launchable anymore. */
    override fun applicationExists(packageName: String): Boolean = try {
        packageManager.getApplicationInfo(packageName, PackageManager.MATCH_UNINSTALLED_PACKAGES)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun launchApp(packageName: String): Boolean {
        val intent = packageManager.getLeanbackLaunchIntentForPackage(packageName)
            ?: packageManager.getLaunchIntentForPackage(packageName)
            ?: return false
        return start(intent)
    }

    fun openSettings(): Boolean = start(Intent(Settings.ACTION_SETTINGS))

    /**
     * Opens the system side panel: the Google TV dashboard (quick settings and notifications), or
     * the notifications panel on Android TV. The panel's own activities need a system permission,
     * so it goes through the status bar service, as `cmd statusbar expand-notifications` does:
     * SystemUI then opens whichever panel the device has.
     */
    fun openQuickSettings(): Boolean {
        try {
            @Suppress("WrongConstant") // "statusbar" is hidden, its manager is StatusBarManager.
            val statusBar = context.getSystemService("statusbar")
            if (statusBar != null) {
                statusBar.javaClass.getMethod("expandNotificationsPanel").invoke(statusBar)
                return true
            }
        } catch (e: ReflectiveOperationException) {
            Log.w(TAG, "Cannot expand the notifications panel", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to expand the notifications panel", e)
        }
        // Older Android TV versions open their panel with a public intent.
        return start(Intent("com.android.tv.action.OPEN_NOTIFICATIONS_PANEL"))
    }

    fun openAppInfo(packageName: String): Boolean =
        start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", packageName, null)))

    fun uninstallApp(packageName: String): Boolean =
        start(Intent(Intent.ACTION_DELETE).setData(Uri.fromParts("package", packageName, null)))

    fun isDefaultLauncher(): Boolean = try {
        val home = packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
        home?.activityInfo?.packageName == context.packageName
    } catch (_: Exception) {
        false
    }

    /** True if an app can pick an image (needed for a custom wallpaper). */
    fun isGetContentAvailable(): Boolean = try {
        packageManager.queryIntentActivities(
            Intent(Intent.ACTION_GET_CONTENT).setTypeAndNormalize("image/*"),
            0,
        ).isNotEmpty()
    } catch (_: Exception) {
        false
    }

    /** Starts the screensaver ("Daydream"), used when Back is pressed on the home screen. */
    fun startAmbientMode(): Boolean =
        start(Intent(Intent.ACTION_MAIN).setClassName("com.android.systemui", "com.android.systemui.Somnambulator"))

    /** Changes of the installed packages, for as long as the flow is collected. */
    override fun packageEvents(): Flow<PackageEvent> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                trySend(PackageEvent.Removed(packageName))
            }

            override fun onPackageAdded(packageName: String, user: UserHandle) {
                getApplication(packageName)?.let { trySend(PackageEvent.Changed(listOf(it))) }
            }

            override fun onPackageChanged(packageName: String, user: UserHandle) {
                getApplication(packageName)?.let { trySend(PackageEvent.Changed(listOf(it))) }
            }

            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
                val apps = packageNames.mapNotNull(::getApplication)
                if (apps.isNotEmpty()) trySend(PackageEvent.Changed(apps))
            }

            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
                // Kept in the database: the apps come back when their storage is mounted again.
            }
        }
        launcherApps.registerCallback(callback)
        awaitClose { launcherApps.unregisterCallback(callback) }
    }

    private fun queryLauncherActivities(sideloaded: Boolean): List<ActivityInfo> =
        packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN)
                .addCategory(if (sideloaded) Intent.CATEGORY_LAUNCHER else Intent.CATEGORY_LEANBACK_LAUNCHER),
            0,
        ).map { it.activityInfo }

    private fun buildApp(activityInfo: ActivityInfo, sideloaded: Boolean): App? = try {
        App(
            packageName = activityInfo.packageName,
            name = activityInfo.loadLabel(packageManager).toString(),
            version = packageManager.getPackageInfo(activityInfo.packageName, 0).versionName ?: UNKNOWN_VERSION,
            banner = activityInfo.loadBanner(packageManager)?.toPng(),
            icon = activityInfo.loadIcon(packageManager)?.toPng(),
            sideloaded = sideloaded,
        )
    } catch (e: PackageManager.NameNotFoundException) {
        Log.w(TAG, "Package vanished while reading it: ${activityInfo.packageName}", e)
        null
    }

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "No activity for $intent", e)
        false
    } catch (e: SecurityException) {
        Log.w(TAG, "Not allowed to start $intent", e)
        false
    }

    private fun Drawable.toPng(): ByteArray? {
        if (intrinsicWidth <= 0 || intrinsicHeight <= 0) return null
        val bitmap = Bitmap.createBitmap(intrinsicWidth, intrinsicHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        return ByteArrayOutputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            bitmap.recycle()
            stream.toByteArray()
        }
    }

    companion object {
        const val UNKNOWN_VERSION = "(unknown)"
        private const val TAG = "SystemApps"
    }
}
