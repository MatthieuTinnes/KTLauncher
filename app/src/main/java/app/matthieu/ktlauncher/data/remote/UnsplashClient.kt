/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** A photo from Unsplash, with what the launcher needs to show, download and credit it. */
data class Photo(
    val id: String,
    val username: String,
    val small: String,
    val raw: String,
    val userLink: String,
    val downloadLocation: String,
)

/**
 * Minimal client of the Unsplash API (https://unsplash.com/documentation): random landscape
 * photos for a query, and their download following the API guidelines.
 */
class UnsplashClient(
    private val accessKey: String,
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val baseUrl: HttpUrl = "https://api.unsplash.com/".toHttpUrl(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    val enabled: Boolean get() = accessKey.isNotBlank()

    suspend fun randomPhoto(query: String): Photo =
        json.decodeFromString<UnsplashPhoto>(get(randomUrl(query, count = null))).toPhoto()

    suspend fun searchPhotos(query: String): List<Photo> =
        json.decodeFromString<List<UnsplashPhoto>>(get(randomUrl(query, count = SEARCH_COUNT))).map { it.toPhoto() }

    /**
     * Downloads the photo resized to the screen. Unsplash asks to call the photo's download
     * endpoint whenever a photo is used, so that its author gets credited.
     */
    suspend fun downloadPhoto(photo: Photo, width: Int, height: Int): ByteArray {
        get(photo.downloadLocation.toHttpUrl())
        val url = photo.raw.toHttpUrl().newBuilder()
            .setQueryParameter("w", width.toString())
            .setQueryParameter("h", height.toString())
            .setQueryParameter("fit", "clip")
            .setQueryParameter("fm", "jpg")
            .setQueryParameter("q", "75")
            .build()
        return getBytes(url, authenticated = false)
    }

    /** Downloads a thumbnail (`photo.small`), shown in the search results. */
    suspend fun downloadThumbnail(photo: Photo): ByteArray = getBytes(photo.small.toHttpUrl(), authenticated = false)

    private fun randomUrl(query: String, count: Int?): HttpUrl = baseUrl.newBuilder()
        .addPathSegments("photos/random")
        .addQueryParameter("query", query)
        .addQueryParameter("orientation", "landscape")
        .apply { if (count != null) addQueryParameter("count", count.toString()) }
        .build()

    private suspend fun get(url: HttpUrl): String = getBytes(url, authenticated = true).decodeToString()

    private suspend fun getBytes(url: HttpUrl, authenticated: Boolean): ByteArray = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).apply {
            if (authenticated) {
                header("Authorization", "Client-ID $accessKey")
                header("Accept-Version", "v1")
            }
        }.build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Unsplash answered ${response.code} for ${url.encodedPath}")
            response.body?.bytes() ?: throw IOException("Empty answer from Unsplash")
        }
    }

    @Serializable
    private data class UnsplashPhoto(
        val id: String,
        val urls: Urls,
        val user: User,
        val links: PhotoLinks,
    ) {
        fun toPhoto() = Photo(
            id = id,
            username = user.name,
            small = urls.small,
            raw = urls.raw,
            userLink = user.links.html.toHttpUrl().newBuilder()
                .setQueryParameter("utm_source", UTM_SOURCE)
                .setQueryParameter("utm_medium", "referral")
                .build()
                .toString(),
            downloadLocation = links.downloadLocation,
        )
    }

    @Serializable
    private data class Urls(val raw: String, val small: String)

    @Serializable
    private data class User(val name: String, val links: UserLinks)

    @Serializable
    private data class UserLinks(val html: String)

    @Serializable
    private data class PhotoLinks(@SerialName("download_location") val downloadLocation: String)

    private companion object {
        const val SEARCH_COUNT = 30
        const val UTM_SOURCE = "ktlauncher"
    }
}
