package lt.setkus.pliuskis.core.scan

class PhotoTooLargeException : Exception("A photo is too large for the scan API")

class UnsupportedPhotoException : Exception("A photo is neither a JPEG nor a PNG")

class IdentificationUnavailableException : Exception("No identification service answered")

class BadScanRequestException : Exception("The scan API refused the request")

class ScanNetworkException(
    cause: Throwable? = null,
) : Exception("The scan API could not be reached", cause)

class ScanSignInRequiredException : Exception("A scan needs a signed-in session")

class AppNotGenuineException : Exception("The scan API did not accept the app as genuine")
