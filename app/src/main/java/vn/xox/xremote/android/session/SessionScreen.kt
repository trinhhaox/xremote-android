package vn.xox.xremote.android.session

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import vn.xox.xremote.android.R
import vn.xox.xremote.android.XremoteApp
import vn.xox.xremote.android.guide.GestureGuideScreen
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.android.ui.theme.XremoteTheme
import vn.xox.xremote.android.settings.PointerMode
import vn.xox.xremote.android.input.KeyBar
import vn.xox.xremote.android.input.RemoteScreen
import vn.xox.xremote.android.input.ScreenController
import vn.xox.xremote.android.input.TextComposer
import vn.xox.xremote.android.input.VirtualMouse
import vn.xox.xremote.android.transfer.TransferBanner
import vn.xox.xremote.android.transfer.TransferListSheet
import vn.xox.xremote.core.HostAddress

/**
 * The remote session: connects to [host], shows its screen and sends input until the user leaves.
 *
 * [host] must come from `HostLink.parse`, which refuses plain HTTP on anything but a private network.
 * Access code, client id and stream settings come from the app's host store and settings.
 */
@Composable
public fun SessionScreen(host: HostAddress, onExit: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.applicationContext as XremoteApp
    val session = remember(host) {
        val settings = app.settings
        val options = SessionOptions(
            fps = settings.fps,
            maxBitrateMbps = settings.quality.maxBitrateMbps,
            forcedCodec = settings.codec.forced,
            isSoundOn = settings.isSoundOn,
            copiesHostClipboard = settings.copiesClipboard,
        )
        RemoteSession(context, host, options, app.hostStore.clientId, app.hostStore.tokens.token(host)) {
            app.hostStore.tokens.save(host.origin, it)
        }
    }
    val screen = remember(session) { ScreenController(session).also { it.pointerSpeed = app.settings.pointerSpeed.toDouble() } }
    val composer = remember(session) { TextComposer({ code, modifiers -> session.input?.tap(code, modifiers) }, session::type) }
    var showsMouse by rememberSaveable { mutableStateOf(app.settings.showsMouse) }
    var pointerMode by rememberSaveable { mutableStateOf(app.settings.pointerMode) }
    var showsStatistics by rememberSaveable { mutableStateOf(false) }
    var isPanelOpen by rememberSaveable { mutableStateOf(false) }
    var isShowingTransfers by rememberSaveable { mutableStateOf(false) }
    var isShowingGuide by rememberSaveable { mutableStateOf(false) }

    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { session.transfers.send(it) }
    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { session.transfers.send(it) }

    ImmersiveWhileShown()
    SessionLifecycle(session)
    LaunchedEffect(session) { session.start() }
    DisposableEffect(session) { onDispose(session::release) }
    BackHandler(onBack = onExit)
    BackHandler(enabled = isPanelOpen) { isPanelOpen = false }
    BackHandler(enabled = isShowingGuide) { isShowingGuide = false }

    // The session is always dark, as on iOS, whatever the system appearance.
    XremoteTheme(darkTheme = true) {
        Box(modifier.fillMaxSize().background(Color.Black)) {
            Column(Modifier.fillMaxSize().imePadding()) {
                RemoteScreen(screen, composer, showsMouse, isDirect = pointerMode == PointerMode.TOUCH, Modifier.weight(1f))
                if (composer.isActive) KeyBar(composer, session.platform)
            }
            val isLive = session.phase.showsVideo
            if (isLive) {
                Column(
                    Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (showsStatistics) Notice(statisticsText(session))
                    if (!session.canControl) Notice(stringResource(R.string.session_view_only))
                    if (session.pasteFailed) Notice(stringResource(R.string.session_paste_failed))
                    if (composer.preview.isNotEmpty()) Notice(composer.preview)
                    TransferBanner(session.transfers, onShowList = { isShowingTransfers = true })
                }
            }
            if (isLive && !composer.isActive) {
                if (isPanelOpen) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)).clickable(indication = null, interactionSource = null) { isPanelOpen = false })
                    ControlPanel(
                        session = session,
                        showsMouse = showsMouse,
                        onShowsMouse = { showsMouse = it },
                        pointerMode = pointerMode,
                        onPointerMode = { pointerMode = it; app.settings.pointerMode = it },
                        showsStatistics = showsStatistics,
                        onShowsStatistics = { showsStatistics = it },
                        perform = { action ->
                            isPanelOpen = false
                            when (action) {
                                PanelAction.PASTE -> session.pasteToComputer()
                                PanelAction.FILES -> pickFiles.launch(arrayOf("*/*"))
                                PanelAction.PHOTOS -> pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                PanelAction.TRANSFERS -> isShowingTransfers = true
                                PanelAction.GUIDE -> isShowingGuide = true
                                PanelAction.DISCONNECT -> onExit()
                            }
                        },
                        onClose = { isPanelOpen = false },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).widthIn(max = 380.dp),
                    )
                } else {
                    // The mouse sits at the edge, under the right thumb.
                    Row(
                        Modifier.align(Alignment.BottomEnd).padding(16.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ControlBar(onKeyboard = composer::toggleKeyboard, onMore = { isPanelOpen = true })
                        if (showsMouse && session.canControl) VirtualMouse(screen)
                    }
                }
            }
            if (!isLive) SessionStatusView(session, onClose = onExit)
            if (isShowingTransfers) TransferListSheet(session.transfers) { isShowingTransfers = false }
            if (isShowingGuide) {
                // The guide covers the screen, so touches must not reach the remote screen under it.
                Box(Modifier.fillMaxSize().clickable(indication = null, interactionSource = null) {}) {
                    GestureGuideScreen(isFirstRun = false, onDone = { isShowingGuide = false })
                }
            }
        }
    }
}

@Composable
private fun Notice(text: String) {
    Text(
        text,
        color = Color.White,
        style = IosType.Caption,
        modifier = Modifier.background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

private fun statisticsText(session: RemoteSession): String {
    val size = session.videoSize
    return listOfNotNull(
        "${size.width.toInt()}×${size.height.toInt()}",
        session.statistics.codec,
        "${session.framesPerSecond} fps",
        "%.1f Mbps".format(session.megabitsPerSecond),
        session.statistics.roundTripMilliseconds?.let { "$it ms" },
    ).joinToString(" · ")
}

/** Keeps the screen awake and hides the system bars while the session is shown. */
@Composable
private fun ImmersiveWhileShown() {
    val activity = LocalContext.current.findActivity() ?: return
    DisposableEffect(activity) {
        val window = activity.window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

/** Android freezes background apps, so the session closes when the app leaves the screen and reopens on return. */
@Composable
private fun SessionLifecycle(session: RemoteSession) {
    val owner = LocalContext.current.findActivity() as? LifecycleOwner ?: return
    DisposableEffect(owner, session) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> session.input?.releaseAll()
                Lifecycle.Event.ON_STOP -> session.suspend()
                Lifecycle.Event.ON_START -> session.resume()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
