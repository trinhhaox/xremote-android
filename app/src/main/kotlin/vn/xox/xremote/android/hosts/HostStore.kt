package vn.xox.xremote.android.hosts

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import vn.xox.xremote.core.ConnectionMode
import vn.xox.xremote.core.HostLink
import java.util.UUID

/** Saved computers, persisted as JSON in SharedPreferences. Access codes live in [TokenVault]. */
class HostStore private constructor(private val prefs: SharedPreferences, val tokens: TokenVault) {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(SavedHost.serializer())
    private val state = MutableStateFlow(load())

    val hosts: StateFlow<List<SavedHost>> = state.asStateFlow()

    /** Identifies this installation, so reconnecting does not look like a second viewer. */
    val clientId: String
        get() = prefs.getString(CLIENT_KEY, null) ?: "android-${UUID.randomUUID().toString().lowercase()}".also {
            prefs.edit().putString(CLIENT_KEY, it).apply()
        }

    fun host(id: String): SavedHost? = state.value.firstOrNull { it.id == id }

    /** Adds the host, or returns the one already saved at this address. A code carried by the link is stored. */
    fun add(link: HostLink): SavedHost {
        link.token?.let { tokens.save(link.address.origin, it) }
        state.value.firstOrNull { it.address == link.address }?.let { return it }
        val fallback = link.address.host.substringBefore('.')
        val host = SavedHost(
            id = UUID.randomUUID().toString(),
            name = if (link.address.mode == ConnectionMode.TAILSCALE) fallback else link.address.host,
            mode = link.address.mode,
            host = link.address.host,
            port = link.address.port,
        )
        state.update { it + host }
        persist()
        return host
    }

    fun update(id: String, change: (SavedHost) -> SavedHost) {
        var changed = false
        state.update { list ->
            list.map { if (it.id == id) change(it).also { next -> changed = next != it } else it }
        }
        if (changed) persist()
    }

    fun remove(host: SavedHost) {
        state.update { list -> list.filterNot { it.id == host.id } }
        tokens.remove(host.address.origin)
        persist()
    }

    private fun load(): List<SavedHost> {
        val text = prefs.getString(LIST_KEY, null) ?: return emptyList()
        return try {
            json.decodeFromString(serializer, text)
        } catch (_: SerializationException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    private fun persist() {
        prefs.edit().putString(LIST_KEY, json.encodeToString(serializer, state.value)).apply()
    }

    companion object {
        private const val LIST_KEY = "hosts.list"
        private const val CLIENT_KEY = "client.id"

        fun from(context: Context): HostStore {
            val app = context.applicationContext
            return HostStore(app.getSharedPreferences("xremote_hosts", Context.MODE_PRIVATE), TokenVault.from(app))
        }
    }
}
