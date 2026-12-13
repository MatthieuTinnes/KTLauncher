/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.settings

import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.matthieu.ktlauncher.R
import app.matthieu.ktlauncher.data.Gradients
import app.matthieu.ktlauncher.data.remote.Photo
import app.matthieu.ktlauncher.ui.LocalLauncher
import app.matthieu.ktlauncher.ui.components.FocusableSurface
import app.matthieu.ktlauncher.ui.components.PanelButton
import app.matthieu.ktlauncher.ui.components.PanelTitle
import app.matthieu.ktlauncher.ui.components.rememberInitialFocus
import app.matthieu.ktlauncher.ui.dialogs.WebPageDialog
import app.matthieu.ktlauncher.ui.theme.Swatch
import app.matthieu.ktlauncher.ui.theme.brush
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val TAG = "WallpaperPages"
private val CardShape = RoundedCornerShape(4.dp)

/** Wallpaper sources: Unsplash (when configured), a gradient, or an image file. */
@Composable
fun WallpaperPage(navigator: SettingsNavigator) {
    val launcher = LocalLauncher.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by launcher.settings.collectAsStateWithLifecycle()
    var authorPage by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    launcher.setWallpaperFromUri(uri)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Cannot use $uri as wallpaper", e)
                    Toast.makeText(context, R.string.wallpaper_error, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        PanelTitle(stringResource(R.string.wallpaper))
        if (launcher.unsplashEnabled) {
            FocusableSurface(
                onClick = { navigator.push(SettingsRoute.Unsplash) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(rememberInitialFocus()),
            ) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.unsplash_logo), contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.unsplash), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        PanelButton(
            Icons.Default.Gradient,
            stringResource(R.string.gradient),
            onClick = { navigator.push(SettingsRoute.Gradient) },
            modifier = if (!launcher.unsplashEnabled) Modifier.focusRequester(rememberInitialFocus()) else Modifier,
        )
        PanelButton(
            Icons.AutoMirrored.Outlined.InsertDriveFile,
            stringResource(R.string.custom),
            onClick = {
                if (launcher.isImagePickerAvailable()) {
                    picker.launch("image/*")
                } else {
                    Toast.makeText(context, R.string.no_file_explorer, Toast.LENGTH_LONG).show()
                }
            },
        )
        Spacer(Modifier.weight(1f))
        settings.unsplashAuthor?.let { author ->
            FocusableSurface(onClick = { authorPage = author.link }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.photo_by, author.username),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
    }

    authorPage?.let { WebPageDialog(url = it, onDismiss = { authorPage = null }) }
}

@Composable
fun GradientPage() {
    val launcher = LocalLauncher.current
    val settings by launcher.settings.collectAsStateWithLifecycle()
    val selected = Gradients.byUuid(settings.gradientUuid)
    Column {
        PanelTitle(stringResource(R.string.gradient))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(Gradients.all, key = { _, gradient -> gradient.uuid }) { _, gradient ->
                val brush = remember(gradient) { gradient.brush() }
                FocusableSurface(
                    onClick = { launcher.setGradient(gradient) },
                    focusedBorder = true,
                    shape = CardShape,
                    modifier = if (gradient == selected) Modifier.focusRequester(rememberInitialFocus()) else Modifier,
                ) { focused ->
                    Column(Modifier.padding(2.dp)) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .background(brush, CardShape),
                        )
                        Text(
                            gradient.name,
                            style = MaterialTheme.typography.bodySmall,
                            textDecoration = TextDecoration.Underline,
                            color = if (focused) Color.White else Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

private data class RandomTopic(val label: Int, val query: String, val icon: Int)

private val RANDOM_TOPICS = listOf(
    RandomTopic(R.string.unsplash_landscape, "landscape", R.drawable.unsplash_landscape),
    RandomTopic(R.string.unsplash_abstract, "abstract", R.drawable.unsplash_abstract),
    RandomTopic(R.string.unsplash_minimal, "minimal", R.drawable.unsplash_minimal),
    RandomTopic(R.string.unsplash_texture, "texture", R.drawable.unsplash_texture),
    RandomTopic(R.string.unsplash_architecture, "architecture", R.drawable.unsplash_architecture),
    RandomTopic(R.string.unsplash_plant, "plant", R.drawable.unsplash_plant),
    RandomTopic(R.string.unsplash_technology, "technology", R.drawable.unsplash_technology),
    RandomTopic(R.string.unsplash_animal, "animal", R.drawable.unsplash_animal),
    RandomTopic(R.string.unsplash_colorful, "colorful", R.drawable.unsplash_colorful),
    RandomTopic(R.string.unsplash_space, "space", R.drawable.unsplash_space),
)

/** Unsplash wallpapers: a random photo of a topic, or a search. */
@Composable
fun UnsplashPage() {
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    Column {
        PanelTitle(stringResource(R.string.unsplash))
        SecondaryTabRow(selectedTabIndex = tabIndex, containerColor = Color.Transparent, contentColor = Color.White) {
            Tab(
                selected = tabIndex == 0,
                onClick = { tabIndex = 0 },
                text = { Text(stringResource(R.string.random)) },
                icon = { Icon(Icons.Default.Sync, contentDescription = null) },
            )
            Tab(
                selected = tabIndex == 1,
                onClick = { tabIndex = 1 },
                text = { Text(stringResource(R.string.search)) },
                icon = { Icon(Icons.Default.Search, contentDescription = null) },
            )
        }
        Spacer(Modifier.height(8.dp))
        if (tabIndex == 0) RandomTab() else SearchTab()
    }
}

/** Runs one Unsplash call at a time and reports failures; returns the key being processed. */
@Composable
private fun rememberUnsplashRunner(): Pair<String?, (String, suspend () -> Unit) -> Unit> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    val run: (String, suspend () -> Unit) -> Unit = { key, block ->
        if (busy == null) {
            busy = key
            scope.launch {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Unsplash request failed", e)
                    Toast.makeText(context, R.string.unsplash_error, Toast.LENGTH_LONG).show()
                } finally {
                    busy = null
                }
            }
        }
    }
    return busy to run
}

@Composable
private fun RandomTab() {
    val launcher = LocalLauncher.current
    val (busy, run) = rememberUnsplashRunner()
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(RANDOM_TOPICS, key = { _, topic -> topic.query }) { index, topic ->
            FocusableSurface(
                onClick = { run(topic.query) { launcher.randomFromUnsplash("${topic.query} wallpaper") } },
                focusedBorder = true,
                color = Swatch.S300,
                shape = CardShape,
                modifier = Modifier
                    .aspectRatio(16f / 9f)
                    .then(if (index == 0) Modifier.focusRequester(rememberInitialFocus()) else Modifier),
            ) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(topic.icon), contentDescription = null, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(topic.label),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (busy == topic.query) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun SearchTab() {
    val launcher = LocalLauncher.current
    val (busy, run) = rememberUnsplashRunner()
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Photo>>(emptyList()) }

    Column {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.search)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    if (query.isNotBlank()) {
                        results = emptyList()
                        run(SEARCH_KEY) { results = launcher.searchFromUnsplash(query) }
                    }
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(rememberInitialFocus()),
        )
        Spacer(Modifier.height(16.dp))
        if (busy == SEARCH_KEY) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = Color.White)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(results, key = { _, photo -> photo.id }) { _, photo ->
                SearchResult(photo, loading = busy == photo.id) {
                    run(photo.id) { launcher.setFromUnsplash(photo) }
                }
            }
        }
    }
}

@Composable
private fun SearchResult(photo: Photo, loading: Boolean, onClick: () -> Unit) {
    val launcher = LocalLauncher.current
    val thumbnail by produceState<android.graphics.Bitmap?>(null, photo.id) {
        value = runCatching { launcher.unsplashThumbnail(photo) }.getOrNull()
    }
    FocusableSurface(onClick = onClick, focusedBorder = true, shape = CardShape) {
        Column(Modifier.padding(2.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Swatch.S300, CardShape),
            ) {
                thumbnail?.let {
                    Image(
                        remember(it) { it.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (loading) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            }
            Text(
                photo.username,
                style = MaterialTheme.typography.bodySmall,
                textDecoration = TextDecoration.Underline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

private const val SEARCH_KEY = "\u0000search"
