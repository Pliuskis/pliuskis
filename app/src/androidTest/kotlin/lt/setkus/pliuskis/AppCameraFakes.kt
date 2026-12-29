package lt.setkus.pliuskis

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.app.ActivityOptionsCompat
import androidx.test.platform.app.InstrumentationRegistry
import lt.setkus.pliuskis.core.presentation.camera.FlashMode
import lt.setkus.pliuskis.feature.camera.CameraCapture
import java.io.ByteArrayOutputStream
import java.io.File

private const val APP_FIXTURE_WIDTH = 640
private const val APP_FIXTURE_HEIGHT = 480
private const val APP_FIXTURE_JPEG_QUALITY = 90

internal class AppFakeCameraCapture : CameraCapture {
    private val photo = appFixtureJpeg()

    override fun isAvailable(context: Context): Boolean = true

    @Composable
    override fun Preview(modifier: Modifier) {
        Box(modifier = modifier.background(Color.DarkGray))
    }

    override suspend fun takePhoto(flash: FlashMode): ByteArray? = photo
}

internal class AppPhotoPickerRegistry : ActivityResultRegistry() {
    @Volatile
    var answer: Uri? = null

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?,
    ) {
        check(contract is ActivityResultContracts.PickVisualMedia) { "Unexpected contract $contract" }
        dispatchResult(requestCode, answer)
    }
}

internal class CameraPermissionContext(
    base: Context,
    private val cameraGranted: Boolean,
) : ContextWrapper(base) {
    private val cameraResult: Int
        get() = if (cameraGranted) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED

    override fun checkPermission(
        permission: String,
        pid: Int,
        uid: Int,
    ): Int = if (permission == Manifest.permission.CAMERA) cameraResult else super.checkPermission(permission, pid, uid)

    override fun checkSelfPermission(permission: String): Int =
        if (permission == Manifest.permission.CAMERA) cameraResult else super.checkSelfPermission(permission)
}

internal fun appFixtureJpeg(): ByteArray {
    val bitmap = Bitmap.createBitmap(APP_FIXTURE_WIDTH, APP_FIXTURE_HEIGHT, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawColor(android.graphics.Color.GREEN)
    val output = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, APP_FIXTURE_JPEG_QUALITY, output)
    bitmap.recycle()
    return output.toByteArray()
}

internal fun appFixtureUri(): Uri {
    val cacheDir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
    val file = File.createTempFile("story3-app-gallery", ".jpg", cacheDir)
    file.writeBytes(appFixtureJpeg())
    return Uri.fromFile(file)
}
