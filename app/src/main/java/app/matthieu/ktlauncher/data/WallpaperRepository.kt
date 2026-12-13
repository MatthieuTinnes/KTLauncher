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
import app.matthieu.ktlauncher.data.remote.BingClient
import app.matthieu.ktlauncher.data.remote.CommonsPhoto
import app.matthieu.ktlauncher.data.remote.Http
import app.matthieu.ktlauncher.data.remote.OnlinePhoto
import app.matthieu.ktlauncher.data.remote.WikimediaClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * The launcher's own wallpaper: `WallpaperManager` is missing on some Android TV devices, so the
 * image is kept in the app's files and drawn behind the home screen. Without one, the selected
 * gradient is drawn instead. Port of FLauncher's WallpaperService, with Bing and Wikimedia Commons
 * in place of Unsplash: neither needs an API key.
 */
class WallpaperRepository(
    context: Context,
    private val settings: SettingsStore,
    private val http: Http,
    private val bing: BingClient,
    private val wikimedia: WikimediaClient,
) {
    private val context = context.applicationContext
    private val file = File(this.context.filesDir, "wallpaper")

    private val _wallpaper = MutableStateFlow<Bitmap?>(null)

    /** The wallpaper image, or null when the gradient is shown. */
    val wallpaper: StateFlow<Bitmap?> = _wallpaper.asStateFlow()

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
        settings.setPhotoCredit(null)
    }

    /** One of Bing's pictures of the last days, captioned in the language of the device. */
    suspend fun randomFromBing() = setFromOnline(bing.randomPhoto(Locale.getDefault().toLanguageTag(), screenSize().first))

    /** One of Wikimedia Commons' pictures of the day. */
    suspend fun randomPictureOfTheDay() = setFromOnline(wikimedia.randomPictureOfTheDay(screenSize().first))

    /** A featured picture of Wikimedia Commons about the topic (an English search). */
    suspend fun randomFromCommons(topic: String) = setFromOnline(wikimedia.randomPhoto(topic, screenSize().first))

    suspend fun searchCommons(query: String): List<CommonsPhoto> = wikimedia.search(query)

    suspend fun thumbnail(photo: CommonsPhoto): Bitmap? {
        val bytes = http.getBytes(photo.thumbnailUrl.toHttpUrl())
        return withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
    }

    suspend fun setFromCommons(photo: CommonsPhoto) = setFromOnline(wikimedia.photo(photo, screenSize().first))

    private suspend fun setFromOnline(photo: OnlinePhoto) {
        store(http.getBytes(photo.imageUrl.toHttpUrl()))
        settings.setPhotoCredit(photo.credit)
    }

    suspend fun setGradient(gradient: LauncherGradient) {
        withContext(Dispatchers.IO) { file.delete() }
        _wallpaper.value = null
        settings.setPhotoCredit(null)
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
