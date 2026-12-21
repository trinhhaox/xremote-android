package vn.xox.xremote.android.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.xox.xremote.core.HostClient
import vn.xox.xremote.core.InputSender
import vn.xox.xremote.core.KeyModifiers
import vn.xox.xremote.core.LinuxTextStep

/** Typing and clipboard traffic between this phone and the computer, kept in order. */
internal class ComputerActions(
    private val scope: CoroutineScope,
    private val client: HostClient,
    private val clipboard: DeviceClipboard,
    private val input: () -> InputSender?,
    private val platform: () -> String,
) {
    var pasteFailed by mutableStateOf(false)
        private set
    private var textQueue: Job? = null

    fun reset() {
        textQueue?.cancel()
        textQueue = null
    }

    /** Puts this device's text on the computer's clipboard, then presses the paste shortcut there. */
    fun pasteToComputer() {
        val text = clipboard.read()
        if (text.isNullOrEmpty()) return
        scope.launch {
            try {
                client.setClipboard(text)
                input()?.tap("KeyV", pasteModifier())
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                pasteFailed = true
                delay(3_000)
                pasteFailed = false
            }
        }
    }

    /** [text] is null when the host only announced a change, so the content has to be fetched. */
    fun receiveFromComputer(text: String?) {
        if (text != null) return clipboard.write(text)
        scope.launch {
            try {
                client.clipboard().takeIf { it.isNotEmpty() }?.let(clipboard::write)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The next change on the computer announces itself again; a missed copy is not worth a message.
            }
        }
    }

    fun type(text: String) {
        if (platform() != "linux") {
            input()?.type(text)
            return
        }
        for (step in LinuxTextStep.plan(text)) enqueue(step)
    }

    /** Keeps key strokes and clipboard pastes in order on Linux hosts, which do not take text messages. */
    private fun enqueue(step: LinuxTextStep) {
        val previous = textQueue
        textQueue = scope.launch {
            previous?.join()
            when (step) {
                is LinuxTextStep.Keys -> step.strokes.forEach {
                    input()?.tap(it.code, if (it.needsShift) KeyModifiers.SHIFT else KeyModifiers.NONE)
                }
                is LinuxTextStep.Paste -> {
                    try {
                        client.setClipboard(step.text)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        return@launch
                    }
                    input()?.tap("KeyV", KeyModifiers.CONTROL)
                    // The target program reads the clipboard after the key arrives.
                    delay(120)
                }
            }
        }
    }

    private fun pasteModifier() = if (platform() == "macos") KeyModifiers.COMMAND else KeyModifiers.CONTROL
}
