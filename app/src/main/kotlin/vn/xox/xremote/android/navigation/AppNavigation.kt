package vn.xox.xremote.android.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import vn.xox.xremote.android.R
import vn.xox.xremote.android.XremoteApp
import vn.xox.xremote.android.guide.GestureGuideScreen
import vn.xox.xremote.android.hosts.AddHostScreen
import vn.xox.xremote.android.hosts.ConnectGate
import vn.xox.xremote.android.hosts.HostListActions
import vn.xox.xremote.android.hosts.HostListScreen
import vn.xox.xremote.android.hosts.QrScannerScreen
import vn.xox.xremote.android.hosts.SavedHost
import vn.xox.xremote.android.settings.SettingsScreen
import vn.xox.xremote.android.tailscale.TailscaleHelpScreen
import vn.xox.xremote.core.HostLink
import vn.xox.xremote.core.LinkParseError

private const val HOSTS = "hosts"
private const val ADD = "add"
private const val SCAN = "scan"
private const val SETTINGS = "settings"
private const val GUIDE = "guide"
private const val TAILSCALE = "tailscale"
private const val FIRST_GUIDE = "first-guide:"
private const val SESSION = "session:"

/**
 * Computer list, add/scan, settings, guide, Tailscale help and the session, as a saved back stack of route strings.
 * Screens beyond the list push onto it; the system Back button pops.
 */
@Composable
fun AppNavigation(app: XremoteApp) {
    val store = app.hostStore
    val monitor = app.hostMonitor
    val tailscale = app.tailscale
    val settings = app.settings
    val hosts by store.hosts.collectAsStateWithLifecycle()
    val presence by monitor.presence.collectAsStateWithLifecycle()

    var stack by rememberSaveable { mutableStateOf(arrayListOf(HOSTS)) }
    var connectingId by rememberSaveable { mutableStateOf<String?>(null) }
    val route = stack.last()

    fun push(next: String) { stack = ArrayList(stack + next) }
    fun pop() { if (stack.size > 1) stack = ArrayList(stack.dropLast(1)) }
    fun backToList() { stack = arrayListOf(HOSTS) }
    fun connect(host: SavedHost) {
        if (settings.hasSeenGuide) connectingId = host.id else push(FIRST_GUIDE + host.id)
    }
    fun add(link: HostLink) {
        val host = store.add(link)
        backToList()
        connect(host)
    }

    BackHandler(enabled = stack.size > 1 && connectingId == null) { pop() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tailscale.refresh() }

    val owner = LocalLifecycleOwner.current
    val watching = route == HOSTS && connectingId == null
    LaunchedEffect(watching, hosts.size) {
        if (watching) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { monitor.watch() }
    }

    when {
        route == HOSTS -> HostListScreen(
            hosts = hosts,
            presence = presence,
            tailscale = tailscale.state,
            actions = HostListActions(
                onConnect = ::connect,
                onScan = { push(SCAN) },
                onType = { push(ADD) },
                onSettings = { push(SETTINGS) },
                onGuide = { push(GUIDE) },
                onTailscale = { push(TAILSCALE) },
                onTurnOnTailscale = tailscale::openOrInstall,
                onRename = { host, name ->
                    store.update(host.id) { it.copy(name = name.trim(), hasCustomName = true) }
                },
                onRemove = store::remove,
                onWake = monitor::wake,
                onRefresh = monitor::check,
            ),
        )
        route == ADD -> AddHostScreen(onScan = { push(SCAN) }, onAdd = ::add, onBack = ::pop)
        route == SCAN -> QrScannerScreen(
            onText = { text ->
                try {
                    add(HostLink.parse(text))
                    null
                } catch (_: LinkParseError) {
                    R.string.scan_not_xremote
                }
            },
            onType = { stack = arrayListOf(HOSTS, ADD) },
            onBack = ::pop,
        )
        route == SETTINGS -> SettingsScreen(settings, tailscale, onGuide = { push(GUIDE) }, onTailscaleHelp = { push(TAILSCALE) }, onBack = ::pop)
        route == GUIDE -> GestureGuideScreen(isFirstRun = false, onDone = ::pop)
        route == TAILSCALE -> TailscaleHelpScreen(tailscale, onBack = ::pop)
        route.startsWith(FIRST_GUIDE) -> GestureGuideScreen(isFirstRun = true, onDone = {
            settings.hasSeenGuide = true
            pop()
            connectingId = route.removePrefix(FIRST_GUIDE)
        })
        route.startsWith(SESSION) -> {
            val host = store.host(route.removePrefix(SESSION))
            if (host == null) {
                LaunchedEffect(route) { pop() }
            } else {
                SessionDestination(host.address, onExit = ::pop)
            }
        }
    }

    connectingId?.let { id ->
        val host = store.host(id)
        if (host == null) {
            LaunchedEffect(id) { connectingId = null }
        } else {
            ConnectGate(
                host = host,
                store = store,
                settings = settings,
                onReady = {
                    store.update(id) { it.copy(lastConnectedMillis = System.currentTimeMillis()) }
                    connectingId = null
                    push(SESSION + id)
                },
                onCancel = { connectingId = null },
            )
        }
    }
}
