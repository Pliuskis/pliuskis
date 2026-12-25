package lt.setkus.pliuskis.core.carecard

class CareCardNetworkException(
    cause: Throwable? = null,
) : Exception("The care card API could not be reached", cause)

class CareCardUnavailableException(
    status: Int,
) : Exception("The care card API answered HTTP $status")
