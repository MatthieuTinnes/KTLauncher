package app.matthieu.ktlauncher.data.remote

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UnsplashClientTest {
    private val server = MockWebServer()
    private lateinit var client: UnsplashClient

    @Before
    fun setUp() {
        server.start()
        client = UnsplashClient("key", baseUrl = server.url("/"))
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun photoJson(id: String) = """
        {
          "id": "$id",
          "unused": true,
          "urls": {"raw": "${server.url("/raw/$id")}", "small": "${server.url("/small/$id")}", "full": "x"},
          "user": {"name": "Jane", "links": {"html": "https://unsplash.com/@jane"}},
          "links": {"download_location": "${server.url("/photos/$id/download")}"}
        }
    """.trimIndent()

    @Test
    fun `enabled only with an access key`() {
        assertTrue(client.enabled)
        assertFalse(UnsplashClient("").enabled)
    }

    @Test
    fun `random photo is a landscape one for the query`() = runTest {
        server.enqueue(MockResponse().setBody(photoJson("p1")))

        val photo = client.randomPhoto("space wallpaper")

        val request = server.takeRequest()
        assertEquals("/photos/random", request.requestUrl!!.encodedPath)
        assertEquals("space wallpaper", request.requestUrl!!.queryParameter("query"))
        assertEquals("landscape", request.requestUrl!!.queryParameter("orientation"))
        assertEquals("Client-ID key", request.getHeader("Authorization"))
        assertEquals("p1", photo.id)
        assertEquals("Jane", photo.username)
        assertEquals("https://unsplash.com/@jane?utm_source=ktlauncher&utm_medium=referral", photo.userLink)
    }

    @Test
    fun `search asks for 30 photos`() = runTest {
        server.enqueue(MockResponse().setBody("[${photoJson("p1")}, ${photoJson("p2")}]"))

        val photos = client.searchPhotos("cats")

        assertEquals("30", server.takeRequest().requestUrl!!.queryParameter("count"))
        assertEquals(listOf("p1", "p2"), photos.map { it.id })
    }

    @Test
    fun `download tracks the photo then fetches it resized`() = runTest {
        server.enqueue(MockResponse().setBody(photoJson("p1")))
        val photo = client.randomPhoto("x")
        server.takeRequest()
        server.enqueue(MockResponse().setBody("{}"))
        server.enqueue(MockResponse().setBody(Buffer().write(byteArrayOf(1, 2, 3))))

        val bytes = client.downloadPhoto(photo, 1920, 1080)

        assertEquals("/photos/p1/download", server.takeRequest().requestUrl!!.encodedPath)
        val image = server.takeRequest().requestUrl!!
        assertEquals("/raw/p1", image.encodedPath)
        assertEquals("1920", image.queryParameter("w"))
        assertEquals("1080", image.queryParameter("h"))
        assertEquals("jpg", image.queryParameter("fm"))
        assertArrayEquals(byteArrayOf(1, 2, 3), bytes)
    }

    @Test(expected = java.io.IOException::class)
    fun `http errors are reported`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403))
        client.randomPhoto("x")
    }
}
