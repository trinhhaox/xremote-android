package vn.xox.xremote.android.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DesktopAccessDisabled
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import vn.xox.xremote.android.R
import vn.xox.xremote.android.ui.PrimaryButton
import vn.xox.xremote.android.ui.SecondaryButton
import vn.xox.xremote.android.ui.scenes.LinkScene
import vn.xox.xremote.android.ui.scenes.LinkStyle
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.android.ui.theme.warning
import vn.xox.xremote.core.ConnectionMode

private class Message(val scene: LinkStyle, val title: String, val detail: String? = null)

/** Everything shown instead of the remote screen: progress, the code prompt, and reasons for stopping. */
@Composable
internal fun SessionStatusView(session: RemoteSession, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val phase = session.phase
    var isSlow by remember { mutableStateOf(false) }
    LaunchedEffect(phase) {
        isSlow = false
        if (!phase.isWorking) return@LaunchedEffect
        delay(SLOW_AFTER_MILLIS)
        isSlow = true
    }
    val message = messageFor(session, isSlow)
    Box(modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 420.dp).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            LinkScene(message.scene, session.platform, backdrop = Color.Black)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(message.title, style = IosType.Title2, color = Color.White, textAlign = TextAlign.Center)
                message.detail?.let { Text(it, style = IosType.Body, color = Color.White.copy(alpha = 0.6f), textAlign = TextAlign.Center) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when (phase) {
                    is SessionPhase.NeedsCode -> CodeEntry(phase.wasWrong, session::submit)
                    SessionPhase.ConfirmsTakeover -> PrimaryButton(stringResource(R.string.session_takeover_action), session::takeOver)
                    is SessionPhase.Ended -> if (phase.reason != SessionEnd.SAME_DEVICE) {
                        PrimaryButton(stringResource(R.string.session_reconnect), session::start, icon = Icons.Default.Refresh)
                    }
                    else -> Unit
                }
                SecondaryButton(stringResource(if (phase.isWorking) R.string.session_cancel else R.string.session_close), onClose, onDark = true)
            }
        }
    }
}

@Composable
private fun messageFor(session: RemoteSession, isSlow: Boolean): Message {
    val brand = MaterialTheme.colorScheme.primary
    val orange = MaterialTheme.colorScheme.warning
    val red = MaterialTheme.colorScheme.error
    return when (val phase = session.phase) {
        SessionPhase.Connecting, SessionPhase.Live, SessionPhase.Suspended -> Message(
            LinkStyle.Flowing(brand),
            stringResource(R.string.session_connecting, session.hostName),
            if (isSlow) stringResource(R.string.session_slow) else null,
        )
        SessionPhase.Reconnecting -> Message(
            LinkStyle.Flowing(orange), stringResource(R.string.session_reconnecting), stringResource(R.string.session_reconnecting_detail),
        )
        is SessionPhase.NeedsCode -> Message(
            LinkStyle.Stopped(Icons.Default.Lock, brand), stringResource(R.string.session_code_title), stringResource(R.string.session_code_detail),
        )
        SessionPhase.ConfirmsTakeover -> Message(
            LinkStyle.Stopped(Icons.Default.SwapHoriz, orange), stringResource(R.string.session_takeover_title), stringResource(R.string.session_takeover_detail),
        )
        is SessionPhase.Ended -> endedMessage(session, phase, orange, red)
    }
}

@Composable
private fun endedMessage(session: RemoteSession, phase: SessionPhase.Ended, orange: Color, red: Color): Message = when (phase.reason) {
    SessionEnd.REPLACED -> Message(
        LinkStyle.Stopped(Icons.Default.People, orange), stringResource(R.string.session_end_replaced), stringResource(R.string.session_end_replaced_detail),
    )
    SessionEnd.DIRECTION_SWITCHED -> Message(LinkStyle.Stopped(Icons.Default.SwapHoriz, orange), stringResource(R.string.session_end_direction))
    SessionEnd.SAME_DEVICE -> Message(LinkStyle.Stopped(Icons.Default.Warning, orange), stringResource(R.string.session_end_same_device))
    SessionEnd.NO_DISPLAY -> Message(
        LinkStyle.Stopped(Icons.Default.DesktopAccessDisabled, orange), stringResource(R.string.session_end_no_display), stringResource(R.string.session_end_no_display_detail),
    )
    SessionEnd.SCREEN_RECORDING_OFF -> Message(
        LinkStyle.Stopped(Icons.Default.VisibilityOff, orange), stringResource(R.string.session_end_recording), stringResource(R.string.session_end_recording_detail),
    )
    SessionEnd.UNSUPPORTED_HOST -> Message(LinkStyle.Stopped(Icons.Default.QuestionMark, orange), stringResource(R.string.session_end_unsupported))
    SessionEnd.UNREACHABLE -> Message(
        LinkStyle.Stopped(Icons.Default.WifiOff, red),
        stringResource(R.string.session_end_unreachable),
        stringResource(
            if (session.address.mode == ConnectionMode.TAILSCALE) R.string.session_end_unreachable_tailscale
            else R.string.session_end_unreachable_direct,
        ),
    )
    SessionEnd.TOO_MANY_ATTEMPTS -> Message(
        LinkStyle.Stopped(Icons.Default.HourglassEmpty, orange),
        stringResource(R.string.session_end_busy),
        stringResource(R.string.session_end_busy_detail, phase.retryAfter ?: DEFAULT_RETRY_SECONDS),
    )
    SessionEnd.REJECTED -> Message(LinkStyle.Stopped(Icons.Default.PanTool, red), stringResource(R.string.session_end_rejected), phase.message)
}

private const val SLOW_AFTER_MILLIS = 8_000L
private const val DEFAULT_RETRY_SECONDS = 60
