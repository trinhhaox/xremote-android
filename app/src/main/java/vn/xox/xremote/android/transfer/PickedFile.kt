package vn.xox.xremote.android.transfer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

/** A file readable from the system picker, which does not always know its own size. */
internal class PickedFile(val uri: Uri, val name: String, private val size: Long?) {

    /** What the upload needs: a length known in advance, a way to read it again, and cleanup. */
    class Source(val length: Long, val open: () -> InputStream, val release: () -> Unit)

    /** Copies the file to the cache first when the picker gave no size, as the host needs a `Content-Length`. */
    fun readable(context: Context): Source {
        val resolver = context.contentResolver
        if (size != null && size >= 0) {
            return Source(size, { resolver.openInputStream(uri) ?: throw IOException("Cannot read $uri") }, {})
        }
        val copy = File(context.cacheDir, "picked-${UUID.randomUUID()}")
        resolver.openInputStream(uri)?.use { input -> copy.outputStream().use { input.copyTo(it) } }
            ?: throw IOException("Cannot read $uri")
        return Source(copy.length(), { copy.inputStream() }, { copy.delete() })
    }

    companion object {
        fun describe(context: Context, uri: Uri): PickedFile {
            var name: String? = null
            var size: Long? = null
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        name = cursor.getString(0)
                        if (!cursor.isNull(1)) size = cursor.getLong(1)
                    }
                }
            val fallback = uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifEmpty { "file" }
            return PickedFile(uri, name?.takeIf { it.isNotBlank() } ?: fallback, size)
        }
    }
}
