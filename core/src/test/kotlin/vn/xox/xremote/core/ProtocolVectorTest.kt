package vn.xox.xremote.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Runs every entry of the shared `test-vectors.json` (same file the iOS core is tested with). */
class ProtocolVectorTest {
    private val vectors: JsonObject = Json.parseToJsonElement(
        checkNotNull(javaClass.getResourceAsStream("/test-vectors.json")) { "test-vectors.json missing" }
            .readBytes().toString(Charsets.UTF_8),
    ).jsonObject

    private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }

    private fun String.unhex(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun JsonObject.str(key: String): String = getValue(key).jsonPrimitive.content

    @Test
    fun framesMatch() {
        val frames = vectors.getValue("frames").jsonArray
        assertTrue(frames.size >= 12)
        for (element in frames) {
            val frame = element.jsonObject
            val name = frame.str("name")
            val point = ScreenPoint(frame["x"]?.jsonPrimitive?.double ?: 0.0, frame["y"]?.jsonPrimitive?.double ?: 0.0)
            val modifiers = KeyModifiers(frame.getValue("modifiers").jsonPrimitive.int)
            val seq = frame["seq"]?.jsonPrimitive?.long ?: 0L
            val data: ByteArray? = when (val type = frame.str("type")) {
                "move" -> InputFrame.move(point, modifiers, seq)
                "down", "up" -> InputFrame.button(
                    MouseButton.entries.first { it.code == frame.getValue("button").jsonPrimitive.int },
                    type == "down", point, modifiers, seq,
                )
                "wheel" -> {
                    val flags = frame.getValue("flags").jsonPrimitive.int
                    InputFrame.wheel(
                        frame.getValue("dx").jsonPrimitive.double, frame.getValue("dy").jsonPrimitive.double,
                        if (flags and 2 == 0) null else point, modifiers, isPixel = flags and 1 != 0,
                    )
                }
                else -> InputFrame.key(
                    frame.str("code"), type == "keydown", modifiers, frame.getValue("repeat").jsonPrimitive.boolean,
                )
            }
            assertEquals(frame.str("hex"), data?.hex(), name)
            assertTrue(InputFrame.isWellFormed(data!!), "$name should be well formed")
        }
    }

    @Test
    fun rejectedFramesAreNotWellFormed() {
        val rejected = vectors.getValue("rejectedFrames").jsonArray
        assertTrue(rejected.isNotEmpty())
        for (element in rejected) {
            val entry = element.jsonObject
            assertFalse(InputFrame.isWellFormed(entry.str("hex").unhex()), entry.str("name"))
        }
    }

    @Test
    fun sequenceWraps() {
        for (element in vectors.getValue("sequence").jsonArray) {
            val step = element.jsonObject
            assertEquals(step.getValue("next").jsonPrimitive.long, SequenceCounter(step.getValue("previous").jsonPrimitive.long).next())
        }
    }

    @Test
    fun tokensNormalize() {
        for (element in vectors.getValue("tokens").jsonArray) {
            val token = element.jsonObject
            assertEquals(token.str("normalized"), AccessToken.normalize(token.str("input")))
        }
        assertEquals("legacy-Long_Token", AccessToken.normalize("legacy-Long_Token"))
    }

    @Test
    fun linksParse() {
        for (element in vectors.getValue("links").jsonArray) {
            val link = element.jsonObject
            val parsed = HostLink.parse(link.str("input"))
            assertEquals(link.str("origin"), parsed.address.origin)
            assertEquals(link.str("mode"), parsed.address.mode.name.lowercase())
            assertEquals(link.getValue("token").jsonPrimitive.let { if (it.content == "null") null else it.content }, parsed.token)
        }
    }

    @Test
    fun typedAddressesGetDefaults() {
        assertEquals("http://192.168.1.20:7444", HostLink.parse(" 192.168.1.20 ").address.origin)
        assertEquals("https://may-a.example.ts.net:7443", HostLink.parse("May-A.example.ts.net").address.origin)
        assertEquals(9000, HostLink.parse("10.0.0.5:9000").address.port)
        assertNull(HostLink.parse("http://192.168.1.20:7444/").token)
        assertNotNull(HostLink.parse("http://192.168.1.20:7444/t/7k3-qxd").token)
    }

    @Test
    fun badAddressesFail() {
        for (text in listOf("", "ftp://192.168.1.2", "http://a b", "http://u:p@192.168.1.2", "192.168.1.2:99999", "http://", "[::1]")) {
            assertFailsWith<LinkParseError.Invalid>(text) { HostLink.parse(text) }
        }
    }

    @Test
    fun publicPlainHttpIsRefused() {
        for (text in listOf("http://8.8.8.8", "http://example.com", "172.32.0.1", "192.168.1.20.evil.com")) {
            assertFailsWith<LinkParseError.InsecurePublicHost>(text) { HostLink.parse(text) }
        }
    }

    @Test
    fun invalidFramesAreNotBuilt() {
        assertNull(InputFrame.wheel(Double.NaN, 0.0, null, KeyModifiers.NONE))
        assertNull(InputFrame.key("", true, KeyModifiers.NONE))
        assertNull(InputFrame.key("a".repeat(256), true, KeyModifiers.NONE))
    }
}
