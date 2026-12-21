package vn.xox.xremote.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/** Messages the host sends on the `input` channel. Unknown ones are ignored, as the protocol asks. */
public sealed interface HostMessage {
    public data object DisplayConfigurationChanged : HostMessage

    public data object DirectionSwitched : HostMessage

    public data object SessionReplaced : HostMessage

    public data class CursorShape(val name: String) : HostMessage

    public data class CursorEmbedded(val embedded: Boolean) : HostMessage

    /** [text] is null when the text is too long for a message and has to be fetched. */
    public data class ClipboardText(val text: String?) : HostMessage

    public data class ClipboardFiles(val files: List<RemoteFile>) : HostMessage

    public companion object {
        private val json = Json { isLenient = false }

        /** Returns null for unknown, malformed or incomplete messages. */
        public fun parse(text: String): HostMessage? {
            if (!text.startsWith("{")) return from(text, null)
            val body = try {
                json.parseToJsonElement(text).jsonObject
            } catch (_: Exception) {
                return null
            }
            val type = (body["type"] as? JsonPrimitive)?.contentOrNull ?: return null
            return from(type, body)
        }

        public fun parse(data: ByteArray): HostMessage? = parse(String(data, Charsets.UTF_8))

        private fun from(name: String, body: JsonObject?): HostMessage? = when (name) {
            "display-configuration-changed" -> DisplayConfigurationChanged
            "direction-switched" -> DirectionSwitched
            "session-replaced" -> SessionReplaced
            "cursor-shape" -> CursorShape(body.string("cursor") ?: "default")
            "cursor-embedded" -> CursorEmbedded(body.boolean("embedded") ?: false)
            "clipboard-text" -> ClipboardText(body.string("text"))
            "clipboard-file" -> clipboardFiles(body)
            else -> null
        }

        private fun clipboardFiles(body: JsonObject?): HostMessage? {
            val list = body?.get("files")?.let { runCatching { it.jsonArray }.getOrNull() }
            val many = list?.mapNotNull { (it as? JsonObject)?.let(::file) }.orEmpty()
            if (many.isNotEmpty()) return ClipboardFiles(many)
            return file(body ?: return null)?.let { ClipboardFiles(listOf(it)) }
        }

        private fun file(item: JsonObject): RemoteFile? {
            val name = item.string("name") ?: return null
            val size = (item["size"] as? JsonPrimitive)?.longOrNull ?: return null
            val token = item.string("token") ?: return null
            return RemoteFile(name, size, token)
        }

        private fun JsonObject?.string(key: String): String? = (this?.get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

        private fun JsonObject?.boolean(key: String): Boolean? = (this?.get(key) as? JsonPrimitive)?.booleanOrNull
    }
}
