package lt.setkus.pliuskis.shared

import org.koin.mp.KoinPlatform

fun createPhotoTrainingChoice(): PhotoTrainingSetting = PhotoTrainingSetting(KoinPlatform.getKoin().get())

fun createInMemoryPhotoTrainingChoice(initial: Boolean): PhotoTrainingSetting =
    PhotoTrainingSetting(InMemoryPhotoTrainingChoice(initial))
