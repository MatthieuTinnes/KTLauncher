package app.matthieu.ktlauncher.data.remote

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import kotlin.random.Random

class WikimediaClientTest {
    private val server = MockWebServer()
    private val today = LocalDate.of(2026, 12, 13)
    private lateinit var client: WikimediaClient

    @Before
    fun setUp() {
        server.start()
        client = WikimediaClient(Http("test-agent"), baseUrl = server.url("/"), random = Random(42), today = { today })
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun page(
        name: String,
        width: Int = 3000,
        height: Int = 2000,
        index: Int = 1,
        mime: String = "image/jpeg",
        artist: String = """<bdi><a href=\"https://www.wikidata.org/wiki/Q1\">Jane &amp; John</a></bdi>""",
    ) = """
        {
          "title": "File:$name.jpg",
          "index": $index,
          "imageinfo": [{
            "width": $width, "height": $height, "mime": "$mime", "size": 1,
            "thumburl": "https://upload.example/thumb/$name.jpg",
            "descriptionurl": "https://commons.example/wiki/File:$name.jpg",
            "extmetadata": {
              "Artist": {"value": "$artist", "source": "commons-desc-page"},
              "LicenseShortName": {"value": "CC BY-SA 4.0", "source": "commons-desc-page"}
            }
          }]
        }
    """.trimIndent()

    private fun pages(vararg pages: String) = """{"batchcomplete": true, "query": {"pages": [${pages.joinToString()}]}}"""

    @Test
    fun `search keeps big landscape images, in the search order`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                pages(
                    page("Second", index = 2),
                    page("Portrait", width = 2000, height = 3000, index = 3),
                    page("Small", width = 1280, height = 720, index = 4),
                    page("Panorama", width = 8000, height = 2000, index = 5),
                    page("Video", mime = "video/webm", index = 6),
                    page("First", width = 3840, height = 2160, index = 1),
                ),
            ),
        )

        val photos = client.search("cats")

        val url = server.takeRequest().requestUrl!!
        assertEquals("/w/api.php", url.encodedPath)
        assertEquals("search", url.queryParameter("generator"))
        assertEquals("6", url.queryParameter("gsrnamespace"))
        assertEquals(
            "cats incategory:Featured_pictures_on_Wikimedia_Commons|Quality_images filetype:bitmap filew:>1919",
            url.queryParameter("gsrsearch"),
        )
        assertEquals("330", url.queryParameter("iiurlwidth"))
        assertEquals(listOf("File:First.jpg", "File:Second.jpg"), photos.map { it.title })
        assertEquals("https://upload.example/thumb/First.jpg", photos[0].thumbnailUrl)
        assertEquals(PhotoCredit("Jane & John · CC BY-SA 4.0", "https://commons.example/wiki/File:First.jpg"), photos[0].credit)
    }

    @Test
    fun `picture of the day is one of random days since 2010, sized for the screen`() = runTest {
        server.enqueue(MockResponse().setBody(pages(page("Portrait", width = 2000, height = 3000), page("Lake"))))

        val photo = client.randomPictureOfTheDay(screenWidth = 1920)

        val url = server.takeRequest().requestUrl!!
        assertEquals("images", url.queryParameter("generator"))
        assertEquals("1920", url.queryParameter("iiurlwidth"))
        val days = url.queryParameter("titles")!!.split("|").map { LocalDate.parse(it.removePrefix("Template:Potd/")) }
        assertTrue(days.size in 2..10)
        assertTrue(days.all { !it.isBefore(WikimediaClient.FIRST_PICTURE_OF_THE_DAY) && !it.isAfter(today) })
        assertEquals("https://upload.example/thumb/Lake.jpg", photo.imageUrl)
    }

    @Test(expected = IOException::class)
    fun `picture of the day fails when none fits the screen`() = runTest {
        server.enqueue(MockResponse().setBody(pages(page("Portrait", width = 2000, height = 3000))))
        client.randomPictureOfTheDay(screenWidth = 1920)
    }

    @Test
    fun `topic picks among featured pictures at a random offset`() = runTest {
        server.enqueue(MockResponse().setBody("""{"query": {"searchinfo": {"totalhits": 120}, "search": []}}"""))
        server.enqueue(MockResponse().setBody(pages(page("Mountain"))))

        val photo = client.randomPhoto("landscape", screenWidth = 2560)

        val count = server.takeRequest().requestUrl!!
        assertEquals("search", count.queryParameter("list"))
        assertEquals("landscape incategory:Featured_pictures_on_Wikimedia_Commons filetype:bitmap filew:>1919", count.queryParameter("srsearch"))
        val search = server.takeRequest().requestUrl!!
        assertTrue(search.queryParameter("gsroffset")!!.toInt() in 0..100)
        assertEquals("20", search.queryParameter("gsrlimit"))
        assertEquals("3840", search.queryParameter("iiurlwidth"))
        assertEquals("https://upload.example/thumb/Mountain.jpg", photo.imageUrl)
    }

    @Test(expected = IOException::class)
    fun `topic without featured pictures fails`() = runTest {
        server.enqueue(MockResponse().setBody("""{"query": {"searchinfo": {"totalhits": 0}, "search": []}}"""))
        client.randomPhoto("nothing", screenWidth = 1920)
    }

    @Test
    fun `search result is downloaded at the screen width`() = runTest {
        val found = CommonsPhoto("File:Lake.jpg", "https://upload.example/thumb/small.jpg", PhotoCredit("x", "y"))
        server.enqueue(MockResponse().setBody(pages(page("Lake"))))

        val photo = client.photo(found, screenWidth = 1280)

        val url = server.takeRequest().requestUrl!!
        assertEquals("File:Lake.jpg", url.queryParameter("titles"))
        assertEquals("1280", url.queryParameter("iiurlwidth"))
        assertEquals("https://upload.example/thumb/Lake.jpg", photo.imageUrl)
    }

    @Test
    fun `credit without author shows the licence`() = runTest {
        server.enqueue(MockResponse().setBody(pages(page("Lake", artist = ""))))

        assertEquals("CC BY-SA 4.0", client.search("lake").single().credit.text)
    }

    @Test
    fun `html metadata becomes plain text`() {
        assertEquals(
            "Diego Delso & <friends> é",
            WikimediaClient.htmlToText("<bdi><a href=\"x\"><span title=\"y\">Diego Delso</span></a></bdi> &amp; &lt;friends&gt;\n&#233;"),
        )
        assertEquals("&lt;", WikimediaClient.htmlToText("&amp;lt;"))
    }

    @Test
    fun `thumbnails use the widths Wikimedia renders ahead`() {
        assertEquals(1280, WikimediaClient.standardWidth(960))
        assertEquals(1920, WikimediaClient.standardWidth(1920))
        assertEquals(3840, WikimediaClient.standardWidth(2560))
        assertEquals(3840, WikimediaClient.standardWidth(7680))
    }

    @Test(expected = IOException::class)
    fun `http errors are reported`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429))
        client.search("x")
    }
}
