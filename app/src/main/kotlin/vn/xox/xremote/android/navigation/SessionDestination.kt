package vn.xox.xremote.android.navigation

import androidx.compose.runtime.Composable
import vn.xox.xremote.android.session.SessionScreen
import vn.xox.xremote.core.HostAddress

@Composable
fun SessionDestination(host: HostAddress, onExit: () -> Unit) = SessionScreen(host, onExit)
