package vn.xox.xremote.core

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SupportTest {
    @Test
    fun vietnameseEditsBecomeSmallDiffs() {
        assertEquals(TextEdit.between("xxe", "xxê"), TextEdit.between("tie", "tiê"))
        val edit = TextEdit.between("Vi\u00EAt", "Vi\u1EC7t")
        assertEquals(2, edit.deleteCount)
        assertEquals("\u1EC7t", edit.insertion)
        assertEquals(0, TextEdit.between("", "").deleteCount)
    }

    @Test
    fun chunksKeepCharactersWhole() {
        val text = "\uD83D\uDC68".repeat(700) + "e\u0302".repeat(600)
        val chunks = TextChunks.split(text)
        assertEquals(text, chunks.joinToString(""))
        assertTrue(chunks.all { it.length <= 1024 })
        // No chunk starts with a low surrogate or a lone combining mark.
        assertTrue(chunks.none { it.first().isLowSurrogate() || it.first() == '\u0302' })
        assertTrue(TextChunks.split("").isEmpty())
    }

    @Test
    fun oversizedClusterNeverSplitsSurrogates() {
        val cluster = "a" + "\u0301".repeat(30)
        val chunks = TextChunks.split(cluster, limit = 8)
        assertEquals(cluster, chunks.joinToString(""))
        val emoji = TextChunks.split("\uD83D\uDC68".repeat(5), limit = 3)
        assertEquals(5, emoji.size)
        assertTrue(emoji.all { it == "\uD83D\uDC68" })
    }

    @Test
    fun linuxPlanSplitsKeysFromPaste() {
        val plan = LinuxTextStep.plan("a\u1EC7B")
        assertEquals(
            listOf(
                LinuxTextStep.Keys(listOf(KeyCode.stroke('a')!!)),
                LinuxTextStep.Paste("\u1EC7"),
                LinuxTextStep.Keys(listOf(KeyCode.stroke('B')!!)),
            ),
            plan,
        )
    }

    @Test
    fun keyCodes() {
        assertEquals(KeyStroke("KeyB", true), KeyCode.stroke('B'))
        assertEquals(KeyStroke("Digit1", true), KeyCode.stroke('!'))
        assertNull(KeyCode.stroke('\u1EC7'))
        assertEquals("KeyA", KeyCode.code(0x04))
        assertEquals("KeyZ", KeyCode.code(0x1D))
        assertEquals("Digit9", KeyCode.code(0x26))
        assertEquals("Digit0", KeyCode.code(0x27))
        assertEquals("F12", KeyCode.code(0x45))
        assertEquals("F13", KeyCode.code(0x68))
        assertEquals("Numpad1", KeyCode.code(0x59))
        assertNull(KeyCode.code(0x01))
        assertTrue(KeyCode.isModifier("MetaRight"))
        assertTrue(KeyCode.isModifier("CapsLock"))
        assertFalse(KeyCode.isModifier("KeyA"))
        assertEquals(listOf("ControlLeft", "MetaLeft"), KeyCode.codes(KeyModifiers.COMMAND + KeyModifiers.CONTROL))
    }

    @Test
    fun hostMessages() {
        assertEquals(HostMessage.SessionReplaced, HostMessage.parse("session-replaced"))
        assertEquals(HostMessage.DirectionSwitched, HostMessage.parse("""{"type":"direction-switched"}"""))
        assertEquals(HostMessage.DisplayConfigurationChanged, HostMessage.parse("display-configuration-changed".toByteArray()))
        assertEquals(HostMessage.CursorShape("text"), HostMessage.parse("""{"type":"cursor-shape","cursor":"text"}"""))
        assertEquals(HostMessage.CursorShape("default"), HostMessage.parse("""{"type":"cursor-shape"}"""))
        assertEquals(HostMessage.CursorEmbedded(true), HostMessage.parse("""{"type":"cursor-embedded","embedded":true}"""))
        assertNull(HostMessage.parse("{broken"))
        assertNull(HostMessage.parse("""{"type":"new-thing"}"""))
        assertNull(HostMessage.parse("""{"nothing":1}"""))
        assertNull(HostMessage.parse("some-unknown-text"))
    }

    @Test
    fun clipboardMessages() {
        assertEquals(HostMessage.ClipboardText("chào"), HostMessage.parse("""{"type":"clipboard-text","text":"chào"}"""))
        assertEquals(HostMessage.ClipboardText(null), HostMessage.parse("""{"type":"clipboard-text","fetch":true}"""))
        val one = RemoteFile("a", 1, "t")
        val two = RemoteFile("b", 2, "u")
        assertEquals(HostMessage.ClipboardFiles(listOf(one)), HostMessage.parse("""{"type":"clipboard-file","name":"a","size":1,"token":"t"}"""))
        val many = """{"type":"clipboard-file","name":"a","size":1,"token":"t","files":[{"name":"a","size":1,"token":"t"},{"name":"b","size":2,"token":"u"}]}"""
        assertEquals(HostMessage.ClipboardFiles(listOf(one, two)), HostMessage.parse(many))
        assertNull(HostMessage.parse("""{"type":"clipboard-file","name":"a"}"""))
    }

    @Test
    fun remoteNamesAreSafe() {
        for ((name, expected) in listOf("../.." to "file", "" to "file", "C:\\x\\y.txt" to "y.txt", "\u1EA3nh.png" to "\u1EA3nh.png")) {
            assertEquals(expected, RemoteFile(name, 0, "").safeName, name)
        }
        assertEquals(120, RemoteFile("a".repeat(300), 0, "").safeName.length)
    }

    @Test
    fun offerIsRaisedToLargeDisplays() {
        val sdp = listOf(
            "a=rtpmap:96 H264/90000", "a=fmtp:96 level-asymmetry-allowed=1;packetization-mode=1;profile-level-id=640c1f",
            "a=rtpmap:98 H265/90000", "a=fmtp:98 level-id=93;profile-id=1;tier-flag=0",
            "a=rtpmap:99 rtx/90000", "a=fmtp:99 apt=96",
            "a=rtpmap:111 opus/48000/2", "a=fmtp:111 minptime=10;useinbandfec=1", "",
        ).joinToString("\r\n")
        val tuned = SessionDescriptionTuning.tuned(sdp)
        assertTrue(tuned.contains("packetization-mode=1;profile-level-id=640c34\r\n"))
        assertTrue(tuned.contains("a=fmtp:98 level-id=153;profile-id=1;tier-flag=0"))
        assertTrue(tuned.contains("a=fmtp:99 apt=96\r\n"))
        assertTrue(tuned.contains("useinbandfec=1;stereo=1"))
        assertEquals(tuned, SessionDescriptionTuning.tuned(tuned))
    }

    @Test
    fun highEnoughLevelsAreKept() {
        val sdp = "a=rtpmap:96 H264/90000\na=fmtp:96 profile-level-id=640c34\na=rtpmap:98 H265/90000\na=fmtp:98 level-id=180\n"
        assertEquals(sdp, SessionDescriptionTuning.tuned(sdp))
    }

    private val lenient = Json { ignoreUnknownKeys = true }
    private val wire = Json { encodeDefaults = true; explicitNulls = false }

    @Test
    fun offerEncodesExactFieldNames() {
        val offer = OfferRequest("v=0", "d", 60, true, "android-12345678", preferredCodec = VideoCodec.H265)
        val json: JsonObject = wire.parseToJsonElement(wire.encodeToString(offer)).jsonObject
        assertEquals(setOf("sdp", "displayID", "fps", "audio", "clientId", "showCursor", "preferredCodec"), json.keys)
        assertEquals("H265", json.getValue("preferredCodec").jsonPrimitive.content)
        assertEquals("60", json.getValue("fps").jsonPrimitive.content)
        assertEquals("true", json.getValue("audio").jsonPrimitive.content)
    }

    @Test
    fun offerCarriesDecoderLimitAndDisplayPixels() {
        val offer = OfferRequest("v=0", "d", 60, true, "android-12345678", maxWidth = 1838, maxHeight = 1148)
        val json: JsonObject = wire.parseToJsonElement(wire.encodeToString(offer)).jsonObject
        assertEquals("1838", json.getValue("maxWidth").jsonPrimitive.content)
        assertEquals("1148", json.getValue("maxHeight").jsonPrimitive.content)
        val display = lenient.decodeFromString<HostDisplay>("""{"id":"x","name":"n","width":1470,"height":918,"pixelWidth":2940,"pixelHeight":1836}""")
        assertEquals(2940, display.pixelWidth)
    }

    @Test
    fun modelsDecodeHostJson() {
        val status = lenient.decodeFromString<HostStatus>(
            """{"name":"Mac","platform":"macos","displays":[{"id":"a","name":"A","width":1,"height":2,"pixelWidth":3,"primary":false},
            {"id":"b","name":"B","width":1,"height":2,"primary":true}],"codecs":["H265","H264"],"sessions":[],"update":{"current":"2"}}""",
        )
        assertTrue(status.supportsH265)
        assertEquals("b", status.preferredDisplay(null)?.id)
        assertEquals("a", status.preferredDisplay("a")?.id)
        assertEquals("b", status.preferredDisplay("gone")?.id)
        assertNull(HostStatus("x").preferredDisplay(null))
    }

    @Test
    fun reconnectStops() {
        val policy = ReconnectPolicy()
        for (expected in ReconnectPolicy.DELAYS) assertEquals(expected, policy.nextDelay())
        assertNull(policy.nextDelay())
        policy.reset()
        assertEquals(ReconnectPolicy.DELAYS[0], policy.nextDelay())
    }

    @Test
    fun tailnetRecognised() {
        for ((nic, address) in listOf("tun0" to "100.64.0.1", "utun0" to "100.127.255.254", "utun4" to "fd7a:115c:a1e0::1", "tun1" to "fd7a:115c:a1e0:ab12::1%tun1")) {
            assertTrue(TailnetInterface.isTailnet(nic, address), "$nic $address")
        }
        for ((nic, address) in listOf(
            "rmnet0" to "100.70.1.2", "tun3" to "10.8.0.2", "tun3" to "100.63.0.1", "tun3" to "100.128.0.1",
            "utun1" to "fe80::1%utun1", "wlan0" to "192.168.1.5", "tun2" to "", "tun2" to "100.64.0",
        )) {
            assertFalse(TailnetInterface.isTailnet(nic, address), "$nic $address")
        }
        TailnetInterface.isUp()
    }

    @Test
    fun viewportMapsAndZooms() {
        val view = Viewport(PxSize(400.0, 800.0), PxSize(1600.0, 1000.0))
        assertEquals(PxRect(0.0, 275.0, 400.0, 250.0), view.contentFrame)
        assertNull(view.screenPoint(PxPoint(200.0, 100.0)))
        assertEquals(ScreenPoint(0.25, 0.5), view.screenPoint(PxPoint(100.0, 400.0)))

        val anchor = PxPoint(100.0, 400.0)
        view.scale(2.0, anchor)
        val held = assertNotNull(view.screenPoint(anchor))
        assertTrue(abs(held.x - 0.25) < 1e-9 && abs(held.y - 0.5) < 1e-9)

        view.reveal(ScreenPoint(1.0, 0.5), 40.0)
        assertEquals(400.0, view.contentFrame.maxX)
        view.scale(0.01, anchor)
        assertEquals(1.0, view.zoom)
        assertEquals(PxPoint.ZERO, view.offset)
    }

    @Test
    fun smallPictureMovesButStaysVisible() {
        val view = Viewport(PxSize(400.0, 800.0), PxSize(1600.0, 1000.0))
        view.pan(PxPoint(50.0, -100.0))
        assertEquals(PxRect(0.0, 175.0, 400.0, 250.0), view.contentFrame)
        view.pan(PxPoint(0.0, -1000.0))
        assertEquals(0.0, view.contentFrame.minY)
        view.reveal(ScreenPoint(0.5, 0.0), 48.0)
        assertEquals(0.0, view.contentFrame.minY)
    }

    @Test
    fun emptyViewportIsSafe() {
        val view = Viewport()
        assertNull(view.screenPoint(PxPoint.ZERO))
        assertEquals(ScreenPoint.CENTER, view.moving(ScreenPoint.CENTER, PxPoint(5.0, 5.0)))
    }

    @Test
    fun modifiersCombine() {
        val both = KeyModifiers.SHIFT + KeyModifiers.COMMAND
        assertEquals(9, both.bits)
        assertTrue(KeyModifiers.SHIFT in both)
        assertEquals(KeyModifiers.COMMAND, both - KeyModifiers.SHIFT)
    }
}
