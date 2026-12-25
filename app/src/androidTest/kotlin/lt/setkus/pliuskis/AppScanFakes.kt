package lt.setkus.pliuskis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import lt.setkus.pliuskis.core.presentation.camera.FlashMode
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.feature.camera.CameraCapture
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.ByteArrayOutputStream
import java.util.concurrent.CopyOnWriteArrayList

private const val SOLID_WIDTH = 640
private const val SOLID_HEIGHT = 480
private const val SOLID_JPEG_QUALITY = 90

internal class AppFakeScanRepository : ScanRepository {
    private class Request(
        val photos: List<ByteArray>,
        val onPhotosSent: () -> Unit,
        val answer: CompletableDeferred<ScanResult>,
    )

    private val recorded = CopyOnWriteArrayList<Request>()

    val requestCount: Int
        get() = recorded.size

    val requests: List<List<ByteArray>>
        get() = recorded.map { it.photos }

    override suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult {
        val request = Request(photos, onPhotosSent, CompletableDeferred())
        recorded += request
        return request.answer.await()
    }

    fun reportPhotosSent() {
        recorded.lastOrNull()?.onPhotosSent?.invoke()
    }

    fun answer(result: ScanResult) {
        recorded.lastOrNull()?.answer?.complete(result)
    }

    fun fail(failure: Throwable) {
        recorded.lastOrNull()?.answer?.completeExceptionally(failure)
    }
}

internal class AppFakeScanConnectivity(
    online: Boolean,
) : ScanConnectivity {
    private val online = MutableStateFlow(online)

    override val isOnline: Flow<Boolean> = this.online
}

internal class AppInMemoryKeptScans : KeptScanStore {
    private val entries = CopyOnWriteArrayList<KeptScan>()

    override suspend fun add(
        photos: List<ByteArray>,
        keptAtMillis: Long,
    ): KeptScan =
        KeptScan("app-kept-${entries.size + 1}", photos, keptAtMillis, KeptScanState.Waiting).also {
            entries +=
                it
        }

    override suspend fun all(): List<KeptScan> = entries.toList()

    override suspend fun markReady(
        id: String,
        outcome: KeptScanOutcome,
    ) {
        val index = entries.indexOfFirst { it.id == id }
        if (index >= 0) entries[index] = entries[index].copy(state = KeptScanState.Ready(outcome))
    }

    override suspend fun delete(id: String) {
        entries.removeAll { it.id == id }
    }
}

internal fun appScanFakesModule(
    repository: AppFakeScanRepository,
    connectivity: AppFakeScanConnectivity,
    keptScans: AppInMemoryKeptScans,
): Module =
    module {
        single<ScanRepository> { repository }
        single<ScanConnectivity> { connectivity }
        single<KeptScanStore> { keptScans }
        single<ScanClock> { ScanClock { 0L } }
        single { ScanAttempts() }
    }

internal class AppSequencedCameraCapture : CameraCapture {
    private val colors = listOf(android.graphics.Color.RED, android.graphics.Color.BLUE, android.graphics.Color.GREEN)
    private var taken = 0

    override fun isAvailable(context: Context): Boolean = true

    @Composable
    override fun Preview(modifier: Modifier) {
        Box(modifier = modifier.background(Color.DarkGray))
    }

    override suspend fun takePhoto(flash: FlashMode): ByteArray? = appSolidJpeg(colors[taken++ % colors.size])
}

internal fun appSolidJpeg(color: Int): ByteArray {
    val bitmap = Bitmap.createBitmap(SOLID_WIDTH, SOLID_HEIGHT, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawColor(color)
    val output = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, SOLID_JPEG_QUALITY, output)
    bitmap.recycle()
    return output.toByteArray()
}

internal fun appCenterPixel(jpeg: ByteArray): Int {
    val bitmap = checkNotNull(BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)) { "Photo is not an image" }
    val pixel = bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
    bitmap.recycle()
    return pixel
}

internal object AppScanAnswers {
    private val monstera =
        ScanCandidate(
            speciesId = "monstera-deliciosa",
            latinName = "Monstera deliciosa",
            commonName = "Monstera",
            otherCommonNames = emptyList(),
            score = 0.90,
            gardenPlant = false,
            referencePhotos = listOf("https://example.invalid/m1.jpg"),
        )

    val identified: ScanResult =
        ScanResult.Identified(
            scanId = "6f1c2d1e-4b7a-4c55-9d8e-0a1b2c3d4e5f",
            provider = IdentificationProvider.PLANT_ID,
            reranked = false,
            candidates = listOf(monstera),
        )

    val noPlant: ScanResult =
        ScanResult.NoPlant(
            scanId = "1c1c1c1c-2222-4333-8444-555566667777",
            provider = IdentificationProvider.PLANT_ID,
        )
}
