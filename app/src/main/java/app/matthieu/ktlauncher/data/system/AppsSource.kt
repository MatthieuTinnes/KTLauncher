/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data.system

import app.matthieu.ktlauncher.data.model.App
import kotlinx.coroutines.flow.Flow

/** Where the installed apps come from: [SystemApps] on a device, a fake in tests. */
interface AppsSource {
    fun getApplications(): List<App>
    fun applicationExists(packageName: String): Boolean
    fun packageEvents(): Flow<PackageEvent>
}
