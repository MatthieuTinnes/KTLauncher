/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** Who to credit for an online photo used as wallpaper, and the page that tells more about it. */
data class PhotoCredit(val text: String, val link: String)

/** An online photo ready to be downloaded, sized for the screen. */
data class OnlinePhoto(val imageUrl: String, val credit: PhotoCredit)

/**
 * GET requests to the photo services. None of them needs a key, but Wikimedia asks every client
 * to send a User-Agent naming it (https://meta.wikimedia.org/wiki/User-Agent_policy).
 */
class Http(
    private val userAgent: String,
    private val client: OkHttpClient = OkHttpClient(),
) {
    suspend fun getString(url: HttpUrl): String = getBytes(url).decodeToString()

    suspend fun getBytes(url: HttpUrl): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("User-Agent", userAgent).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("${url.host} answered ${response.code} for ${url.encodedPath}")
            response.body?.bytes() ?: throw IOException("Empty answer from ${url.host}")
        }
    }
}

/** Whether a photo of this size fills a TV screen without much cropping (4:3 to 2.4:1). */
internal fun isLandscape(width: Int, height: Int): Boolean =
    height > 0 && width >= height * 1.3 && width <= height * 2.4
