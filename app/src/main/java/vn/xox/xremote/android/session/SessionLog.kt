package vn.xox.xremote.android.session

import android.os.SystemClock
import android.util.Log

/** Phase timings of one connection attempt, in milliseconds since it began; a handful of lines per session. */
internal object SessionLog {
    private const val TAG = "Xremote"

    @Volatile
    private var startedAt = SystemClock.elapsedRealtime()

    fun begin(what: String) {
        startedAt = SystemClock.elapsedRealtime()
        Log.i(TAG, "t=0 $what")
    }

    fun mark(what: String) {
        Log.i(TAG, "t=${SystemClock.elapsedRealtime() - startedAt} $what")
    }
}
