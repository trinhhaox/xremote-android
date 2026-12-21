@file:OptIn(ExperimentalLayoutApi::class)

package vn.xox.xremote.android.input

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.withFrameNanos
import vn.xox.xremote.android.R
import vn.xox.xremote.core.GesturePolicy

/** The remote display and the pointer, with the touch, hardware-keyboard and soft-keyboard input that drives them. */
@Composable
internal fun RemoteScreen(
    controller: ScreenController,
    composer: TextComposer,
    showsMouse: Boolean,
    isDirect: Boolean,
    modifier: Modifier = Modifier,
) {
    val session = controller.session
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    val focus = remember { FocusRequester() }
    val isKeyboardUp = WindowInsets.isImeVisible
    val wantsKeys = session.phase.showsVideo && !composer.isActive
    val description = stringResource(R.string.session_screen_description)

    SideEffect {
        controller.density = density
        controller.policy = GesturePolicy(isDirect, hasMouseWheel = showsMouse)
        // A click moves the caret on the computer, so earlier typing can no longer be corrected from here.
        controller.onInteraction = composer::startOver
        controller.onDoubleTap = {
            val isTextField = composer.isActive || session.cursorShape == "text"
            if (isTextField) composer.toggleKeyboard()
            isTextField
        }
    }
    LaunchedEffect(session.videoSize) { controller.updateVideo(session.videoSize) }
    LaunchedEffect(controller) {
        while (true) withFrameNanos { controller.step() }
    }
    LaunchedEffect(isKeyboardUp) {
        composer.isActive = isKeyboardUp
        if (!isKeyboardUp) {
            composer.keyboardClosed()
            composer.hide()
        }
    }
    LaunchedEffect(wantsKeys) {
        // The root view holds focus once drawn; this hands it to the screen so hardware keys arrive here.
        if (wantsKeys) focus.requestFocus()
    }

    val revision = controller.revision
    val pointer = controller.viewport.location(controller.pointer)
    val showsCursor = !session.isCursorInVideo && session.cursorShape != "none" && session.videoSize.width > 0
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { controller.layout(it.width, it.height) }
            .screenGestures(controller) { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
            .focusRequester(focus)
            .focusable()
            .onKeyEvent(controller::onKey)
            .semantics { contentDescription = description },
    ) {
        VideoSurface(session.videoTrack, controller.viewport.contentFrame, session.videoSize)
        if (showsCursor) {
            Canvas(Modifier.fillMaxSize()) {
                if (revision >= 0) drawCursor(session.cursorShape, Offset(pointer.x.toFloat(), pointer.y.toFloat()), this.density)
            }
        }
        AndroidView(factory = { ComposerEditText(it, composer) }, modifier = Modifier.size(1.dp))
    }
}
