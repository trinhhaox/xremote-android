package vn.xox.xremote.core

/**
 * What fingers mean on the remote screen.
 *
 * - Trackpad ([isDirect] false): one finger moves the pointer, a tap clicks where the pointer is, two fingers
 *   scroll, or move the picture when the virtual mouse is shown because its wheel scrolls.
 * - Direct ([isDirect] true): a tap clicks under the finger, one finger scrolls, two fingers move the picture.
 *
 * Both modes: pinch zooms, hold then drag drags, hold then lift or a two-finger tap right-clicks.
 */
public class GesturePolicy(public val isDirect: Boolean, private val hasMouseWheel: Boolean) {
    /** Two fingers pan the zoomed picture (and zoom it) instead of scrolling. */
    public val movesPicture: Boolean get() = isDirect || hasMouseWheel

    /** One finger scrolls the page instead of moving the pointer. */
    public val oneFingerScrolls: Boolean get() = isDirect

    /**
     * Where the pointer must jump to for a touch at [location], or null when the touch is outside the picture and
     * must do nothing. Only direct mode jumps; for the trackpad this is always null and callers keep the pointer.
     */
    public fun target(viewport: Viewport, location: PxPoint): ScreenPoint? = if (isDirect) viewport.screenPoint(location) else null

    /** True when a touch at [location] may click, drag or scroll: direct mode needs it inside the picture. */
    public fun accepts(viewport: Viewport, location: PxPoint): Boolean = !isDirect || viewport.screenPoint(location) != null
}
