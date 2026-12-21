package vn.xox.xremote.android.input

import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import vn.xox.xremote.core.KeyCode
import vn.xox.xremote.core.KeyModifiers
import vn.xox.xremote.core.TextEdit

/**
 * Connects the soft keyboard to the computer. Text an input method is still composing (Vietnamese Telex and VNI,
 * for one) is only shown, not sent; it goes out once the keyboard commits it.
 */
internal class TextComposer(
    private val tapKey: (code: String, modifiers: KeyModifiers) -> Unit,
    private val typeText: (String) -> Unit,
) {
    var isActive: Boolean by mutableStateOf(false)
    var preview: String by mutableStateOf("")
        private set

    /** Modifiers chosen on the key bar; they stay on until the next key. */
    var sticky: KeyModifiers by mutableStateOf(KeyModifiers.NONE)
    private var field: ComposerEditText? = null
    private var synced = ""

    fun attach(view: ComposerEditText) {
        field = view
    }

    fun toggleKeyboard() = if (isActive) hide() else show()

    fun show() {
        val view = field ?: return
        view.requestFocus()
        view.context.getSystemService(InputMethodManager::class.java).showSoftInput(view, 0)
    }

    fun hide() {
        val view = field ?: return
        view.clearFocus()
        view.context.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(view.windowToken, 0)
    }

    fun toggle(modifier: KeyModifiers) {
        sticky = if (modifier in sticky) sticky - modifier else sticky + modifier
    }

    /** A key that moves the caret makes the hidden field out of date, so the field starts over. */
    fun tap(code: String) {
        startOver()
        tapKey(code, sticky)
        sticky = KeyModifiers.NONE
    }

    fun startOver() {
        field?.commitAndClear()
        synced = ""
        preview = ""
    }

    fun fieldCleared() {
        synced = ""
    }

    fun keyboardClosed() {
        synced = ""
        preview = ""
        sticky = KeyModifiers.NONE
    }

    // From the field

    fun composing(text: String) {
        preview = text
    }

    /** Returns true when the text was used as a shortcut and the field has to be emptied. */
    fun textChanged(text: String): Boolean {
        preview = ""
        val edit = TextEdit.between(synced, text)
        synced = text
        repeat(edit.deleteCount) { tapKey("Backspace", KeyModifiers.NONE) }
        if (edit.insertion.isEmpty()) return false
        val single = edit.insertion.singleOrNull()
        val stroke = single?.let(KeyCode::stroke)
        if (!sticky.isEmpty && stroke != null) {
            tapKey(stroke.code, if (stroke.needsShift) sticky + KeyModifiers.SHIFT else sticky)
            sticky = KeyModifiers.NONE
            synced = ""
            return true
        }
        send(edit.insertion)
        return false
    }

    /** Line breaks and tabs are keys; everything else is text. */
    private fun send(insertion: String) {
        val pending = StringBuilder()
        fun flush() {
            if (pending.isNotEmpty()) typeText(pending.toString())
            pending.clear()
        }
        for (character in insertion) {
            when (character) {
                '\n' -> { flush(); tapKey("Enter", KeyModifiers.NONE) }
                '\t' -> { flush(); tapKey("Tab", KeyModifiers.NONE) }
                '\r' -> Unit
                else -> pending.append(character)
            }
        }
        flush()
    }

    fun backspaceOnEmptyField() {
        tapKey("Backspace", sticky)
        sticky = KeyModifiers.NONE
    }
}

/** Invisible field that receives what the soft keyboard types, including composed Vietnamese. */
internal class ComposerEditText(context: Context, private val composer: TextComposer) : EditText(context) {
    private var isClearing = false

    init {
        alpha = 0.01f
        background = null
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        inputType = InputType.TYPE_CLASS_TEXT
        imeOptions = EditorInfo.IME_ACTION_NONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(editable: Editable) = edited(editable)
        })
        composer.attach(this)
    }

    private fun edited(editable: Editable) {
        if (isClearing) return
        val start = BaseInputConnection.getComposingSpanStart(editable)
        val end = BaseInputConnection.getComposingSpanEnd(editable)
        if (start >= 0 && end > start) {
            composer.composing(editable.substring(start, end))
        } else if (composer.textChanged(editable.toString()) || editable.length > MAX_LENGTH) {
            clear(editable)
            composer.fieldCleared()
        }
    }

    private fun clear(editable: Editable) {
        isClearing = true
        editable.clear()
        isClearing = false
    }

    /** Sends whatever was typed but not yet sent, then empties the field. */
    fun commitAndClear() {
        val editable = text ?: return
        BaseInputConnection.removeComposingSpans(editable)
        val current = editable.toString()
        clear(editable)
        if (current.isNotEmpty()) composer.textChanged(current)
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val base = super.onCreateInputConnection(outAttrs) ?: return null
        return object : InputConnectionWrapper(base, true) {
            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                if (text.isNullOrEmpty()) {
                    repeat(beforeLength.coerceAtLeast(1)) { composer.backspaceOnEmptyField() }
                    return true
                }
                return super.deleteSurroundingText(beforeLength, afterLength)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DEL -> if (text.isNullOrEmpty()) {
                composer.backspaceOnEmptyField()
                return true
            }
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> return tapped("Enter")
            KeyEvent.KEYCODE_TAB -> return tapped("Tab")
            KeyEvent.KEYCODE_ESCAPE -> return tapped("Escape")
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun tapped(code: String): Boolean {
        composer.tap(code)
        return true
    }

    private companion object {
        const val MAX_LENGTH = 500
    }
}
