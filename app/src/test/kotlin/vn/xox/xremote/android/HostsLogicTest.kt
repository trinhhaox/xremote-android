package vn.xox.xremote.android

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json
import vn.xox.xremote.android.guide.ScreenGesture
import vn.xox.xremote.android.hosts.SavedHost
import vn.xox.xremote.android.settings.CodecChoice
import vn.xox.xremote.android.settings.PointerMode
import vn.xox.xremote.android.settings.QualityChoice
import vn.xox.xremote.core.ConnectionMode
import vn.xox.xremote.core.HostAddress
import vn.xox.xremote.core.HostLink
import vn.xox.xremote.core.VideoCodec
import vn.xox.xremote.core.WakeTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HostsLogicTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(SavedHost.serializer())

    @Test
    fun savedHostsSurviveSerialization() {
        val hosts = listOf(
            SavedHost("a", "Mac", false, ConnectionMode.TAILSCALE, "mac.example.ts.net", 7443, "macos", listOf(WakeTarget("aa:bb:cc:dd:ee:ff", "192.168.1.255")), "1", 1_700_000_000_000),
            SavedHost("b", "Desk", true, ConnectionMode.DIRECT, "192.168.1.20", 7444),
        )
        assertEquals(hosts, json.decodeFromString(serializer, json.encodeToString(serializer, hosts)))
    }

    @Test
    fun savedHostIgnoresUnknownKeysAndKeepsDefaults() {
        val text = """[{"id":"x","name":"N","mode":"DIRECT","host":"10.0.0.2","port":7444,"future":1}]"""
        val host = json.decodeFromString(serializer, text).single()
        assertEquals(HostAddress(ConnectionMode.DIRECT, "10.0.0.2", 7444), host.address)
        assertNull(host.lan)
        assertEquals(false, host.hasCustomName)
    }

    @Test
    fun linkWithCodeKeepsItOutOfTheSavedHost() {
        val link = HostLink.parse("HTTP://192.168.1.20:7444/T/7K3QXD")
        assertEquals("7K3QXD", link.token)
        assertTrue(SavedHost.serializer().descriptor.elementNames.none { it.contains("token", ignoreCase = true) })
    }

    @Test
    fun gesturesFollowThePointerMode() {
        assertTrue(ScreenGesture.MOVE in ScreenGesture.available(PointerMode.TRACKPAD, showsMouse = true))
        assertTrue(ScreenGesture.SCROLL_TWO in ScreenGesture.available(PointerMode.TRACKPAD, showsMouse = false))
        assertTrue(ScreenGesture.MOVE_PICTURE in ScreenGesture.available(PointerMode.TRACKPAD, showsMouse = true))
        assertTrue(ScreenGesture.POINT_AND_CLICK in ScreenGesture.available(PointerMode.TOUCH, showsMouse = true))
        assertTrue(ScreenGesture.MOVE !in ScreenGesture.available(PointerMode.TOUCH, showsMouse = true))
    }

    @Test
    fun streamChoicesMapToSessionValues() {
        assertNull(QualityChoice.AUTOMATIC.maxBitrateMbps)
        assertEquals(3, QualityChoice.DATA_SAVER.maxBitrateMbps)
        assertNull(CodecChoice.AUTOMATIC.forced)
        assertEquals(VideoCodec.H265, CodecChoice.H265.forced)
    }
}
