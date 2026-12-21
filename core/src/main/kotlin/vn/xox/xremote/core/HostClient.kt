package vn.xox.xremote.core

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import okio.source
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * HTTP side of the protocol (sections 3-6 and 11). The access cookie is sent by hand, so nothing is written to any
 * shared cookie store, and redirects are never followed because `/api` has none and following one could only leak it.
 *
 * Kept in `:core` on top of OkHttp (pure JVM) so every rule is unit-tested against a local server. Pass your own
 * [OkHttpClient] to bind sockets to a particular network; its timeouts are overridden per call.
 */
public class HostClient(
    public val address: HostAddress,
    token: String? = null,
    client: OkHttpClient = OkHttpClient(),
) {
    @Volatile
    private var token: String? = token

    private val http: OkHttpClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .cookieJar(okhttp3.CookieJar.NO_COOKIES)
        .build()

    /** Signs in on a direct connection and returns the token to store securely. */
    public suspend fun signIn(code: String): String {
        val normalized = AccessToken.normalize(code)
        val response = execute(post("/api/auth", json.encodeToString(AuthBody(normalized)).toByteArray()), REQUEST_TIMEOUT)
        response.use { checked(it) }
        val cookie = accessCookie(response) ?: normalized
        token = cookie
        return cookie
    }

    public suspend fun device(timeoutSeconds: Long = 5): HostDevice {
        val device: HostDevice = decode(get("/api/device"), timeoutSeconds)
        if (!device.isSupported) throw HostError.UnsupportedHost
        return device
    }

    public suspend fun status(): HostStatus = decode(get("/api/status"), REQUEST_TIMEOUT)

    public suspend fun open(offer: OfferRequest): OfferAnswer =
        decode(post("/api/offer", json.encodeToString(offer).toByteArray()), 20)

    /** Succeeds even when the session no longer exists, as the host does. */
    public suspend fun close(sessionId: String) {
        send(delete(sessionPath(sessionId)), 5)
    }

    public suspend fun changeDisplay(sessionId: String, displayId: String) {
        send(post(sessionPath(sessionId) + "/display", json.encodeToString(DisplayChange(displayId)).toByteArray()), REQUEST_TIMEOUT)
    }

    /** A null [maxBitrateMbps] returns the bitrate to the host default. */
    public suspend fun changeStream(sessionId: String, fps: Int, maxBitrateMbps: Int?) {
        send(post(sessionPath(sessionId) + "/stream", json.encodeToString(StreamChange(fps, true, maxBitrateMbps)).toByteArray()), REQUEST_TIMEOUT)
    }

    public suspend fun setClipboard(text: String) {
        send(post("/api/clipboard", json.encodeToString(ClipboardBody(text)).toByteArray()), REQUEST_TIMEOUT)
    }

    public suspend fun clipboard(): String {
        val body: ClipboardBody = decode(get("/api/clipboard"), REQUEST_TIMEOUT)
        return body.text.orEmpty()
    }

    /** Asks this computer to wake another one on its own network. Success means the packet was sent. */
    public suspend fun wake(target: WakeTarget) {
        send(post("/api/wake", json.encodeToString(target).toByteArray()), REQUEST_TIMEOUT)
    }

    /**
     * Saves the stream in the computer's Downloads folder and returns the name it was given there. [contentLength]
     * must be the exact byte count; [open] is called once and the stream is closed afterwards. [progress] receives
     * 0.0..1.0 on the thread doing the I/O. Stalls (no bytes for 60 s) time out; total time is not limited.
     */
    public suspend fun upload(
        name: String,
        contentLength: Long,
        open: () -> InputStream,
        progress: (Double) -> Unit = {},
    ): UploadedFile {
        val body = StreamBody(contentLength, open, progress)
        val request = builder("/api/files/upload")
            .header("Origin", address.origin)
            .header("X-Filename", percentEncode(name))
            .header("X-Destination", "downloads")
            .post(body)
            .build()
        return execute(request, STREAM_TIMEOUT).use { response ->
            checked(response)
            decodeBody(response)
        }
    }

    /** Streams the file into [sink] (the caller closes it) and returns the number of bytes written. */
    public suspend fun download(file: RemoteFile, sink: OutputStream, progress: (Double) -> Unit = {}): Long {
        val request = builder("/api/files/download?token=${percentEncode(file.token)}").get().build()
        return execute(request, STREAM_TIMEOUT).use { response ->
            checked(response)
            val body = response.body ?: throw HostError.UnsupportedHost
            val total = body.contentLength()
            var written = 0L
            val buffer = ByteArray(BUFFER_SIZE)
            try {
                body.byteStream().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        sink.write(buffer, 0, read)
                        written += read
                        if (total > 0) progress((written.toDouble() / total).coerceAtMost(1.0))
                    }
                }
            } catch (_: IOException) {
                throw HostError.Unreachable
            }
            written
        }
    }

    // Requests

    private fun builder(path: String): Request.Builder {
        val builder = Request.Builder().url(address.url(path))
        val current = token
        if (current != null && address.mode == ConnectionMode.DIRECT) builder.header("Cookie", "$COOKIE_NAME=$current")
        return builder
    }

    private fun get(path: String): Request = builder(path).get().build()

    private fun delete(path: String): Request = builder(path).header("Origin", address.origin).delete().build()

    private fun post(path: String, body: ByteArray): Request =
        builder(path).header("Origin", address.origin).post(body.toRequestBody(JSON_TYPE)).build()

    private suspend inline fun <reified T> decode(request: Request, timeoutSeconds: Long): T =
        execute(request, timeoutSeconds).use { response ->
            checked(response)
            decodeBody(response)
        }

    private inline fun <reified T> decodeBody(response: Response): T {
        val text = try {
            response.body?.string().orEmpty()
        } catch (_: IOException) {
            throw HostError.Unreachable
        }
        return try {
            json.decodeFromString<T>(text)
        } catch (_: SerializationException) {
            // A page that is not JSON, or JSON of another shape, means this is some other server.
            throw if (response.code == 200) HostError.UnsupportedHost else HostError.Rejected(response.code, null)
        } catch (_: IllegalArgumentException) {
            throw if (response.code == 200) HostError.UnsupportedHost else HostError.Rejected(response.code, null)
        }
    }

    private suspend fun send(request: Request, timeoutSeconds: Long) {
        execute(request, timeoutSeconds).use { checked(it) }
    }

    private fun checked(response: Response) {
        if (response.isSuccessful) return
        val body = try {
            response.body?.string().orEmpty()
        } catch (_: IOException) {
            ""
        }
        throw mapError(response.code, body, response.header("Retry-After"))
    }

    /** Runs [request] on OkHttp's dispatcher; cancelling the coroutine cancels the call. */
    private suspend fun execute(request: Request, timeoutSeconds: Long): Response {
        val call = http.newBuilder()
            .callTimeout(if (timeoutSeconds == STREAM_TIMEOUT) 0 else timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(if (timeoutSeconds == STREAM_TIMEOUT) 60 else timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(if (timeoutSeconds == STREAM_TIMEOUT) 60 else timeoutSeconds, TimeUnit.SECONDS)
            .build()
            .newCall(request)
        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(HostError.Unreachable)
                }

                override fun onResponse(call: Call, response: Response) {
                    if (continuation.isActive) continuation.resume(response) else response.close()
                }
            })
        }
    }

    private class StreamBody(
        private val length: Long,
        private val open: () -> InputStream,
        private val progress: (Double) -> Unit,
    ) : RequestBody() {
        override fun contentType() = "application/octet-stream".toMediaType()

        override fun contentLength(): Long = length

        override fun writeTo(sink: BufferedSink) {
            var sent = 0L
            open().source().use { source ->
                while (true) {
                    val read = source.read(sink.buffer, BUFFER_SIZE.toLong())
                    if (read < 0) break
                    sink.emit()
                    sent += read
                    if (length > 0) progress((sent.toDouble() / length).coerceAtMost(1.0))
                }
            }
        }
    }

    public companion object {
        internal const val COOKIE_NAME: String = "tr_direct"
        private const val REQUEST_TIMEOUT: Long = 12
        private const val STREAM_TIMEOUT: Long = -1
        private const val BUFFER_SIZE: Int = 64 * 1024
        private val JSON_TYPE = "application/json".toMediaType()
        private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }

        /** Maps a failed answer to a [HostError] by status and `code`, never by the host's English message. */
        public fun mapError(status: Int, body: String, retryAfter: String?): HostError {
            val parsed = try {
                json.decodeFromString<ErrorBody>(body)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
            val seconds = retryAfter?.trim()?.toIntOrNull()
            return when {
                status == 401 -> HostError.AuthRequired
                status == 404 -> HostError.NotFound
                status == 409 && parsed?.code == "reverse-control" -> HostError.ReverseControl
                status == 429 -> HostError.TooManyAttempts(seconds)
                status == 503 -> HostError.Busy(seconds)
                else -> HostError.Rejected(status, parsed?.error)
            }
        }

        /** Extracts the `tr_direct` value from the `Set-Cookie` header(s), or null. */
        internal fun accessCookie(response: Response): String? =
            response.headers("Set-Cookie")
                .map { it.substringBefore(';').trim() }
                .firstOrNull { it.startsWith("$COOKIE_NAME=") }
                ?.substringAfter('=')
                ?.takeIf { it.isNotEmpty() }

        private fun sessionPath(id: String): String {
            if (id.isEmpty() || !id.all { it.isLetterOrDigit() && it.code < 128 || it == '-' || it == '_' }) throw HostError.NotFound
            return "/api/sessions/$id"
        }

        /** Percent-encodes everything except RFC 3986 unreserved characters, as UTF-8. */
        internal fun percentEncode(value: String): String = buildString {
            for (byte in value.toByteArray(Charsets.UTF_8)) {
                val c = byte.toInt() and 0xFF
                if (c < 128 && (c.toChar().isLetterOrDigit() || c.toChar() in "-._~")) {
                    append(c.toChar())
                } else {
                    append('%').append("0123456789ABCDEF"[c shr 4]).append("0123456789ABCDEF"[c and 15])
                }
            }
        }
    }
}

@kotlinx.serialization.Serializable
private data class ErrorBody(val error: String? = null, val code: String? = null)
