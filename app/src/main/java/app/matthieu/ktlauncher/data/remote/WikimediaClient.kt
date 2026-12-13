/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.IOException
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.min
import kotlin.random.Random

/** A photo found on Wikimedia Commons, with a small thumbnail to show it in a list. */
data class CommonsPhoto(val title: String, val thumbnailUrl: String, val credit: PhotoCredit)

/**
 * Wikimedia Commons, through its Action API (https://commons.wikimedia.org/w/api.php), which needs
 * no key: pictures of the day, featured pictures of a topic, and search.
 *
 * Commons hosts files of any size and shape, so only landscape images at least 1920 pixels wide
 * are kept, and they are downloaded as thumbnails of a standard width close to the screen's.
 */
class WikimediaClient(
    private val http: Http,
    private val baseUrl: HttpUrl = "https://commons.wikimedia.org/".toHttpUrl(),
    private val random: Random = Random.Default,
    private val today: () -> LocalDate = LocalDate::now,
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** A picture of the day of Commons, picked at random since [FIRST_PICTURE_OF_THE_DAY]. */
    suspend fun randomPictureOfTheDay(screenWidth: Int): OnlinePhoto {
        val days = ChronoUnit.DAYS.between(FIRST_PICTURE_OF_THE_DAY, today())
        val titles = List(PICTURES_OF_THE_DAY_TRIED) { FIRST_PICTURE_OF_THE_DAY.plusDays(random.nextLong(days + 1)) }
            .distinct()
            .joinToString("|") { "Template:Potd/$it" }
        val pages = query(imageInfoUrl(standardWidth(screenWidth)).addQueryParameter("generator", "images").addQueryParameter("titles", titles))
        return pickLandscape(pages)?.toOnlinePhoto() ?: throw IOException("No landscape picture of the day found")
    }

    /** A featured picture of Commons matching the topic, picked at random. */
    suspend fun randomPhoto(topic: String, screenWidth: Int): OnlinePhoto {
        val search = "$topic incategory:$FEATURED $IMAGE_FILTER"
        val totalHits = queryResponse(
            apiUrl()
                .addQueryParameter("list", "search")
                .addQueryParameter("srnamespace", FILE_NAMESPACE)
                .addQueryParameter("srsearch", search)
                .addQueryParameter("srlimit", "1")
                .addQueryParameter("srprop", "")
                .addQueryParameter("srinfo", "totalhits"),
        ).query?.searchinfo?.totalhits ?: 0
        if (totalHits == 0) throw IOException("No featured picture for $topic")
        val offset = random.nextInt(maxOf(1, min(totalHits, MAX_SEARCH_OFFSET) - RANDOM_BATCH + 1))
        val pages = query(searchUrl(search, offset, RANDOM_BATCH, standardWidth(screenWidth)))
        return pickLandscape(pages)?.toOnlinePhoto() ?: throw IOException("No landscape featured picture for $topic")
    }

    /** Featured and quality images of Commons matching the query, in the search order. */
    suspend fun search(query: String): List<CommonsPhoto> =
        query(searchUrl("$query incategory:$FEATURED|$QUALITY $IMAGE_FILTER", 0, SEARCH_COUNT, THUMBNAIL_WIDTH))
            .filter { it.isUsableLandscape() }
            .sortedBy { it.index }
            .map { page -> CommonsPhoto(page.title, page.image!!.thumburl!!, page.credit()) }

    /** The photo found by [search], sized for the screen. */
    suspend fun photo(photo: CommonsPhoto, screenWidth: Int): OnlinePhoto =
        query(imageInfoUrl(standardWidth(screenWidth)).addQueryParameter("titles", photo.title))
            .firstOrNull { it.image?.thumburl != null }
            ?.toOnlinePhoto()
            ?: throw IOException("${photo.title} is not available")

    private fun apiUrl(): HttpUrl.Builder = baseUrl.newBuilder()
        .addPathSegments("w/api.php")
        .addQueryParameter("action", "query")
        .addQueryParameter("format", "json")
        .addQueryParameter("formatversion", "2")

    private fun imageInfoUrl(width: Int): HttpUrl.Builder = apiUrl()
        .addQueryParameter("prop", "imageinfo")
        .addQueryParameter("iiprop", "url|size|mime|extmetadata")
        .addQueryParameter("iiextmetadatafilter", "Artist|LicenseShortName")
        .addQueryParameter("iiurlwidth", width.toString())

    private fun searchUrl(search: String, offset: Int, limit: Int, width: Int): HttpUrl.Builder = imageInfoUrl(width)
        .addQueryParameter("generator", "search")
        .addQueryParameter("gsrnamespace", FILE_NAMESPACE)
        .addQueryParameter("gsrsearch", search)
        .addQueryParameter("gsroffset", offset.toString())
        .addQueryParameter("gsrlimit", limit.toString())

    private suspend fun queryResponse(url: HttpUrl.Builder): Response =
        json.decodeFromString<Response>(http.getString(url.build()))

    private suspend fun query(url: HttpUrl.Builder): List<Page> = queryResponse(url).query?.pages.orEmpty()

    private fun pickLandscape(pages: List<Page>): Page? =
        pages.filter { it.isUsableLandscape() }.takeIf { it.isNotEmpty() }?.let { it[random.nextInt(it.size)] }

    private fun Page.toOnlinePhoto() = OnlinePhoto(image!!.thumburl!!, credit())

    private fun Page.credit(): PhotoCredit {
        val info = image
        val artist = htmlToText(info?.metadata("Artist").orEmpty())
        val license = info?.metadata("LicenseShortName").orEmpty()
        val text = listOf(artist, license).filter { it.isNotBlank() }.joinToString(" · ")
        val link = info?.descriptionurl ?: baseUrl.newBuilder().addPathSegment("wiki").addPathSegment(title).build().toString()
        return PhotoCredit(text.ifBlank { title.removePrefix("File:") }, link)
    }

    @Serializable
    private data class Response(val query: Query? = null)

    @Serializable
    private data class Query(val pages: List<Page> = emptyList(), val searchinfo: SearchInfo? = null)

    @Serializable
    private data class SearchInfo(val totalhits: Int = 0)

    @Serializable
    private data class Page(
        val title: String,
        /** Rank of the page in the search results. */
        val index: Int = 0,
        val imageinfo: List<ImageInfo> = emptyList(),
    ) {
        val image: ImageInfo? get() = imageinfo.firstOrNull()

        /** A still image (not a video or a sound), big enough and shaped for a TV screen. */
        fun isUsableLandscape(): Boolean {
            val info = image ?: return false
            return info.thumburl != null &&
                info.mime.orEmpty().startsWith("image/") &&
                info.width >= MIN_WIDTH &&
                isLandscape(info.width, info.height)
        }
    }

    @Serializable
    private data class ImageInfo(
        val width: Int = 0,
        val height: Int = 0,
        val mime: String? = null,
        val thumburl: String? = null,
        val descriptionurl: String? = null,
        val extmetadata: Map<String, Metadata> = emptyMap(),
    ) {
        fun metadata(name: String): String? = (extmetadata[name]?.value as? JsonPrimitive)?.content
    }

    @Serializable
    private data class Metadata(val value: JsonElement? = null)

    companion object {
        /** Commons pictures of the day are kept as `Template:Potd/<date>` pages, and complete from then on. */
        val FIRST_PICTURE_OF_THE_DAY: LocalDate = LocalDate.of(2010, 1, 1)

        private const val FILE_NAMESPACE = "6"
        private const val FEATURED = "Featured_pictures_on_Wikimedia_Commons"
        private const val QUALITY = "Quality_images"
        private const val MIN_WIDTH = 1920
        private const val IMAGE_FILTER = "filetype:bitmap filew:>${MIN_WIDTH - 1}"
        private const val PICTURES_OF_THE_DAY_TRIED = 10
        private const val RANDOM_BATCH = 20
        private const val SEARCH_COUNT = 50

        /** CirrusSearch refuses to page past the 10 000th result. */
        private const val MAX_SEARCH_OFFSET = 10_000

        /** Thumbnail widths Wikimedia renders ahead: others are slower and may be refused. */
        private const val THUMBNAIL_WIDTH = 330
        private val STANDARD_WIDTHS = listOf(1280, 1920, 3840)

        internal fun standardWidth(screenWidth: Int): Int = STANDARD_WIDTHS.firstOrNull { it >= screenWidth } ?: STANDARD_WIDTHS.last()

        private val TAG = Regex("<[^>]*>")
        private val NUMERIC_ENTITY = Regex("&#(x?)([0-9a-fA-F]+);")
        // &amp; last, so that "&amp;lt;" gives "&lt;" and not "<".
        private val NAMED_ENTITIES = mapOf("&lt;" to "<", "&gt;" to ">", "&quot;" to "\"", "&apos;" to "'", "&nbsp;" to " ", "&amp;" to "&")

        /** The text of the HTML snippets Commons gives in its metadata, such as the author's link. */
        internal fun htmlToText(html: String): String {
            var text = TAG.replace(html, " ")
            text = NUMERIC_ENTITY.replace(text) { match ->
                val code = match.groupValues[2].toIntOrNull(if (match.groupValues[1].isEmpty()) 10 else 16)
                code?.let { runCatching { String(Character.toChars(it)) }.getOrNull() } ?: match.value
            }
            NAMED_ENTITIES.forEach { (entity, value) -> text = text.replace(entity, value) }
            return text.replace(Regex("\\s+"), " ").trim()
        }
    }
}
