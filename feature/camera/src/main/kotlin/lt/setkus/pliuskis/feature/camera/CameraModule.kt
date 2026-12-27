package lt.setkus.pliuskis.feature.camera

import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.data.photo.AndroidPhotoProcessor
import lt.setkus.pliuskis.data.photo.PhotoProcessor
import org.koin.dsl.module

val cameraModule =
    module {
        single { ScanAttempts() }
        single<PhotoProcessor> { AndroidPhotoProcessor() }
        factory<CameraCapture> { CameraXCapture() }
    }
