package vn.xox.xremote.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HostClientTest {
    private val server = MockWebServer().apply { start() }
    private val address = HostAddress(ConnectionMode.DIRECT, server.hostName, server.port)

    @AfterTest
    fun stop() = server.shutdown()

    private fun blocking(block: suspend () -> Unit) = runBlocking { block() }

    private fun client(token: String? = null) = HostClient(address, token)

    private fun reply(status: Int = 200, body: String = "{}", headers: Map<String, String> = emptyMap()) {
        server.enqueue(MockResponse().setResponseCode(status).setBody(body).also { r -> headers.forEach { (k, v) -> r.addHeader(k, v) } })
    }

    @Test
    fun signInKeepsCookieForLaterRequests() = blocking {
        reply(body = """{"ok":true}""", headers = mapOf("Set-Cookie" to "tr_direct=7K3QXD; HttpOnly; Path=/"))
        reply(body = """{"service":"tailremote","name":"Mac","lan":[{"ip":"1.2.3.4","mac":"AA:BB","broadcast":"1.2.3.255","subnet":"x"}]}""")
        val client = client()
        assertEquals("7K3QXD", client.signIn("7k3-qxd"))
        val device = client.device()
        assertEquals("Mac", device.name)
        assertEquals(listOf(WakeTarget("AA:BB", "1.2.3.255")), device.lan)

        val auth = server.takeRequest()
        assertEquals("POST", auth.method)
        assertEquals("/api/auth", auth.path)
        assertEquals("http://${server.hostName}:${server.port}", auth.getHeader("Origin"))
        assertEquals("""{"token":"7K3QXD"}""", auth.body.readUtf8())
        assertEquals("application/json", auth.getHeader("Content-Type"))
        val get = server.takeRequest()
        assertEquals("tr_direct=7K3QXD", get.getHeader("Cookie"))
        assertNull(get.getHeader("Origin"))
    }

    @Test
    fun statusCodesBecomeErrors() = blocking {
        val cases: List<Triple<MockResponse, String, HostError>> = listOf(
            Triple(MockResponse().setResponseCode(401), "", HostError.AuthRequired),
            Triple(MockResponse().setResponseCode(404), "", HostError.NotFound),
            Triple(MockResponse().setResponseCode(409).setBody("""{"code":"reverse-control"}"""), "", HostError.ReverseControl),
            Triple(MockResponse().setResponseCode(409).setBody("""{"error":"Same device"}"""), "", HostError.Rejected(409, "Same device")),
            Triple(MockResponse().setResponseCode(429).addHeader("Retry-After", "30"), "", HostError.TooManyAttempts(30)),
            Triple(MockResponse().setResponseCode(503).addHeader("Retry-After", "5"), "", HostError.Busy(5)),
            Triple(MockResponse().setResponseCode(500).setBody("oops"), "", HostError.Rejected(500, null)),
            Triple(MockResponse().setBody("<html>router</html>"), "", HostError.UnsupportedHost),
            Triple(MockResponse().setBody("""{"service":"other","name":"x"}"""), "", HostError.UnsupportedHost),
        )
        for ((response, _, expected) in cases) {
            server.enqueue(response)
            val error = assertFailsWith<HostError> { client().device() }
            assertEquals(expected, error)
        }
        assertTrue(HostError.Busy(null).isRetryable)
        assertTrue(HostError.Unreachable.isRetryable)
        assertTrue(HostError.Rejected(502, null).isRetryable)
        assertTrue(!HostError.Rejected(400, null).isRetryable)
        assertTrue(!HostError.AuthRequired.isRetryable)
    }

    @Test
    fun offerGoesOutWithOriginAndExactJson() = blocking {
        reply(body = """{"sessionID":"abc-1","sdp":"answer"}""")
        val answer = client("TOKEN1").open(OfferRequest("v=0", "disp", 60, false, "android-abcdefgh", maxBitrateMbps = 3))
        assertEquals(OfferAnswer("abc-1", "answer"), answer)
        val request = server.takeRequest()
        assertEquals("/api/offer", request.path)
        assertEquals(
            """{"sdp":"v=0","displayID":"disp","fps":60,"audio":false,"clientId":"android-abcdefgh","showCursor":false,"maxBitrateMbps":3}""",
            request.body.readUtf8(),
        )
    }

    @Test
    fun sessionCallsUseTheRightBodies() = blocking {
        repeat(4) { reply() }
        val client = client()
        client.changeDisplay("s-1", "d2")
        client.changeStream("s-1", 30, null)
        client.changeStream("s-1", 60, 25)
        client.close("s-1")
        assertEquals("""{"displayId":"d2"}""", server.takeRequest().also { assertEquals("/api/sessions/s-1/display", it.path) }.body.readUtf8())
        assertEquals("""{"fps":30,"updateBitrate":true}""", server.takeRequest().body.readUtf8())
        assertEquals("""{"fps":60,"updateBitrate":true,"maxBitrateMbps":25}""", server.takeRequest().body.readUtf8())
        val delete = server.takeRequest()
        assertEquals("DELETE", delete.method)
        assertEquals("http://${server.hostName}:${server.port}", delete.getHeader("Origin"))
        assertFailsWith<HostError.NotFound> { client.close("../x") }
    }

    @Test
    fun clipboardRoundTrip() = blocking {
        reply()
        reply(body = """{"text":"xin chào"}""")
        val client = client()
        client.setClipboard("Ti\u1EBFng")
        assertEquals("{\"text\":\"Ti\u1EBFng\"}", server.takeRequest().body.readUtf8())
        assertEquals("xin chào", client.clipboard())
    }

    @Test
    fun uploadNamesTheFileSafely() = blocking {
        reply(body = """{"name":"Ảnh 1.txt","path":"/x","size":9}""")
        val data = "xin chào".toByteArray()
        val progress = ArrayList<Double>()
        val saved = client().upload("Ảnh 1.txt", data.size.toLong(), { ByteArrayInputStream(data) }) { progress.add(it) }
        assertEquals(9L, saved.size)
        val request = server.takeRequest()
        assertEquals("Ảnh 1.txt", java.net.URLDecoder.decode(request.getHeader("X-Filename"), Charsets.UTF_8))
        assertTrue(request.getHeader("X-Filename")!!.all { it.code < 128 })
        assertEquals("downloads", request.getHeader("X-Destination"))
        assertEquals("application/octet-stream", request.getHeader("Content-Type"))
        assertEquals(data.size.toLong(), request.bodySize)
        assertEquals("http://${server.hostName}:${server.port}", request.getHeader("Origin"))
        assertEquals(1.0, progress.last())
    }

    @Test
    fun downloadEncodesTokenAndHandlesExpiry() = blocking {
        server.enqueue(MockResponse().setBody("data"))
        val sink = ByteArrayOutputStream()
        assertEquals(4L, client().download(RemoteFile("../a b.txt", 4, "t&x=1"), sink))
        assertEquals("data", sink.toString())
        assertEquals("/api/files/download?token=t%26x%3D1", server.takeRequest().path)
        reply(status = 404)
        assertFailsWith<HostError.NotFound> { client().download(RemoteFile("x", 1, "old"), ByteArrayOutputStream()) }
    }

    @Test
    fun redirectsAreNotFollowed() = blocking {
        server.enqueue(MockResponse().setResponseCode(302).addHeader("Location", "http://evil.example/"))
        val error = assertFailsWith<HostError> { client("TOKEN1").status() }
        assertEquals(HostError.Rejected(302, null), error)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun originFollowsTheMode() {
        assertEquals("https://may-a.example.ts.net:7443", HostAddress(ConnectionMode.TAILSCALE, "May-A.example.ts.net", 7443).origin)
        assertEquals("http://192.168.1.20:7444", HostAddress(ConnectionMode.DIRECT, "192.168.1.20", 7444).origin)
    }

    @Test
    fun missingHostIsUnreachable() = blocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertFailsWith<HostError.Unreachable> { client().status() }
    }

    @Test
    fun mapErrorIgnoresEnglishMessage() {
        assertEquals(HostError.ReverseControl, HostClient.mapError(409, """{"error":"whatever","code":"reverse-control"}""", null))
        assertEquals(HostError.Busy(null), HostClient.mapError(503, "", "soon"))
    }
}
