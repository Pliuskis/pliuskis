package lt.setkus.pliuskis.feature.camera

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import lt.setkus.pliuskis.data.photo.PhotoProcessor

internal class PhotoIntake(
    private val resolver: ContentResolver,
    private val processor: PhotoProcessor,
) {
    private val order = Mutex()

    suspend fun add(
        source: suspend () -> ByteArray?,
        onPhoto: (ByteArray) -> Unit,
    ) {
        order.withLock {
            val processed = source()?.let { process(it) }
            if (processed != null) onPhoto(processed)
        }
    }

    suspend fun read(uri: Uri): ByteArray? =
        withContext(Dispatchers.IO) {
            runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        }

    private suspend fun process(source: ByteArray): ByteArray? =
        withContext(Dispatchers.Default) {
            runCatching { processor.process(source) }.getOrNull()
        }
}
