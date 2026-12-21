package vn.xox.xremote.android.guide

import androidx.annotation.StringRes
import vn.xox.xremote.android.R
import vn.xox.xremote.android.settings.PointerMode

/** What fingers can do on the remote screen. */
enum class ScreenGesture(@StringRes val title: Int, @StringRes val detail: Int) {
    MOVE(R.string.gesture_move_title, R.string.gesture_move_detail),
    CLICK(R.string.gesture_click_title, R.string.gesture_click_detail),
    POINT_AND_CLICK(R.string.gesture_click_title, R.string.gesture_point_detail),
    RIGHT_CLICK(R.string.gesture_right_title, R.string.gesture_right_detail),
    DRAG(R.string.gesture_drag_title, R.string.gesture_drag_detail),
    ZOOM(R.string.gesture_zoom_title, R.string.gesture_zoom_detail),
    MOVE_PICTURE(R.string.gesture_pan_title, R.string.gesture_pan_detail),
    SCROLL_TWO(R.string.gesture_scroll_title, R.string.gesture_scroll_two_detail),
    SCROLL_ONE(R.string.gesture_scroll_title, R.string.gesture_scroll_one_detail),
    KEYBOARD(R.string.gesture_keyboard_title, R.string.gesture_keyboard_detail);

    companion object {
        fun available(mode: PointerMode, showsMouse: Boolean): List<ScreenGesture> = when (mode) {
            PointerMode.TRACKPAD -> listOf(MOVE, CLICK, KEYBOARD, ZOOM, if (showsMouse) MOVE_PICTURE else SCROLL_TWO, DRAG, RIGHT_CLICK)
            PointerMode.TOUCH -> listOf(POINT_AND_CLICK, SCROLL_ONE, KEYBOARD, ZOOM, MOVE_PICTURE, DRAG, RIGHT_CLICK)
        }
    }
}
