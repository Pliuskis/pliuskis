package lt.setkus.pliuskis.feature.camera

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import lt.setkus.pliuskis.core.presentation.camera.FlashMode

interface CameraCapture {
    val hasFlash: Boolean
        get() = true

    fun isAvailable(context: Context): Boolean

    @Composable
    fun Preview(modifier: Modifier)

    suspend fun takePhoto(flash: FlashMode): ByteArray?
}
