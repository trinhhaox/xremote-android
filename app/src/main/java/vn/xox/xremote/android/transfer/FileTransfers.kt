package vn.xox.xremote.android.transfer

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.xox.xremote.core.HostClient
import vn.xox.xremote.core.RemoteFile

internal sealed interface TransferState {
    data object Waiting : TransferState
    data class Running(val fraction: Double) : TransferState

    /** [file] is the downloaded copy in the app's cache; null for uploads. */
    data class Done(val file: File?) : TransferState
    data object Failed : TransferState

    val isFinished: Boolean get() = this is Done || this is Failed
}

internal class TransferItem(val name: String, val isUpload: Boolean, state: TransferState = TransferState.Waiting) {
    val id: String = UUID.randomUUID().toString()
    var state: TransferState by mutableStateOf(state)
}

/** Files going to and from the computer during one session, one at a time. */
internal class FileTransfers(
    private val context: Context,
    private val scope: CoroutineScope,
    private val client: HostClient,
) {
    val items = mutableStateListOf<TransferItem>()

    /** Files copied on the computer that can be fetched. */
    var offered: List<RemoteFile> by mutableStateOf(emptyList())
        private set
    private var queue: Job? = null
    private val folder = File(context.cacheDir, "transfers-${UUID.randomUUID()}")

    val active: TransferItem? get() = items.firstOrNull { !it.state.isFinished }

    fun offer(files: List<RemoteFile>) {
        offered = files
    }

    fun dismissOffer() {
        offered = emptyList()
    }

    fun fetchOffered() {
        val files = offered
        offered = emptyList()
        for (file in files) {
            enqueue(TransferItem(file.safeName, isUpload = false)) { report ->
                // A folder of its own keeps files with the same name apart.
                val own = File(folder, UUID.randomUUID().toString()).also { it.mkdirs() }
                val target = File(own, file.safeName)
                val written = withContext(Dispatchers.IO) {
                    target.outputStream().use { client.download(file, it, report) }
                }
                if (file.size > 0 && written != file.size) throw IOException("Incomplete download")
                target
            }
        }
    }

    fun send(uris: List<Uri>) {
        for (uri in uris) {
            val picked = PickedFile.describe(context, uri)
            enqueue(TransferItem(picked.name, isUpload = true)) { report ->
                val source = withContext(Dispatchers.IO) { picked.readable(context) }
                try {
                    client.upload(picked.name, source.length, source.open, report)
                } finally {
                    source.release()
                }
                null
            }
        }
    }

    fun clearFinished() {
        items.removeAll { it.state.isFinished }
    }

    /** Ends all transfers and deletes downloads that were not saved elsewhere. */
    fun cancel() {
        queue?.cancel()
        queue = null
        items.clear()
        offered = emptyList()
        // Deleting may take a moment and must outlive the session scope.
        Thread { folder.deleteRecursively() }.start()
    }

    private fun enqueue(item: TransferItem, work: suspend (report: (Double) -> Unit) -> File?) {
        items.add(item)
        val previous = queue
        queue = scope.launch {
            previous?.join()
            item.state = TransferState.Running(0.0)
            item.state = try {
                TransferState.Done(work { fraction -> scope.launch { advance(item, fraction) } })
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                TransferState.Failed
            }
        }
    }

    private fun advance(item: TransferItem, fraction: Double) {
        if (item.state is TransferState.Running) item.state = TransferState.Running(fraction)
    }
}
