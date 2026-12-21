package vn.xox.xremote.core

/** Adjusts our own offer so the host may send the full resolution and stereo sound. */
public object SessionDescriptionTuning {
    /** H.264 level 5.2 and H.265 level 5.1 cover a 4K-class display at 60 fps on phones that decode in hardware. */
    public const val MINIMUM_H264_LEVEL: Int = 0x34
    public const val MINIMUM_H265_LEVEL: Int = 153

    public fun tuned(sdp: String): String {
        val newline = if (sdp.contains("\r\n")) "\r\n" else "\n"
        val lines = sdp.split(newline)
        val codecs = payloadNames(lines)
        return lines.joinToString(newline) { line -> tuneLine(line, codecs) }
    }

    private fun tuneLine(line: String, codecs: Map<String, String>): String {
        if (!line.startsWith("a=fmtp:")) return line
        val space = line.indexOf(' ')
        if (space < 0) return line
        val payload = line.substring(7, space)
        val parameters = line.substring(space + 1).split(';').map { it.trim() }
        val changed = tune(parameters, codecs[payload]) ?: return line
        return "a=fmtp:$payload ${changed.joinToString(";")}"
    }

    private fun tune(parameters: List<String>, codec: String?): List<String>? = when (codec) {
        "h264" -> parameters.map { parameter ->
            val value = parameter.valueOf("profile-level-id")
            val level = value?.takeIf { it.length == 6 }?.substring(4)?.toIntOrNull(16)
            if (value != null && level != null && level < MINIMUM_H264_LEVEL) {
                "profile-level-id=${value.substring(0, 4)}${MINIMUM_H264_LEVEL.toString(16)}"
            } else {
                parameter
            }
        }
        "h265" -> parameters.map { parameter ->
            val level = parameter.valueOf("level-id")?.toIntOrNull()
            if (level != null && level < MINIMUM_H265_LEVEL) "level-id=$MINIMUM_H265_LEVEL" else parameter
        }
        "opus" -> if (parameters.any { it.startsWith("stereo=") }) null else parameters + "stereo=1"
        else -> null
    }

    private fun payloadNames(lines: List<String>): Map<String, String> {
        val names = HashMap<String, String>()
        for (line in lines) {
            if (!line.startsWith("a=rtpmap:")) continue
            val parts = line.removePrefix("a=rtpmap:").split(' ', limit = 2)
            if (parts.size != 2) continue
            val name = parts[1].split('/').firstOrNull() ?: continue
            names[parts[0]] = name.lowercase()
        }
        return names
    }

    private fun String.valueOf(name: String): String? = if (startsWith("$name=")) substring(name.length + 1) else null
}
