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
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.Image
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
import app.matthieu.ktlauncher.data.remote.CommonsPhoto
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

/** Wallpaper sources: online photos, a gradient, or an image file. */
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
        PanelButton(
            Icons.Outlined.Image,
            stringResource(R.string.online_photos),
            onClick = { navigator.push(SettingsRoute.OnlinePhotos) },
            modifier = Modifier.focusRequester(rememberInitialFocus()),
        )
        PanelButton(
            Icons.Default.Gradient,
            stringResource(R.string.gradient),
            onClick = { navigator.push(SettingsRoute.Gradient) },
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
        settings.photoCredit?.let { credit ->
            FocusableSurface(onClick = { authorPage = credit.link }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.photo_credit, credit.text),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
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

/** A topic of featured pictures of Wikimedia Commons; the query is an English search. */
private data class RandomTopic(val label: Int, val query: String, val icon: Int)

private val RANDOM_TOPICS = listOf(
    RandomTopic(R.string.topic_landscape, "landscape", R.drawable.topic_landscape),
    RandomTopic(R.string.topic_abstract, "abstract", R.drawable.topic_abstract),
    RandomTopic(R.string.topic_minimal, "minimalism", R.drawable.topic_minimal),
    RandomTopic(R.string.topic_texture, "texture", R.drawable.topic_texture),
    RandomTopic(R.string.topic_architecture, "architecture", R.drawable.topic_architecture),
    RandomTopic(R.string.topic_plant, "plant", R.drawable.topic_plant),
    RandomTopic(R.string.topic_technology, "technology", R.drawable.topic_technology),
    RandomTopic(R.string.topic_animal, "animal", R.drawable.topic_animal),
    RandomTopic(R.string.topic_colorful, "colorful", R.drawable.topic_colorful),
    RandomTopic(R.string.topic_space, "astronomy", R.drawable.topic_space),
)

/**
 * Online photos, none of them needing an API key: a random picture of the day (Bing or Wikimedia
 * Commons) or featured picture of a topic, or a search on Wikimedia Commons.
 */
@Composable
fun OnlinePhotosPage() {
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    Column {
        PanelTitle(stringResource(R.string.online_photos))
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

/** Runs one download at a time and reports failures; returns the key being processed. */
@Composable
private fun rememberPhotoRunner(): Pair<String?, (String, suspend () -> Unit) -> Unit> {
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
                    Log.w(TAG, "Online photo request failed", e)
                    Toast.makeText(context, R.string.online_photos_error, Toast.LENGTH_LONG).show()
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
    val (busy, run) = rememberPhotoRunner()
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = BING_KEY) {
            RandomTile(
                label = stringResource(R.string.bing_picture_of_the_day),
                loading = busy == BING_KEY,
                onClick = { run(BING_KEY) { launcher.randomFromBing() } },
                modifier = Modifier.focusRequester(rememberInitialFocus()),
            ) { Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(32.dp)) }
        }
        item(key = COMMONS_KEY) {
            RandomTile(
                label = stringResource(R.string.commons_picture_of_the_day),
                loading = busy == COMMONS_KEY,
                onClick = { run(COMMONS_KEY) { launcher.randomPictureOfTheDay() } },
            ) { Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(32.dp)) }
        }
        itemsIndexed(RANDOM_TOPICS, key = { _, topic -> topic.query }) { _, topic ->
            RandomTile(
                label = stringResource(topic.label),
                loading = busy == topic.query,
                onClick = { run(topic.query) { launcher.randomFromCommons(topic.query) } },
            ) { Image(painterResource(topic.icon), contentDescription = null, modifier = Modifier.size(32.dp)) }
        }
    }
}

@Composable
private fun RandomTile(
    label: String,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    FocusableSurface(
        onClick = onClick,
        focusedBorder = true,
        color = Swatch.S300,
        shape = CardShape,
        modifier = modifier.aspectRatio(16f / 9f),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            icon()
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (loading) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
    }
}

@Composable
private fun SearchTab() {
    val launcher = LocalLauncher.current
    val (busy, run) = rememberPhotoRunner()
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<CommonsPhoto>>(emptyList()) }

    Column {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.search_commons)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    if (query.isNotBlank()) {
                        results = emptyList()
                        run(SEARCH_KEY) { results = launcher.searchCommons(query) }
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
            itemsIndexed(results, key = { _, photo -> photo.title }) { _, photo ->
                SearchResult(photo, loading = busy == photo.title) {
                    run(photo.title) { launcher.setFromCommons(photo) }
                }
            }
        }
    }
}

@Composable
private fun SearchResult(photo: CommonsPhoto, loading: Boolean, onClick: () -> Unit) {
    val launcher = LocalLauncher.current
    val thumbnail by produceState<android.graphics.Bitmap?>(null, photo.title) {
        value = runCatching { launcher.commonsThumbnail(photo) }.getOrNull()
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
                photo.credit.text,
                style = MaterialTheme.typography.bodySmall,
                textDecoration = TextDecoration.Underline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

// Keys of the downloads in progress; topics use their query and search results their title.
private const val SEARCH_KEY = "\u0000search"
private const val BING_KEY = "\u0000bing"
private const val COMMONS_KEY = "\u0000commons"
