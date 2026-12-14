/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.dialogs

import android.annotation.SuppressLint
import android.util.Log
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.TextView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.matthieu.ktlauncher.BuildConfig
import app.matthieu.ktlauncher.R
import app.matthieu.ktlauncher.data.model.App
import app.matthieu.ktlauncher.ui.LocalLauncher
import app.matthieu.ktlauncher.ui.components.FocusableSurface
import app.matthieu.ktlauncher.ui.components.ignoreKeysHeldBeforeShowing
import app.matthieu.ktlauncher.ui.components.rememberInitialFocus
import app.matthieu.ktlauncher.ui.theme.Swatch

const val SOURCE_URL = "https://github.com/MatthieuTinnes/KTLauncher"

@Composable
private fun DialogCard(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Swatch.S400,
            contentColor = Color.White,
            modifier = Modifier.ignoreKeysHeldBeforeShowing(),
        ) {
            content()
        }
    }
}

/** Name of a new category, or the new name of [initialValue]'s category. */
@Composable
fun CategoryNameDialog(initialValue: String?, onDismiss: () -> Unit, onSubmit: (String) -> Unit) {
    var value by remember {
        val text = initialValue.orEmpty()
        mutableStateOf(TextFieldValue(text, TextRange(text.length)))
    }
    val invalid = value.text.isBlank()
    fun submit() {
        if (!invalid) onSubmit(value.text.trim())
    }
    DialogCard(onDismiss) {
        Column(Modifier.padding(24.dp)) {
            Text(
                stringResource(if (initialValue != null) R.string.rename_category else R.string.add_category),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(stringResource(R.string.name)) },
                isError = invalid,
                supportingText = if (invalid) {
                    { Text(stringResource(R.string.must_not_be_empty)) }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.focusRequester(rememberInitialFocus()),
            )
        }
    }
}

/** Picks a category the app is not in yet, and adds the app to it. */
@Composable
fun AddToCategoryDialog(app: App, onDismiss: () -> Unit) {
    val launcher = LocalLauncher.current
    val appsState by launcher.appsState.collectAsStateWithLifecycle()
    val categories = appsState.categoriesWithApps
        .filter { item -> item.applications.none { it.packageName == app.packageName } }
        .map { it.category }
    DialogCard(onDismiss) {
        Column(
            Modifier
                .padding(16.dp)
                .width(320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.add_to), style = MaterialTheme.typography.titleLarge)
            if (categories.isEmpty()) {
                Text(stringResource(R.string.no_category_left), style = MaterialTheme.typography.bodyMedium)
            }
            categories.forEachIndexed { index, category ->
                FocusableSurface(
                    onClick = {
                        launcher.addToCategory(app, category)
                        onDismiss()
                    },
                    color = Swatch.S300,
                    focusedBorder = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (index == 0) Modifier.focusRequester(rememberInitialFocus()) else Modifier),
                ) {
                    Text(category.name, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    DialogCard(onDismiss) {
        Column(
            Modifier
                .padding(24.dp)
                .width(420.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(painterResource(R.drawable.logo), contentDescription = null, modifier = Modifier.height(72.dp))
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.about_description, SOURCE_URL), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.about_credits), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.about_legalese),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.focusRequester(rememberInitialFocus())) {
                Text(stringResource(R.string.close), color = Color.White)
            }
        }
    }
}

/** Shows a web page full screen (the page crediting the photo used as wallpaper). */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebPageDialog(url: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                try {
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        webViewClient = WebViewClient()
                        loadUrl(url)
                    }
                } catch (e: Exception) {
                    // Some TV devices ship without a WebView.
                    Log.w("WebPageDialog", "No WebView available", e)
                    TextView(context).apply { text = url }
                }
            },
        )
    }
}
