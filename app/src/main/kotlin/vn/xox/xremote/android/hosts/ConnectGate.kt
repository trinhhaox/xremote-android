package vn.xox.xremote.android.hosts

import androidx.annotation.StringRes
import kotlinx.coroutines.CancellationException
import vn.xox.xremote.android.R
import vn.xox.xremote.core.HostClient
import vn.xox.xremote.core.HostError

/** Where the checks before a session stand. LAN hosts need an access code and a one-time warning; Tailscale hosts need neither. */
sealed interface GateStep {
    data object Consent : GateStep
    data object Checking : GateStep
    data class Code(val wasWrong: Boolean) : GateStep
    data class Submitting(val code: String) : GateStep
    data class Failed(@StringRes val message: Int, val seconds: Int? = null) : GateStep
    data object Ready : GateStep
}

/** The network side of [GateStep]: asks the host whether this device may open a session. */
class ConnectChecks(private val store: HostStore, private val host: SavedHost) {

    suspend fun preflight(): GateStep {
        val client = HostClient(host.address, store.tokens.token(host.address))
        return try {
            client.device()
            // Only a signed-in client can read the status; anything else is the session's to report.
            try {
                client.status()
            } catch (e: CancellationException) {
                throw e
            } catch (e: HostError.AuthRequired) {
                throw e
            } catch (_: Exception) {
                Unit
            }
            GateStep.Ready
        } catch (e: CancellationException) {
            throw e
        } catch (e: HostError) {
            failure(e, wrongCode = false)
        } catch (_: Exception) {
            GateStep.Failed(R.string.gate_err_unreachable)
        }
    }

    suspend fun signIn(code: String): GateStep =
        try {
            val token = HostClient(host.address).signIn(code)
            store.tokens.save(host.address.origin, token)
            GateStep.Ready
        } catch (e: CancellationException) {
            throw e
        } catch (e: HostError) {
            failure(e, wrongCode = true)
        } catch (_: Exception) {
            GateStep.Failed(R.string.gate_err_unreachable)
        }

    private fun failure(error: HostError, wrongCode: Boolean): GateStep = when (error) {
        HostError.AuthRequired -> GateStep.Code(wasWrong = wrongCode)
        is HostError.TooManyAttempts ->
            error.retryAfter?.let { GateStep.Failed(R.string.gate_err_too_many, it) } ?: GateStep.Failed(R.string.gate_err_too_many_generic)
        HostError.UnsupportedHost -> GateStep.Failed(R.string.gate_err_unsupported)
        else -> GateStep.Failed(R.string.gate_err_unreachable)
    }
}
