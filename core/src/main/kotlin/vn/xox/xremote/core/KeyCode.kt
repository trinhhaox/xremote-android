package vn.xox.xremote.core

public data class KeyStroke(val code: String, val needsShift: Boolean)

/** W3C `KeyboardEvent.code` names, looked up by character (US layout) or by USB HID usage. */
public object KeyCode {
    private val modifierCodes: List<Pair<KeyModifiers, String>> = listOf(
        KeyModifiers.CONTROL to "ControlLeft",
        KeyModifiers.OPTION to "AltLeft",
        KeyModifiers.SHIFT to "ShiftLeft",
        KeyModifiers.COMMAND to "MetaLeft",
    )

    /** Key codes of the modifier keys in [modifiers], in the order they are pressed. */
    public fun codes(modifiers: KeyModifiers): List<String> =
        modifierCodes.filter { (flag, _) -> flag in modifiers }.map { it.second }

    public fun modifier(code: String): KeyModifiers = when (code) {
        "ShiftLeft", "ShiftRight" -> KeyModifiers.SHIFT
        "ControlLeft", "ControlRight" -> KeyModifiers.CONTROL
        "AltLeft", "AltRight" -> KeyModifiers.OPTION
        "MetaLeft", "MetaRight" -> KeyModifiers.COMMAND
        else -> KeyModifiers.NONE
    }

    public fun isModifier(code: String): Boolean = code == "CapsLock" || !modifier(code).isEmpty

    /** The key stroke that types [character] on a US layout, or null when it has no key of its own. */
    public fun stroke(character: Char): KeyStroke? = strokes[character]

    private val strokes: Map<Char, KeyStroke> = buildMap {
        for (letter in 'a'..'z') {
            val upper = letter.uppercaseChar()
            put(letter, KeyStroke("Key$upper", false))
            put(upper, KeyStroke("Key$upper", true))
        }
        "1234567890".zip("!@#$%^&*()").forEach { (digit, symbol) ->
            put(digit, KeyStroke("Digit$digit", false))
            put(symbol, KeyStroke("Digit$digit", true))
        }
        listOf(
            Triple('-', '_', "Minus"), Triple('=', '+', "Equal"), Triple('[', '{', "BracketLeft"),
            Triple(']', '}', "BracketRight"), Triple('\\', '|', "Backslash"), Triple(';', ':', "Semicolon"),
            Triple('\'', '"', "Quote"), Triple('`', '~', "Backquote"), Triple(',', '<', "Comma"),
            Triple('.', '>', "Period"), Triple('/', '?', "Slash"),
        ).forEach { (plain, shifted, code) ->
            put(plain, KeyStroke(code, false))
            put(shifted, KeyStroke(code, true))
        }
        put(' ', KeyStroke("Space", false))
    }

    /** USB HID keyboard page usage, as reported by a hardware keyboard. */
    public fun code(hidUsage: Int): String? = when (hidUsage) {
        in 0x04..0x1D -> "Key${'A' + (hidUsage - 0x04)}"
        in 0x1E..0x26 -> "Digit${hidUsage - 0x1D}"
        in 0x3A..0x45 -> "F${hidUsage - 0x39}"
        in 0x68..0x6F -> "F${hidUsage - 0x68 + 13}"
        in 0x59..0x61 -> "Numpad${hidUsage - 0x58}"
        else -> namedUsages[hidUsage]
    }

    private val namedUsages: Map<Int, String> = mapOf(
        0x27 to "Digit0", 0x28 to "Enter", 0x29 to "Escape", 0x2A to "Backspace", 0x2B to "Tab", 0x2C to "Space",
        0x2D to "Minus", 0x2E to "Equal", 0x2F to "BracketLeft", 0x30 to "BracketRight", 0x31 to "Backslash",
        0x33 to "Semicolon", 0x34 to "Quote", 0x35 to "Backquote", 0x36 to "Comma", 0x37 to "Period", 0x38 to "Slash",
        0x39 to "CapsLock", 0x49 to "Insert", 0x4A to "Home", 0x4B to "PageUp", 0x4C to "Delete", 0x4D to "End",
        0x4E to "PageDown", 0x4F to "ArrowRight", 0x50 to "ArrowLeft", 0x51 to "ArrowDown", 0x52 to "ArrowUp",
        0x54 to "NumpadDivide", 0x55 to "NumpadMultiply", 0x56 to "NumpadSubtract", 0x57 to "NumpadAdd",
        0x58 to "NumpadEnter", 0x62 to "Numpad0", 0x63 to "NumpadDecimal", 0x64 to "IntlBackslash",
        0xE0 to "ControlLeft", 0xE1 to "ShiftLeft", 0xE2 to "AltLeft", 0xE3 to "MetaLeft",
        0xE4 to "ControlRight", 0xE5 to "ShiftRight", 0xE6 to "AltRight", 0xE7 to "MetaRight",
    )
}
