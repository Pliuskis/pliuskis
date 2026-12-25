package lt.setkus.pliuskis.core.scan

interface ScanRepository {
    suspend fun identify(
        photos: List<ByteArray>,
        onPhotosSent: () -> Unit,
    ): ScanResult
}
