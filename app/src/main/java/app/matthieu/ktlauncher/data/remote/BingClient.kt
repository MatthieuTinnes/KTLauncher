/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.IOException
import kotlin.random.Random

/**
 * Bing's picture of the day, through the archive its home page reads: the pictures of the last
 * 8 days, without any key.
 */
class BingClient(
    private val http: Http,
    private val baseUrl: HttpUrl = "https://www.bing.com/".toHttpUrl(),
    private val random: Random = Random.Default,
) {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * One of the pictures of the last days, at random.
     *
     * @param market Bing market, such as `fr-FR`: the pictures and their captions depend on it.
     * @param screenWidth Width of the screen: the 4K picture is only downloaded for bigger ones.
     */
    suspend fun randomPhoto(market: String, screenWidth: Int): OnlinePhoto {
        val url = baseUrl.newBuilder()
            .addPathSegment("HPImageArchive.aspx")
            .addQueryParameter("format", "js")
            .addQueryParameter("idx", "0")
            .addQueryParameter("n", ARCHIVE_SIZE.toString())
            .addQueryParameter("mkt", market)
            .build()
        val images = json.decodeFromString<Archive>(http.getString(url)).images.filter { it.wp }
        if (images.isEmpty()) throw IOException("No Bing picture available as wallpaper")
        val image = images[random.nextInt(images.size)]
        val size = if (screenWidth > FULL_HD_WIDTH) "UHD" else "1920x1080"
        return OnlinePhoto(
            imageUrl = baseUrl.resolve("${image.urlbase}_$size.jpg")!!.toString(),
            credit = PhotoCredit(image.copyright, baseUrl.resolve(image.copyrightlink)!!.toString()),
        )
    }

    @Serializable
    private data class Archive(val images: List<Image> = emptyList())

    @Serializable
    private data class Image(
        val urlbase: String,
        val copyright: String,
        val copyrightlink: String,
        /** False when Bing does not offer the picture as a wallpaper. */
        val wp: Boolean = true,
    )

    private companion object {
        const val ARCHIVE_SIZE = 8
        const val FULL_HD_WIDTH = 1920
    }
}
