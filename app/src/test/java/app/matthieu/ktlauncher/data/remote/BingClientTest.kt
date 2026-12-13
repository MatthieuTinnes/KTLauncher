package app.matthieu.ktlauncher.data.remote

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException
import kotlin.random.Random

class BingClientTest {
    private val server = MockWebServer()
    private lateinit var client: BingClient

    @Before
    fun setUp() {
        server.start()
        // Random(0).nextInt(1) is 0: with one wallpaper left, it is always picked.
        client = BingClient(Http("test-agent"), baseUrl = server.url("/"), random = Random(0))
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun image(name: String, wallpaper: Boolean) = """
        {
          "urlbase": "/th?id=OHR.${name}_FR-FR123",
          "copyright": "$name (© Someone/Getty Images)",
          "copyrightlink": "https://www.bing.com/search?q=$name",
          "wp": $wallpaper,
          "unused": 1
        }
    """.trimIndent()

    @Test
    fun `asks for the archive of the market and keeps the wallpapers only`() = runTest {
        server.enqueue(MockResponse().setBody("""{"images": [${image("NoWallpaper", false)}, ${image("Horses", true)}]}"""))

        val photo = client.randomPhoto("fr-FR", screenWidth = 1920)

        val request = server.takeRequest()
        assertEquals("/HPImageArchive.aspx", request.requestUrl!!.encodedPath)
        assertEquals("js", request.requestUrl!!.queryParameter("format"))
        assertEquals("8", request.requestUrl!!.queryParameter("n"))
        assertEquals("fr-FR", request.requestUrl!!.queryParameter("mkt"))
        assertEquals("test-agent", request.getHeader("User-Agent"))
        assertEquals(server.url("/th?id=OHR.Horses_FR-FR123_1920x1080.jpg").toString(), photo.imageUrl)
        assertEquals("Horses (© Someone/Getty Images)", photo.credit.text)
        assertEquals("https://www.bing.com/search?q=Horses", photo.credit.link)
    }

    @Test
    fun `4K screens get the UHD picture`() = runTest {
        server.enqueue(MockResponse().setBody("""{"images": [${image("Horses", true)}]}"""))

        val photo = client.randomPhoto("en-US", screenWidth = 3840)

        assertEquals(server.url("/th?id=OHR.Horses_FR-FR123_UHD.jpg").toString(), photo.imageUrl)
    }

    @Test(expected = IOException::class)
    fun `fails without any wallpaper`() = runTest {
        server.enqueue(MockResponse().setBody("""{"images": [${image("NoWallpaper", false)}]}"""))
        client.randomPhoto("fr-FR", screenWidth = 1920)
    }

    @Test(expected = IOException::class)
    fun `http errors are reported`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        client.randomPhoto("fr-FR", screenWidth = 1920)
    }
}
