package vn.xox.xremote.android.hosts

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import vn.xox.xremote.core.ConnectionMode
import vn.xox.xremote.core.HostClient
import vn.xox.xremote.core.HostError

enum class Presence { CHECKING, READY, MISSING }

enum class WakeResult { NO_HELPER, SENT, FAILED }

/** Knows which saved computers answer right now, and asks other computers to wake the ones that do not. */
class HostMonitor(private val store: HostStore) {
    private val state = MutableStateFlow<Map<String, Presence>>(emptyMap())
    val presence: StateFlow<Map<String, Presence>> = state.asStateFlow()

    /** Asks every computer again every ten seconds, until the calling coroutine is cancelled. */
    suspend fun watch() {
        while (true) {
            check()
            delay(CHECK_INTERVAL_MILLIS)
        }
    }

    suspend fun check() {
        val hosts = store.hosts.value
        coroutineScope { hosts.map { host -> async { probe(host) } }.awaitAll() }
    }

    private suspend fun probe(host: SavedHost) {
        val result = try {
            val device = HostClient(host.address, store.tokens.token(host.address)).device(PROBE_TIMEOUT_SECONDS)
            store.update(host.id) {
                it.copy(
                    name = if (it.hasCustomName || device.name.isBlank()) it.name else device.name,
                    platform = device.deviceType ?: it.platform,
                    lan = device.lan ?: it.lan,
                )
            }
            Presence.READY
        } catch (e: CancellationException) {
            throw e
        } catch (e: HostError) {
            // Asking for a code, or limiting attempts, still means the computer is on.
            if (e is HostError.AuthRequired || e is HostError.TooManyAttempts || e is HostError.Busy) Presence.READY else Presence.MISSING
        } catch (_: Exception) {
            // Malformed answers and network failures both mean there is no Xremote host to use.
            Presence.MISSING
        }
        state.update { it + (host.id to result) }
    }

    /** Only another computer on the same network can send the wake-up packet, so every available one is asked. */
    suspend fun wake(host: SavedHost): WakeResult {
        val targets = host.lan.orEmpty()
        val helpers = store.hosts.value.filter {
            it.id != host.id && it.mode == ConnectionMode.TAILSCALE && state.value[it.id] == Presence.READY
        }
        if (helpers.isEmpty() || targets.isEmpty()) return WakeResult.NO_HELPER
        var sent = false
        for (helper in helpers) {
            val client = HostClient(helper.address)
            for (target in targets) {
                try {
                    client.wake(target)
                    sent = true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    continue
                }
            }
        }
        return if (sent) WakeResult.SENT else WakeResult.FAILED
    }

    private companion object {
        const val CHECK_INTERVAL_MILLIS = 10_000L
        const val PROBE_TIMEOUT_SECONDS = 4L
    }
}
