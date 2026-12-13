/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import app.matthieu.ktlauncher.ui.LauncherViewModel
import app.matthieu.ktlauncher.ui.LocalLauncher
import app.matthieu.ktlauncher.ui.home.LauncherScreen
import app.matthieu.ktlauncher.ui.theme.KtLauncherTheme

class MainActivity : ComponentActivity() {
    private val container by lazy { (application as KtLauncherApp).container }
    private val viewModel: LauncherViewModel by viewModels { LauncherViewModel.factory(container) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container.start()
        setContent {
            KtLauncherTheme {
                CompositionLocalProvider(LocalLauncher provides viewModel) {
                    LauncherScreen()
                }
            }
        }
    }
}
