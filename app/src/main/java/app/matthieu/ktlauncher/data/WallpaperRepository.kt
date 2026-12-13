/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import app.matthieu.ktlauncher.data.local.SettingsStore
import app.matthieu.ktlauncher.data.local.UnsplashAuthor
import app.matthieu.ktlauncher.data.remote.Photo
import app.matthieu.ktlauncher.data.remote.UnsplashClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.min

/**
 * The launcher's own wallpaper: `WallpaperManager` is missing on some Android TV devices, so the
 * image is kept in the app's files and drawn behind the home screen. Without one, the selected
 * gradient is drawn instead. Port of FLauncher's WallpaperService.
 */
class WallpaperRepository(
    context: Context,
    private val settings: SettingsStore,
    private val unsplash: UnsplashClient,
) {
    private val context = context.applicationContext
    private val file = File(this.context.filesDir, "wallpaper")

    private val _wallpaper = MutableStateFlow<Bitmap?>(null)

    /** The wallpaper image, or null when the gradient is shown. */
    val wallpaper: StateFlow<Bitmap?> = _wallpaper.asStateFlow()

    val unsplashEnabled: Boolean get() = unsplash.enabled

    suspend fun load() {
        _wallpaper.value = withContext(Dispatchers.IO) { if (file.exists()) decode(file) else null }
    }

    /** Uses the picked image (from `ACTION_GET_CONTENT`) as wallpaper. */
    suspend fun setFromUri(uri: Uri) {
        val bytes = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IOException("Cannot read $uri")
        }
        store(bytes)
        settings.setUnsplashAuthor(null)
    }

    suspend fun randomFromUnsplash(query: String) = setFromUnsplash(unsplash.randomPhoto(query))

    suspend fun searchFromUnsplash(query: String): List<Photo> = unsplash.searchPhotos(query)

    suspend fun thumbnail(photo: Photo): Bitmap? = withContext(Dispatchers.IO) {
        val bytes = unsplash.downloadThumbnail(photo)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    suspend fun setFromUnsplash(photo: Photo) {
        val (width, height) = screenSize()
        store(unsplash.downloadPhoto(photo, width, height))
        settings.setUnsplashAuthor(UnsplashAuthor(photo.username, photo.userLink))
    }

    suspend fun setGradient(gradient: LauncherGradient) {
        withContext(Dispatchers.IO) { file.delete() }
        _wallpaper.value = null
        settings.setUnsplashAuthor(null)
        settings.setGradientUuid(gradient.uuid)
    }

    private suspend fun store(bytes: ByteArray) {
        val bitmap = withContext(Dispatchers.IO) {
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeBytes(bytes)
            // Check that it is an image before replacing the current wallpaper.
            val decoded = decode(temp) ?: run {
                temp.delete()
                throw IOException("Not an image")
            }
            if (!temp.renameTo(file)) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            }
            decoded
        }
        _wallpaper.value = bitmap
    }

    /** Decodes the image, subsampled so that it is not much bigger than the screen. */
    private fun decode(source: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val (screenWidth, screenHeight) = screenSize()
        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= screenWidth && bounds.outHeight / (sampleSize * 2) >= screenHeight) {
            sampleSize *= 2
        }
        return BitmapFactory.decodeFile(source.path, BitmapFactory.Options().apply { inSampleSize = sampleSize })
    }

    /** Landscape size of the screen, in pixels. */
    private fun screenSize(): Pair<Int, Int> {
        val metrics = context.resources.displayMetrics
        return max(metrics.widthPixels, metrics.heightPixels) to min(metrics.widthPixels, metrics.heightPixels)
    }
}
